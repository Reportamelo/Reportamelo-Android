package app.reportamelo.communityIssues.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import app.reportamelo.communityIssues.R

enum class LinkType {
    TermsAndConditions, Full, Privacy, Policies, EndUserLicenseAgreement
}

private val SecondaryLinkTextColor = Color(0xFF8E8E93)

/**
 * Legal copy with inline links. Each link is a real link node (TalkBack announces it as "link",
 * lists it in the links menu and it is reachable with keyboard / Switch Access) and opens in the
 * in-app browser sheet instead of an external browser.
 */
@Composable
fun LinksView(
    modifier: Modifier = Modifier,
    type: LinkType = LinkType.TermsAndConditions
) {
    val browser = rememberInAppBrowser()

    val text = when (type) {
        LinkType.Full -> stringResource(R.string.links_full)
        LinkType.TermsAndConditions -> stringResource(R.string.links_terms_and_conditions)
        LinkType.Privacy -> stringResource(R.string.links_privacy)
        LinkType.Policies -> stringResource(R.string.links_policies)
        LinkType.EndUserLicenseAgreement -> stringResource(R.string.links_eula)
    }

    val links = mapOf(
        stringResource(R.string.link_terms_of_service) to "https://reportamelo.app/legal/terms",
        stringResource(R.string.link_privacy_policy) to "https://reportamelo.app/legal/privacy",
        stringResource(R.string.link_eula) to "https://reportamelo.app/legal/eula",
        stringResource(R.string.link_end_user_license_agreement) to "https://reportamelo.app/legal/eula",
        stringResource(R.string.link_policies) to "https://reportamelo.app/legal/policies"
    )

    val primary = MaterialTheme.colorScheme.primary
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = primary,
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline
        ),
        // Visible feedback for keyboard / Switch Access focus and touch
        focusedStyle = SpanStyle(background = primary.copy(alpha = 0.16f)),
        pressedStyle = SpanStyle(background = primary.copy(alpha = 0.24f))
    )

    val annotatedString = buildAnnotatedString {
        append(text)
        links.forEach { (phrase, url) ->
            val startIndex = text.indexOf(phrase)
            if (startIndex >= 0) {
                addLink(
                    LinkAnnotation.Url(url = url, styles = linkStyles) { browser.open(url) },
                    start = startIndex,
                    end = startIndex + phrase.length
                )
            }
        }
    }

    Text(
        text = annotatedString,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = (-0.1).sp,
            color = SecondaryLinkTextColor
        )
    )

    InAppBrowserSheet(browser)
}
