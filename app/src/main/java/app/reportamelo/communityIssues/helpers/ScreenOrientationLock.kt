package app.reportamelo.communityIssues.helpers

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext

/**
 * Keeps the activity in [orientation] while the calling composable is in the composition, and
 * gives back the orientation it found when it leaves. Locks nest: an inner lock restores the outer
 * one's orientation, not the system default.
 *
 * Rotating the device recreates the single activity and drops the `remember` state of the screen
 * (an open report wizard closes and its progress is lost), so screens that hold such state lock
 * the orientation instead.
 */
@SuppressLint("SourceLockedOrientationActivity")
@Composable
fun LockScreenOrientation(orientation: Int = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
    val activity = LocalContext.current.findActivity() ?: return
    // Saved across recreation: locking while in landscape recreates the activity once, and the new
    // instance would otherwise read its own lock back as the orientation to restore
    val previous = rememberSaveable { activity.requestedOrientation }
    DisposableEffect(activity, orientation) {
        activity.requestedOrientation = orientation
        onDispose {
            orientationToRestore(previous, activity.isChangingConfigurations)?.let {
                activity.requestedOrientation = it
            }
        }
    }
}

/**
 * The orientation to give back when a lock leaves, or null to keep the current one. While the
 * activity is being recreated the lock is kept: the screen composes again in the new instance and
 * locks once more. Restoring here would rotate that new instance back and recreate it in a loop.
 */
internal fun orientationToRestore(previous: Int, isChangingConfigurations: Boolean): Int? =
    if (isChangingConfigurations) null else previous

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
