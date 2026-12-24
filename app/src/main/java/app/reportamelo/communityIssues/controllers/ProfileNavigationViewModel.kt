package app.reportamelo.communityIssues.controllers

import androidx.lifecycle.ViewModel
import app.reportamelo.communityIssues.datamodel.Report
import app.reportamelo.communityIssues.ui.screens.modals.ProfileDestinations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the profile has stacked on top of its root: a cell's sub-view, the timeline, the wizard. */
data class ProfileNavigationState(
    val currentDestination: ProfileDestinations? = null,
    val reportToModify: Report? = null,
    val timelineReportId: String? = null
)

/**
 * Holds the profile's navigation stack outside the composition, so it outlives the activity being
 * recreated: the modify wizard locks the screen to portrait, and opening it in landscape recreates
 * the activity right away. With plain `remember` state the wizard closed as soon as it opened.
 */
class ProfileNavigationViewModel : ViewModel() {

    private val _state = MutableStateFlow(ProfileNavigationState())
    val state: StateFlow<ProfileNavigationState> = _state.asStateFlow()

    fun openDestination(destination: ProfileDestinations?) {
        _state.update { it.copy(currentDestination = destination) }
    }

    fun closeDestination() = openDestination(null)

    fun openModify(report: Report) {
        _state.update { it.copy(reportToModify = report) }
    }

    fun closeModify() {
        _state.update { it.copy(reportToModify = null) }
    }

    fun openTimeline(reportId: String) {
        _state.update { it.copy(timelineReportId = reportId) }
    }

    fun closeTimeline() {
        _state.update { it.copy(timelineReportId = null) }
    }

    /** iOS popToRoot(): closes everything stacked on top of the profile, then opens [destination]. */
    fun popToRoot(destination: ProfileDestinations? = null) {
        _state.value = ProfileNavigationState(currentDestination = destination)
    }

    /** Pops one level: the wizard first, then the timeline, then the cell's sub-view. */
    fun back() {
        _state.update {
            when {
                it.reportToModify != null -> it.copy(reportToModify = null)
                it.timelineReportId != null -> it.copy(timelineReportId = null)
                else -> it.copy(currentDestination = null)
            }
        }
    }
}
