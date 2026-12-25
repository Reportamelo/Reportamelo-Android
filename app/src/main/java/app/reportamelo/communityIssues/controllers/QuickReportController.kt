package app.reportamelo.communityIssues.controllers

import app.reportamelo.commons.CreationMode
import app.reportamelo.communityIssues.datamodel.Locator
import app.reportamelo.communityIssues.datamodel.MatterToSolve
import app.reportamelo.communityIssues.datamodel.QuickReportOption
import app.reportamelo.communityIssues.datamodel.QuickReportPlace
import app.reportamelo.communityIssues.datamodel.Report
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.datamodel.mattersToResolve
import app.reportamelo.communityIssues.datamodel.toMapExplorerReport
import app.reportamelo.models.Coordinate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class QuickReportPhase { CHOOSING, SENDING, SUBMITTED }

data class QuickReportState(
    val place: QuickReportPlace,
    val phase: QuickReportPhase = QuickReportPhase.CHOOSING,
    /** What was reported, once it is sent. */
    val submittedOption: QuickReportOption? = null,
    val reportId: String = "",
    /** Null when the report was sent but its link could not be created. */
    val shareLink: String? = null,
    val showSendError: Boolean = false
) {
    /** Null until the place is known: nothing can be sent without its city. */
    val locator: Locator?
        get() = (place as? QuickReportPlace.Found)?.locator
}

/**
 * Sends a report of a place of the map with a single tap, without photos.
 *
 * It isn't a ViewModel on purpose: it lives as long as its popup, in the scope of the
 * [QuickReportLauncher] that opened it, so that a rotation doesn't stop what is being sent.
 *
 * @param isNearReport whether there is already a report in the same place.
 */
class QuickReportController(
    val coordinate: Coordinate,
    place: QuickReportPlace,
    val isNearReport: Boolean,
    private val scope: CoroutineScope,
    private val lookUpPlace: suspend (Coordinate) -> QuickReportPlace,
    private val sender: ReportController = ReportController(),
    private val map: MapExplorerViewModel = MapExplorerViewModel.shared
) {
    private val _state = MutableStateFlow(QuickReportState(place))
    val state: StateFlow<QuickReportState> = _state.asStateFlow()

    private var submittedReport: Report? = null

    /** Looks for the city and the address again, after a failure. */
    fun resolvePlace() {
        if (_state.value.place == QuickReportPlace.Resolving) return
        _state.update { it.copy(place = QuickReportPlace.Resolving) }
        scope.launch {
            val place = lookUpPlace(coordinate)
            _state.update { it.copy(place = place) }
        }
    }

    fun submit(option: QuickReportOption) {
        val locator = _state.value.locator ?: return
        if (_state.value.phase != QuickReportPhase.CHOOSING) return
        val matter = mattersToResolve.firstOrNull { it.id == option.matterId } ?: return

        _state.update { it.copy(phase = QuickReportPhase.SENDING) }
        scope.launch { send(option, matter, locator) }
    }

    private suspend fun send(option: QuickReportOption, matter: MatterToSolve, locator: Locator) {
        // Its own model: the shared one may hold the draft of the full form
        val model = ReportDataModel().apply {
            setMatterToSolve(matter)
            setPlace(coordinate, locator)
            updateTitle(option.title)
            updateDescription(option.reportDescription)
            setCreationMode(CreationMode.EXPRESS)
        }

        // On the map right away, with an id of its own until the backend answers with the real one
        val provisionalId = UUID.randomUUID().toString()
        map.showRecent(model.report.value.toMapExplorerReport(provisionalId, locator.cityId))

        try {
            sender.startSession(model)
            sender.createReport(model)
        } catch (e: Exception) {
            map.removeRecent(provisionalId)
            if (e is CancellationException) throw e
            android.util.Log.w("QuickReportController", "The report could not be sent", e)
            _state.update { it.copy(phase = QuickReportPhase.CHOOSING, showSendError = true) }
            return
        }

        // From here on the report exists: a missing link only leaves the share button disabled
        sender.createShareableLink(model)
        map.showRecent(sender.sentReport(model), replacing = provisionalId)
        submittedReport = model.report.value
        _state.update {
            it.copy(
                phase = QuickReportPhase.SUBMITTED,
                submittedOption = option,
                reportId = sender.reportId.value,
                shareLink = sender.shareableLink.value.ifEmpty { null }
            )
        }
        sender.countReport()
    }

    fun dismissSendError() {
        _state.update { it.copy(showSendError = false) }
    }

    /** A copy, so that leaving the form without saving doesn't change the one that was sent. */
    fun reportToModify(): Report? =
        submittedReport?.let { it.copy(attachments = it.attachments.toMutableList()) }
}
