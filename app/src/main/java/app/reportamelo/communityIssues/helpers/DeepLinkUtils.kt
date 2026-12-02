package app.reportamelo.communityIssues.helpers

import app.reportamelo.models.*
import app.reportamelo.repository.MapExplorerRepository
import app.reportamelo.commons.CommonIntercommunicationErrors

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import app.reportamelo.communityIssues.R

data class ProfileLink(val profileId: String)

fun profileDeepLinkHandler(uri: Uri): ProfileLink? {
    val path = uri.path ?: return null
    if (path.contains("profile")) {
        return ProfileLink(profileId = "")
    }
    return null
}

enum class DeepLinkHandlerType {
    REPORT, PETITION, UPDATE_INFO, UNKNOWN
}

data class DeepLink(
    val resourceHash: String,
    val slug: String,
    val type: DeepLinkHandlerType,
    val countryCode: String,
    val cityCode: String,
    val date: String
) {
    val reportId: String
        get() = "$countryCode-$cityCode-$date-$resourceHash"
}

/**
 * Parses a share link such as
 * `https://development-share.reportamelo.app/40nPehqkecslz7GJ/report/20260906/SSC/SV/baches`
 * into its parts: `{hash}/{type}/{date}/{cityCode}/{countryCode}/{slug}`.
 * Port of iOS `deepLinkHandler(_:)` (DeepLinkHandler.swift).
 */
fun deepLinkHandler(uri: Uri): DeepLink? = deepLinkHandler(uri.pathSegments.orEmpty())

fun deepLinkHandler(pathSegments: List<String>): DeepLink? {
    val segments = pathSegments.filter { it.isNotEmpty() && it != "/" }

    if (segments.size < 6) return null

    val resourceHash = segments[0]
    val resourceType = segments[1]
    val date = segments[2]
    val cityCode = segments[3]
    val countryCode = segments[4]
    val slug = segments[5]

    val type = when (resourceType) {
        "report" -> DeepLinkHandlerType.REPORT
        "petition" -> DeepLinkHandlerType.PETITION
        "update-info" -> DeepLinkHandlerType.UPDATE_INFO
        else -> DeepLinkHandlerType.UNKNOWN
    }

    return DeepLink(
        resourceHash = resourceHash,
        slug = slug,
        type = type,
        date = date,
        cityCode = cityCode,
        countryCode = countryCode
    )
}

/**
 * Empty report shown (behind the skeleton) while a deep-linked report loads, like the blank
 * `report` iOS DeepLinkRouter starts with. Its blank id keeps DetailView from fetching anything.
 */
val DeepLinkPlaceholderReport = MapExplorerReport(
    id = "",
    lat = 0.0,
    lng = 0.0,
    address = "",
    title = "",
    description = "",
    severityId = 1,
    statusId = 1,
    issueTypeId = 1,
    matterToSolveId = 1,
    reportedAtRaw = 0,
    cellIndex = "",
    createdAtRaw = 0,
    updatedAtRaw = 0,
    reportedBy = "",
    userName = "",
    cityId = "",
    petitionId = "",
    shareUrl = "",
    reportContainer = "",
    profileId = ""
)

/**
 * Port of iOS DeepLinkRouter. Links that arrive before the TabBarView is on screen (cold start,
 * user still on the login) are kept in [pendingDeepLink] and routed once it appears.
 * A report link switches to the map tab and presents the report in a sheet: [isPresented] opens it
 * right away with [isLoading] (skeleton) and [report] is filled in when the request finishes; if
 * it fails the sheet is closed and [presentAlert] shows [message].
 */
class DeepLinkRouter internal constructor(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val reportLoader: suspend (reportId: String) -> MapExplorerReport = { reportId ->
        MapExplorerRepository.report(reportId, "SV", "")
    }
) {
    companion object {
        val shared = DeepLinkRouter()
    }

    var pendingDeepLink: DeepLink? = null
    var activeReportID: String? = null
    var activeTab = MutableStateFlow(0)
    var isPresented = MutableStateFlow(false)
    var isLoading = MutableStateFlow(false)
    var message = MutableStateFlow("")
    var report = MutableStateFlow<MapExplorerReport?>(null)
    var presentAlert = MutableStateFlow(false)
    var isReadyToRoute = false

    private var loadJob: Job? = null

    fun handleIncomingURL(url: Uri) {
        handleDeepLink(deepLinkHandler(url) ?: return)
    }

    fun handleDeepLink(deepLink: DeepLink) {
        if (isReadyToRoute) {
            route(deepLink)
        } else {
            pendingDeepLink = deepLink
        }
    }

    fun processPendingDeepLink() {
        val deepLink = pendingDeepLink ?: return
        pendingDeepLink = null
        route(deepLink)
    }

    fun dismissAlert() {
        presentAlert.value = false
    }

    private fun route(deepLink: DeepLink) {
        when (deepLink.type) {
            DeepLinkHandlerType.REPORT -> {
                activeTab.value = 1
                activeReportID = deepLink.reportId
                activeReportID?.let { retrieveAndPresentReportDetails(it) }
            }
            else -> {}
        }
    }

    private suspend fun dismissAndShowAlert(msg: String) {
        message.value = msg
        isLoading.value = false
        if (isPresented.value) {
            isPresented.value = false
            // Wait for the sheet dismissal animation to finish before presenting the alert
            delay(500)
        }
        presentAlert.value = true
    }

    private fun retrieveAndPresentReportDetails(reportId: String) {
        loadJob?.cancel()
        loadJob = scope.launch {
            // Drop the previous report so the skeleton doesn't show stale details
            report.value = null
            isLoading.value = true
            isPresented.value = true
            try {
                report.value = reportLoader(reportId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CommonIntercommunicationErrors.InvalidPetition) {
                dismissAndShowAlert(localized(R.string.that_link_is_invalid, "That link is invalid"))
            } catch (e: CommonIntercommunicationErrors.NotFound) {
                dismissAndShowAlert(localized(R.string.that_link_does_not_exist, "That link does not exist"))
            } catch (e: Exception) {
                dismissAndShowAlert(localized(R.string.something_went_wrong, "Something went wrong"))
            }
            isLoading.value = false
        }
    }
}
