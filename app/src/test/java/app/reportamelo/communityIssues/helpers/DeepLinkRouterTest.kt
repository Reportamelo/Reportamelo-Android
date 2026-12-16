package app.reportamelo.communityIssues.helpers

import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.communityIssues.ui.screens.modals.ProfileDestinations
import app.reportamelo.models.MapExplorerReport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeepLinkRouterTest {

    // https://development-share.reportamelo.app/40nPehqkecslz7GJ/report/20260906/SSC/SV/baches
    private val reportSegments = listOf("40nPehqkecslz7GJ", "report", "20260906", "SSC", "SV", "baches")
    private val expectedReportId = "SV-SSC-20260906-40nPehqkecslz7GJ"

    private val loadedReport = DeepLinkPlaceholderReport.copy(
        id = expectedReportId,
        title = "Baches",
        shareUrl = "/40nPehqkecslz7GJ/report/20260906/SSC/SV/baches"
    )

    private fun TestScope.router(
        loader: suspend (String) -> MapExplorerReport
    ) = DeepLinkRouter(
        // Same scheduler as the test (not backgroundScope) so advanceUntilIdle runs the request
        scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler)),
        reportLoader = loader
    )

    // region deepLinkHandler

    @Test
    fun `deepLinkHandler parses a report share link into its parts`() {
        val deepLink = deepLinkHandler(reportSegments)!!

        assertEquals("40nPehqkecslz7GJ", deepLink.resourceHash)
        assertEquals(DeepLinkHandlerType.REPORT, deepLink.type)
        assertEquals("20260906", deepLink.date)
        assertEquals("SSC", deepLink.cityCode)
        assertEquals("SV", deepLink.countryCode)
        assertEquals("baches", deepLink.slug)
        assertEquals(expectedReportId, deepLink.reportId)
    }

    @Test
    fun `deepLinkHandler ignores links without all the parts`() {
        assertNull(deepLinkHandler(emptyList()))
        assertNull(deepLinkHandler(listOf("40nPehqkecslz7GJ", "report", "20260906")))
    }

    @Test
    fun `deepLinkHandler maps the resource type`() {
        fun typeOf(type: String) = deepLinkHandler(
            reportSegments.toMutableList().apply { set(1, type) }
        )!!.type

        assertEquals(DeepLinkHandlerType.PETITION, typeOf("petition"))
        assertEquals(DeepLinkHandlerType.UPDATE_INFO, typeOf("update-info"))
        assertEquals(DeepLinkHandlerType.UNKNOWN, typeOf("something-else"))
    }

    // endregion

    // region DeepLinkRouter

    @Test
    fun `a link received before the tabs are ready waits until processPendingDeepLink`() = runTest {
        val requested = mutableListOf<String>()
        val router = router { id -> requested += id; loadedReport }
        val deepLink = deepLinkHandler(reportSegments)!!

        router.handleDeepLink(deepLink)
        runCurrent()

        assertEquals(deepLink, router.pendingDeepLink)
        assertTrue(requested.isEmpty())
        assertFalse(router.isPresented.value)

        router.isReadyToRoute = true
        router.processPendingDeepLink()
        advanceUntilIdle()

        assertNull(router.pendingDeepLink)
        assertEquals(listOf(expectedReportId), requested)
    }

    @Test
    fun `a report link switches to the map tab and shows the sheet loading, then the report`() = runTest {
        val response = CompletableDeferred<MapExplorerReport>()
        val router = router { response.await() }
        router.isReadyToRoute = true
        router.report.value = loadedReport.copy(id = "previous")

        router.handleDeepLink(deepLinkHandler(reportSegments)!!)
        runCurrent()

        assertEquals(1, router.activeTab.value)
        assertEquals(expectedReportId, router.activeReportID)
        assertTrue(router.isPresented.value)
        assertTrue(router.isLoading.value)
        assertNull("The previous report must not show behind the skeleton", router.report.value)

        response.complete(loadedReport)
        advanceUntilIdle()

        assertFalse(router.isLoading.value)
        assertTrue(router.isPresented.value)
        assertEquals(loadedReport, router.report.value)
        assertFalse(router.presentAlert.value)
    }

    @Test
    fun `a link to a missing report closes the sheet and tells the user`() = runTest {
        val router = router { throw CommonIntercommunicationErrors.NotFound }
        router.isReadyToRoute = true

        router.handleDeepLink(deepLinkHandler(reportSegments)!!)
        advanceUntilIdle()

        assertFalse(router.isPresented.value)
        assertFalse(router.isLoading.value)
        assertTrue(router.presentAlert.value)
        assertEquals("That link does not exist", router.message.value)

        router.dismissAlert()
        assertFalse(router.presentAlert.value)
    }

    @Test
    fun `an invalid link tells the user it is invalid`() = runTest {
        val router = router { throw CommonIntercommunicationErrors.InvalidPetition("INVALID_ID") }
        router.isReadyToRoute = true

        router.handleDeepLink(deepLinkHandler(reportSegments)!!)
        advanceUntilIdle()

        assertTrue(router.presentAlert.value)
        assertEquals("That link is invalid", router.message.value)
    }

    @Test
    fun `any other failure shows a generic message`() = runTest {
        val router = router { throw CommonIntercommunicationErrors.GenericError("boom") }
        router.isReadyToRoute = true

        router.handleDeepLink(deepLinkHandler(reportSegments)!!)
        advanceUntilIdle()

        assertTrue(router.presentAlert.value)
        assertEquals("Something went wrong", router.message.value)
    }

    @Test
    fun `non report links are ignored`() = runTest {
        val requested = mutableListOf<String>()
        val router = router { id -> requested += id; loadedReport }
        router.isReadyToRoute = true

        router.handleDeepLink(
            deepLinkHandler(reportSegments.toMutableList().apply { set(1, "petition") })!!
        )
        advanceUntilIdle()

        assertTrue(requested.isEmpty())
        assertFalse(router.isPresented.value)
        assertEquals(0, router.activeTab.value)
    }

    // endregion

    // region Push notification routes

    @Test
    fun `route reports push opens My Reports on the profile tab like iOS`() = runTest {
        ProfileRouter.shared.consume()
        val router = router { loadedReport }
        router.isReadyToRoute = true

        router.openMyReports()

        assertEquals(4, router.activeTab.value)
        assertEquals(ProfileRouter.Request(ProfileDestinations.REPORTS), ProfileRouter.shared.request.value)
        ProfileRouter.shared.consume()
    }

    @Test
    fun `handleNotificationTap maps the backend payload route reports to My Reports`() {
        val shared = DeepLinkRouter.shared
        val wasReady = shared.isReadyToRoute
        shared.isReadyToRoute = false
        try {
            // Payload of FCMMessage{Title, Body, Data: {"route": "reports"}} in the Go service
            AppNotificationManager.handleNotificationTap(mapOf("route" to "reports"))

            assertEquals(DeepLinkRouter.PushRoute.MyReports, shared.pendingPushRoute)
        } finally {
            shared.pendingPushRoute = null
            shared.isReadyToRoute = wasReady
        }
    }

    @Test
    fun `route reports push on a cold start waits for the tabs and wins over a pending link`() = runTest {
        ProfileRouter.shared.consume()
        val requested = mutableListOf<String>()
        val router = router { id -> requested += id; loadedReport }

        router.handleDeepLink(deepLinkHandler(reportSegments)!!)
        router.openMyReports()

        assertEquals(0, router.activeTab.value)
        assertNull(ProfileRouter.shared.request.value)

        router.isReadyToRoute = true
        router.processPendingDeepLink()
        advanceUntilIdle()

        assertEquals(4, router.activeTab.value)
        assertEquals(
            ProfileDestinations.REPORTS,
            ProfileRouter.shared.request.value?.destination
        )
        assertNull(router.pendingDeepLink)
        assertNull(router.pendingPushRoute)
        assertTrue(requested.isEmpty())
        ProfileRouter.shared.consume()
    }

    @Test
    fun `reportId push opens that report on the map tab`() = runTest {
        val requested = mutableListOf<String>()
        val router = router { id -> requested += id; loadedReport }
        router.isReadyToRoute = true

        router.openReport(expectedReportId)
        advanceUntilIdle()

        assertEquals(1, router.activeTab.value)
        assertEquals(listOf(expectedReportId), requested)
        assertEquals(loadedReport, router.report.value)
    }

    // endregion

    // region Create report link (welcome email)

    @Test
    fun `isCreateReportLink matches only reports create`() {
        // https://reportamelo.app/reports/create and with a trailing slash
        assertTrue(isCreateReportLink(listOf("reports", "create")))
        assertTrue(isCreateReportLink(listOf("reports", "create", "")))

        assertFalse(isCreateReportLink(emptyList()))
        assertFalse(isCreateReportLink(listOf("reports")))
        assertFalse(isCreateReportLink(listOf("reports", "create", "extra")))
        assertFalse(isCreateReportLink(listOf("legal", "terms")))
        assertFalse(isCreateReportLink(reportSegments))
    }

    @Test
    fun `create report link opens the create report tab`() = runTest {
        val router = router { loadedReport }
        router.isReadyToRoute = true

        router.openCreateReport()

        assertEquals(5, router.activeTab.value)
        assertTrue(router.createReportRequested.value)
        assertFalse(router.isPresented.value)

        router.consumeCreateReportRequest()
        assertFalse(router.createReportRequested.value)
    }

    @Test
    fun `create report link asks to navigate again even when activeTab already points to it`() = runTest {
        val router = router { loadedReport }
        router.isReadyToRoute = true
        router.activeTab.value = 5

        router.openCreateReport()

        assertTrue(router.createReportRequested.value)
    }

    @Test
    fun `create report link on a cold start waits for the tabs`() = runTest {
        val requested = mutableListOf<String>()
        val router = router { id -> requested += id; loadedReport }

        router.handleDeepLink(deepLinkHandler(reportSegments)!!)
        router.openCreateReport()

        assertEquals(DeepLinkRouter.PushRoute.CreateReport, router.pendingPushRoute)
        assertFalse(router.createReportRequested.value)

        router.isReadyToRoute = true
        router.processPendingDeepLink()
        advanceUntilIdle()

        assertEquals(5, router.activeTab.value)
        assertTrue(router.createReportRequested.value)
        assertNull(router.pendingDeepLink)
        assertNull(router.pendingPushRoute)
        assertTrue(requested.isEmpty())
    }

    // endregion
}
