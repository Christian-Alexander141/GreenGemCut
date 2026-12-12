package org.greengemcut.plugin.lang

import com.intellij.codeInsight.AutoPopupController
import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.completion.InsertHandler
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.patterns.PlatformPatterns
import com.intellij.util.ProcessingContext
import com.intellij.util.ui.ColorIcon
import org.greengemcut.lang.CompletionAnalyzer
import org.greengemcut.lang.CompletionSlot
import org.greengemcut.lang.KeywordDocs
import org.greengemcut.materials.Hue
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.materials.Tone
import org.greengemcut.materials.label
import org.greengemcut.texts.Texts
import java.awt.Color

/**
 * Completion for Greencode: keywords that fit at the caret, materials after `material` and the facet names
 * declared above after `meet`. What fits is decided by [CompletionAnalyzer] in the core module.
 */
class GreencodeCompletionContributor : CompletionContributor() {
    init {
        extend(CompletionType.BASIC, PlatformPatterns.psiElement().withLanguage(GreencodeIdeLanguage), Provider())
    }

    private class Provider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val text = parameters.editor.document.charsSequence
            val offset = parameters.offset
            val analysis = CompletionAnalyzer.analyze(text.toString(), offset)
            val prefix = text.subSequence(analysis.prefixStart, offset).toString()
            val results = result.withPrefixMatcher(prefix)
            when (analysis.slot) {
                CompletionSlot.KEYWORDS -> analysis.keywords.forEachIndexed { i, keyword -> results.addElement(keyword(keyword, i)) }

                CompletionSlot.MATERIAL ->
                    MaterialDatabase.builtIn.materials.forEach { material ->
                        results.addElement(
                            LookupElementBuilder
                                .create(material.id)
                                .withLookupStrings(material.aliases)
                                .withIcon(AllIcons.Nodes.Constant)
                                .withTailText(" " + material.displayName(Texts.language), true)
                                .withTypeText(
                                    "n = " + Texts.number(material.refractiveIndex.min, 3),
                                    true,
                                ),
                        )
                        // Varieties after their material, e.g. amethyst → Quarz.
                        material.varieties.forEach { variety ->
                            results.addElement(
                                LookupElementBuilder
                                    .create(variety.id)
                                    .withIcon(variety.color?.let { ColorIcon(ICON_SIZE, Color(it.rgb)) } ?: AllIcons.Nodes.Constant)
                                    .withTailText(" " + variety.displayName(Texts.language), true)
                                    .withTypeText(material.displayName(Texts.language), true),
                            )
                        }
                    }

                CompletionSlot.COLOR ->
                    Hue.entries.forEach { hue ->
                        results.addElement(
                            LookupElementBuilder
                                .create(hue.id)
                                .withIcon(ColorIcon(ICON_SIZE, Color(hue.rgb)))
                                .withTailText(" " + hue.label(Texts.language), true)
                                .withInsertHandler(if (hue.hasTone) SPACE_AND_POPUP else null),
                        )
                    }

                CompletionSlot.TONE ->
                    Tone.entries.forEach { tone ->
                        results.addElement(LookupElementBuilder.create(tone.id).withTailText(" " + tone.label(Texts.language), true))
                    }

                CompletionSlot.FACET_NAME ->
                    analysis.facetNames.forEach { name ->
                        results.addElement(LookupElementBuilder.create(name).withIcon(AllIcons.Nodes.Property))
                    }

                CompletionSlot.NONE -> {}
            }
            if (analysis.slot != CompletionSlot.NONE) results.stopHere()
        }

        private fun keyword(
            keyword: String,
            order: Int,
        ): LookupElement {
            val element =
                LookupElementBuilder
                    .create(keyword)
                    .bold()
                    .withTypeText(
                        KeywordDocs
                            .of(keyword)
                            ?.syntax
                            ?.lineSequence()
                            ?.first(),
                        true,
                    ).withInsertHandler(if (keyword in TAKES_ARGUMENT) SPACE_AND_POPUP else null)
            // Keep the order of the analysis (properties before tiers, cuts in usual order).
            return com.intellij.codeInsight.completion.PrioritizedLookupElement
                .withPriority(element, -order.toDouble())
        }
    }

    private companion object {
        const val ICON_SIZE = 12

        /** Keywords followed by a value; completing them adds a space and shows the values right away. */
        val TAKES_ARGUMENT =
            setOf(
                "greencode",
                "stone",
                "material",
                "color",
                "gear",
                "symmetry",
                "outline",
                "angle",
                "index",
                "level",
                "depth",
                "meet",
                "table",
                "ratio",
            )

        val SPACE_AND_POPUP =
            InsertHandler<LookupElement> { context: InsertionContext, _ ->
                val document = context.document
                val tail = context.tailOffset
                if (tail >= document.textLength || document.charsSequence[tail] != ' ') document.insertString(tail, " ")
                context.editor.caretModel.moveToOffset(tail + 1)
                AutoPopupController.getInstance(context.project).scheduleAutoPopup(context.editor)
            }
    }
}
