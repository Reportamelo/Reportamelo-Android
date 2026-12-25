package app.reportamelo.communityIssues.ui.components.quickreport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.ui.components.ReportCodeActions
import app.reportamelo.communityIssues.ui.components.ThemedButton
import app.reportamelo.communityIssues.ui.components.ThemedButtonType
import app.reportamelo.communityIssues.ui.theme.CommunityIssueReporterTheme
import app.reportamelo.communityIssues.ui.theme.Dimensions

/**
 * Short version of `ConfirmationView` for a quick report.
 *
 * @param onModify opens the report to add photos to it, or to change its data.
 */
@Composable
fun QuickReportSuccessView(
    modifier: Modifier = Modifier,
    title: String,
    placeName: String,
    reportId: String,
    shareLink: String?,
    onModify: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 4)
    ) {
        Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = null,
            tint = Color(0xFF34C759),
            modifier = Modifier.size(64.dp)
        )

        Text(
            text = stringResource(R.string.your_report_has_been_submitted),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )

        Text(
            text = "$title · $placeName",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        ReportCodeActions(reportId = reportId, url = shareLink.orEmpty())

        ThemedButton(
            modifier = Modifier.testTag("quick_report_modify_button"),
            message = stringResource(R.string.modify_report),
            icon = Icons.Filled.CameraAlt,
            type = ThemedButtonType.SECONDARY,
            onClick = onModify
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun QuickReportSuccessViewPreview() {
    CommunityIssueReporterTheme {
        QuickReportSuccessView(
            title = "Bache",
            placeName = "Cuscatancingo",
            reportId = "SV-SS-20260619-ro7kMoZIYwqoD0XL",
            shareLink = "/hOJgzH9zfAKHeToZ/report/20260701/SS/SV/baches",
            onModify = {}
        )
    }
}
