package app.reportamelo.communityIssues.ui.components.quickreport

import android.Manifest
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Pending
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.controllers.QuickReportController
import app.reportamelo.communityIssues.controllers.QuickReportForm
import app.reportamelo.communityIssues.controllers.QuickReportPhase
import app.reportamelo.communityIssues.datamodel.QuickReportOption
import app.reportamelo.communityIssues.datamodel.QuickReportPlace
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.helpers.DisableNavigationBarScrim
import app.reportamelo.communityIssues.helpers.maps.hasLocationPermission
import app.reportamelo.communityIssues.ui.components.ExistingReportTip
import app.reportamelo.communityIssues.ui.components.LocationPermissionAlert
import app.reportamelo.communityIssues.ui.components.ThemedButton
import app.reportamelo.communityIssues.ui.components.ThemedButtonStyle
import app.reportamelo.communityIssues.ui.components.ThemedButtonType
import app.reportamelo.communityIssues.ui.components.appSettingsIntent
import app.reportamelo.communityIssues.ui.theme.Dimensions
import kotlinx.coroutines.launch

/**
 * The popup of a long press on the map: pick what is there and the report is sent.
 *
 * @param form the full form that is open over the popup, if any.
 * @param onLocationPermissionResult called when the citizen answers the permission request.
 * @param onClose called to close the popup, also when a form opened from it is done.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickReportSheet(
    modifier: Modifier = Modifier,
    controller: QuickReportController,
    form: QuickReportForm?,
    onOpenForm: (QuickReportForm) -> Unit,
    onCloseForm: () -> Unit,
    onLocationPermissionResult: () -> Unit = {},
    onClose: () -> Unit
) {
    val state by controller.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var isNearReportTipVisible by rememberSaveable { mutableStateOf(controller.isNearReport) }

    // Remembered: another instance would create another sheet state
    val confirmValueChange = remember(controller) {
        { value: SheetValue ->
            value != SheetValue.Hidden || controller.state.value.phase != QuickReportPhase.SENDING
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = confirmValueChange
    )

    LaunchedEffect(controller) {
        if (state.place == QuickReportPlace.Failed) controller.resolvePlace()
    }
    LaunchedEffect(state.phase) {
        if (state.phase == QuickReportPhase.SUBMITTED) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }

    ModalBottomSheet(
        modifier = modifier,
        onDismissRequest = onClose,
        sheetState = sheetState
    ) {
        DisableNavigationBarScrim()

        IconButton(
            modifier = Modifier
                .padding(start = Dimensions.ThemeSpacing * 2)
                .testTag("quick_report_close_button"),
            onClick = {
                coroutineScope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
            },
            enabled = state.phase != QuickReportPhase.SENDING
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.close)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimensions.ThemeSpacing * 5)
                .padding(top = Dimensions.ThemeSpacing, bottom = Dimensions.ThemeSpacing * 4)
        ) {
            when (state.phase) {
                QuickReportPhase.CHOOSING -> QuickReportChoices(
                    place = state.place,
                    isTipVisible = isNearReportTipVisible,
                    onCloseTip = { isNearReportTipVisible = false },
                    onRetry = controller::resolvePlace,
                    onLocationPermissionResult = onLocationPermissionResult,
                    onSelect = controller::submit,
                    onOtherProblem = {
                        ReportDataModel.shared.clear()
                        onOpenForm(QuickReportForm.OTHER_PROBLEM)
                    }
                )

                QuickReportPhase.SENDING -> QuickReportSending()

                QuickReportPhase.SUBMITTED -> QuickReportSuccessView(
                    title = state.submittedOption?.let { stringResource(it.titleRes) }.orEmpty(),
                    placeName = (state.place as? QuickReportPlace.Found)?.name.orEmpty(),
                    reportId = state.reportId,
                    shareLink = state.shareLink,
                    onModify = {
                        ReportDataModel.shared.clear()
                        onOpenForm(QuickReportForm.MODIFY)
                    }
                )
            }
        }

        when (form) {
            QuickReportForm.OTHER_PROBLEM -> OtherProblemReportView(
                coordinate = controller.coordinate,
                locator = state.locator,
                onClose = onCloseForm,
                onDone = onClose
            )

            QuickReportForm.MODIFY -> remember(controller) { controller.reportToModify() }?.let { report ->
                ModifyQuickReportView(report = report, onClose = onCloseForm, onDone = onClose)
            }

            null -> Unit
        }
    }

    if (state.showSendError) {
        AlertDialog(
            onDismissRequest = controller::dismissSendError,
            title = { Text(stringResource(R.string.we_couldnt_send_your_report)) },
            text = { Text(stringResource(R.string.check_your_connection_and_try_again)) },
            confirmButton = {
                TextButton(onClick = controller::dismissSendError) { Text("OK") }
            }
        )
    }
}

@Composable
private fun QuickReportChoices(
    modifier: Modifier = Modifier,
    place: QuickReportPlace,
    isTipVisible: Boolean,
    onCloseTip: () -> Unit,
    onRetry: () -> Unit,
    onLocationPermissionResult: () -> Unit,
    onSelect: (QuickReportOption) -> Unit,
    onOtherProblem: () -> Unit
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val view = LocalView.current
    // The option that waits for the location permission
    var waitingOption by rememberSaveable { mutableStateOf<QuickReportOption?>(null) }
    var showLocationAlert by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val option = waitingOption
        waitingOption = null
        onLocationPermissionResult()
        if (context.hasLocationPermission()) {
            option?.let(onSelect)
        } else if (
            activity == null || !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        ) {
            showLocationAlert = true
        }
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        // Nothing is sent on coming back: the option has to be tapped again
        onLocationPermissionResult()
    }

    val select: (QuickReportOption) -> Unit = { option ->
        if (context.hasLocationPermission()) {
            onSelect(option)
        } else {
            waitingOption = option
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        if (isTipVisible) {
            ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.REJECT)
        }
    }

    val isPlaceKnown = place is QuickReportPlace.Found

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 4)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing)) {
            Text(
                text = stringResource(R.string.what_do_you_see_here),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            PlaceDescription(place = place, onRetry = onRetry)
        }

        if (isTipVisible) {
            ExistingReportTip(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                onClose = onCloseTip
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isPlaceKnown) 1f else 0.5f),
            horizontalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 3)
        ) {
            QuickReportOption.entries.forEach { option ->
                OptionButton(
                    modifier = Modifier.weight(1f),
                    option = option,
                    isEnabled = isPlaceKnown && waitingOption == null,
                    onClick = { select(option) }
                )
            }
        }

        ThemedButton(
            modifier = Modifier.testTag("quick_report_other_button"),
            message = stringResource(R.string.other_problem),
            icon = Icons.Outlined.Pending,
            type = ThemedButtonType.OUTLINE,
            style = ThemedButtonStyle.NORMAL,
            // The full form has its own way to pick the location: no permission needed
            isEnabled = place != QuickReportPlace.NotSupported,
            onClick = onOtherProblem
        )
    }

    if (showLocationAlert) {
        LocationPermissionAlert(
            onOpenSettings = { settingsLauncher.launch(context.appSettingsIntent()) },
            onDismiss = { showLocationAlert = false }
        )
    }
}

@Composable
private fun PlaceDescription(
    modifier: Modifier = Modifier,
    place: QuickReportPlace,
    onRetry: () -> Unit
) {
    val message = when (place) {
        QuickReportPlace.Resolving -> stringResource(R.string.looking_up_the_address)
        is QuickReportPlace.Found -> place.name
        QuickReportPlace.NotSupported -> stringResource(R.string.this_country_is_not_supported_at_the_moment)
        QuickReportPlace.Failed -> stringResource(R.string.we_couldnt_find_the_address_of_this_place)
    }

    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (place == QuickReportPlace.Failed) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
private fun OptionButton(
    modifier: Modifier = Modifier,
    option: QuickReportOption,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.testTag("quick_report_${option.name.lowercase()}"),
        onClick = onClick,
        enabled = isEnabled,
        shape = RoundedCornerShape(Dimensions.ThemeRadius * 1.5f),
        color = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceVariant else Color.White
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Dimensions.ThemeSpacing,
                vertical = Dimensions.ThemeSpacing * 3
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 2)
        ) {
            Image(
                painter = painterResource(option.imageRes),
                contentDescription = null,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = stringResource(option.titleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickReportSending(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Dimensions.ThemeSpacing * 8)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 4)
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.sending_your_report),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
