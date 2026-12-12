package org.greengemcut.geometry.faceting

import org.greengemcut.geometry.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class Tier { PAVILION, CROWN }

/** Facet orientation from the values a cutter sets on the machine. */
object FacetOrientation {
    /**
     * Outward unit normal of a facet with the given [angleDegrees] against the girdle plane
     * (0° = horizontal like the table, 90° = vertical like the girdle) and [azimuthRadians]
     * (0 = index 0 along +x, counter-clockwise seen from the crown).
     */
    fun normal(
        tier: Tier,
        angleDegrees: Double,
        azimuthRadians: Double,
    ): Vec3 {
        val angle = Math.toRadians(angleDegrees)
        val horizontal = sin(angle)
        val vertical = if (angleDegrees >= 90.0) 0.0 else cos(angle)
        val z = if (tier == Tier.PAVILION) -vertical else vertical
        return Vec3(horizontal * cos(azimuthRadians), horizontal * sin(azimuthRadians), z)
    }

    /** Azimuth of index [index] on an index gear with [gear] teeth. */
    fun azimuth(
        index: Int,
        gear: Int,
    ): Double = 2.0 * Math.PI * (index % gear) / gear
}

/** Target outline of the girdle, used by `girdle` cuts. Length runs along index 0 (x), width along y. */
sealed interface Outline {
    val length: Double
    val width: Double

    /** Distance from the stone axis to the tangent of the outline in direction [azimuth]. */
    fun support(azimuth: Double): Double

    data class Round(
        val diameter: Double,
    ) : Outline {
        override val length get() = diameter
        override val width get() = diameter

        override fun support(azimuth: Double) = diameter / 2.0
    }

    data class Oval(
        override val length: Double,
        override val width: Double,
    ) : Outline {
        override fun support(azimuth: Double): Double {
            val a = length / 2.0
            val b = width / 2.0
            return sqrt(a * a * cos(azimuth) * cos(azimuth) + b * b * sin(azimuth) * sin(azimuth))
        }
    }

    data class Rectangle(
        override val length: Double,
        override val width: Double,
    ) : Outline {
        override fun support(azimuth: Double) = length / 2.0 * abs(cos(azimuth)) + width / 2.0 * abs(sin(azimuth))
    }

    /**
     * Marquise (navette): the lens of two circular arcs with tips at (±length/2, 0).
     * Arc radius R = (a² + b²) / (2b) with a = length/2, b = width/2; arc centres at (0, ±(R − b)).
     */
    data class Marquise(
        override val length: Double,
        override val width: Double,
    ) : Outline {
        private val a = length / 2.0
        private val b = width / 2.0
        private val r = (a * a + b * b) / (2.0 * b)

        override fun support(azimuth: Double): Double {
            val c = abs(cos(azimuth))
            val s = abs(sin(azimuth))
            // Touch point on the arc (r·|cos θ| ≤ a): distance of the arc; otherwise the tip.
            return if (r * c <= a) r - (r - b) * s else a * c
        }
    }

    /**
     * Pear: round end at −x (semicircle of radius width/2 centred at x_c = −length/2 + width/2),
     * pointed end at +x (half marquise from x_c to the tip at length/2). Both parts meet at (x_c, ±b)
     * with a horizontal tangent, so the outline is smooth and convex. Requires length > width.
     */
    data class Pear(
        override val length: Double,
        override val width: Double,
    ) : Outline {
        private val b = width / 2.0
        private val xc = -length / 2.0 + b
        private val a = length / 2.0 - xc
        private val r = (a * a + b * b) / (2.0 * b)

        override fun support(azimuth: Double): Double {
            val c = cos(azimuth)
            val s = abs(sin(azimuth))
            // Round end (left half-disk): semicircle for c ≤ 0, flat edge at x = xc otherwise.
            val round = xc * c + if (c <= 0.0) b else b * s
            // Tip (right half-lens): arcs for c ≥ 0, flat edge at x = xc otherwise.
            val tip =
                when {
                    c < 0.0 -> xc * c + b * s
                    r * c <= a -> xc * c + r - (r - b) * s
                    else -> length / 2.0 * c
                }
            return maxOf(round, tip)
        }
    }
}

/**
 * One physical facet: a single index position of a facet line. [tag] is unique within a stone.
 * [mirrorBisectors] are the azimuths (radians) of the mirror lines between this facet and its nearest
 * mirror twins; `meet` looks for the meet point on these lines. Empty without mirror symmetry.
 */
data class FacetInstance(
    val tag: Int,
    val normal: Vec3,
    val mirrorBisectors: List<Double> = emptyList(),
)

/** How deep a facet line is cut; see the Greencode specification. */
sealed interface CutRule {
    /** Plane at [distance] mm from the centre of the stone. */
    data class Depth(
        val distance: Double,
    ) : CutRule

    /** The facet reaches the girdle outline at the girdle level of its tier. */
    data object Girdle : CutRule

    /**
     * The facet touches the current surface of the stone at [height] mm below (pavilion) or above (crown)
     * the girdle level of its tier. Used for the rows of step cuts.
     */
    data class Level(
        val height: Double,
    ) : CutRule

    /** The facet passes through the centre point of its tier on the stone axis (culet or crown apex). */
    data object Center : CutRule

    /**
     * Cut until the facet meets its mirror twin on the edge where the facets of [targetGroups] meet.
     * Without mirror symmetry: cut until the target facets just still share a point.
     */
    data class Meet(
        val targetGroups: List<Int>,
    ) : CutRule

    /** Horizontal crown facet; [ratio] = table width / stone width, both measured across index 0 (along y). */
    data class TableRatio(
        val ratio: Double,
    ) : CutRule
}

/**
 * One facet line. [orbits] groups the instances that are symmetric images of each other;
 * instances of one orbit are always cut to the same depth.
 */
data class CutStep(
    val group: Int,
    val tier: Tier,
    val orbits: List<List<FacetInstance>>,
    val rule: CutRule,
) {
    val instances: List<FacetInstance> get() = orbits.flatten()
}

data class FacetingSettings(
    val outline: Outline,
    /** Girdle thickness in mm: pavilion facets reference z = 0, crown facets z = [girdleThickness]. */
    val girdleThickness: Double,
)
