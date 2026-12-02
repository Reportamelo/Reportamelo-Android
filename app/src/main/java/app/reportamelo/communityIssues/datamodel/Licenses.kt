package app.reportamelo.communityIssues.datamodel

import android.content.res.AssetManager

/**
 * A third-party notice shown in the Licenses screen.
 *
 * @property id the source file name, stable across launches.
 * @property library name shown in the list, taken from the file name (`coil.LICENSE.txt` -> `coil`).
 * @property paragraphs the text split into paragraphs and reflowed (see [LicenseCatalog.reflow]).
 * @property isCredit `true` for attribution files (`*.CREDITS.txt`), listed after the licenses.
 * @property isHtml `true` when the text carries HTML links (the Unsplash credits) that should be
 *   rendered as tappable links instead of raw markup.
 */
data class License(
    val id: String,
    val library: String,
    val paragraphs: List<String>,
    val isCredit: Boolean = false,
    val isHtml: Boolean = false
)

/** Where the license files come from. Abstracted so the catalog can be tested without Android. */
interface LicenseSource {
    /** File names available, e.g. `coil.LICENSE.txt`. */
    fun list(): List<String>

    /** Full text of [fileName]. */
    fun read(fileName: String): String
}

/** Reads the files bundled by the `sync<Variant>LicenseAssets` Gradle task into `assets/licenses/`. */
class AssetLicenseSource(
    private val assets: AssetManager,
    private val directory: String = "licenses"
) : LicenseSource {
    override fun list(): List<String> = assets.list(directory)?.toList().orEmpty()

    override fun read(fileName: String): String =
        assets.open("$directory/$fileName").bufferedReader().use { it.readText() }
}

object LicenseCatalog {
    private const val LICENSE_SUFFIX = ".LICENSE.txt"
    private const val CREDITS_SUFFIX = ".CREDITS.txt"
    private val htmlLink = Regex("<a\\s+href", RegexOption.IGNORE_CASE)
    private val blankLines = Regex("\\n\\s*\\n")

    /**
     * Builds the list from every `{library}.LICENSE.txt` and `{name}.CREDITS.txt` in [source]:
     * licenses first, alphabetically (case-insensitive), then credits. Other files are ignored.
     * A file that can't be read is still listed, with [unavailableText] as its body.
     */
    fun load(source: LicenseSource, unavailableText: String): List<License> =
        source.list()
            .mapNotNull { fileName ->
                val isCredit = fileName.endsWith(CREDITS_SUFFIX)
                val suffix = when {
                    isCredit -> CREDITS_SUFFIX
                    fileName.endsWith(LICENSE_SUFFIX) -> LICENSE_SUFFIX
                    else -> return@mapNotNull null
                }
                val text = runCatching { source.read(fileName) }.getOrNull()
                val paragraphs = text?.let(::reflow).orEmpty().ifEmpty { listOf(unavailableText) }
                License(
                    id = fileName,
                    library = fileName.removeSuffix(suffix),
                    paragraphs = paragraphs,
                    isCredit = isCredit,
                    isHtml = text != null && htmlLink.containsMatchIn(text)
                )
            }
            .sortedWith(compareBy<License> { it.isCredit }.thenBy { it.library.lowercase() })

    /**
     * Splits [text] into paragraphs at blank lines and joins the hard-wrapped lines inside each
     * one. Most license files are wrapped at ~80 columns with indentation, which on a phone
     * leaves ragged half-empty lines; reflowing lets the text wrap to the screen instead.
     */
    fun reflow(text: String): List<String> =
        text.replace("\r\n", "\n")
            .split(blankLines)
            .map { paragraph ->
                paragraph.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
            }
            .filter { it.isNotEmpty() }
}
