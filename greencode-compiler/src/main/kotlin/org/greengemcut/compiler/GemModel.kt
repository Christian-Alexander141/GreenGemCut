package org.greengemcut.compiler

import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Material
import org.greengemcut.materials.MaterialChoice
import org.greengemcut.materials.Variety
import org.greengemcut.texts.Texts
import java.util.Locale

enum class FacetKind(
    val labelDe: String,
) {
    PAVILION("Pavillon"),
    GIRDLE("Rondiste"),
    CROWN("Krone"),
    TABLE("Tafel"),

    /** Uncut surface of the raw block; only present if the stone is not closed. */
    RAW("Rohblock"),
    ;

    /** Label in the current UI language (ADR 0018); [labelDe] stays for machine formats like JSON. */
    val label: String get() = CompilerTexts.get("facetkind.${name.lowercase(Locale.ROOT)}")
}

/** One facet of the finished stone. [index] is the position on the index gear, null for the table. */
data class GemFacet(
    val name: String,
    val kind: FacetKind,
    val angle: Double?,
    val index: Int?,
    val normal: Vec3,
    /** Corner points, counter-clockwise seen from outside, in mm. */
    val vertices: List<Vec3>,
    val area: Double,
    /** Cut but not polished (silky, matte surface); the geometry is the same as a polished facet. */
    val frosted: Boolean = false,
)

/** Main dimensions in mm; percentages relative to [width] unless stated otherwise. */
data class Measurements(
    /** Extent along index 0 (x). */
    val length: Double,
    /** Extent perpendicular to index 0 (y). */
    val width: Double,
    val totalHeight: Double,
    val crownHeight: Double,
    val pavilionDepth: Double,
    val girdleThickness: Double,
    /** Table width / stone width, both measured across index 0 (along y); null without table. */
    val tableRatio: Double?,
    /** Volume in mm³. */
    val volume: Double,
    /** Weight in carat; null without material. */
    val caratWeight: Double?,
) {
    val totalDepthPercent get() = totalHeight / width * 100.0
    val crownHeightPercent get() = crownHeight / width * 100.0
    val pavilionDepthPercent get() = pavilionDepth / width * 100.0
}

/** Design metadata of the cut (specification §5.2): `designer`, `date` (as written) and `notes`. */
data class DesignInfo(
    val designer: String? = null,
    val date: String? = null,
    val notes: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = designer == null && date == null && notes.isEmpty()
}

/** The compiled stone: what the emulator shows and what exports are made from. */
data class GemModel(
    val name: String,
    val material: Material?,
    val gear: Int,
    val symmetry: Symmetry,
    val facets: List<GemFacet>,
    val measurements: Measurements,
    /** The variety named after `material`, e.g. amethyst; null for a plain material. */
    val variety: Variety? = null,
    /** The colour given with `color`; null if the script gives none. */
    val color: BodyColor? = null,
    /** `designer`/`date`/`notes` from the script; empty without them. */
    val design: DesignInfo = DesignInfo(),
) {
    val facetCount: Int get() = facets.count { it.kind != FacetKind.RAW }

    /** Colour to show: the one from the script, else that of the variety, else that of the material. */
    val bodyColor: BodyColor? get() = color ?: variety?.color ?: material?.color

    /** German name of the material, e.g. „Amethyst (Quarz)“; null without material. */
    val materialLabelDe: String? get() = material?.let { MaterialChoice(it, variety).labelDe }

    /** Name of the material in the current UI language, e.g. "Amethyst (Quartz)"; null without material. */
    val materialLabel: String? get() = material?.let { MaterialChoice(it, variety).label(Texts.language) }

    fun facetCount(kind: FacetKind): Int = facets.count { it.kind == kind }
}
