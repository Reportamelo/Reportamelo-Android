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
import app.reportamelo.communityIssues.ui.screens.TabDestination
import app.reportamelo.communityIssues.ui.screens.modals.ProfileDestinations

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
 * `https://reportamelo.app/reports/create`: the "create your first report" button of the welcome
 * email. Opens [app.reportamelo.communityIssues.ui.screens.tabs.CreateReportView].
 */
fun isCreateReportLink(uri: Uri): Boolean = isCreateReportLink(uri.pathSegments.orEmpty())

fun isCreateReportLink(pathSegments: List<String>): Boolean =
    pathSegments.filter { it.isNotEmpty() && it != "/" } == listOf("reports", "create")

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

    /** Destinations a push notification tap (or a link without a resource, like create) can open. */
    sealed interface PushRoute {
        data class Report(val reportId: String) : PushRoute
        data object MyReports : PushRoute
        data object CreateReport : PushRoute
    }

    var pendingDeepLink: DeepLink? = null
    var pendingPushRoute: PushRoute? = null
    var activeReportID: String? = null
    var activeTab = MutableStateFlow(0)
    var isPresented = MutableStateFlow(false)
    var isLoading = MutableStateFlow(false)
    var message = MutableStateFlow("")
    var report = MutableStateFlow<MapExplorerReport?>(null)
    var presentAlert = MutableStateFlow(false)
    var isReadyToRoute = false

    /**
     * One-shot request to show the create report tab, consumed by TabBarView with
     * [consumeCreateReportRequest]. [activeTab] alone is not enough: it may already hold the ADD
     * index (e.g. after going back from it), and writing the same value again emits nothing.
     */
    val createReportRequested = MutableStateFlow(false)

    private var loadJob: Job? = null

    fun handleIncomingURL(url: Uri) {
        if (isCreateReportLink(url)) {
            openCreateReport()
            return
        }
        handleDeepLink(deepLinkHandler(url) ?: return)
    }

    /** `https://reportamelo.app/reports/create` (welcome email): goes to the create report tab. */
    fun openCreateReport() {
        handlePushRoute(PushRoute.CreateReport)
    }

    fun consumeCreateReportRequest() {
        createReportRequested.value = false
    }

    fun handleDeepLink(deepLink: DeepLink) {
        if (isReadyToRoute) {
            route(deepLink)
        } else {
            pendingDeepLink = deepLink
        }
    }

    /** Opens a report by id (e.g. from a push notification tap) on the map tab. */
    fun openReport(reportId: String) {
        handlePushRoute(PushRoute.Report(reportId))
    }

    /**
     * Push with `route: "reports"` (e.g. "Tu reporte fue resuelto."). Same as iOS:
     * `activeTab = 4; ProfileRouter.shared.popToRoot(); ProfileRouter.shared.goTo(.reports)`.
     */
    fun openMyReports() {
        handlePushRoute(PushRoute.MyReports)
    }

    private fun handlePushRoute(pushRoute: PushRoute) {
        if (isReadyToRoute) {
            route(pushRoute)
        } else {
            // The notification is newer than any link left pending: it wins
            pendingDeepLink = null
            pendingPushRoute = pushRoute
        }
    }

    fun processPendingDeepLink() {
        pendingPushRoute?.let { pushRoute ->
            pendingPushRoute = null
            pendingDeepLink = null
            route(pushRoute)
            return
        }
        val deepLink = pendingDeepLink ?: return
        pendingDeepLink = null
        route(deepLink)
    }

    private fun route(pushRoute: PushRoute) {
        when (pushRoute) {
            is PushRoute.Report -> routeToReport(pushRoute.reportId)
            PushRoute.MyReports -> {
                activeTab.value = TabDestination.PROFILE.activeTabIndex
                ProfileRouter.shared.popToRoot()
                ProfileRouter.shared.goTo(ProfileDestinations.REPORTS)
            }
            PushRoute.CreateReport -> {
                activeTab.value = TabDestination.ADD.activeTabIndex
                createReportRequested.value = true
            }
        }
    }

    private fun routeToReport(reportId: String) {
        activeTab.value = 1
        activeReportID = reportId
        retrieveAndPresentReportDetails(reportId)
    }

    fun dismissAlert() {
        presentAlert.value = false
    }

    private fun route(deepLink: DeepLink) {
        when (deepLink.type) {
            DeepLinkHandlerType.REPORT -> routeToReport(deepLink.reportId)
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
