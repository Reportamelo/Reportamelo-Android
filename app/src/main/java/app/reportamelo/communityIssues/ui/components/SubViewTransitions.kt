package app.reportamelo.communityIssues.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Hierarchical (push / pop) transition between a screen and the sub-view it opens, following the
 * Material "shared axis X" pattern: both screens move together on the same horizontal axis.
 *
 * - Forward: the new screen comes in from the end edge while the old one drifts toward the start.
 * - Back: the mirror image, so the motion always matches the user's mental model of the stack.
 *
 * The whole screen is the only thing that moves (nothing inside it is staggered), and the outgoing
 * screen fades out faster than the incoming one fades in so the two never compete for attention.
 * Springs come from [MaterialTheme.motionScheme], so a transition interrupted mid-flight (a fast
 * double back, back right after opening) retargets smoothly instead of restarting.
 *
 * The offset is deliberately short (30dp) to tell these apart from the tab bar transitions in
 * `TabBarView`, which travel 1/8 of the screen.
 */
@Immutable
class SubViewTransitions internal constructor(
    private val offsetPx: Int,
    private val slideSpec: FiniteAnimationSpec<IntOffset>,
    private val enterFadeSpec: FiniteAnimationSpec<Float>,
    private val exitFadeSpec: FiniteAnimationSpec<Float>
) {
    /** Transition for the screen that becomes visible. */
    fun enter(forward: Boolean): EnterTransition =
        slideInHorizontally(slideSpec) { if (forward) offsetPx else -offsetPx } +
            fadeIn(enterFadeSpec)

    /** Transition for the screen that is being left. */
    fun exit(forward: Boolean): ExitTransition =
        slideOutHorizontally(slideSpec) { if (forward) -offsetPx else offsetPx } +
            fadeOut(exitFadeSpec)

    /** Both halves together, for `AnimatedContent`. Screens fill the container, so no size animation. */
    fun transform(forward: Boolean): ContentTransform =
        ContentTransform(
            targetContentEnter = enter(forward),
            initialContentExit = exit(forward),
            sizeTransform = null
        )
}

private val SharedAxisOffset = 30.dp

@Composable
fun rememberSubViewTransitions(): SubViewTransitions {
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    return remember(motionScheme, density, layoutDirection) {
        val offset = with(density) { SharedAxisOffset.roundToPx() }
        SubViewTransitions(
            // "Forward" always enters from the end edge, also in RTL
            offsetPx = if (layoutDirection == LayoutDirection.Rtl) -offset else offset,
            slideSpec = motionScheme.defaultSpatialSpec(),
            enterFadeSpec = motionScheme.defaultEffectsSpec(),
            exitFadeSpec = motionScheme.fastEffectsSpec()
        )
    }
}
