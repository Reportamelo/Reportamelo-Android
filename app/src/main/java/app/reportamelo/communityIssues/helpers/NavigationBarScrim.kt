package app.reportamelo.communityIssues.helpers

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.View
import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Removes the translucent scrim the system draws behind the navigation bar when
 * `isNavigationBarContrastEnforced` is true (the default left by `enableEdgeToEdge()` and by the
 * window of every `ModalBottomSheet`). The scrim shows up as a light/gray strip at the bottom of
 * edge-to-edge content.
 *
 * Call it inside the content of a `ModalBottomSheet` (or any Dialog): it targets the window that
 * hosts the current composition, so the sheet's own dialog window gets fixed too.
 */
@Composable
fun DisableNavigationBarScrim() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        view.hostWindow()?.isNavigationBarContrastEnforced = false
    }
}

/**
 * Keeps the icons of the status and navigation bars readable over a full-screen `Dialog`: its window
 * starts with light icons, whatever the theme is.
 */
@Composable
fun ThemedSystemBarIcons(darkTheme: Boolean = isSystemInDarkTheme()) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.hostWindow() ?: return@SideEffect
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !darkTheme
        insetsController.isAppearanceLightNavigationBars = !darkTheme
    }
}

private fun View.hostWindow(): Window? {
    var current: Any? = this
    while (current is View) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent
    }
    return context.findActivity()?.window
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
