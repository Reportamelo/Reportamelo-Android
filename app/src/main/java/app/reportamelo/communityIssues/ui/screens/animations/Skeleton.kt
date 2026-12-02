package app.reportamelo.communityIssues.ui.screens.animations

import androidx.compose.animation.core.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Counterpart of iOS `.skeleton(isRedacted:)`: while [isRedacted] a soft highlight sweeps from
 * left to right over the content and touches are blocked, so placeholder content (e.g. a report
 * that is still loading) can't be interacted with.
 */
fun Modifier.skeleton(isRedacted: Boolean): Modifier = composed {
    if (!isRedacted) return@composed this

    val highlight = if (isSystemInDarkTheme()) Color.White else Color.Black
    val transition = rememberInfiniteTransition(label = "SkeletonTransition")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SkeletonProgress"
    )

    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
        .drawWithContent {
            drawContent()
            // The progress is only read here, so the animation redraws without recomposing
            val bandWidth = size.width / 2
            val start = -bandWidth + (size.width + bandWidth) * progress
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        highlight.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    startX = start,
                    endX = start + bandWidth
                )
            )
        }
}
