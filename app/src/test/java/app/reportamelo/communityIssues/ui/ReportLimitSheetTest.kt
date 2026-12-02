package app.reportamelo.communityIssues.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import app.reportamelo.communityIssues.ui.screens.tabs.ReportLimitSheetConfirmValueChange
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalMaterial3Api::class)
class ReportLimitSheetTest {

    @Test
    fun `the report limit sheet is allowed to open`() {
        // SheetState.show() asks confirmValueChange first: vetoing Expanded leaves an invisible
        // sheet whose dialog window blocks every touch
        assertTrue(ReportLimitSheetConfirmValueChange(SheetValue.Expanded))
    }

    @Test
    fun `the report limit sheet cannot be swiped or tapped away`() {
        assertFalse(ReportLimitSheetConfirmValueChange(SheetValue.Hidden))
    }
}
