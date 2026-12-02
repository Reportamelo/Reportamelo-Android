package app.reportamelo.communityIssues.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reportamelo.communityIssues.R

/**
 * Destinations of [TabBarView]. [activeTabIndex] is the contract with
 * `DeepLinkRouter.shared.activeTab`, shared with iOS `TabView(selection:)`: the values 1, 3, 4
 * and 5 come from iOS `Tab(value:)`. 2 (Petitions) is commented out on iOS and not mapped.
 */
enum class TabDestination(
    val route: String,
    val activeTabIndex: Int,
    @StringRes val label: Int,
    /** Hidden behind an account: guests see the item disabled, like iOS `.disabled(isGuestUser())`. */
    val requiresAccount: Boolean
) {
    ISSUES("issues", 1, R.string.issues, requiresAccount = false),
    INSIGHTS("insights", 3, R.string.insights, requiresAccount = true),
    PROFILE("profile", 4, R.string.profile, requiresAccount = false),

    /** Reached through the FAB, not through an item of the navigation bar. */
    ADD("add", 5, R.string.add, requiresAccount = false);

    fun isEnabled(isGuestSession: Boolean): Boolean = !(requiresAccount && isGuestSession)

    companion object {
        /** Items of the navigation bar, left to right. [ADD] lives in the FAB. */
        val barItems: List<TabDestination> = listOf(ISSUES, INSIGHTS, PROFILE)

        /**
         * `null` for any index without a tab, including the 0 that `SettingsSubView` writes to
         * re-trigger a change to 1: that value must not navigate.
         */
        fun fromActiveTab(index: Int): TabDestination? = entries.firstOrNull { it.activeTabIndex == index }

        fun fromRoute(route: String?): TabDestination? = entries.firstOrNull { it.route == route }
    }
}

val TabDestination.icon: ImageVector
    get() = when (this) {
        TabDestination.ISSUES -> Icons.Default.Map
        TabDestination.INSIGHTS -> Icons.Default.AutoAwesome
        TabDestination.PROFILE -> Icons.Default.Person
        TabDestination.ADD -> Icons.Default.Add
    }

/**
 * Bottom space [TabBarView] already reserves under each tab (navigation bar height, system
 * navigation bar included). Screens hosted outside the tabs read 0.dp.
 */
val LocalTabBarBottomPadding = compositionLocalOf<Dp> { 0.dp }

/**
 * These insets minus the bottom space the tab bar already reserves. Use it instead of
 * `navigationBarsPadding()` or a raw `WindowInsets.ime` inside a tab, so the system navigation bar
 * is not counted twice and the keyboard only pushes content by the part it rises above the bar.
 */
@Composable
fun WindowInsets.excludingTabBar(): WindowInsets =
    exclude(WindowInsets(bottom = LocalTabBarBottomPadding.current))
