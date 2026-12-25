package app.reportamelo.communityIssues.ui.components.quickreport

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.datamodel.Locator
import app.reportamelo.communityIssues.datamodel.MatterToSolve
import app.reportamelo.communityIssues.datamodel.Report
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.datamodel.mattersToResolve
import app.reportamelo.communityIssues.helpers.DisableNavigationBarScrim
import app.reportamelo.communityIssues.helpers.LockScreenOrientation
import app.reportamelo.communityIssues.helpers.ThemedSystemBarIcons
import app.reportamelo.communityIssues.ui.components.wizard.ReportStep
import app.reportamelo.communityIssues.ui.components.wizard.ReportWizardContainer
import app.reportamelo.communityIssues.ui.screens.LocalTabBarBottomPadding
import app.reportamelo.communityIssues.ui.screens.tabs.CardView
import app.reportamelo.communityIssues.ui.theme.Dimensions
import app.reportamelo.models.Coordinate

/** Covers the whole screen, tabs included. Equivalent to iOS `.fullScreenCover`. */
@Composable
private fun FullScreenForm(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        DisableNavigationBarScrim()
        ThemedSystemBarIcons()
        // There are no tabs under it: the form reserves the system bar on its own
        CompositionLocalProvider(LocalTabBarBottomPadding provides 0.dp) {
            Surface(
                modifier = modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                content = content
            )
        }
    }
}

/**
 * The full report flow, for what the quick options don't cover, at the place picked on the map. The
 * location step is already done, so the form opens on the photos.
 *
 * @param locator city and address of the place. Without them the form opens on the location step,
 * and looks them up.
 * @param onDone called when the report was sent.
 */
@Composable
fun OtherProblemReportView(
    modifier: Modifier = Modifier,
    coordinate: Coordinate,
    locator: Locator?,
    model: ReportDataModel = ReportDataModel.shared,
    onClose: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var selectedMatter by remember { mutableStateOf<MatterToSolve?>(null) }
    // The address may arrive while the form is open: it stays on the step it opened with
    var initialStep by remember { mutableStateOf(ReportStep.LOCATION) }

    FullScreenForm(modifier = modifier, onBack = onClose) {
        // Before the wizard opens: its own lock would recreate the activity and close it
        LockScreenOrientation()

        if (selectedMatter == null) {
            MattersGrid(
                onClose = onClose,
                onSelect = { matter ->
                    model.clear()
                    model.setMatterToSolve(matter)
                    model.setPlace(coordinate, locator)
                    if (locator == null) model.resolveAddress(context, coordinate)
                    initialStep = if (locator == null) ReportStep.LOCATION else ReportStep.MEDIA
                    selectedMatter = matter
                }
            )
        } else {
            BackHandler {
                model.clear()
                selectedMatter = null
            }
            ReportWizardContainer(
                model = model,
                initialStep = initialStep,
                onCompletion = { reportId, _ ->
                    // Without a report it was canceled: back to the list of problems
                    if (reportId.isEmpty()) selectedMatter = null else onDone()
                }
            )
        }
    }
}

@Composable
private fun MattersGrid(
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onSelect: (MatterToSolve) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Dimensions.ThemeSpacing, end = Dimensions.ThemePadding)
                .padding(vertical = Dimensions.ThemeSpacing * 2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.padding(start = Dimensions.ThemeSpacing)) {
                Text(
                    text = stringResource(R.string.report),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.what_do_you_want_to_report),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = Dimensions.ThemePadding,
                end = Dimensions.ThemePadding,
                top = Dimensions.ThemeSpacing,
                bottom = Dimensions.ThemePadding +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            horizontalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 3),
            verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 3),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items = mattersToResolve, key = { it.id }) { matter ->
                CardView(matter = matter, onClick = { onSelect(matter) })
            }
        }
    }
}

/**
 * The quick report that was just sent, open in the full form on its photos.
 *
 * @param onDone called when the changes were saved.
 */
@Composable
fun ModifyQuickReportView(
    modifier: Modifier = Modifier,
    report: Report,
    model: ReportDataModel = ReportDataModel.shared,
    onClose: () -> Unit,
    onDone: () -> Unit
) {
    val close = {
        model.clear()
        onClose()
    }
    FullScreenForm(modifier = modifier, onBack = close) {
        ReportWizardContainer(
            model = model,
            reportToModify = report,
            initialStep = ReportStep.MEDIA,
            showCancelButton = true,
            onCompletion = { reportId, _ -> if (reportId.isEmpty()) onClose() else onDone() }
        )
    }
}
