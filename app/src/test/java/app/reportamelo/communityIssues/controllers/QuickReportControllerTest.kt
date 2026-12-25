package app.reportamelo.communityIssues.controllers

import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.commons.CreationMode
import app.reportamelo.communityIssues.datamodel.LocatorDAO
import app.reportamelo.communityIssues.datamodel.QuickReportOption
import app.reportamelo.communityIssues.datamodel.QuickReportPlace
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.models.Coordinate
import app.reportamelo.models.CustomizedResponse
import app.reportamelo.models.Report
import app.reportamelo.models.ReportSessionResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickReportControllerTest {

    private val place = Coordinate(13.6769, -89.2797)
    private val locator = LocatorDAO.defaultLocator("Calle Principal, Santa Tecla", place.lat, place.lng)
        .copy(cityId = "santa-tecla", groupingNameCode = "LLS", groupingId = "la-libertad-sur")
    private val found = QuickReportPlace.Found(locator, "Calle Principal")
    private val map = MapExplorerViewModel()

    private val sent = mutableListOf<Report>()
    private val sentHeaders = mutableListOf<List<String?>>()
    private var gate: CompletableDeferred<Unit>? = null
    private var startError: Exception? = null
    private var createError: Exception? = null
    private var linkError: Exception? = null
    private var counted = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ReportDataModel.shared.clear()
    }

    @After
    fun tearDown() {
        ReportDataModel.shared.clear()
        Dispatchers.resetMain()
    }

    private fun controller(
        place: QuickReportPlace = found,
        lookUpPlace: suspend (Coordinate) -> QuickReportPlace = { found }
    ) = QuickReportController(
        coordinate = this.place,
        place = place,
        isNearReport = false,
        scope = CoroutineScope(UnconfinedTestDispatcher()),
        lookUpPlace = lookUpPlace,
        sender = ReportController(
            startReportProvider = {
                startError?.let { throw it }
                CustomizedResponse("", "", ReportSessionResponse("container", "hash", "20261225"))
            },
            createReportProvider = { report, country, city, hash, container, groupingCode, grouping ->
                gate?.await()
                createError?.let { throw it }
                sent += report
                sentHeaders += listOf(country, city, hash, container, groupingCode, grouping)
                "SV-LLS-20261225-hash"
            },
            createShareableLinkProvider = {
                linkError?.let { throw it }
                "/share/report"
            },
            isGuestUserProvider = { false },
            increaseCounterProvider = { counted += 1 },
            map = map
        ),
        map = map
    )

    @Test
    fun `sends the texts the backend confirms without photos`() {
        // Same table as lambdas/classifier/internal/utils/express.go
        val expected = mapOf(
            QuickReportOption.POTHOLE to Triple(1, "Pothole", "A pothole was reported at this location."),
            QuickReportOption.STREET_LIGHT to
                Triple(5, "Burned out light", "A burned out street light was reported at this location."),
            QuickReportOption.FALLEN_TREE to Triple(6, "Fallen tree", "A fallen tree was reported at this location.")
        )

        QuickReportOption.entries.forEach { option ->
            controller().submit(option)
            val report = sent.last()
            assertEquals(expected[option], Triple(report.matterToSolveId, report.title, report.description))
            assertEquals(CreationMode.EXPRESS, report.creationMode)
            assertTrue(report.attachmentRequests.isEmpty())
        }
    }

    @Test
    fun `the report is filed under the city of the pressed place`() {
        controller().submit(QuickReportOption.POTHOLE)

        val report = sent.single()
        assertEquals(place, report.coordinate)
        assertEquals("santa-tecla", report.cityId)
        assertEquals("Calle Principal, Santa Tecla", report.address)
        assertEquals("container", report.reportContainer)
        assertEquals(
            listOf("SV", "santa-tecla", "hash", "container", "LLS", "la-libertad-sur"),
            sentHeaders.single()
        )
    }

    @Test
    fun `the report is on the map while it is being sent`() {
        gate = CompletableDeferred()
        val controller = controller()

        controller.submit(QuickReportOption.POTHOLE)
        assertEquals(QuickReportPhase.SENDING, controller.state.value.phase)
        val provisional = map.visibleReports.value.single()
        assertEquals(place, Coordinate(provisional.lat, provisional.lng))
        assertNotEquals("SV-LLS-20261225-hash", provisional.id)

        // A second tap doesn't send it twice
        controller.submit(QuickReportOption.FALLEN_TREE)

        gate?.complete(Unit)
        val report = map.visibleReports.value.single()
        assertEquals("SV-LLS-20261225-hash", report.id)
        assertEquals("/share/report", report.shareUrl)
        assertEquals(1, sent.size)
        assertEquals(1, counted)

        val state = controller.state.value
        assertEquals(QuickReportPhase.SUBMITTED, state.phase)
        assertEquals(QuickReportOption.POTHOLE, state.submittedOption)
        assertEquals("SV-LLS-20261225-hash", state.reportId)
        assertEquals("/share/report", state.shareLink)
    }

    @Test
    fun `a report that fails leaves the map and can be sent again`() {
        createError = CommonIntercommunicationErrors.NetworkError("offline")
        val controller = controller()

        controller.submit(QuickReportOption.POTHOLE)
        assertEquals(QuickReportPhase.CHOOSING, controller.state.value.phase)
        assertTrue(controller.state.value.showSendError)
        assertTrue(map.visibleReports.value.isEmpty())
        assertEquals(0, counted)
        assertNull(controller.reportToModify())

        controller.dismissSendError()
        createError = null
        controller.submit(QuickReportOption.POTHOLE)
        assertEquals(QuickReportPhase.SUBMITTED, controller.state.value.phase)
        assertFalse(controller.state.value.showSendError)
    }

    @Test
    fun `nothing is sent without a session of the backend`() {
        startError = CommonIntercommunicationErrors.NetworkError("offline")
        val controller = controller()

        controller.submit(QuickReportOption.POTHOLE)

        assertTrue(sent.isEmpty())
        assertTrue(controller.state.value.showSendError)
        assertTrue(map.visibleReports.value.isEmpty())
    }

    @Test
    fun `a missing link doesn't undo the report`() {
        linkError = CommonIntercommunicationErrors.NetworkError("offline")
        val controller = controller()

        controller.submit(QuickReportOption.POTHOLE)

        assertEquals(QuickReportPhase.SUBMITTED, controller.state.value.phase)
        assertNull(controller.state.value.shareLink)
        assertEquals(listOf("SV-LLS-20261225-hash"), map.visibleReports.value.map { it.id })
    }

    @Test
    fun `an unknown place has to be looked up before sending`() {
        val controller = controller(place = QuickReportPlace.Failed)

        controller.submit(QuickReportOption.POTHOLE)
        assertTrue(sent.isEmpty())

        controller.resolvePlace()
        assertEquals(found, controller.state.value.place)
        controller.submit(QuickReportOption.POTHOLE)
        assertEquals(1, sent.size)
    }

    @Test
    fun `the draft of the full form is left alone`() {
        ReportDataModel.shared.updateTitle("My own report")

        controller().submit(QuickReportOption.POTHOLE)

        assertEquals("My own report", ReportDataModel.shared.report.value.title)
        assertNull(ReportDataModel.shared.report.value.creationMode)
    }

    @Test
    fun `the sent report can be modified without changing the original`() {
        val controller = controller()
        controller.submit(QuickReportOption.POTHOLE)

        val report = requireNotNull(controller.reportToModify())
        assertEquals("SV-LLS-20261225-hash", report.id)
        assertEquals("santa-tecla", report.cityId)
        assertEquals("container", report.reportContainer)
        assertEquals("/share/report", report.shareUrl)

        report.title = "Changed"
        assertEquals("Pothole", controller.reportToModify()?.title)
    }
}
