package app.reportamelo.communityIssues.ui.theme

import androidx.compose.ui.unit.dp

object Dimensions {
    val ThemeRadius = 12.dp
    val ThemeSpacing = 4.dp
    val ThemePadding = 16.dp
    val ThemeCardCornerRadius = 24.dp

    /**
     * Room under scrollable content of the tabs so the last item can rise above the FAB
     * (56dp FAB + 16dp margin). The navigation bar itself is already reserved by TabBarView.
     */
    val FabClearance = 72.dp
}
