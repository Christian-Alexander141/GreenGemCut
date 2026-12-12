package org.greengemcut.compiler.export

import org.greengemcut.compiler.CompilationResult
import org.greengemcut.compiler.CompilerTexts
import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.lang.CenterCut
import org.greengemcut.lang.DepthCut
import org.greengemcut.lang.FacetDecl
import org.greengemcut.lang.GirdleCut
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.LevelCut
import org.greengemcut.lang.MeetCut
import org.greengemcut.lang.TableCut
import org.greengemcut.lang.TierKind
import org.greengemcut.texts.Texts
import java.time.LocalDate

/**
 * One line of the cutting guide = one facet line of the script, in script order.
 *
 * @property number 1, 2, 3 … in script order
 * @property tierLabel section label ("Pavillon", "Rondiste", "Krone" or "Tafel"), from the finished stone (see [CuttingGuideBuilder])
 * @property name facet name from the script, e.g. "P1"
 * @property angle null for the table
 * @property indexes all index positions after symmetry; empty for the table
 * @property cut text of the cut spec in the current UI language
 * @property facetCount number of facets with this name in the finished stone ([GemModel]); 0 for a preform
 * @property frosted from `frosted` in the script: cut but not polished
 * @property preform from `preform` in the script: only provides meetpoints, cut away completely (specification §7.4)
 */
data class CuttingStep(
    val number: Int,
    val tierLabel: String,
    val name: String,
    val angle: Double?,
    val indexes: List<Int>,
    val cut: String,
    val facetCount: Int,
    val frosted: Boolean = false,
    val preform: Boolean = false,
)

data class CuttingGuide(
    val gem: GemModel,
    val steps: List<CuttingStep>,
)

object CuttingGuideBuilder {
    /** Null if the script has errors (result.gem == null) or no stone. */
    fun build(result: CompilationResult): CuttingGuide? {
        val gem = result.gem ?: return null
        val stone = GreencodeParser.parse(result.source.text).file.stone ?: return null
        val steps = ArrayList<CuttingStep>()
        for (tierBlock in stone.tiers) {
            for (decl in tierBlock.facets) {
                val indexes =
                    decl.indexes
                        .flatMap { gem.symmetry.orbit(it.value, gem.gear) }
                        .distinct()
                        // Index 0 is written as gear on the machine; it comes first, then ascending.
                        .sortedBy { it % gem.gear }
                steps +=
                    CuttingStep(
                        number = steps.size + 1,
                        tierLabel = tierLabel(gem, decl, tierBlock.kind),
                        name = decl.name,
                        angle = decl.angle,
                        indexes = indexes,
                        cut = cutText(decl, tierBlock.kind),
                        // A preform is cut away completely, so it never counts in the finished stone.
                        facetCount = if (decl.preform) 0 else gem.facets.count { it.name == decl.name },
                        frosted = decl.frosted,
                        preform = decl.preform,
                    )
            }
        }
        return CuttingGuide(gem, steps)
    }

    /** Label of the facet kind in the finished stone; a preform line is always labelled „Vorform“, otherwise falls back to the block kind if the line was ground away completely. */
    private fun tierLabel(
        gem: GemModel,
        decl: FacetDecl,
        tierKind: TierKind,
    ): String {
        if (decl.preform) return CompilerTexts.get("guide.tier.preform")
        val kind = gem.facets.firstOrNull { it.name == decl.name }?.kind
        return kind?.label
            ?: when (tierKind) {
                TierKind.PAVILION -> FacetKind.PAVILION.label
                TierKind.CROWN -> FacetKind.CROWN.label
            }
    }

    private fun cutText(
        decl: FacetDecl,
        tierKind: TierKind,
    ): String =
        when (val cut = decl.cut) {
            is CenterCut -> CompilerTexts.get("cut.center")
            is GirdleCut -> CompilerTexts.get("cut.girdle")
            is DepthCut -> CompilerTexts.get("cut.depth", number(cut.millimetres))
            is LevelCut ->
                if (tierKind == TierKind.PAVILION) {
                    CompilerTexts.get("cut.level.pavilion", number(cut.millimetres))
                } else {
                    CompilerTexts.get("cut.level.crown", number(cut.millimetres))
                }
            is MeetCut -> CompilerTexts.get("cut.meet", cut.targets.joinToString(", ") { it.name })
            is TableCut -> CompilerTexts.get("cut.table", number(cut.percent))
        }

    /** Number in the UI language without trailing zeros: 4.5 → "4,5" (de) / "4.5" (en), 55.0 → "55". */
    private fun number(value: Double): String = Texts.number(value, 6).trimEnd('0').trimEnd(',', '.')
}

/**
 * Text fragments of the cutting guide that the Markdown and the printable HTML output share,
 * so both show the same columns and wording.
 */
