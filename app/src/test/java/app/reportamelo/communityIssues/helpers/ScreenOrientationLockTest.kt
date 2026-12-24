package app.reportamelo.communityIssues.helpers

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenOrientationLockTest {

    @Test
    fun `leaving the screen gives back the orientation found on entry`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            orientationToRestore(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, isChangingConfigurations = false)
        )
    }

    @Test
    fun `a nested lock gives back the outer lock`() {
        // The wizard locks inside CreateReportView: closing it must keep the grid in portrait
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            orientationToRestore(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, isChangingConfigurations = false)
        )
    }

    @Test
    fun `the lock is kept while the activity is being recreated`() {
        // Restoring during recreation rotates the new instance back, which locks again: a loop
        assertNull(
            orientationToRestore(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, isChangingConfigurations = true)
        )
    }
}
