package org.greengemcut.optimizer

import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.Material
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.rough.VoxelGrid
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Measurements of a rough stone as taken with a caliper, in mm. [height] is the direction in which the stone
 * would stand on the dop; [caratWeight] is optional and makes the estimated shape fuller or slimmer.
 */
data class RoughMeasurements(
    val length: Double,
    val width: Double,
    val height: Double,
    val caratWeight: Double? = null,
) {
    /** Volume of the box around the stone in mm³. */
    val boxVolume: Double get() = length * width * height
}

/** A rough stone model estimated from measurements, with what the cutter should know about it. */
class EstimatedRough(
    val stone: RoughStone,
    /** Exponent of the superellipsoid: 2 is an egg shape, larger values approach the box. */
    val exponent: Double,
    val notes: List<String>,
) {
    companion object {
        /** Names of the model axes x, y and z, for instructions in the generated script. */
        val AXIS_NAMES = listOf("Länge", "Breite", "Höhe")

        /** [AXIS_NAMES] in [language] (ADR 0018). */
        fun axisNames(language: UiLanguage): List<String> =
            if (language == UiLanguage.GERMAN) {
                AXIS_NAMES
            } else {
                listOf(OptimizerTexts.get("axis.length"), OptimizerTexts.get("axis.width"), OptimizerTexts.get("axis.height"))
            }
    }
}

/**
 * Builds a rough stone model from its measurements when there are no photos: a superellipsoid
 * `|x/a|^p + |y/b|^p + |z/c|^p <= 1` that fills the measured box. Without a weight it is an ellipsoid (p = 2),
 * a usual shape for water-worn rough. With a weight, p is chosen so that the model weighs as much as the stone.
 */
object RoughEstimate {
    /** Cells along the longest side: enough for a volume within about 1 %, few enough for a quick search. */
    private const val CELLS_ALONG_LONGEST = 90

    private const val MIN_EXPONENT = 1.0
    private const val MAX_EXPONENT = 40.0

    /** Weights are shown with two decimals; a weight typed as shown must pass. */
    const val WEIGHT_TOLERANCE = 0.005

    /** Share of the box that a superellipsoid with [exponent] fills: Γ(1 + 1/p)³ / Γ(1 + 3/p). */
    fun fill(exponent: Double): Double {
        val single = gamma(1.0 + 1.0 / exponent)
        return single * single * single / gamma(1.0 + 3.0 / exponent)
    }

    /** Heaviest stone of [material] with these measurements in carat: one that fills the whole box. */
    fun maxCarats(
        measurements: RoughMeasurements,
        material: Material,
    ): Double = material.caratWeight(measurements.boxVolume)

    /**
     * Lightest stone of [material] with these measurements that the estimate can model: the most pointed shape,
     * a double pyramid. A lighter stone is so irregular that an estimate from measurements would be far too full.
     */
    fun minCarats(
        measurements: RoughMeasurements,
        material: Material,
    ): Double = maxCarats(measurements, material) * fill(MIN_EXPONENT)

    /** Exponent whose superellipsoid fills [share] of its box, within the exponents used for rough stones. */
    fun exponentFor(share: Double): Double {
        if (share <= fill(MIN_EXPONENT)) return MIN_EXPONENT
        if (share >= fill(MAX_EXPONENT)) return MAX_EXPONENT
        var low = MIN_EXPONENT
        var high = MAX_EXPONENT
        repeat(60) {
            val mid = (low + high) / 2
            if (fill(mid) < share) low = mid else high = mid
        }
        return (low + high) / 2
    }

