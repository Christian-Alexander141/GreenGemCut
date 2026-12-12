package org.greengemcut.optimizer

import org.greengemcut.texts.UiLanguage
import java.util.Locale
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A parameter of a cut family, searched from [min] to [max] in steps of [step]. */
data class CutParameter(
    val id: String,
    val labelDe: String,
    val unit: String,
    val min: Double,
    val max: Double,
    val step: Double,
    /** Key of the English label in the language file (ADR 0018). */
    private val labelKey: String,
) {
    val values: List<Double>
        get() {
            val count = ((max - min) / step + 1e-9).toInt()
            return (0..count).map { min + it * step }
        }

    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else OptimizerTexts.get(labelKey)
}

/**
 * A family of cuts with the same facet layout, e.g. all round brilliants. Its [parameters] change angles and
 * proportions; [script] writes the Greencode for one parameter set at a given width.
 *
 * Shapes with a length different from the width have an extra [ratios] list; the ratio changes how a stone
 * fits into the rough much more than how it shines, so it is searched only when fitting.
 */
enum class CutFamily(
    val labelDe: String,
    /** Rotational symmetry of the layout (for the search over rotations). */
    val fold: Int,
    val parameters: List<CutParameter>,
    val ratios: List<Double> = listOf(1.0),
) {
    SIMPLE_ROUND(
        "Einfacher Rundschliff",
        8,
        listOf(pavilion(38.0, 47.0, 1.0), crown(28.0, 44.0, 2.0), table(48.0, 64.0, 4.0)),
    ),
    BRILLIANT(
        "Rundbrillant",
        8,
        listOf(pavilion(38.0, 46.0, 1.0), crown(30.0, 42.0, 2.0), table(50.0, 62.0, 4.0)),
    ),
    OVAL(
        "Ovalschliff",
        2,
        listOf(
            pavilion(38.0, 47.0, 1.0, "Pavillonwinkel an der Flanke", "param.OVAL.pavilion"),
            crown(30.0, 42.0, 2.0, "Kronenwinkel an der Flanke", "param.OVAL.crown"),
            table(48.0, 62.0, 7.0),
        ),
        ratios = listOf(1.2, 1.33, 1.45, 1.6),
    ),
    CUSHION(
        "Kissenschliff",
        4,
        listOf(
            pavilion(38.0, 47.0, 1.0, "Pavillonwinkel an der Seite", "param.CUSHION.pavilion"),
            crown(30.0, 42.0, 2.0, "Kronenwinkel an der Seite", "param.CUSHION.crown"),
            table(48.0, 62.0, 7.0),
        ),
    ),
    STEP(
        "Treppenschliff",
        2,
        listOf(
            pavilion(46.0, 58.0, 2.0, "Winkel der ersten Pavillonstufe", "param.STEP.pavilion"),
            crown(38.0, 50.0, 3.0, "Winkel der ersten Kronenstufe", "param.STEP.crown"),
            table(50.0, 66.0, 8.0),
        ),
        ratios = listOf(1.2, 1.35, 1.5),
    ),
    ;

    /** With the definite article as the subject of a German sentence, e.g. "der einfache Rundschliff". */
    val subjectDe: String
        get() =
            when (this) {
                SIMPLE_ROUND -> "der einfache Rundschliff"
                else -> "der $labelDe"
            }

    /** With the definite article as the object, e.g. "den Rundbrillanten" (Brillant is a weak noun). */
    val objectDe: String
        get() =
            when (this) {
                SIMPLE_ROUND -> "den einfachen Rundschliff"
                BRILLIANT -> "den Rundbrillanten"
                else -> "den $labelDe"
            }

    /** Display name in [language] (ADR 0018). */
    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else OptimizerTexts.get("family.$name.label")

    /** As the subject of a sentence, e.g. "the round brilliant fits best". */
    fun subject(language: UiLanguage): String = if (language == UiLanguage.GERMAN) subjectDe else "the ${label(language)}"

    /** As the object of a sentence, e.g. "replaced by the round brilliant". */
    fun objectForm(language: UiLanguage): String = if (language == UiLanguage.GERMAN) objectDe else "the ${label(language)}"

    /**
     * Greencode for this family. [width] is the outline width in mm (across index 24), [ratio] the length divided
     * by the width, [values] the parameter values by id.
     */
    fun script(
        name: String,
        material: String,
        width: Double,
        ratio: Double,
        values: Map<String, Double>,
        header: String = "",
    ): String {
        val p = values.getValue(PAVILION)
        val c = values.getValue(CROWN)
        val t = values.getValue(TABLE)
        val half = width / 2
        val body =
            when (this) {
                SIMPLE_ROUND ->
                    """
                    |    symmetry  8 mirror
                    |    outline   round ${mm(width)} mm
                    |    girdle    2 %
                    |
                    |    pavilion {
                    |        G1  angle 90.0  index 96  girdle
                    |        P1  angle ${deg(p)}  index 96  center
                    |    }
                    |
                    |    crown {
                    |        C1  angle ${deg(c)}  index 96  girdle
                    |        T   table ratio ${pct(t)} %
                    |    }
                    """.trimMargin()

                BRILLIANT ->
                    """
                    |    symmetry  8 mirror
                    |    outline   round ${mm(width)} mm
                    |    girdle    1.5 %
                    |
                    |    pavilion {
                    |        G1  angle 90.0  index 96, 6  girdle
                    |        P1  angle ${deg(p)}  index 96     center
                    |        P2  angle ${deg(p + 1.5)}  index 3      meet P1, G1
                    |    }
                    |
                    |    crown {
                    |        C1  angle ${deg(c)}  index 96     girdle
                    |        T   table ratio ${pct(t)} %
                    |        C2  angle ${deg(c - 14.0)}  index 6      meet C1, T
                    |        C3  angle ${deg(c + 4.0)}  index 3      meet C1, G1
                    |    }
                    """.trimMargin()

                OVAL -> {
                    // All pavilion mains reach the same culet depth, all crown mains the same height: the angle at
                    // each index follows from the distance of the girdle facet (support function of the ellipse).
                    val a = half * ratio
                    val indices = listOf(96, 6, 12, 18, 24)

                    fun distance(index: Int): Double {
                        val theta = Math.toRadians(360.0 * (index % 96) / 96)
                        return sqrt(a * a * cos(theta) * cos(theta) + half * half * sin(theta) * sin(theta))
                    }
                    val pavilionLines =
                        indices.mapIndexed { i, index ->
                            "        P${i + 1}  angle ${deg(sameDepth(p, half, distance(index)))}  index $index  center"
                        }
                    val crownLines =
                        indices.mapIndexed { i, index ->
                            "        C${i + 1}  angle ${deg(sameDepth(c, half, distance(index)))}  index $index  girdle"
                        }
                    """
                    |    symmetry  2 mirror
                    |    outline   oval ${mm(width * ratio)} x ${mm(width)} mm
                    |    girdle    2 %
                    |
                    |    pavilion {
                    |        G1  angle 90.0  index 96, 6, 12, 18, 24  girdle
                    |${pavilionLines.joinToString("\n")}
                    |    }
                    |
                    |    crown {
                    |${crownLines.joinToString("\n")}
                    |        T   table ratio ${pct(t)} %
                    |    }
                    """.trimMargin()
                }

                CUSHION -> {
                    // Corners cut back to 1.25 and 1.1875 half-widths, as in reference cut 5.
                    val corner = half * 1.25
                    val between = half * 1.1875
                    """
                    |    symmetry  4 mirror
                    |    outline   square ${mm(width)} mm
                    |    girdle    2 %
                    |
                    |    pavilion {
                    |        G1  angle 90.0  index 96  girdle
                    |        G2  angle 90.0  index 12  depth ${mm(corner)} mm
                    |        G3  angle 90.0  index 6   depth ${mm(between)} mm
                    |        P1  angle ${deg(p)}  index 96  center
                    |        P2  angle ${deg(sameDepth(p, half, corner))}  index 12  center
                    |        P3  angle ${deg(sameDepth(p, half, between))}  index 6   center
                    |    }
                    |
                    |    crown {
                    |        C1  angle ${deg(c)}  index 96  girdle
                    |        C2  angle ${deg(sameDepth(c, half, corner))}  index 12  girdle
                    |        C3  angle ${deg(sameDepth(c, half, between))}  index 6   girdle
                    |        T   table ratio ${pct(t)} %
                    |    }
                    """.trimMargin()
                }

                STEP -> {
                    // Proportions of reference cut 3 (11 x 8 mm), relative to the width.
                    val length = width * ratio
                    val cornerCut = 0.874 * (length / 2 + half) / sqrt(2.0)
                    """
                    |    symmetry  2 mirror
                    |    outline   rectangle ${mm(length)} x ${mm(width)} mm
                    |    girdle    2.5 %
                    |
                    |    pavilion {
                    |        G1  angle 90.0  index 96, 24  girdle
                    |        G2  angle 90.0  index 12      depth ${mm(cornerCut)} mm
                    |        P1  angle ${deg(p)}  index 96, 24, 12  girdle
                    |        P2  angle ${deg(p - 8.0)}  index 96, 24, 12  level ${mm(width * 0.15)} mm
                    |        P3  angle ${deg(p - 12.0)}  index 96, 24, 12  level ${mm(width * 0.325)} mm
                    |    }
                    |
                    |    crown {
                    |        C1  angle ${deg(c)}  index 96, 24, 12  girdle
                    |        C2  angle ${deg(c - 15.0)}  index 96, 24, 12  level ${mm(width * 0.0625)} mm
                    |        T   table ratio ${pct(t)} %
                    |    }
                    """.trimMargin()
                }
            }
        return buildString {
            append("greencode 0.1\n\n")
            if (header.isNotEmpty()) append(header.trimEnd()).append("\n\n")
            append("stone \"").append(name.replace("\"", "'")).append("\" {\n")
            append("    material  ").append(material).append('\n')
            append("    gear      96\n")
            append(body).append('\n')
            append("}\n")
        }
    }

    companion object {
        const val PAVILION = "pavilion"
        const val CROWN = "crown"
        const val TABLE = "table"

        /** Angle of a facet at [distance] from the axis that reaches the same depth as [angle] at [reference]. */
        internal fun sameDepth(
            angle: Double,
            reference: Double,
            distance: Double,
        ): Double = Math.toDegrees(atan(tan(Math.toRadians(angle)) * reference / distance))

        internal fun mm(value: Double) = String.format(Locale.ROOT, "%.2f", value)

        private fun deg(value: Double) = String.format(Locale.ROOT, "%.1f", value)

        private fun pct(value: Double) = String.format(Locale.ROOT, "%.0f", value)
    }
}

private fun pavilion(
    min: Double,
    max: Double,
    step: Double,
    label: String = "Pavillonwinkel",
    labelKey: String = "param.pavilion",
) = CutParameter(CutFamily.PAVILION, label, "°", min, max, step, labelKey)

private fun crown(
    min: Double,
    max: Double,
    step: Double,
    label: String = "Kronenwinkel",
    labelKey: String = "param.crown",
) = CutParameter(CutFamily.CROWN, label, "°", min, max, step, labelKey)

private fun table(
    min: Double,
    max: Double,
    step: Double,
) = CutParameter(CutFamily.TABLE, "Tafelgröße", "%", min, max, step, "param.table")
