package app.reportamelo.communityIssues.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.ui.components.RefreshableContainer
import app.reportamelo.communityIssues.ui.components.refreshAccessibilityAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RefreshAccessibilityActionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val refreshLabel = context.getString(R.string.refresh)
    private val loadingLabel = context.getString(R.string.loading)

    @Test
    fun theTitleOffersRefreshAndTheIndicatorAnnouncesIt() {
        var refreshCount = 0

        composeRule.setContent {
            var isRefreshing by remember { mutableStateOf(false) }
            val refresh = {
                refreshCount += 1
                isRefreshing = true
            }
            Text(
                text = "My reports",
                modifier = Modifier.refreshAccessibilityAction(refresh)
            )
            RefreshableContainer(isRefreshing = isRefreshing, onRefresh = refresh) {
                LazyColumn { item { Text("row") } }
            }
        }

        val title = composeRule.onNodeWithText("My reports")
        title.assert(
            SemanticsMatcher("has the $refreshLabel custom action") { node ->
                node.config.getOrNull(SemanticsActions.CustomActions)
                    ?.any { it.label == refreshLabel } == true
            }
        )

        // Lo mismo que hace TalkBack al elegir "Recargar" en su menú de acciones.
        val refreshAction = title.fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .single { it.label == refreshLabel }
        composeRule.runOnIdle { refreshAction.action() }
        composeRule.waitForIdle()

        assertEquals(1, refreshCount)
        composeRule.onNodeWithContentDescription(loadingLabel)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertIsDisplayed()
    }
}
