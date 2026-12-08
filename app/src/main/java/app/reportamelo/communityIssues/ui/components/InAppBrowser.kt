package app.reportamelo.communityIssues.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.reportamelo.communityIssues.helpers.DisableNavigationBarScrim
import kotlinx.coroutines.launch

/**
 * Android counterpart of the iOS in-app Safari sheet: shows web documents (legal pages, etc.)
 * without leaving the app.
 *
 * ```
 * val browser = rememberInAppBrowser()
 * Button(onClick = { browser.open("https://reportamelo.app/legal/terms") }) { ... }
 * InAppBrowserSheet(browser)
 * ```
 */
@Stable
class InAppBrowserState internal constructor(initialUrl: String? = null) {
    /** URL currently presented, or `null` when the browser is closed. */
    var currentUrl: String? by mutableStateOf(initialUrl)
        private set

    /** Presents [url] if it is an http(s) address; anything else is ignored. */
    fun open(url: String) {
        if (InAppBrowserPolicy.isWebUrl(url)) currentUrl = url
    }

    fun dismiss() {
        currentUrl = null
    }

    companion object {
        val Saver: Saver<InAppBrowserState, String> = Saver(
            save = { it.currentUrl },
            restore = { InAppBrowserState(it) }
        )
    }
}

/** Remembers an [InAppBrowserState] that survives configuration changes and process death. */
@Composable
fun rememberInAppBrowser(): InAppBrowserState =
    rememberSaveable(saver = InAppBrowserState.Saver) { InAppBrowserState() }

/**
 * Presents [state]'s URL in a full-height bottom sheet. Place it once next to the content that
 * calls [InAppBrowserState.open].
 *
 * Sheet drag gestures are disabled on purpose: the sheet's `anchoredDraggable` steals vertical
 * drags from the WebView (which does not take part in Compose nested scrolling) and cancels its
 * fling, making the page scroll with heavy friction. Close it with the X button or system back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppBrowserSheet(
    state: InAppBrowserState,
    modifier: Modifier = Modifier
) {
    val url = state.currentUrl ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val animatedDismiss: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { state.dismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = state::dismiss,
        modifier = modifier,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        dragHandle = null
    ) {
        DisableNavigationBarScrim()
        WebBrowserView(url = url, onDismiss = animatedDismiss)
    }
}

/** Pure navigation rules for the in-app browser, kept free of Android types for unit testing. */
object InAppBrowserPolicy {

    fun isWebUrl(url: String): Boolean {
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
        return scheme == "https" || scheme == "http"
    }

    /**
     * A navigation is allowed only over http(s) and to [allowedHost] or one of its subdomains, so
     * links to third-party sites never open (the user must not leave the documents' site).
     */
    fun isNavigationAllowed(scheme: String?, host: String?, allowedHost: String): Boolean {
        if (scheme?.lowercase() !in setOf("http", "https")) return false
        if (host.isNullOrEmpty() || allowedHost.isEmpty()) return false
        val normalizedHost = host.lowercase()
        val normalizedAllowed = allowedHost.lowercase().removePrefix("www.")
        return normalizedHost == normalizedAllowed ||
            normalizedHost.endsWith(".$normalizedAllowed")
    }
}