    /**
     * The model for a rough stone named [name]. Throws [IllegalArgumentException] with a German message if the
     * measurements are not positive, the weight is more than the measured box can hold, or the weight is below
     * [minCarats] (rounded to the shown 0.01 ct).
     */
    fun stone(
        name: String,
        measurements: RoughMeasurements,
        material: Material,
    ): EstimatedRough {
        val (length, width, height, carats) = measurements
        require(length > 0.0 && width > 0.0 && height > 0.0) { OptimizerTexts.get("estimate.positive") }
        val notes = ArrayList<String>()
        val language = Texts.language
        val exponent =
            if (carats == null) {
                2.0
            } else {
                require(carats > 0.0) { OptimizerTexts.get("estimate.weightPositive") }
                val maximum = maxCarats(measurements, material)
                require(carats <= maximum) {
                    OptimizerTexts.get("estimate.tooHeavy", size(measurements), material.displayName(language), two(maximum))
                }
                val minimum = minCarats(measurements, material)
                require(carats >= minimum - WEIGHT_TOLERANCE) {
                    OptimizerTexts.get("estimate.tooLight", size(measurements), material.displayName(language), two(minimum))
                }
                exponentFor(carats / maximum)
            }
        val grid = superellipsoid(length / 2, width / 2, height / 2, exponent)
        val info =
            linkedMapOf(
                OptimizerTexts.get("estimate.infoSize") to size(measurements),
                OptimizerTexts.get("estimate.infoModel") to OptimizerTexts.get("estimate.infoModelValue", shape(exponent)),
            )
        notes += OptimizerTexts.get("estimate.note", shape(exponent))
        return EstimatedRough(RoughStone(name, grid, RoughFrame.FREE, info = info), exponent, notes)
    }

    private fun superellipsoid(
        a: Double,
        b: Double,
        c: Double,
        p: Double,
    ): VoxelGrid {
        val cell = 2 * max(a, max(b, c)) / CELLS_ALONG_LONGEST
        val nx = ceil(2 * a / cell).toInt() + 2
        val ny = ceil(2 * b / cell).toInt() + 2
        val nz = ceil(2 * c / cell).toInt() + 2
        // Centred on the origin, so that the middle of the rough is (0, 0, 0).
        val grid = VoxelGrid(Vec3(-nx * cell / 2, -ny * cell / 2, -nz * cell / 2), cell, nx, ny, nz)
        for (k in 0 until nz) {
            for (j in 0 until ny) {
                val centre = grid.cellCenter(0, j, k)
                val rest = 1.0 - abs(centre.y / b).pow(p) - abs(centre.z / c).pow(p)
                if (rest <= 0.0) continue
                val reach = a * rest.pow(1.0 / p)
                // Cells whose centre lies within ±reach.
                val i0 = ceil((-reach - grid.origin.x) / cell - 0.5).toInt()
                val i1 = floor((reach - grid.origin.x) / cell - 0.5).toInt() + 1
                grid.fillRow(i0, i1, j, k)
            }
        }
        return grid
    }

    private fun shape(exponent: Double) =
        OptimizerTexts.get(
            when {
                exponent < 1.6 -> "shape.sharp"
                exponent < 2.6 -> "shape.egg"
                exponent < 6.0 -> "shape.rounded"
                else -> "shape.boxy"
            },
        )

    private fun size(m: RoughMeasurements) = "${one(m.length)} × ${one(m.width)} × ${one(m.height)} mm"

    private fun one(value: Double) = Texts.number(value, 1)

    private fun two(value: Double) = Texts.number(value, 2)

    /** Gamma function for positive arguments (Lanczos approximation, g = 7, about 15 significant digits). */
    internal fun gamma(x: Double): Double {
        if (x < 0.5) return Math.PI / (sin(Math.PI * x) * gamma(1.0 - x))
        val z = x - 1.0
        var sum = LANCZOS[0]
        for (i in 1 until LANCZOS.size) sum += LANCZOS[i] / (z + i)
        val t = z + 7.5
        return exp(0.5 * ln(2 * Math.PI) + (z + 0.5) * ln(t) - t) * sum
    }

    private val LANCZOS =
        doubleArrayOf(
            0.99999999999980993,
            676.5203681218851,
            -1259.1392167224028,
            771.32342877765313,
            -176.61502916214059,
            12.507343278686905,
            -0.13857109526572012,
            9.9843695780195716e-6,
            1.5056327351493116e-7,
        )
}
