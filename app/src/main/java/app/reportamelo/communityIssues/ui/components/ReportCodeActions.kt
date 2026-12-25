package app.reportamelo.communityIssues.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.reportamelo.commons.utils.buildShareURLString
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.localized
import app.reportamelo.communityIssues.ui.theme.Dimensions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The code of a report that was just sent, to copy it or to share the report.
 *
 * @param url share path given by the backend. Empty leaves the share button disabled.
 */
@Composable
fun ReportCodeActions(
    modifier: Modifier = Modifier,
    reportId: String,
    url: String
) {
    var showCopiedCodeMicroInteraction by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val resolvedShareUrl = remember(url) { buildShareURLString(url) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 3)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Text(
                text = reportId,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ThemedButton(
                    message = if (showCopiedCodeMicroInteraction) stringResource(R.string.copied) else stringResource(R.string.copy_report_code),
                    icon = if (showCopiedCodeMicroInteraction) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                    type = ThemedButtonType.OUTLINE,
                    style = ThemedButtonStyle.NORMAL,
                    onClick = {
                        clipboardManager.setText(AnnotatedString(reportId))
                        coroutineScope.launch {
                            showCopiedCodeMicroInteraction = true
                            delay(2000)
                            showCopiedCodeMicroInteraction = false
                        }
                    }
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                ThemedButton(
                    message = stringResource(R.string.share_report),
                    icon = Icons.Filled.Share,
                    type = ThemedButtonType.OUTLINE,
                    style = ThemedButtonStyle.NORMAL,
                    isEnabled = resolvedShareUrl != null,
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, resolvedShareUrl.orEmpty())
                            type = "text/plain"
                        }
                        val shareIntent = Intent.createChooser(sendIntent, localized(R.string.share_report, "Share Report"))
                        context.startActivity(shareIntent)
                    }
                )
            }
        }
    }
}
