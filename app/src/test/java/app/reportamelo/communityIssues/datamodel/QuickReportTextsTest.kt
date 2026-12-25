package app.reportamelo.communityIssues.datamodel

import app.reportamelo.commons.FREE_TEXT_REGEX
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The backend only confirms a quick report without photos when its texts are these ones
 * (`lambdas/classifier/internal/utils/express.go`), so changing them needs both sides.
 */
class QuickReportTextsTest {

    private val expected = mapOf(
        "values" to mapOf(
            "quick_report_pothole" to "Pothole",
            "quick_report_pothole_description" to "A pothole was reported at this location.",
            "quick_report_street_light" to "Burned out light",
            "quick_report_street_light_description" to "A burned out street light was reported at this location.",
            "quick_report_fallen_tree" to "Fallen tree",
            "quick_report_fallen_tree_description" to "A fallen tree was reported at this location."
        ),
        "values-es" to mapOf(
            "quick_report_pothole" to "Bache",
            "quick_report_pothole_description" to "Se reportó un bache en este lugar.",
            "quick_report_street_light" to "Lámpara quemada",
            "quick_report_street_light_description" to "Se reportó una lámpara quemada del alumbrado público en este lugar.",
            "quick_report_fallen_tree" to "Árbol caído",
            "quick_report_fallen_tree_description" to "Se reportó un árbol caído en este lugar."
        )
    )

    @Test
    fun `the texts are the ones that the backend confirms`() {
        expected.forEach { (folder, texts) -> assertEquals(folder, texts, quickReportStrings(folder)) }
    }

    @Test
    fun `the form keeps the texts as they are when the report is modified`() {
        val allowed = FREE_TEXT_REGEX.toRegex()

        expected.keys.flatMap { quickReportStrings(it).values }.forEach { text ->
            assertEquals(text, text.filter { allowed.matches(it.toString()) })
        }
    }

    private fun quickReportStrings(folder: String): Map<String, String> {
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml"))
            .getElementsByTagName("string")
        return (0 until strings.length)
            .map { strings.item(it) }
            .associate { it.attributes.getNamedItem("name").nodeValue to it.textContent }
            .filterKeys { it.startsWith("quick_report_") }
    }
}
