package org.greengemcut.compiler

import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.Material

enum class FacetKind(
    val labelDe: String,
) {
    PAVILION("Pavillon"),
    GIRDLE("Rondiste"),
    CROWN("Krone"),
    TABLE("Tafel"),

    /** Uncut surface of the raw block; only present if the stone is not closed. */
    RAW("Rohblock"),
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

/** The compiled stone: what the emulator shows and what exports are made from. */
data class GemModel(
    val name: String,
    val material: Material?,
    val gear: Int,
    val symmetry: Symmetry,
    val facets: List<GemFacet>,
    val measurements: Measurements,
) {
    val facetCount: Int get() = facets.count { it.kind != FacetKind.RAW }

    fun facetCount(kind: FacetKind): Int = facets.count { it.kind == kind }
}
