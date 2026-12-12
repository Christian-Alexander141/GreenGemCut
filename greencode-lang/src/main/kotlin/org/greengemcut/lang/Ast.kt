package org.greengemcut.lang

/** Syntax tree of a Greencode file. Every node keeps its source [Span] for diagnostics. */
data class GreencodeFile(
    val header: Header?,
    val stone: StoneDecl?,
)

/** `greencode 0.1` */
data class Header(
    val version: String,
    val span: Span,
)

/** `stone "Name" { … }` */
data class StoneDecl(
    val name: String,
    val nameSpan: Span,
    val properties: List<Property>,
    val tiers: List<TierBlock>,
    val span: Span,
)

sealed interface Property {
    val span: Span
}

/** `material quartz` */
data class MaterialProperty(
    val id: String,
    override val span: Span,
) : Property

/**
 * `color violet dark` or `color "#7C42B8"`: body colour of the stone, for the realistic view.
 * Either [hue] (with an optional [tone]) or [code] is set; the compiler checks the words.
 */
data class ColorProperty(
    val hue: String?,
    val tone: String?,
    val code: String?,
    /** Span of the hue word or the colour code. */
    val valueSpan: Span,
    /** Span of the tone word, if there is one. */
    val toneSpan: Span?,
    override val span: Span,
) : Property

/** `gear 96` */
data class GearProperty(
    val teeth: Int,
    override val span: Span,
) : Property

/** `symmetry 8 mirror` */
data class SymmetryProperty(
    val fold: Int,
    val mirror: Boolean,
    override val span: Span,
) : Property

enum class OutlineShape(
    val keyword: String,
    val dimensionCount: Int,
) {
    ROUND("round", 1),
    OVAL("oval", 2),
    RECTANGLE("rectangle", 2),
    SQUARE("square", 1),
    PEAR("pear", 2),
    MARQUISE("marquise", 2),
}

/** `outline round 10 mm`, `outline oval 14 x 10 mm` – dimensions in millimetres. */
data class OutlineProperty(
    val shape: OutlineShape,
    val dimensions: List<Double>,
    override val span: Span,
) : Property

enum class LengthUnit { MILLIMETRE, PERCENT }

/** `girdle 0.2 mm` or `girdle 2 %` – girdle thickness. */
data class GirdleProperty(
    val value: Double,
    val unit: LengthUnit,
    override val span: Span,
) : Property

/** `designer "Alex Schmitt"` – who designed the cut (specification §5.2). */
data class DesignerProperty(
    val text: String,
    override val span: Span,
) : Property

/** `date "2026-12-12"` – date of the design, as written: YYYY, YYYY-MM or YYYY-MM-DD. */
data class DateProperty(
    val text: String,
    override val span: Span,
) : Property

/** `notes "…"` – one paragraph of notes about the design; may appear several times, in file order. */
data class NotesProperty(
    val text: String,
    override val span: Span,
) : Property

enum class TierKind(
    val keyword: String,
) {
    PAVILION("pavilion"),
    CROWN("crown"),
}

/** `pavilion { … }` or `crown { … }` */
data class TierBlock(
    val kind: TierKind,
    val facets: List<FacetDecl>,
    val span: Span,
)

/**
 * One facet line, e.g. `P1 angle 43.0 index 96 center`.
 * For a table line (`T table ratio 55 %`) [angle] is null and [indexes] is empty.
 * With [frosted] the facet is cut but not polished; with [preform] it only provides meetpoints for later
 * facets and is cut away completely (specification §7.4); [span] covers the trailing words.
 */
data class FacetDecl(
    val name: String,
    val nameSpan: Span,
    val angle: Double?,
    val angleSpan: Span?,
    val indexes: List<IndexRef>,
    val cut: CutSpec,
    val span: Span,
    val frosted: Boolean = false,
    val frostedSpan: Span? = null,
    val preform: Boolean = false,
    val preformSpan: Span? = null,
)

data class IndexRef(
    val value: Int,
    val span: Span,
)

data class NameRef(
    val name: String,
    val span: Span,
)

/** How deep a facet is cut. */
sealed interface CutSpec {
    val span: Span
}

/** `center` – through the centre point on the stone axis. */
data class CenterCut(
    override val span: Span,
) : CutSpec

/** `girdle` – down to the girdle outline. */
data class GirdleCut(
    override val span: Span,
) : CutSpec

/** `depth 4.5 mm` – plane at this distance from the centre of the stone. */
data class DepthCut(
    val millimetres: Double,
    override val span: Span,
) : CutSpec

/** `level 1.2 mm` – through the current surface of the stone at this height below (pavilion) or above (crown) the girdle. */
data class LevelCut(
    val millimetres: Double,
    override val span: Span,
) : CutSpec

/** `meet P1, G1` – until the named facets just still meet in a point. */
data class MeetCut(
    val targets: List<NameRef>,
    override val span: Span,
) : CutSpec

/** `table ratio 55 %` – table width as percentage of the stone width. */
data class TableCut(
    val percent: Double,
    override val span: Span,
) : CutSpec
