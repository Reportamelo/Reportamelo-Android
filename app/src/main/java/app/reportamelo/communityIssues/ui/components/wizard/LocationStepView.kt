package app.reportamelo.communityIssues.ui.components.wizard

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import app.reportamelo.communityIssues.datamodel.LocatorDAO
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.ui.components.ExistingReportHaptics
import app.reportamelo.communityIssues.ui.components.ExistingReportTipOverlay
import app.reportamelo.communityIssues.ui.components.MiniMapLocator
import app.reportamelo.communityIssues.ui.components.rememberReportSpotsController
import app.reportamelo.communityIssues.ui.screens.modals.MapPickerScreen
import app.reportamelo.communityIssues.ui.theme.Dimensions
import androidx.compose.ui.res.stringResource
import app.reportamelo.communityIssues.R

@Composable
fun LocationStepView(
    modifier: Modifier = Modifier,
    model: ReportDataModel,
    onMapTouchChanged: (Boolean) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val report by model.report.collectAsState()
    val currentLocator by model.locator.collectAsState()
    var showMapPickerModal by remember { mutableStateOf(false) }

    // Shared by both maps: they show the same place, so it is requested and warned only once
    val spotsController = rememberReportSpotsController(modifyingReportId = report.id)
    val spotsState by spotsController.state.collectAsState()
    ExistingReportHaptics(spotInPlace = spotsState.spotInPlace)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Above the text below: the tip may be taller than half of the map, which clips its content
        Box(modifier = Modifier.zIndex(1f)) {
            MiniMapLocator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimensions.ThemeRadius * 2))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(Dimensions.ThemeRadius * 2)
                    ),
                coordinate = report.coordinate,
                spotsController = spotsController,
                isPicking = !showMapPickerModal,
                onExpandMap = { currentCenter ->
                    model.updateCoordinate(currentCenter)
                    showMapPickerModal = true
                },
                onCoordinateChanged = { newCoordinate ->
                    model.updateCoordinate(newCoordinate)
                    if (currentLocator.cityId.isEmpty()) {
                        model.updateLocator(
                            LocatorDAO.defaultLocator(
                                lat = newCoordinate.lat,
                                lng = newCoordinate.lng
                            )
                        )
                    }
                    model.setDifferentLocation(true)
                },
                onMapTouchChanged = onMapTouchChanged,
                onSettled = { settledCoordinate, debounceMillis ->
                    model.resolveAddress(context, settledCoordinate, debounceMillis)
                }
            )

            ExistingReportTipOverlay(
                modifier = Modifier.matchParentSize(),
                isVisible = spotsState.isTipVisible,
                offset = 16.dp,
                onClose = spotsController::dismissTip
            )
        }

        Text(
            text = stringResource(R.string.please_pan_the_map_to_select_where_the_issue_is),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showMapPickerModal) {
        Dialog(
            onDismissRequest = { showMapPickerModal = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            MapPickerScreen(
                initialCoordinate = report.coordinate,
                spotsController = spotsController,
                model = model,
                onDismiss = { showMapPickerModal = false },
                onConfirm = { confirmedCoordinate, confirmedLocator ->
                    model.updateCoordinate(confirmedCoordinate)
                    model.updateLocator(confirmedLocator)
                    model.setDifferentLocation(true)
                    showMapPickerModal = false
                    // Resolve latest address asynchronously in case the user confirmed mid-pan
                    model.resolveAddress(context, confirmedCoordinate)
                }
            )
        }
    }
}
