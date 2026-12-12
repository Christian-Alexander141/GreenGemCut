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
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage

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
            section(message("doc.example"), "<code>" + StringUtil.escapeXmlEntities(doc.example).replace("\n", "<br>") + "</code>")
            section(message("doc.specification"), message("doc.specificationRef", doc.section))
            append(DocumentationMarkup.SECTIONS_END)
        }

    private fun material(choice: MaterialChoice): String =
        buildString {
            val material = choice.material
            val variety = choice.variety
            val language = Texts.language
            val german = language == UiLanguage.GERMAN

            // The name in the UI language first, the other language in brackets.
            fun nameOf(
                nameDe: String,
                nameEn: String,
            ) = if (german) nameDe to nameEn else nameEn to nameDe

            append(DocumentationMarkup.DEFINITION_START)
            if (variety != null) {
                val (varietyName, varietyNameOther) = nameOf(variety.nameDe, variety.nameEn)
                val (materialName, _) = nameOf(material.nameDe, material.nameEn)
                append(StringUtil.escapeXmlEntities(message("doc.varietyOf", varietyName, varietyNameOther, materialName)))
            } else {
                val (materialName, materialNameOther) = nameOf(material.nameDe, material.nameEn)
                append(StringUtil.escapeXmlEntities(message("doc.material", materialName, materialNameOther)))
            }
            append(DocumentationMarkup.DEFINITION_END)
            append(DocumentationMarkup.SECTIONS_START)
            section(message("doc.identifier"), "<code>${choice.id}</code>")
            choice.typicalColor?.let { section(message("doc.typicalColor"), StringUtil.escapeXmlEntities(it.label(language))) }
            if (variety == null && material.varieties.isNotEmpty()) {
                section(
                    message("doc.varieties"),
                    material.varieties.joinToString(", ") {
                        val (name) = nameOf(it.nameDe, it.nameEn)
                        "<code>${it.id}</code> " + StringUtil.escapeXmlEntities(name)
                    },
                )
            }
            if (material.aliases.isNotEmpty()) section(message("doc.aliases"), material.aliases.joinToString(", "))
            section(
                message("doc.refractiveIndex"),
                Texts.number(material.refractiveIndex.min, 3) +
                    if (material.refractiveIndex.max > material.refractiveIndex.min) {
                        " – " + Texts.number(material.refractiveIndex.max, 3)
                    } else {
                        ""
                    },
            )
            section(message("doc.criticalAngle"), Texts.number(material.criticalAngleDegrees, 1) + "°")
            section(message("doc.birefringence"), Texts.number(material.birefringence, 3))
            section(message("doc.dispersion"), Texts.number(material.dispersion, 3))
            section(message("doc.hardness"), Texts.number(material.hardnessMohs, 1))
            section(message("doc.density"), Texts.number(material.density, 2) + " g/cm³")
            section(message("doc.cleavage"), CLEAVAGE[material.cleavage.name]?.let { message(it) } ?: material.cleavage.name)
            append(DocumentationMarkup.SECTIONS_END)
        }

    private fun facet(
        text: String,
        facet: FacetDecl,
        tier: TierKind,
    ): String =
        buildString {
            append(DocumentationMarkup.DEFINITION_START)
            append(message("doc.facet")).append(" <b>").append(StringUtil.escapeXmlEntities(facet.name)).append("</b> · ")
            append(if (tier == TierKind.PAVILION) message("tier.pavilion") else message("tier.crown"))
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
            mapOf(
                "NONE" to "doc.cleavage.none",
                "POOR" to "doc.cleavage.poor",
                "IMPERFECT" to "doc.cleavage.imperfect",
                "GOOD" to "doc.cleavage.good",
                "PERFECT" to "doc.cleavage.perfect",
            )
    }
}
