package app.reportamelo.communityIssues.ui.components

import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.localized
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val DefaultUrl = "https://reportamelo.app/"

/**
 * In-app browser chrome around a [WebView]. Navigation is confined to the host of [url] (and its
 * subdomains) so the user never leaves the app; any other link is blocked with a snackbar.
 *
 * Prefer opening it through [rememberInAppBrowser] + [InAppBrowserSheet] instead of hosting it
 * directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebBrowserView(
    modifier: Modifier = Modifier,
    url: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val initialUrl = url ?: DefaultUrl
    val allowedHost = remember(initialUrl) { Uri.parse(initialUrl).host.orEmpty() }

    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var isLoading by remember { mutableStateOf(true) }

    // WebView ignores the system font scale on its own; mirror it so large text settings apply.
    val textZoom = (LocalDensity.current.fontScale * 100).roundToInt()
    val blockedMessage = stringResource(R.string.in_app_browser_link_blocked)
    val onBlocked by rememberUpdatedState {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(blockedMessage)
        }
    }

    // System back walks the page history first, then falls through to the sheet (dismiss).
    BackHandler(enabled = canGoBack) { webView?.goBack() }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        Text(
                            text = allowedHost.ifEmpty { stringResource(R.string.website) },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (webView?.canGoBack() == true) webView?.goBack() else onDismiss()
                        }) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
                        }
                    }
                )
                if (isLoading) {
                    val loadingDescription = stringResource(R.string.in_app_browser_loading)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .semantics { contentDescription = loadingDescription }
                    )
                }
            }
        },
        bottomBar = {
            BottomAppBar(
                actions = {
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, webView?.url ?: initialUrl)
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, localized(R.string.share_via, "Share via"))
                        )
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share))
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { webView?.reload() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.reload))
                    }
                }
            )
        }
    ) { paddingValues ->
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url ?: return true
                            if (InAppBrowserPolicy.isNavigationAllowed(target.scheme, target.host, allowedHost)) {
                                return false
                            }
                            // Only react to taps; silently drop script-initiated redirects.
                            if (request.hasGesture()) onBlocked()
                            return true
                        }

                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            canGoBack = view?.canGoBack() == true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            isLoading = true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress / 100f
                        }
                    }
                    settings.textZoom = textZoom
                    loadUrl(initialUrl)
                    webView = this
                }
            },
            update = { it.settings.textZoom = textZoom },
            onRelease = {
                it.stopLoading()
                it.destroy()
                webView = null
            }
        )
    }
}