internal object CuttingGuideText {
    /** "Material: … · Teilscheibe: … · Symmetrie: …" (material omitted if the stone has none). */
    fun metaLine(gem: GemModel): String {
        val sep = CompilerTexts.get("guide.meta.separator")
        val material = gem.materialLabel
        return buildString {
            if (material != null) append(CompilerTexts.get("guide.meta.material")).append(material).append(sep)
            append(CompilerTexts.get("guide.meta.gear"))
                .append(gem.gear)
                .append(sep)
                .append(CompilerTexts.get("guide.meta.symmetry"))
                .append(gem.symmetry)
        }
    }

    /** "Entwurf: Alex Schmitt · 12.12.2026" from the parts that are present; null without designer and date. */
    fun designLine(gem: GemModel): String? {
        val parts = mutableListOf<String>()
        gem.design.designer?.let { parts += it }
        gem.design.date?.let { parts += designDate(it) }
        if (parts.isEmpty()) return null
        return CompilerTexts.get("guide.design", parts.joinToString(CompilerTexts.get("guide.meta.separator")))
    }

    /** A full date is shown in the UI language (12.12.2026); "2026-12" and "2026" stay as written. */
    private fun designDate(text: String): String =
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) Texts.date(LocalDate.parse(text)) else text

    /** The `notes` lines of the script; each one becomes its own paragraph. */
    fun notes(gem: GemModel): List<String> = gem.design.notes

    /** Angle with the UI-language decimal separator and degree sign; "–" for the table. */
    fun angleText(step: CuttingStep): String = step.angle?.let { Texts.number(it, 2) + "°" } ?: "–"

    /** Index positions joined with "-"; "–" for the table. */
    fun indexText(step: CuttingStep): String = if (step.indexes.isEmpty()) "–" else step.indexes.joinToString("-")

    /** Cut spec text, with the frosted suffix if the facet is frosted. */
    fun cutText(step: CuttingStep): String = if (step.frosted) step.cut + CompilerTexts.get("cut.frosted.suffix") else step.cut

    /** Note about the frosted facets, or null if there are none. */
    fun frostedNote(steps: List<CuttingStep>): String? {
        val frostedNames = steps.filter { it.frosted }.map { it.name }
        if (frostedNames.isEmpty()) return null
        return CompilerTexts.get("guide.frosted.note", frostedNames.joinToString(", "))
    }

    /** Note about the preform lines, or null if there are none. */
    fun preformNote(steps: List<CuttingStep>): String? {
        val preformNames = steps.filter { it.preform }.map { it.name }
        if (preformNames.isEmpty()) return null
        return CompilerTexts.get("guide.preform.note", preformNames.joinToString(", "))
    }

    /** Escapes &, <, > and " for use in HTML text and attribute values. */
    fun htmlEscape(text: String): String =
        text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}

/** The cutting guide as a Markdown document: a facet table in cutting order plus the measurements of the stone. */
object CuttingGuideMarkdown {
    fun write(guide: CuttingGuide): String {
        val gem = guide.gem
        return buildString {
            append("# ").append(CompilerTexts.get("guide.title", escape(gem.name))).append("\n\n")
            CuttingGuideText.designLine(gem)?.let { append(escape(it)).append("\n\n") }
            append(CuttingGuideText.metaLine(gem)).append("\n\n")
            if (gem.design.notes.isNotEmpty()) {
                append("## ").append(CompilerTexts.get("guide.notes.heading")).append("\n\n")
                for (note in CuttingGuideText.notes(gem)) {
                    append(escape(note)).append("\n\n")
                }
            }
            append("| ")
                .append(CompilerTexts.get("guide.column.number"))
                .append(" | ")
                .append(CompilerTexts.get("guide.column.tier"))
                .append(" | ")
                .append(CompilerTexts.get("guide.column.facet"))
                .append(" | ")
                .append(CompilerTexts.get("guide.column.angle"))
                .append(" | ")
                .append(CompilerTexts.get("guide.column.index"))
                .append(" | ")
                .append(CompilerTexts.get("guide.column.cut"))
                .append(" | ")
                .append(CompilerTexts.get("guide.column.count"))
                .append(" |\n")
            append("|---:|---|---|---:|---|---|---:|\n")
            for (step in guide.steps) {
                append("| ")
                    .append(step.number)
                    .append(" | ")
                    .append(step.tierLabel)
                    .append(" | ")
                    .append(escape(step.name))
                    .append(" | ")
                    .append(CuttingGuideText.angleText(step))
                    .append(" | ")
                    .append(CuttingGuideText.indexText(step))
                    .append(" | ")
                    .append(CuttingGuideText.cutText(step))
                    .append(" | ")
                    .append(step.facetCount)
                    .append(" |\n")
            }
            CuttingGuideText.frostedNote(guide.steps)?.let { append("\n").append(it).append("\n") }
            CuttingGuideText.preformNote(guide.steps)?.let { append("\n").append(it).append("\n") }
            append("\n## ").append(CompilerTexts.get("guide.measurements")).append("\n\n```text\n")
            append(Summary.write(gem))
            append("```\n")
        }
    }

    /** Pipes would break the Markdown table. */
    private fun escape(text: String): String = text.replace("|", "\\|")
}
