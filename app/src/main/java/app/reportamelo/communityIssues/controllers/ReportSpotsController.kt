package app.reportamelo.communityIssues.controllers

import app.reportamelo.communityIssues.helpers.maps.SpotsArea
import app.reportamelo.communityIssues.helpers.maps.distanceTo
import app.reportamelo.models.Coordinate
import app.reportamelo.models.ReportSpot
import app.reportamelo.repository.MapExplorerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ReportSpotsState(
    val spots: List<ReportSpot> = emptyList(),
    /** The spot that is already in the picked place. */
    val spotInPlace: ReportSpot? = null,
    val isTipVisible: Boolean = false
)

/**
 * Keeps the places already reported around the map where a citizen picks the location of a report,
 * and tells when the picked place is one of them.
 *
 * It isn't a ViewModel on purpose: it lives as long as the location step, so each report starts
 * with fresh spots and is warned again.
 *
 * @param modifyingReportId the report being modified, whose own spot is left out.
 */
class ReportSpotsController(
    private val scope: CoroutineScope,
    private val modifyingReportId: String? = null,
    private val loadSpots: suspend (SpotsArea) -> List<ReportSpot> = ::loadSpots
) {
    companion object {
        /** Up to this distance, in meters, two reports are considered to be in the same place. */
        const val SAME_PLACE_DISTANCE = 30.0

        private suspend fun loadSpots(area: SpotsArea): List<ReportSpot> =
            MapExplorerRepository.spots(area.center, area.radius.roundToInt())

        /** The report that is already in a [place], for when there is no map moving under it. */
        suspend fun reportedSpot(
            place: Coordinate,
            loadSpots: suspend (SpotsArea) -> List<ReportSpot> = ::loadSpots
        ): ReportSpot? = try {
            nearestSpot(place, loadSpots(SpotsArea(place, SAME_PLACE_DISTANCE)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The spots are only a hint: a report can be created without them
            null
        }

        private fun nearestSpot(place: Coordinate, spots: List<ReportSpot>): ReportSpot? =
            spots
                .map { spot -> spot to place.distanceTo(spot.coordinate) }
                .filter { (_, distance) -> distance <= SAME_PLACE_DISTANCE }
                .minByOrNull { (_, distance) -> distance }
                ?.first
    }

    private val _state = MutableStateFlow(ReportSpotsState())
    val state: StateFlow<ReportSpotsState> = _state.asStateFlow()

    private var loadedArea: SpotsArea? = null
    private var pickedPlace: Coordinate? = null
    private var loadJob: Job? = null
    private var requestedArea: SpotsArea? = null

    /** Call it when the map stops moving: the picked place is the center of [visibleArea]. */
    fun mapDidMove(visibleArea: SpotsArea) {
        pickedPlace = visibleArea.center
        checkPickedPlace()

        if (loadJob?.isActive == true && requestedArea?.contains(visibleArea) == true) return
        // Also when the area is already loaded: a late response would replace its spots
        loadJob?.cancel()
        if (loadedArea?.contains(visibleArea) == true) return

        val area = visibleArea.widened
        requestedArea = area
        loadJob = scope.launch {
            val found = try {
                loadSpots(area)
            } catch (_: Exception) {
                // The spots are only a hint: a report can be created without them
                return@launch
            }
            ensureActive()
            loadedArea = area
            _state.update { state -> state.copy(spots = found.filter { it.id != modifyingReportId }) }
            checkPickedPlace()
        }
    }

    fun dismissTip() {
        _state.update { it.copy(isTipVisible = false) }
    }

    private fun checkPickedPlace() {
        val place = pickedPlace ?: return
        _state.update { state ->
            val nearest = nearestSpot(place, state.spots)

            // A tip closed by the user stays closed until another spot is picked
            if (nearest?.id == state.spotInPlace?.id) {
                state
            } else {
                state.copy(spotInPlace = nearest, isTipVisible = nearest != null)
            }
        }
    }
}
