package app.reportamelo.communityIssues.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppBrowserPolicyTest {

    private val host = "reportamelo.app"

    @Test
    fun `allows the documents host and its subdomains over http and https`() {
        assertTrue(InAppBrowserPolicy.isNavigationAllowed("https", "reportamelo.app", host))
        assertTrue(InAppBrowserPolicy.isNavigationAllowed("http", "reportamelo.app", host))
        assertTrue(InAppBrowserPolicy.isNavigationAllowed("https", "www.reportamelo.app", host))
        assertTrue(InAppBrowserPolicy.isNavigationAllowed("HTTPS", "Docs.Reportamelo.App", host))
    }

    @Test
    fun `allows the bare domain when the document was opened on www`() {
        assertTrue(InAppBrowserPolicy.isNavigationAllowed("https", "reportamelo.app", "www.reportamelo.app"))
    }

    @Test
    fun `blocks third party sites, including look-alike hosts`() {
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("https", "google.com", host))
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("https", "reportamelo.app.evil.com", host))
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("https", "evilreportamelo.app", host))
    }

    @Test
    fun `blocks non web schemes and missing hosts`() {
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("mailto", null, host))
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("intent", "reportamelo.app", host))
        assertFalse(InAppBrowserPolicy.isNavigationAllowed(null, "reportamelo.app", host))
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("https", null, host))
        assertFalse(InAppBrowserPolicy.isNavigationAllowed("https", "reportamelo.app", ""))
    }

    @Test
    fun `isWebUrl only accepts http and https`() {
        assertTrue(InAppBrowserPolicy.isWebUrl("https://reportamelo.app/legal/terms"))
        assertTrue(InAppBrowserPolicy.isWebUrl("HTTP://reportamelo.app"))
        assertFalse(InAppBrowserPolicy.isWebUrl("mailto:hello@reportamelo.app"))
        assertFalse(InAppBrowserPolicy.isWebUrl("reportamelo.app/legal"))
    }

    @Test
    fun `state opens web urls, ignores others and dismisses`() {
        val state = InAppBrowserState()
        state.open("mailto:hello@reportamelo.app")
        assertNull(state.currentUrl)

        state.open("https://reportamelo.app/legal/terms")
        assertEquals("https://reportamelo.app/legal/terms", state.currentUrl)

        state.dismiss()
        assertNull(state.currentUrl)
    }
}
