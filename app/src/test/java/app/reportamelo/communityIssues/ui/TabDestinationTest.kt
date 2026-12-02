package app.reportamelo.communityIssues.ui

import app.reportamelo.communityIssues.ui.screens.TabDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabDestinationTest {

    @Test
    fun `activeTab indices shared with iOS map to their destination`() {
        assertEquals(TabDestination.ISSUES, TabDestination.fromActiveTab(1))
        assertEquals(TabDestination.INSIGHTS, TabDestination.fromActiveTab(3))
        assertEquals(TabDestination.PROFILE, TabDestination.fromActiveTab(4))
        assertEquals(TabDestination.ADD, TabDestination.fromActiveTab(5))
    }

    @Test
    fun `unmapped activeTab indices do not navigate`() {
        // 0 is the re-trigger SettingsSubView writes before 1; 2 is Petitions, commented out on iOS
        listOf(0, 2, 6, -1).forEach { index ->
            assertNull("index=$index", TabDestination.fromActiveTab(index))
        }
    }

    @Test
    fun `route round trip for every destination`() {
        TabDestination.entries.forEach { destination ->
            assertEquals(destination, TabDestination.fromRoute(destination.route))
            assertEquals(destination, TabDestination.fromActiveTab(destination.activeTabIndex))
        }
        assertNull(TabDestination.fromRoute(null))
        assertNull(TabDestination.fromRoute("unknown"))
    }

    @Test
    fun `navigation bar shows issues, insights and profile in order, add lives in the FAB`() {
        assertEquals(
            listOf(TabDestination.ISSUES, TabDestination.INSIGHTS, TabDestination.PROFILE),
            TabDestination.barItems
        )
        assertFalse(TabDestination.ADD in TabDestination.barItems)
    }

    @Test
    fun `only insights requires an account`() {
        assertEquals(
            listOf(TabDestination.INSIGHTS),
            TabDestination.entries.filter { it.requiresAccount }
        )
    }

    @Test
    fun `guests get insights disabled and everything else enabled`() {
        TabDestination.entries.forEach { destination ->
            assertTrue("$destination for accounts", destination.isEnabled(isGuestSession = false))
            assertEquals(
                "$destination for guests",
                destination != TabDestination.INSIGHTS,
                destination.isEnabled(isGuestSession = true)
            )
        }
    }
}
