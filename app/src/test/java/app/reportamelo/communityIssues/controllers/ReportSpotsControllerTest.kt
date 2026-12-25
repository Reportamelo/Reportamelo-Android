package app.reportamelo.communityIssues.controllers

import app.reportamelo.communityIssues.helpers.maps.SpotsArea
import app.reportamelo.models.Coordinate
import app.reportamelo.models.ReportSpot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ReportSpotsControllerTest {

    /** Records the requests and answers with the given spots. */
    private class Backend(var spots: List<ReportSpot>) {
        var fails = false
        var gate: CompletableDeferred<Unit>? = null
        val requests = mutableListOf<SpotsArea>()

        suspend fun load(area: SpotsArea): List<ReportSpot> {
            requests += area
            val answer = spots
            gate?.await()
            if (fails) throw IOException("offline")
            return answer
        }
    }

    private val place = Coordinate(13.7264, -89.1807)
    private val nextBlock = Coordinate(13.7274, -89.1807)
    private val anotherTown = Coordinate(13.7364, -89.1807)

    // 0.0001 degrees of latitude are about 11 meters
    private val next = ReportSpot("next", 13.7265, -89.1807)
    private val far = ReportSpot("far", 13.7284, -89.1807)

    private fun controller(backend: Backend, modifyingReportId: String? = null) = ReportSpotsController(
        scope = CoroutineScope(UnconfinedTestDispatcher()),
        modifyingReportId = modifyingReportId,
        loadSpots = backend::load
    )

    private fun ReportSpotsController.moveTo(place: Coordinate) = mapDidMove(SpotsArea(place, 150.0))

    @Test
    fun `warns only when the picked place is reported`() {
        val controller = controller(Backend(listOf(next, far)))

        controller.moveTo(place)
        assertEquals(ReportSpotsState(listOf(next, far), next, isTipVisible = true), controller.state.value)

        controller.moveTo(nextBlock)
        assertEquals(ReportSpotsState(listOf(next, far), null, isTipVisible = false), controller.state.value)
    }

    @Test
    fun `picks the nearest spot when there are several`() {
        val closest = ReportSpot("closest", 13.72645, -89.1807)
        val controller = controller(Backend(listOf(next, closest)))

        controller.moveTo(place)

        assertEquals(closest, controller.state.value.spotInPlace)
    }

    @Test
    fun `a closed tip comes back with the next spot`() {
        val controller = controller(Backend(listOf(next, far)))
        controller.moveTo(place)
        controller.dismissTip()

        controller.moveTo(Coordinate(13.72645, -89.1807))
        assertEquals(next, controller.state.value.spotInPlace)
        assertFalse(controller.state.value.isTipVisible)

        controller.moveTo(far.coordinate)
        assertEquals(far, controller.state.value.spotInPlace)
        assertTrue(controller.state.value.isTipVisible)
    }

    @Test
    fun `ignores the spot of the report being modified`() {
        val controller = controller(Backend(listOf(next, far)), modifyingReportId = "next")

        controller.moveTo(place)

        assertEquals(listOf(far), controller.state.value.spots)
        assertNull(controller.state.value.spotInPlace)
    }

    @Test
    fun `requests again only outside the loaded area`() {
        val backend = Backend(listOf(next))
        val controller = controller(backend)

        controller.moveTo(place)
        controller.moveTo(nextBlock)
        assertEquals(1, backend.requests.size)

        controller.moveTo(anotherTown)
        assertEquals(2, backend.requests.size)
    }

    @Test
    fun `does not repeat a request in progress that covers the new place`() {
        val backend = Backend(listOf(next))
        val gate = CompletableDeferred<Unit>()
        backend.gate = gate
        val controller = controller(backend)

        controller.moveTo(nextBlock)
        controller.moveTo(place)
        gate.complete(Unit)

        assertEquals(1, backend.requests.size)
        // The response is checked against the last picked place
        assertEquals(next, controller.state.value.spotInPlace)
    }

    @Test
    fun `keeps the spots when a request fails and asks again`() {
        val backend = Backend(listOf(next))
        val controller = controller(backend)
        controller.moveTo(place)

        backend.fails = true
        controller.moveTo(anotherTown)
        assertEquals(listOf(next), controller.state.value.spots)

        // The area wasn't loaded, so it is requested again
        controller.moveTo(anotherTown)
        assertEquals(3, backend.requests.size)
    }

    @Test
    fun `a late response does not replace the spots of the place the user went back to`() {
        val backend = Backend(listOf(next))
        val controller = controller(backend)
        controller.moveTo(place)

        val gate = CompletableDeferred<Unit>()
        backend.gate = gate
        backend.spots = listOf(far)
        controller.moveTo(anotherTown)
        controller.moveTo(place)
        gate.complete(Unit)

        assertEquals(listOf(next), controller.state.value.spots)
    }

    @Test
    fun `the radius stays in the limits of the endpoint`() {
        val near = SpotsArea(place, 5.0)
        val country = SpotsArea(place, 150_000.0)

        assertEquals(100.0, near.radius, 0.0)
        assertEquals(500.0, near.widened.radius, 0.0)
        assertEquals(3_000.0, country.radius, 0.0)
        assertEquals(3_000.0, country.widened.radius, 0.0)
    }

    @Test
    fun `tells the report that is already in a place`() = runTest {
        val backend = Backend(listOf(far, next))

        assertEquals(next, ReportSpotsController.reportedSpot(place, backend::load))
        assertNull(ReportSpotsController.reportedSpot(anotherTown, backend::load))

        // Without an answer the report can be created anyway
        backend.fails = true
        assertNull(ReportSpotsController.reportedSpot(place, backend::load))
    }
}
