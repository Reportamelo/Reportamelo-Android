package app.reportamelo.communityIssues.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.reportamelo.communityIssues.datamodel.LocatorDAO
import app.reportamelo.communityIssues.datamodel.QuickReportPlace
import app.reportamelo.models.Coordinate
import app.reportamelo.models.ReportSpot
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The full form opened from the popup of a quick report. */
enum class QuickReportForm { OTHER_PROBLEM, MODIFY }

data class QuickReportLauncherState(
    /** Where the map was pressed, while its popup is open or about to open. */
    val pressedPlace: Coordinate? = null,
    val isChecking: Boolean = false,
    /** The report whose popup is open. */
    val presented: QuickReportController? = null,
    val form: QuickReportForm? = null,
    val showReportLimit: Boolean = false,
    val showOutOfBounds: Boolean = false
)

/**
 * Checks a place pressed on the map, and opens the popup to report a problem there.
 *
 * It also keeps what is open: the full form locks the orientation, which recreates the activity.
 */
class QuickReportLauncher(
    private val limits: CreateReportViewModel = CreateReportViewModel(),
    private val reportedSpot: suspend (Coordinate) -> ReportSpot? = { ReportSpotsController.reportedSpot(it) },
    private val lookUpPlace: suspend (Coordinate) -> QuickReportPlace
) : ViewModel() {

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                QuickReportLauncher(lookUpPlace = { LocatorDAO.lookUpPlace(application, it) })
            }
        }
    }

    private val _state = MutableStateFlow(QuickReportLauncherState())
    val state: StateFlow<QuickReportLauncherState> = _state.asStateFlow()

    /** The report that opens if the citizen gets past the limit. */
    private var waiting: QuickReportController? = null

    /** Returns whether the press was taken: it isn't while another one is open or being checked. */
    fun longPress(place: Coordinate): Boolean {
        if (_state.value.pressedPlace != null) return false
        _state.update { it.copy(pressedPlace = place, isChecking = true) }
        viewModelScope.launch { check(place) }
        return true
    }

    private suspend fun check(coordinate: Coordinate) = coroutineScope {
        val count = async { limits.refreshReportsCount() }
        val spot = async { reportedSpot(coordinate) }

        val place = lookUpPlace(coordinate)
        if (place == QuickReportPlace.NotSupported) {
            // Nothing can be reported there: the other answers don't matter
            coroutineContext.cancelChildren()
            _state.value = QuickReportLauncherState(showOutOfBounds = true)
            return@coroutineScope
        }

        count.await()
        val report = QuickReportController(
            coordinate = coordinate,
            place = place,
            isNearReport = spot.await() != null,
            scope = viewModelScope,
            lookUpPlace = lookUpPlace
        )
        if (limits.state.value.showReportsLimitSheet) {
            waiting = report
            _state.update { it.copy(isChecking = false, showReportLimit = true) }
        } else {
            _state.update { it.copy(isChecking = false, presented = report) }
        }
    }

    fun answerLimit(interaction: InteractionType) {
        limits.handleUserAction(interaction)
        val report = waiting.takeIf { interaction != InteractionType.NO_THANKS }
        waiting = null
        _state.update {
            it.copy(showReportLimit = false, presented = report, pressedPlace = report?.coordinate)
        }
    }

    fun openForm(form: QuickReportForm) {
        _state.update { it.copy(form = form) }
    }

    /** Back to the popup, without sending anything. */
    fun closeForm() {
        _state.update { it.copy(form = null) }
    }

    /** Closes the popup, and the form with it once it is sent. */
    fun close() {
        _state.value = QuickReportLauncherState()
    }

    fun dismissOutOfBounds() {
        _state.update { it.copy(showOutOfBounds = false) }
    }
}
