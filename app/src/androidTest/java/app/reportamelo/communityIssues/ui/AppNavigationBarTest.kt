package app.reportamelo.communityIssues.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reportamelo.communityIssues.ui.screens.AddReportFab
import app.reportamelo.communityIssues.ui.screens.AppNavigationBar
import app.reportamelo.communityIssues.ui.screens.TabDestination
import app.reportamelo.communityIssues.ui.theme.CommunityIssueReporterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val selected = mutableListOf<TabDestination>()

    private fun setBar(currentRoute: String?, isGuestSession: Boolean) {
        composeRule.setContent {
            CommunityIssueReporterTheme {
                Column {
                    AppNavigationBar(
                        currentRoute = currentRoute,
                        isGuestSession = isGuestSession,
                        onSelect = { selected += it }
                    )
                    AddReportFab(
                        visible = currentRoute != TabDestination.ADD.route,
                        onClick = { selected += TabDestination.ADD }
                    )
                }
            }
        }
    }

    @Test
    fun guestsSeeInsightsDisabledAndTappingItDoesNothing() {
        setBar(currentRoute = TabDestination.ISSUES.route, isGuestSession = true)

        composeRule.onNodeWithTag("tab_insights").assertIsNotEnabled().performClick()
        composeRule.onNodeWithTag("tab_issues").assertIsEnabled()
        composeRule.onNodeWithTag("tab_profile").assertIsEnabled()

        assertTrue(selected.isEmpty())
    }

    @Test
    fun tappingTheFabSelectsAdd() {
        setBar(currentRoute = TabDestination.ISSUES.route, isGuestSession = true)

        composeRule.onNodeWithTag("tab_add_fab").performClick()

        assertEquals(listOf(TabDestination.ADD), selected)
    }

    @Test
    fun onTheAddRouteTheFabIsHiddenAndNoItemIsSelected() {
        setBar(currentRoute = TabDestination.ADD.route, isGuestSession = false)

        composeRule.onNodeWithTag("tab_add_fab").assertDoesNotExist()
        TabDestination.barItems.forEach { destination ->
            composeRule.onNodeWithTag("tab_${destination.route}").assertIsNotSelected()
        }
    }

    @Test
    fun theCurrentTabIsSelected() {
        setBar(currentRoute = TabDestination.PROFILE.route, isGuestSession = false)

        composeRule.onNodeWithTag("tab_profile").assertIsSelected()
        composeRule.onNodeWithTag("tab_issues").assertIsNotSelected()
    }
}
