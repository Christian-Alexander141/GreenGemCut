package org.greengemcut.plugin.lang

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.ExternalAnnotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.Diagnostic
import org.greengemcut.lang.HighlightKind
import org.greengemcut.lang.HighlightingLexer
import org.greengemcut.lang.MaterialProperty
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile

/**
 * Errors and warnings of the Greencode compiler in the editor, with their codes (e.g. `GC-E012`).
 * The compiler runs in the background after typing pauses, like other external checks of the platform.
 */
class GreencodeExternalAnnotator : ExternalAnnotator<GreencodeExternalAnnotator.Input, List<Diagnostic>>() {
    class Input(
        val name: String,
        val text: String,
    )

    override fun collectInformation(file: PsiFile): Input = Input(file.name, file.text)

    override fun doAnnotate(input: Input): List<Diagnostic> = GreencodeCompiler.compile(SourceFile(input.name, input.text)).diagnostics

    override fun apply(
        file: PsiFile,
        diagnostics: List<Diagnostic>,
        holder: AnnotationHolder,
    ) {
        val length = file.textLength
        for (diagnostic in diagnostics) {
            val severity = if (diagnostic.severity == Severity.ERROR) HighlightSeverity.ERROR else HighlightSeverity.WARNING
            val message = "${diagnostic.code}: ${diagnostic.message}"
            val builder = holder.newAnnotation(severity, message)
            val span = diagnostic.span
            when {
                span == null -> builder.fileLevel()

                span.start >= length -> builder.range(TextRange(maxOf(0, length - 1), length)).afterEndOfLine()

                else -> builder.range(TextRange(span.start, maxOf(span.end, span.start + 1).coerceAtMost(length)))
            }
            builder.create()
        }
    }
}

/** Colours facet names, their uses in `meet` lists and the material from the syntax tree. */
class GreencodeSemanticAnnotator : Annotator {
    override fun annotate(
        element: PsiElement,
        holder: AnnotationHolder,
    ) {
        if (element !is GreencodePsiFile) return
        val tree = GreencodeSyntaxTree.of(element)
        val stone = tree.file.stone ?: return

        fun color(
            start: Int,
            end: Int,
            key: com.intellij.openapi.editor.colors.TextAttributesKey,
        ) {
            if (start < end && end <= element.textLength) {
                holder
                    .newSilentAnnotation(HighlightSeverity.INFORMATION)
                    .range(TextRange(start, end))
                    .textAttributes(key)
                    .create()
            }
        }

        GreencodeSyntaxTree.facets(element).forEach { color(it.nameSpan.start, it.nameSpan.end, GreencodeColors.FACET_DECLARATION) }
        GreencodeSyntaxTree.references(element).forEach { color(it.span.start, it.span.end, GreencodeColors.FACET_REFERENCE) }
        stone.properties.filterIsInstance<MaterialProperty>().forEach { material ->
            val text = element.text
            HighlightingLexer
                .tokenize(text.subSequence(0, material.span.end))
                .lastOrNull { it.kind == HighlightKind.IDENTIFIER && it.start >= material.span.start }
                ?.let { color(it.start, it.end, GreencodeColors.MATERIAL) }
        }
    }
}
