package org.greengemcut.compiler.export

import org.greengemcut.compiler.CompilationResult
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
import java.util.Locale

/**
 * One line of the cutting guide = one facet line of the script, in script order.
 *
 * @property number 1, 2, 3 … in script order
 * @property tierLabel "Pavillon", "Rondiste", "Krone" or "Tafel", from the finished stone (see [CuttingGuideBuilder])
 * @property name facet name from the script, e.g. "P1"
 * @property angle null for the table
 * @property indexes all index positions after symmetry; empty for the table
 * @property cut German text of the cut spec
 * @property facetCount number of facets with this name in the finished stone ([GemModel])
 * @property frosted from `frosted` in the script: cut but not polished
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
                        tierLabel = tierLabel(gem, decl.name, tierBlock.kind),
                        name = decl.name,
                        angle = decl.angle,
                        indexes = indexes,
                        cut = cutText(decl, tierBlock.kind),
                        facetCount = gem.facets.count { it.name == decl.name },
                        frosted = decl.frosted,
                    )
            }
        }
        return CuttingGuide(gem, steps)
    }

    /** Label of the facet kind in the finished stone; falls back to the block kind if the line was ground away completely. */
    private fun tierLabel(
        gem: GemModel,
        name: String,
        tierKind: TierKind,
    ): String {
        val kind = gem.facets.firstOrNull { it.name == name }?.kind
        return kind?.labelDe
            ?: when (tierKind) {
                TierKind.PAVILION -> FacetKind.PAVILION.labelDe
                TierKind.CROWN -> FacetKind.CROWN.labelDe
            }
    }

    private fun cutText(
        decl: FacetDecl,
        tierKind: TierKind,
    ): String =
        when (val cut = decl.cut) {
            is CenterCut -> "bis zur Mitte"
            is GirdleCut -> "bis zur Rondiste"
            is DepthCut -> "Abstand ${germanNumber(cut.millimetres)} mm zur Steinmitte"
            is LevelCut ->
                if (tierKind == TierKind.PAVILION) {
                    "${germanNumber(cut.millimetres)} mm unter der Rondiste"
                } else {
                    "${germanNumber(cut.millimetres)} mm über der Rondiste"
                }
            is MeetCut -> "Treffpunkt " + cut.targets.joinToString(", ") { it.name }
            is TableCut -> "Tafel ${germanNumber(cut.percent)} % der Breite"
        }

    /** German decimal comma, no trailing zeros: 4.5 → "4,5", 55.0 → "55". */
    private fun germanNumber(value: Double): String = String.format(Locale.GERMANY, "%.6f", value).trimEnd('0').trimEnd(',')
}

/**
 * Text fragments of the cutting guide that the Markdown and the printable HTML output share,
 * so both show the same columns and wording.
 */
internal object CuttingGuideText {
    /** "Material: … · Teilscheibe: … · Symmetrie: …" (material omitted if the stone has none). */
    fun metaLine(gem: GemModel): String {
        val material = gem.materialLabelDe
        return buildString {
            if (material != null) append("Material: ").append(material).append(" · ")
            append("Teilscheibe: ")
                .append(gem.gear)
                .append(" · Symmetrie: ")
                .append(gem.symmetry)
        }
    }

    /** Angle with German decimal comma and degree sign; "–" for the table. */
    fun angleText(step: CuttingStep): String = step.angle?.let { String.format(Locale.GERMANY, "%.2f", it) + "°" } ?: "–"

    /** Index positions joined with "-"; "–" for the table. */
    fun indexText(step: CuttingStep): String = if (step.indexes.isEmpty()) "–" else step.indexes.joinToString("-")

    /** Cut spec text, with the frosted suffix if the facet is frosted. */
    fun cutText(step: CuttingStep): String = if (step.frosted) step.cut + ", mattiert – nicht polieren" else step.cut

    /** Note about the frosted facets, or null if there are none. */
    fun frostedNote(steps: List<CuttingStep>): String? {
        val frostedNames = steps.filter { it.frosted }.map { it.name }
        if (frostedNames.isEmpty()) return null
        return "Mattierte Facetten nach dem Vorpolieren nicht polieren: " + frostedNames.joinToString(", ") + "."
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
            append("# Schleifanleitung: ").append(escape(gem.name)).append("\n\n")
            append(CuttingGuideText.metaLine(gem)).append("\n\n")
            append("| Nr. | Etage | Facette | Winkel | Index | Schnittvorgabe | Anzahl |\n")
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
            append("\n## Maße\n\n```text\n")
            append(Summary.write(gem))
            append("```\n")
        }
    }

    /** Pipes would break the Markdown table. */
    private fun escape(text: String): String = text.replace("|", "\\|")
}
