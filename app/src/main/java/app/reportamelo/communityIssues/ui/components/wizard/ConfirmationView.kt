package app.reportamelo.communityIssues.ui.components.wizard

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.reportamelo.communityIssues.ui.components.ReportCodeActions
import app.reportamelo.communityIssues.ui.theme.Dimensions
import androidx.compose.ui.res.stringResource
import app.reportamelo.communityIssues.R

@Composable
fun ConfirmationView(
    modifier: Modifier = Modifier,
    id: String,
    url: String
) {
    val displayId = id.ifEmpty { "SV-SSC-261027-aXWsaxls" }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 5)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimensions.ThemeSpacing * 3)
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = stringResource(R.string.submitted),
                tint = Color(0xFF34C759),
                modifier = Modifier.size(64.dp)
            )

            Text(
                text = stringResource(R.string.your_report_has_been_submitted),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.please_wait_for_the_report_to_be_reviewed_we_will_notify_you_in_each_s),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.response_time_can_vary_depending_on_the_institution_severity_and_type_of_the_report),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.meanwhile_you_can_copy_report_code_or_share_it_with_others),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        ReportCodeActions(reportId = displayId, url = url)
    }
}
