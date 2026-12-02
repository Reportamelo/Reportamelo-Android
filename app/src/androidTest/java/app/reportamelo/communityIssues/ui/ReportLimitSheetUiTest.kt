package app.reportamelo.communityIssues.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reportamelo.communityIssues.ui.screens.tabs.ReportLimitSheetConfirmValueChange
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(AndroidJUnit4::class)
class ReportLimitSheetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theReportLimitSheetActuallyShowsItsContent() {
        // Same state CreateReportView builds. With `confirmValueChange = { false }` the sheet's
        // dialog window opened but the content never expanded: the app froze behind it.
        composeRule.setContent {
            val sheetState = rememberModalBottomSheetState(
                skipPartiallyExpanded = true,
                confirmValueChange = ReportLimitSheetConfirmValueChange
            )
            ModalBottomSheet(
                onDismissRequest = {},
                sheetState = sheetState,
                dragHandle = null
            ) {
                Text("report limit content")
            }
        }

        composeRule.onNodeWithText("report limit content").assertIsDisplayed()
    }
}
