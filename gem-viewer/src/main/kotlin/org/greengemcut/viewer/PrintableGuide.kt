package org.greengemcut.viewer

import org.greengemcut.compiler.CompilationResult
import org.greengemcut.compiler.export.CuttingGuideBuilder
import org.greengemcut.compiler.export.CuttingGuideHtml
import org.greengemcut.lang.Severity
import org.greengemcut.lang.format
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * Turns a compiled Greencode script into the printable cutting guide page: a self-contained HTML document
 * (A4) with the four standard views embedded as PNG. Pure function of the [CompilationResult] – used by
 * the CLI (`--export anleitung`) and by the IDE action `GreenGemCut.PrintCuttingGuide`, so both produce
 * the same page.
 */
object PrintableGuide {
    sealed interface Outcome {
        /** The printable page. */
        data class Page(
            val html: String,
        ) : Outcome

        /** The script has errors; [message] is the first error with its code, ready to show to the user. */
        data class Failed(
            val message: String,
        ) : Outcome
    }

    fun render(result: CompilationResult): Outcome {
        val firstError = result.diagnostics.firstOrNull { it.severity == Severity.ERROR }
        if (firstError != null) return Outcome.Failed(firstError.format(result.source))
        val guide =
            CuttingGuideBuilder.build(result)
                ?: return Outcome.Failed("Das Skript hat keine fehlerfreie Geometrie.")
        val png =
            ByteArrayOutputStream()
                .also { out ->
                    ImageIO.write(GemImages.overview(guide.gem), "png", out)
                }.toByteArray()
        return Outcome.Page(CuttingGuideHtml.write(guide, png))
    }
}
