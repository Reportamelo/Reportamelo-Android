package app.reportamelo.communityIssues.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.commons.CreationMode
import app.reportamelo.commons.SuccessfulResult
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.datamodel.ReportStates
import app.reportamelo.communityIssues.datamodel.SettingsStore
import app.reportamelo.communityIssues.datamodel.issueType
import app.reportamelo.communityIssues.datamodel.severity
import app.reportamelo.communityIssues.datamodel.status
import app.reportamelo.communityIssues.datamodel.toDao
import app.reportamelo.communityIssues.datamodel.toMapExplorerReport
import app.reportamelo.communityIssues.ui.components.wizard.ReportStep
import app.reportamelo.models.CustomizedResponse
import app.reportamelo.models.GroupedAttachmentPayload
import app.reportamelo.models.MapExplorerReport
import app.reportamelo.models.ReportAttachmentGrouping
import app.reportamelo.models.ReportSessionResponse
import app.reportamelo.models.ReportToShare
import app.reportamelo.repository.CounterRepository
import app.reportamelo.repository.ReportRepository
import app.reportamelo.repository.ShareRepository
import app.reportamelo.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.localized

class ReportError(message: String) : Exception(message)

class ReportController(
    private val startReportProvider: suspend () -> CustomizedResponse<ReportSessionResponse> = {
        ReportRepository.start()
    },
    private val submitGroupedAttachmentsProvider: suspend (List<GroupedAttachmentPayload>) -> CustomizedResponse<List<ReportAttachmentGrouping>> = { payload ->
        ReportRepository.submitGroupedAttachments(payload)
    },
    private val createReportProvider: suspend (
        app.reportamelo.models.Report,
        String?,
        String?,
        String?,
        String?,
        String?,
        String?
    ) -> String = { report, countryCode, cityId, shareIndexHash, reportContainer, groupingNameCode, groupingId ->
        ReportRepository.create(
            report = report,
            countryCode = countryCode,
            cityId = cityId,
            shareIndexHash = shareIndexHash,
            reportContainer = reportContainer,
            groupingNameCode = groupingNameCode,
            groupingId = groupingId
        )
    },
    private val updateReportProvider: suspend (app.reportamelo.models.Report) -> SuccessfulResult = { report ->
        ReportRepository.update(report)
    },
    private val createShareableLinkProvider: suspend (ReportToShare) -> String = { payload ->
        ShareRepository.createShareableLink(payload)
    },
    private val isGuestUserProvider: suspend () -> Boolean = {
        UserRepository.shared.isGuestUser()
    },
    private val increaseCounterProvider: suspend () -> Unit = {
        CounterRepository.increase()
    },
    private val map: MapExplorerViewModel = MapExplorerViewModel.shared
) : ViewModel() {

    private val _reportId = MutableStateFlow("")
    val reportId: StateFlow<String> = _reportId.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _presentAlert = MutableStateFlow(false)
    val presentAlert: StateFlow<Boolean> = _presentAlert.asStateFlow()

    private val _alertMessage = MutableStateFlow("")
    val alertMessage: StateFlow<String> = _alertMessage.asStateFlow()

    private val _shareableLink = MutableStateFlow("")
    val shareableLink: StateFlow<String> = _shareableLink.asStateFlow()

    private val _doneTrigger = MutableStateFlow(false)
    val doneTrigger: StateFlow<Boolean> = _doneTrigger.asStateFlow()

    private val _currentStep = MutableStateFlow(ReportStep.LOCATION)
    val currentStep: StateFlow<ReportStep> = _currentStep.asStateFlow()

    private val _groupingResult = MutableStateFlow<CustomizedResponse<List<ReportAttachmentGrouping>>?>(null)
    val groupingResult: StateFlow<CustomizedResponse<List<ReportAttachmentGrouping>>?> = _groupingResult.asStateFlow()

    /** @param initialStep where the form opens: a place already picked skips the location step. */
    fun startReporting(model: ReportDataModel, initialStep: ReportStep = ReportStep.LOCATION) {
        _currentStep.value = initialStep
        viewModelScope.launch {
            try {
                if (model.report.value.reportState == ReportStates.MODIFYING) {
                    val reportId = model.report.value.id ?: throw ReportError("noIdentifier")
                    val cityId = model.report.value.cityId ?: throw ReportError("noIdentifier")
                    val reportContainer = model.report.value.reportContainer ?: ""

                    val (countryCode, reportSession) = model.getMetadataFromReportId(reportId, reportContainer)

                    model.updateReportSession(reportSession)
                    model.setLocator(countryCode, cityId)
                } else {
                    val result = startReportProvider()
                    model.updateReportSession(result.data)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // G2: en modificación no hay sesión de respaldo. Una sesión con UUID aleatorio
                // enviaría los adjuntos a un contenedor incorrecto.
                if (model.report.value.reportState == ReportStates.MODIFYING) {
                    showAlert(localized(R.string.something_went_wrong_please_try_again_later, "Something went wrong, please try again later"))
                    return@launch
                }
                val datePart = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
                val fallbackSession = ReportSessionResponse(
                    reportContainer = UUID.randomUUID().toString(),
                    shareIndexHash = UUID.randomUUID().toString().replace("-", "").take(8),
                    reportCreationOn = datePart
                )
                model.updateReportSession(fallbackSession)
            }
        }
    }

    /** Unlike [startReporting] it fails without a session: a made up one isn't sent on its own. */
    suspend fun startSession(model: ReportDataModel) {
        model.updateReportSession(startReportProvider().data)
    }

    suspend fun createShareableLink(model: ReportDataModel) {
        val currentReport = model.report.value
        val currentLocator = model.locator.value
        val resolvedReportId = currentReport.id?.takeIf { it.isNotEmpty() } ?: model.buildReportId()

        val url = try {
            createShareableLinkProvider(
                ReportToShare(
                    reportId = resolvedReportId,
                    title = currentReport.title,
                    city = currentLocator.thirdLevel,
                    country = currentLocator.firstLevel,
                    description = currentReport.description,
                    severity = currentReport.severity.title,
                    issueType = currentReport.issueType.title,
                    status = currentReport.status.title,
                    coordinate = currentReport.coordinate,
                    cellIndex = currentReport.cellIndex,
                    openCodeLocation = currentReport.olc ?: "",
                    attachments = currentReport.attachments
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No client-side fallback: only the backend knows the share path, a guessed link would be dead
            android.util.Log.w("ReportController", "createShareableLink failed", e)
            ""
        }

        _shareableLink.value = url
        model.updateShareUrl(url)
    }

    suspend fun createReport(using: ReportDataModel) {
        // Quick reports set their own mode: anything else comes from the full form
        if (using.report.value.creationMode == null) {
            using.setCreationMode(CreationMode.FULL)
        }

        val currentLocator = using.locator.value
        val result = createReportProvider(
            using.report.value.toDao(using),
            currentLocator.countryCode,
            currentLocator.cityId,
            using.reportSession.value.shareIndexHash,
            using.reportSession.value.reportContainer,
            currentLocator.groupingNameCode,
            currentLocator.groupingId
        )
        using.updateReportId(result)
        _reportId.value = result
    }

    suspend fun submitGroupedAttachments(
        attachments: List<PhotoUploadTracker>,
        using: ReportDataModel
    ): CustomizedResponse<List<ReportAttachmentGrouping>>? {
        val newAttachments = attachments.filter { !it.isExisting.value }
        if (newAttachments.isEmpty()) return null

        var reportId = using.buildReportId()
        if (using.report.value.reportState == ReportStates.MODIFYING) {
            using.report.value.id?.let {
                reportId = it
            }
        }

        val payload = newAttachments.map { tracker ->
            GroupedAttachmentPayload(
                attachmentContainer = using.reportSession.value.reportContainer,
                key = tracker.key.value,
                previewFileName = "preview_${tracker.name.value}",
                fileName = tracker.name.value,
                reportId = reportId,
                notes = ""
            )
        }

        return submitGroupedAttachmentsProvider(payload)
    }

    suspend fun modify(using: ReportDataModel, attachments: List<PhotoUploadTracker>): Boolean {
        return try {
            val id = using.report.value.id ?: return false
            _reportId.value = id

            val url = using.report.value.shareUrl ?: ""
            _shareableLink.value = url

            updateReportProvider(using.report.value.toDao(using))
            submitGroupedAttachments(attachments, using)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: CommonIntercommunicationErrors.InvalidPetition) {
            showAlert(e.message)
            false
        } catch (e: CommonIntercommunicationErrors.NetworkError) {
            showAlert(e.message)
            false
        } catch (e: CommonIntercommunicationErrors.ServerError) {
            showAlert(localized(R.string.something_went_wrong_please_try_again_later, "Something went wrong, please try again later"))
            false
        } catch (e: Exception) {
            showAlert(e.localizedMessage ?: localized(R.string.something_went_wrong_please_try_again_later, "Something went wrong, please try again later"))
            false
        }
    }

    /** Takes a report that was just sent from the ones the citizen can send this month. */
    suspend fun countReport() {
        if (!isGuestUserProvider()) {
            runCatching { increaseCounterProvider() }
        }
        SettingsStore.shared.reportsCount += 1
        SettingsStore.shared.lastReportDate = Date()
    }

    /**
     * The report of [model] for the map, once it is sent: the backend doesn't list it until it is
     * validated.
     */
    fun sentReport(model: ReportDataModel): MapExplorerReport =
        model.report.value.toMapExplorerReport(
            id = _reportId.value,
            cityId = model.locator.value.cityId,
            shareUrl = _shareableLink.value
        )

    fun submitReport(
        model: ReportDataModel,
        attachments: List<PhotoUploadTracker>,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true

            model.addAttachments(attachments)

            if (model.report.value.reportState == ReportStates.MODIFYING) {
                val modified = modify(model, attachments)
                if (modified) {
                    map.updateRecent(sentReport(model))
                    model.removeAttachments()
                    onComplete()
                }
            } else {
                try {
                    // Order matters: attachments -> report -> share link -> counter.
                    // The share link needs the report id returned by createReport.
                    val result = submitGroupedAttachments(attachments, model)
                    if (result != null) {
                        model.setAttachmentId(result.data)
                    }
                    createReport(model)
                    createShareableLink(model)
                    map.showRecent(sentReport(model))
                    countReport()

                    model.removeAttachments()

                    onComplete()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CommonIntercommunicationErrors.InvalidPetition) {
                    showAlert(e.message)
                } catch (e: CommonIntercommunicationErrors.NetworkError) {
                    showAlert(e.message)
                } catch (e: CommonIntercommunicationErrors.ServerError) {
                    showAlert(localized(R.string.something_went_wrong_please_try_again_later, "Something went wrong, please try again later"))
                } catch (e: Exception) {
                    showAlert(e.localizedMessage ?: localized(R.string.something_went_wrong_please_try_again_later, "Something went wrong, please try again later"))
                }
            }

            _isLoading.value = false
        }
    }

    fun showAlert(message: String) {
        _presentAlert.value = true
        _alertMessage.value = message
    }

    fun dismissAlert() {
        _presentAlert.value = false
        _alertMessage.value = ""
    }

    fun setStep(step: ReportStep) {
        _currentStep.value = step
    }

    fun goNext() {
        val next = ReportStep.fromRawValue(_currentStep.value.rawValue + 1)
        if (next != null) {
            _currentStep.value = next
        }
    }

    fun goBack() {
        val prev = ReportStep.fromRawValue(_currentStep.value.rawValue - 1)
        if (prev != null) {
            _currentStep.value = prev
        }
    }

    fun getNavigationTitle(reportState: ReportStates): String {
        return if (reportState == ReportStates.NEW) localized(R.string.create_a_report_text, "Create a Report") else localized(R.string.modifying_a_report, "Modifying a Report")
    }

    fun getButtonMessage(step: ReportStep = _currentStep.value): String {
        return when (step) {
            ReportStep.DETAILS -> localized(R.string.submit, "Submit")
            ReportStep.CONFIRMATION -> localized(R.string.done, "Done")
            else -> localized(R.string.next, "Next")
        }
    }

    val buttonMessage: String
        get() = getButtonMessage(_currentStep.value)

    fun submit(model: ReportDataModel, uploadTrackers: List<PhotoUploadTracker>) {
        if (_currentStep.value == ReportStep.DETAILS) {
            submitReport(model, uploadTrackers) {
                goNext()
            }
        } else {
            goNext()
        }
    }
}
