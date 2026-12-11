package org.greengemcut.plugin.lang

import com.intellij.lang.documentation.AbstractDocumentationProvider
import com.intellij.lang.documentation.DocumentationMarkup
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.greengemcut.lang.FacetDecl
import org.greengemcut.lang.KeywordDoc
import org.greengemcut.lang.KeywordDocs
import org.greengemcut.lang.TierKind
import org.greengemcut.materials.MaterialChoice
import org.greengemcut.materials.MaterialDatabase
import java.util.Locale

/**
 * Quick documentation (Ctrl+Q, and on mouse hover) for keywords, materials and facet names:
 * keywords from the language specification, materials from the material database, facet names from their line.
 */
class GreencodeDocumentationProvider : AbstractDocumentationProvider() {
    override fun getCustomDocumentationElement(
        editor: Editor,
        file: PsiFile,
        contextElement: PsiElement?,
        targetOffset: Int,
    ): PsiElement? = contextElement?.takeIf { documentation(it) != null }

    override fun generateDoc(
        element: PsiElement?,
        originalElement: PsiElement?,
    ): String? = element?.let(::documentation)

    private fun documentation(element: PsiElement): String? {
        val type = element.node?.elementType
        val word = element.text
        return when (type) {
            GreencodeTokenTypes.KEYWORD -> KeywordDocs.of(word)?.let(::keyword)

            GreencodeTokenTypes.IDENTIFIER -> {
                val file = element.containingFile ?: return null
                val facet = GreencodeSyntaxTree.facets(file).firstOrNull { it.name == word }
                when {
                    facet != null -> facet(file.text, facet, GreencodeSyntaxTree.tiers(file).first { facet in it.facets }.kind)
                    else -> MaterialDatabase.builtIn.resolve(word)?.let(::material)
                }
            }

            else -> null
        }
    }

    private fun keyword(doc: KeywordDoc): String =
        buildString {
            append(DocumentationMarkup.DEFINITION_START)
            append("<code>").append(StringUtil.escapeXmlEntities(doc.syntax).replace("\n", "<br>")).append("</code>")
            append(DocumentationMarkup.DEFINITION_END)
            append(
                DocumentationMarkup.CONTENT_START,
            ).append(StringUtil.escapeXmlEntities(doc.description)).append(DocumentationMarkup.CONTENT_END)
            append(DocumentationMarkup.SECTIONS_START)
            section("Beispiel", "<code>" + StringUtil.escapeXmlEntities(doc.example).replace("\n", "<br>") + "</code>")
            section("Spezifikation", "Greencode 0.1, Abschnitt ${doc.section}")
            append(DocumentationMarkup.SECTIONS_END)
        }

    private fun material(choice: MaterialChoice): String =
        buildString {
            val material = choice.material
            val variety = choice.variety

            fun number(
                value: Double,
                digits: Int,
            ) = String.format(Locale.GERMANY, "%.${digits}f", value)
            append(DocumentationMarkup.DEFINITION_START)
            if (variety != null) {
                append(StringUtil.escapeXmlEntities("${variety.nameDe} (${variety.nameEn}) – Varietät von ${material.nameDe}"))
            } else {
                append(StringUtil.escapeXmlEntities("${material.nameDe} (${material.nameEn})"))
            }
            append(DocumentationMarkup.DEFINITION_END)
            append(DocumentationMarkup.SECTIONS_START)
            section("Kennung", "<code>${choice.id}</code>")
            choice.typicalColor?.let { section("Typische Farbe", StringUtil.escapeXmlEntities(it.labelDe)) }
            if (variety == null && material.varieties.isNotEmpty()) {
                section(
                    "Varietäten",
                    material.varieties.joinToString(", ") {
                        "<code>${it.id}</code> " +
                            StringUtil.escapeXmlEntities(it.nameDe)
                    },
                )
            }
            if (material.aliases.isNotEmpty()) section("Auch", material.aliases.joinToString(", "))
            section(
                "Brechungsindex",
                number(material.refractiveIndex.min, 3) +
                    if (material.refractiveIndex.max >
                        material.refractiveIndex.min
                    ) {
                        " – " + number(material.refractiveIndex.max, 3)
                    } else {
                        ""
                    },
            )
            section("Kritischer Winkel", number(material.criticalAngleDegrees, 1) + "°")
            section("Doppelbrechung", number(material.birefringence, 3))
            section("Dispersion", number(material.dispersion, 3))
            section("Härte (Mohs)", number(material.hardnessMohs, 1))
            section("Dichte", number(material.density, 2) + " g/cm³")
            section("Spaltbarkeit", CLEAVAGE[material.cleavage.name] ?: material.cleavage.name)
            append(DocumentationMarkup.SECTIONS_END)
        }

    private fun facet(
        text: String,
        facet: FacetDecl,
        tier: TierKind,
    ): String =
        buildString {
            append(DocumentationMarkup.DEFINITION_START)
            append("Facette <b>").append(StringUtil.escapeXmlEntities(facet.name)).append("</b> · ")
            append(if (tier == TierKind.PAVILION) "Pavillon" else "Krone")
            append(DocumentationMarkup.DEFINITION_END)
            append(DocumentationMarkup.CONTENT_START)
            append("<code>").append(StringUtil.escapeXmlEntities(text.substring(facet.span.start, facet.span.end))).append("</code>")
            append(DocumentationMarkup.CONTENT_END)
        }

    private fun StringBuilder.section(
        name: String,
        html: String,
    ) {
        append(DocumentationMarkup.SECTION_HEADER_START).append(name).append(':').append(DocumentationMarkup.SECTION_SEPARATOR)
        append(html).append(DocumentationMarkup.SECTION_END)
    }

    private companion object {
        val CLEAVAGE =
            mapOf("NONE" to "keine", "POOR" to "undeutlich", "IMPERFECT" to "unvollkommen", "GOOD" to "gut", "PERFECT" to "vollkommen")
    }
}
