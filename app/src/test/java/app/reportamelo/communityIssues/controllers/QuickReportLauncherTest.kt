package app.reportamelo.communityIssues.controllers

import app.reportamelo.communityIssues.datamodel.LocatorDAO
import app.reportamelo.communityIssues.datamodel.QuickReportPlace
import app.reportamelo.models.Coordinate
import app.reportamelo.models.ReportSpot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickReportLauncherTest {

    private val place = Coordinate(13.7264, -89.1807)
    private val found = QuickReportPlace.Found(LocatorDAO.defaultLocator(), "Calle Principal")

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun launcher(
        reportsCount: Int = 0,
        spot: ReportSpot? = null,
        lookUpPlace: suspend (Coordinate) -> QuickReportPlace = { found }
    ) = QuickReportLauncher(
        limits = CreateReportViewModel(counterProvider = { reportsCount }, entitlementChecker = {}),
        reportedSpot = { spot },
        lookUpPlace = lookUpPlace
    )

    @Test
    fun `a press opens the popup once the place is checked`() {
        val answer = CompletableDeferred<QuickReportPlace>()
        val launcher = launcher(lookUpPlace = { answer.await() })

        assertTrue(launcher.longPress(place))
        assertEquals(QuickReportLauncherState(pressedPlace = place, isChecking = true), launcher.state.value)
        // Another press meanwhile doesn't move the marker
        assertFalse(launcher.longPress(Coordinate(13.0, -89.0)))

        answer.complete(found)
        val state = launcher.state.value
        assertFalse(state.isChecking)
        assertEquals(place, state.pressedPlace)
        assertEquals(place, state.presented?.coordinate)
        assertEquals(found, state.presented?.state?.value?.place)
        assertEquals(false, state.presented?.isNearReport)

        launcher.close()
        assertEquals(QuickReportLauncherState(), launcher.state.value)
    }

    @Test
    fun `warns when there is already a report in the place`() {
        val launcher = launcher(spot = ReportSpot("next", place.lat, place.lng))
        launcher.longPress(place)
        assertEquals(true, launcher.state.value.presented?.isNearReport)
    }

    @Test
    fun `a place without an address still opens the popup`() {
        val launcher = launcher(lookUpPlace = { QuickReportPlace.Failed })
        launcher.longPress(place)
        assertEquals(QuickReportPlace.Failed, launcher.state.value.presented?.state?.value?.place)
    }

    @Test
    fun `a place out of bounds opens nothing`() {
        val launcher = launcher(lookUpPlace = { QuickReportPlace.NotSupported })
        launcher.longPress(place)
        assertEquals(QuickReportLauncherState(showOutOfBounds = true), launcher.state.value)

        launcher.dismissOutOfBounds()
        assertEquals(QuickReportLauncherState(), launcher.state.value)
    }

    @Test
    fun `the limit comes before the popup`() {
        val overLimit = CreateReportViewModel.MAX_REPORTS_PER_PAID_USERS + 1
        val launcher = launcher(reportsCount = overLimit)

        launcher.longPress(place)
        assertTrue(launcher.state.value.showReportLimit)
        assertNull(launcher.state.value.presented)

        launcher.answerLimit(InteractionType.VIEW_AD)
        assertFalse(launcher.state.value.showReportLimit)
        assertEquals(place, launcher.state.value.presented?.coordinate)
    }

    @Test
    fun `turning down the ways past the limit closes everything`() {
        val overLimit = CreateReportViewModel.MAX_REPORTS_PER_PAID_USERS + 1
        val launcher = launcher(reportsCount = overLimit)
        launcher.longPress(place)

        launcher.answerLimit(InteractionType.NO_THANKS)

        assertEquals(QuickReportLauncherState(), launcher.state.value)
    }

    @Test
    fun `leaving a form goes back to the popup`() {
        val launcher = launcher()
        launcher.longPress(place)

        launcher.openForm(QuickReportForm.OTHER_PROBLEM)
        assertEquals(QuickReportForm.OTHER_PROBLEM, launcher.state.value.form)

        launcher.closeForm()
        assertNull(launcher.state.value.form)
        assertNotNull(launcher.state.value.presented)
    }
}
