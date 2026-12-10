package org.greengemcut.compiler

import kotlin.math.abs

/** Rotational symmetry with [fold] positions, optionally mirrored at the axis through index 0. */
data class Symmetry(
    val fold: Int,
    val mirror: Boolean,
) {
    /**
     * All index positions generated from [base] on an index gear with [gear] teeth, sorted.
     * Index 0 is written as [gear], as on the machine.
     */
    fun orbit(
        base: Int,
        gear: Int,
    ): List<Int> {
        val step = gear / fold
        val start = base % gear
        val positions = sortedSetOf<Int>()
        for (k in 0 until fold) {
            positions += (start + k * step) % gear
            if (mirror) positions += ((gear - start) % gear + k * step) % gear
        }
        return positions.map { if (it == 0) gear else it }.sorted()
    }

    /**
     * Azimuths (radians, 0 ≤ a < 2π) of the mirror half-lines between [position] and its nearest mirror twins.
     * With [fold]-fold mirror symmetry there are [fold] mirror lines through the axis, gear/(2·fold) index steps apart;
     * each line has two halves, and the one next to the facet is returned.
     */
    fun mirrorBisectors(
        position: Int,
        gear: Int,
    ): List<Double> {
        if (!mirror) return emptyList()
        val step = gear.toDouble() / (2 * fold)
        val p = position.toDouble() % gear

        fun distance(
            a: Double,
            b: Double,
        ): Double {
            val d = ((a - b) % gear + gear) % gear
            return minOf(d, gear - d)
        }
        val twins =
            (0 until fold).mapNotNull { k ->
                val line = k * step
                val twin = ((2 * line - p) % gear + gear) % gear
                if (distance(twin, p) < 1e-9) null else line to distance(twin, p)
            }
        val nearest = twins.minOfOrNull { it.second } ?: return emptyList()
        return twins
            .filter { it.second - nearest < 1e-9 }
            .flatMap { (line, _) ->
                val opposite = (line + gear / 2.0) % gear
                val toLine = distance(line, p)
                val toOpposite = distance(opposite, p)
                // A facet at right angles to the mirror line is equally near to both halves.
                when {
                    abs(toLine - toOpposite) < 1e-9 -> listOf(line, opposite)
                    toLine < toOpposite -> listOf(line)
                    else -> listOf(opposite)
                }
            }.map { 2.0 * Math.PI * it / gear }
    }

    override fun toString() = if (mirror) "$fold mirror" else "$fold"
}
