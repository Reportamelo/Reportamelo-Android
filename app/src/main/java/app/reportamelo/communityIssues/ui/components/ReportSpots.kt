package app.reportamelo.communityIssues.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.controllers.ReportSpotsController
import app.reportamelo.communityIssues.helpers.maps.toLatLng
import app.reportamelo.communityIssues.helpers.maps.visibleSpotsArea
import app.reportamelo.communityIssues.ui.theme.CommunityIssueReporterTheme
import app.reportamelo.communityIssues.ui.theme.Dimensions
import app.reportamelo.models.ReportSpot
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import kotlinx.coroutines.flow.filterNotNull

/** Where the tip of the pin is inside `R.drawable.location`, which also draws its shadow. */
private val PinTip = Offset(0.5f, 0.87f)

private val TipArrowWidth = 24.dp
private val TipArrowHeight = 10.dp

/** With a larger text the tip would cover most of the location step. */
private const val TipMaxFontScale = 1.3f

@Composable
fun rememberReportSpotsController(modifyingReportId: String?): ReportSpotsController {
    val scope = rememberCoroutineScope()
    return remember(modifyingReportId) { ReportSpotsController(scope, modifyingReportId) }
}

/** Tells the [controller] which place is picked every time the map stops moving. */
@Composable
fun TrackPickedPlace(controller: ReportSpotsController, cameraPositionState: CameraPositionState) {
    LaunchedEffect(controller, cameraPositionState) {
        snapshotFlow {
            if (cameraPositionState.isMoving) null else cameraPositionState.visibleSpotsArea()
        }
            .filterNotNull()
            .collect { area -> controller.mapDidMove(area) }
    }
}

/**
 * Vibrates when the picked place becomes one that is already reported. REJECT is the closest to the
 * iOS `.warning` feedback, and the compat call has a fallback for Android 10 and older.
 */
@Composable
fun ExistingReportHaptics(spotInPlace: ReportSpot?) {
    val view = LocalView.current
    LaunchedEffect(spotInPlace?.id) {
        if (spotInPlace != null) {
            ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.REJECT)
        }
    }
}

/** The pins of the places that are already reported. */
@Composable
@GoogleMapComposable
fun ReportSpotPins(spots: List<ReportSpot>, size: Dp = 36.dp) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon = remember(context, sizePx) {
        ContextCompat.getDrawable(context, R.drawable.location)
            ?.toBitmap(sizePx, sizePx)
            ?.let(BitmapDescriptorFactory::fromBitmap)
    }
    val description = stringResource(R.string.existing_report)

    spots.forEach { spot ->
        key(spot.id) {
            Marker(
                contentDescription = description,
                state = remember(spot) { MarkerState(position = spot.coordinate.toLatLng()) },
                anchor = PinTip,
                icon = icon,
                // What TalkBack announces. The tap is consumed, so no info window shows it.
                title = description,
                onClick = { true }
            )
        }
    }
}

/**
 * Shows the tip under the center of the map. It has to be as big as the map.
 *
 * @param offset distance from the center to the arrow of the tip.
 */
@Composable
fun ExistingReportTipOverlay(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    offset: Dp,
    onClose: () -> Unit
) {
    val offsetPx = with(LocalDensity.current) { offset.roundToPx() }
    val growFromArrow = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 0f)

    Box(
        modifier = modifier.padding(horizontal = 12.dp),
        // The top of the tip, not its middle, goes under the center
        contentAlignment = Alignment { size, space, _ ->
            IntOffset(x = (space.width - size.width) / 2, y = space.height / 2 + offsetPx)
        }
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn() + scaleIn(initialScale = 0.9f, transformOrigin = growFromArrow),
            exit = fadeOut() + scaleOut(targetScale = 0.9f, transformOrigin = growFromArrow)
        ) {
            ExistingReportTip(onClose = onClose)
        }
    }
}

/**
 * Tells that the picked place is already reported, like the iOS tip. It isn't a Surface so that the
 * map can still be dragged from it.
 */
@Composable
fun ExistingReportTip(modifier: Modifier = Modifier, onClose: () -> Unit) {
    val density = LocalDensity.current
    val limitedDensity = Density(density.density, density.fontScale.coerceAtMost(TipMaxFontScale))

    CompositionLocalProvider(LocalDensity provides limitedDensity) {
        Row(
            modifier = modifier
                .widthIn(max = 360.dp)
                .shadow(elevation = 6.dp, shape = TipBubbleShape)
                .background(color = MaterialTheme.colorScheme.surface, shape = TipBubbleShape)
                .padding(top = TipArrowHeight)
        ) {
            Icon(
                imageVector = Icons.Default.PinDrop,
                contentDescription = null,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .size(28.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.there_is_already_a_report_here),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.check_that_it_isnt_the_same_problem),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** A rounded rectangle with an arrow in the middle of its top edge. */
private object TipBubbleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val (arrowWidth, arrowHeight, radius) = with(density) {
            Triple(TipArrowWidth.toPx(), TipArrowHeight.toPx(), (Dimensions.ThemeRadius * 1.5f).toPx())
        }
        val middle = size.width / 2
        val body = Path().apply {
            addRoundRect(RoundRect(0f, arrowHeight, size.width, size.height, CornerRadius(radius)))
        }
        val arrow = Path().apply {
            moveTo(middle - arrowWidth / 2, arrowHeight)
            lineTo(middle, 0f)
            lineTo(middle + arrowWidth / 2, arrowHeight)
            close()
        }
        return Outline.Generic(body or arrow)
    }
}

@Preview
@Composable
private fun ExistingReportTipPreview() {
    CommunityIssueReporterTheme {
        ExistingReportTip(onClose = {})
    }
}
