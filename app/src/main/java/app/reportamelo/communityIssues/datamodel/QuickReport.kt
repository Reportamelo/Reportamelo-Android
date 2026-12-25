package app.reportamelo.communityIssues.datamodel

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.localized

/**
 * The problems that can be reported with a long press on the map.
 *
 * The backend confirms these reports without photos only when their title and description are
 * exactly these texts, in English or in Spanish: change them there too
 * (`lambdas/classifier/internal/utils/express.go`).
 */
enum class QuickReportOption(
    /** Matter of [mattersToResolve] the report is filed under. */
    val matterId: Int,
    @StringRes val titleRes: Int,
    @StringRes private val descriptionRes: Int,
    @DrawableRes val imageRes: Int,
    private val defaultTitle: String,
    private val defaultDescription: String
) {
    POTHOLE(
        matterId = 1,
        titleRes = R.string.quick_report_pothole,
        descriptionRes = R.string.quick_report_pothole_description,
        imageRes = R.drawable.quick_pothole,
        defaultTitle = "Pothole",
        defaultDescription = "A pothole was reported at this location."
    ),
    FALLEN_TREE(
        matterId = 6,
        titleRes = R.string.quick_report_fallen_tree,
        descriptionRes = R.string.quick_report_fallen_tree_description,
        imageRes = R.drawable.quick_fallen_tree,
        defaultTitle = "Fallen tree",
        defaultDescription = "A fallen tree was reported at this location."
    ),
    STREET_LIGHT(
        matterId = 5,
        titleRes = R.string.quick_report_street_light,
        descriptionRes = R.string.quick_report_street_light_description,
        imageRes = R.drawable.quick_street_light,
        defaultTitle = "Burned out light",
        defaultDescription = "A burned out street light was reported at this location."
    );

    val title: String
        get() = localized(titleRes, defaultTitle)

    val reportDescription: String
        get() = localized(descriptionRes, defaultDescription)
}

/** What is known about the place of a quick report. */
sealed interface QuickReportPlace {
    data object Resolving : QuickReportPlace

    /** @param name the short address, to show it. */
    data class Found(val locator: Locator, val name: String) : QuickReportPlace

    /** Outside the countries of the app. */
    data object NotSupported : QuickReportPlace

    data object Failed : QuickReportPlace
}
