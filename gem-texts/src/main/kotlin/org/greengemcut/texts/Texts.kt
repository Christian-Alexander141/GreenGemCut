package org.greengemcut.texts

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Properties
import java.util.ResourceBundle

/** The current UI language and number formatting (ADR 0018). */
object Texts {
    private val DEFAULT_SOURCE: () -> UiLanguage = { UiLanguage.fromSystem() }

    /** Where the current language comes from. The CLI sets a fixed one, the IDE asks the platform. */
    @Volatile
    var source: () -> UiLanguage = DEFAULT_SOURCE

    val language: UiLanguage get() = source()

    fun use(language: UiLanguage) {
        source = { language }
    }

    fun reset() {
        source = DEFAULT_SOURCE
    }

    /** [value] with exactly [decimals] decimals, rounded half up, without grouping: 1.5 → "1,50" (de) / "1.50" (en). */
    fun number(
        value: Double,
        decimals: Int,
    ): String = String.format(language.locale, "%.${decimals}f", value)

    /** [date] for users: 12.12.2026 (de), 2026-12-12 (en; unambiguous, unlike 12/12/2026). */
    fun date(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern(if (language == UiLanguage.GERMAN) "dd.MM.yyyy" else "yyyy-MM-dd"))
}

/** Placeholders in texts are `{0}`, `{1}` …, replaced without MessageFormat (apostrophes stay as they are). */
private val PLACEHOLDER = Regex("\\{(\\d+)}")

/** One language file pair: `<baseName>.properties` (English) and `<baseName>_de.properties` (German). */
class TextBundle(
    private val baseName: String,
    private val loader: ClassLoader,
) {
    /**
     * Text for [key] in [Texts.language], with {0}, {1} … replaced by [args].
     * Throws [java.util.MissingResourceException] for an unknown key; throws [IllegalArgumentException]
     * for a Double/Float argument (format numbers with [Texts.number]).
     */
    fun get(
        key: String,
        vararg args: Any?,
    ): String = get(Texts.language, key, *args)

    /**
     * Text for [key] in [language] (not necessarily the current one), with {0}, {1} … replaced by [args].
     * Same exceptions as [get].
     */
    fun get(
        language: UiLanguage,
        key: String,
        vararg args: Any?,
    ): String {
        val bundle =
            ResourceBundle.getBundle(
                baseName,
                language.locale,
                loader,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES),
            )
        val pattern = bundle.getString(key)
        if (args.any { it is Double || it is Float }) throw IllegalArgumentException("format numbers with Texts.number")
        // One pass over the pattern: text inside an argument (e.g. a stone name "{1}") is never replaced again.
        return PLACEHOLDER.replace(pattern) { match ->
            val index = match.groupValues[1].toInt()
            if (index < args.size) args[index]?.toString() ?: "null" else match.value
        }
    }
}

/**
 * Checks that a language file pair is complete and consistent: same keys, no empty values, same placeholders,
 * and no spacing or escaping that silently changes the text.
 */
object TextBundleCheck {
    /**
     * Problems of the pair `<baseName>.properties` / `<baseName>_de.properties`: keys missing on one side,
     * empty values, different placeholder sets ({0}, {1} …), a space right after '=' (dropped when loading:
     * write `\ `), a space at the end of a line (removed by editors: write `\u0020`) and `\"` in a value
     * (shows the backslash: write the quote alone). Empty list = fine.
     * The two files are read directly (not via ResourceBundle), so a key missing in one file is really reported –
     * a ResourceBundle would silently fall back to the base file for the German locale.
     */
    fun problems(
        baseName: String,
        loader: ClassLoader,
    ): List<String> {
        val en = load(baseName, null, loader)
        val de = load(baseName, "_de", loader)
        if (en == null) return listOf("$baseName: English file not found")
        if (de == null) return listOf("$baseName: German file (_de) not found")
        val problems = mutableListOf<String>()
        problems += spacingProblems(baseName, null, loader) + spacingProblems(baseName, "_de", loader)
        for ((file, properties) in listOf("English" to en, "German" to de)) {
            for (key in properties.stringPropertyNames().sorted()) {
                if ("\\\"" in properties.getProperty(key)) {
                    problems += "$baseName: key '$key' in the $file file shows a backslash before a quote"
                }
            }
        }
        for (key in en.stringPropertyNames().sorted()) {
            if (!de.containsKey(key)) problems += "$baseName: key '$key' is missing in the German file"
            if (en.getProperty(key).isBlank()) problems += "$baseName: key '$key' is empty in the English file"
            if (de.containsKey(key)) {
                if (de.getProperty(key).isBlank()) problems += "$baseName: key '$key' is empty in the German file"
                if (placeholders(en.getProperty(key)) != placeholders(de.getProperty(key))) {
                    problems +=
                        "$baseName: key '$key' has different placeholders: " +
                        "${placeholders(en.getProperty(key))} vs ${placeholders(de.getProperty(key))}"
                }
            }
        }
        for (key in de.stringPropertyNames().sorted()) {
            if (!en.containsKey(key)) problems += "$baseName: key '$key' is missing in the English file"
        }
        return problems
    }

    /** Reads one properties file as UTF-8; null if the resource does not exist. */
    private fun load(
        baseName: String,
        suffix: String?,
        loader: ClassLoader,
    ): Properties? {
        val path = baseName.replace('.', '/') + (suffix ?: "") + ".properties"
        val stream = loader.getResourceAsStream(path) ?: return null
        return stream.use { input ->
            Properties().apply { load(input.reader(Charsets.UTF_8)) }
        }
    }

    /** Spaces that loading or an editor would remove: right after the '=' of an entry, and at the end of a line. */
    private fun spacingProblems(
        baseName: String,
        suffix: String?,
        loader: ClassLoader,
    ): List<String> {
        val path = baseName.replace('.', '/') + (suffix ?: "") + ".properties"
        val text = loader.getResourceAsStream(path)?.use { it.reader(Charsets.UTF_8).readText() } ?: return emptyList()
        val problems = mutableListOf<String>()
        var continued = false
        for ((index, line) in text.lines().withIndex()) {
            val where = "$path:${index + 1}"
            val startsEntry = !continued
            continued = line.takeLastWhile { it == '\\' }.length % 2 == 1
            if (line.isNotEmpty() && line.last().isWhitespace()) {
                problems += "$where: space at the end of the line (editors remove it): write \\u0020"
            }
            if (startsEntry && !line.trimStart().startsWith("#") && !line.trimStart().startsWith("!")) {
                if (SPACE_AFTER_SEPARATOR.containsMatchIn(line)) {
                    problems += "$where: space right after '=' is dropped when loading: write \\ (backslash, space)"
                }
            }
        }
        return problems
    }

    /** `key= value`: a key without spaces, '=' or ':', then whitespace and more text. */
    private val SPACE_AFTER_SEPARATOR = Regex("^\\s*(?:\\\\.|[^=:\\s\\\\])+[=:][ \\t\\f]+\\S")

    private fun placeholders(text: String): Set<String> = PLACEHOLDER.findAll(text).map { it.value }.toSet()
}
