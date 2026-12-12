package org.greengemcut.lang

import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.util.concurrent.ConcurrentHashMap

/**
 * Short explanation of a keyword for editor help (quick documentation, completion), taken from the language
 * specification docs/spec/greencode-0.1.md. [section] is the section of the specification.
 * The texts come from the language files (ADR 0018): `keyword.<word>.syntax|description|example`.
 */
data class KeywordDoc(
    val keyword: String,
    val syntax: String,
    val description: String,
    val example: String,
    val section: String,
)

object KeywordDocs {
    /** All keywords with a doc, in specification order. */
    private val keywords: List<Pair<String, String>> =
        listOf(
            "greencode" to "4",
            "stone" to "4",
            "material" to "5",
            "color" to "5",
            "gear" to "5",
            "symmetry" to "5, 7.2",
            "mirror" to "7.2",
            "outline" to "5",
            "round" to "5",
            "oval" to "5",
            "rectangle" to "5",
            "square" to "5",
            "pear" to "5",
            "marquise" to "5",
            "girdle" to "5, 8.2",
            "designer" to "5.2",
            "date" to "5.2",
            "notes" to "5.2",
            "pavilion" to "6",
            "crown" to "6",
            "angle" to "7.1",
            "index" to "7.1, 7.2",
            "center" to "8.1",
            "level" to "8.3",
            "depth" to "8.4",
            "meet" to "8.5",
            "table" to "8.6",
            "ratio" to "8.6",
            "frosted" to "7.3",
            "preform" to "7.4",
            "mm" to "5",
        )

    // One map per language, built on first use; the editor asks from several threads.
    private val byLanguage = ConcurrentHashMap<UiLanguage, Map<String, KeywordDoc>>()

    private fun build(): Map<String, KeywordDoc> =
        keywords.associate { (keyword, section) ->
            keyword to
                KeywordDoc(
                    keyword,
                    LangTexts.get("keyword.$keyword.syntax"),
                    LangTexts.get("keyword.$keyword.description"),
                    LangTexts.get("keyword.$keyword.example"),
                    section,
                )
        }

    private fun docs(): Map<String, KeywordDoc> = byLanguage.computeIfAbsent(Texts.language) { build() }

    /** Documentation of [keyword], or null if it is no keyword. */
    fun of(keyword: String): KeywordDoc? = docs()[keyword]

    val all: Collection<KeywordDoc> get() = docs().values
}
