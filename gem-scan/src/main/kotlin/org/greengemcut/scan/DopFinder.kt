package org.greengemcut.scan

import org.greengemcut.geometry.Vec3
import org.greengemcut.rough.VoxelGrid
import java.util.BitSet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * The dop as found in the model: its axis through [shankTop] in [direction] (unit, from the dop into the stone),
 * the [radius] of its straight shank and how far the straight part reaches down ([shankLength]).
 *
 * [shankTop] is where the outline starts to widen: the end of the bare dop, below the wax.
 */
internal class DopAxis(
    val shankTop: Vec3,
    val direction: Vec3,
    val radius: Double,
    val shankLength: Double,
    /** Diameter measured on a fine model of the shank; null if the shank was too short to measure. */
    val diameter: Double? = null,
) {
    /** Angle between the dop axis and the normal of the sheet, in degrees. */
    val tiltDegrees: Double get() = Math.toDegrees(acos(direction.z.coerceIn(-1.0, 1.0)))
}

/** Finds the dop in a coarse model of everything above the sheet (sheet frame, z up). */
internal object DopFinder {
    /** A straight part must be at least this long (mm) to count as dop shank. */
    private const val MIN_SHANK = 2.5

    fun find(
        grid: VoxelGrid,
        expectedDiameter: Double?,
    ): DopAxis {
        val body = largestPart(grid) ?: throw ScanException("Auf den Fotos wurde kein Stein gefunden.")
        val h = grid.cellSize
        val nz = grid.nz
        val count = DoubleArray(nz)
        val sumX = DoubleArray(nz)
        val sumY = DoubleArray(nz)
        val layer = grid.nx * grid.ny
        var bit = body.nextSetBit(0)
        while (bit >= 0) {
            val k = bit / layer
            val rest = bit % layer
            count[k]++
            sumX[k] += grid.origin.x + (rest % grid.nx + 0.5) * h
            sumY[k] += grid.origin.y + (rest / grid.nx + 0.5) * h
            bit = body.nextSetBit(bit + 1)
        }
        val radius = DoubleArray(nz) { sqrt(count[it] * h * h / PI) }
        val highest =
            (nz - 1 downTo 0).firstOrNull { count[it] * h * h >= 0.5 } ?: throw ScanException("Auf den Fotos wurde kein Stein gefunden.")

        fun tolerance(r: Double) = max(0.25, 0.06 * r)

        class Run(
            val top: Int,
            val bottom: Int,
            val radius: Double,
        ) {
            val length get() = (top - bottom + 1) * h
        }
        val runs = ArrayList<Run>()
        for (start in highest - 1 downTo 0) {
            if (count[start] == 0.0) continue
            val r0 = radius[start]
            var k = start
            while (k - 1 >= 0 && count[k - 1] > 0 && abs(radius[k - 1] - r0) <= tolerance(r0)) k--
            val run = Run(start, k, (k..start).map { radius[it] }.sorted()[(start - k) / 2])
            if (run.length < MIN_SHANK) continue
            // Above the shank there must be something wider: wax and stone
            val widerAbove = (start + 1..highest).any { radius[it] > run.radius + 2 * tolerance(run.radius) }
            if (widerAbove) runs += run
        }
        if (runs.isEmpty()) {
            throw ScanException(
                "Der Dop wurde nicht gefunden: Unter dem Stein muss ein gerades Stück Dop von mindestens " +
                    "${MIN_SHANK.toString().replace('.', ',')} mm frei zu sehen sein.",
            )
        }
        val chosen =
            if (expectedDiameter != null) {
                val best = runs.minOf { abs(2 * it.radius - expectedDiameter) }
                runs.filter { abs(2 * it.radius - expectedDiameter) <= best + 2 * tolerance(it.radius) }.maxBy { it.top }
            } else {
                val narrowest = runs.minOf { it.radius }
                runs.filter { it.radius <= narrowest + tolerance(narrowest) }.maxBy { it.top }
            }
        // Axis through the centres of the slices of the straight part (without its ends)
        val slices = (chosen.bottom + 1 until chosen.top).filter { count[it] > 0 }.ifEmpty { (chosen.bottom..chosen.top).toList() }
        val zs = slices.map { grid.origin.z + (it + 0.5) * h }
        val xs = slices.map { sumX[it] / count[it] }
        val ys = slices.map { sumY[it] / count[it] }
        val zMean = zs.average()
        val xMean = xs.average()
        val yMean = ys.average()
        val szz = zs.sumOf { (it - zMean) * (it - zMean) }
        var slopeX = if (szz > 0) zs.indices.sumOf { (zs[it] - zMean) * (xs[it] - xMean) } / szz else 0.0
        var slopeY = if (szz > 0) zs.indices.sumOf { (zs[it] - zMean) * (ys[it] - yMean) } / szz else 0.0
        if (chosen.length < 5.0) {
            // Too short to measure a tilt reliably
            slopeX = 0.0
            slopeY = 0.0
        }
        val direction = Vec3(slopeX, slopeY, 1.0).normalized()
        val topZ = grid.origin.z + (chosen.top + 1) * h
        val shankTop = Vec3(xMean + slopeX * (topZ - zMean), yMean + slopeY * (topZ - zMean), topZ)
        return DopAxis(shankTop, direction, chosen.radius * sqrt(direction.z), chosen.length / direction.z)
    }

    /** The largest 6-connected part of the occupied cells. */
    fun largestPart(grid: VoxelGrid): BitSet? {
        val nx = grid.nx
        val ny = grid.ny
        val nz = grid.nz
        val seen = BitSet(nx * ny * nz)
        var best: BitSet? = null
        var bestSize = 0
        val queue = IntArray(grid.occupiedCells.coerceAtLeast(1))
        for (k in 0 until nz) {
            for (j in 0 until ny) {
                for (i in 0 until nx) {
                    val start = grid.index(i, j, k)
                    if (seen[start] || !grid[i, j, k]) continue
                    val part = BitSet()
                    var head = 0
                    var tail = 0
                    queue[tail++] = start
                    seen.set(start)
                    while (head < tail) {
                        val index = queue[head++]
                        part.set(index)
                        val ci = index % nx
                        val cj = index / nx % ny
                        val ck = index / (nx * ny)
                        for ((di, dj, dk) in STEPS) {
                            val ni = ci + di
                            val nj = cj + dj
                            val nk = ck + dk
                            if (!grid[ni, nj, nk]) continue
                            val next = grid.index(ni, nj, nk)
                            if (seen[next]) continue
                            seen.set(next)
                            queue[tail++] = next
                        }
                    }
                    if (tail > bestSize) {
                        bestSize = tail
                        best = part
                    }
                }
            }
        }
        return best
    }

    private val STEPS = listOf(Triple(1, 0, 0), Triple(-1, 0, 0), Triple(0, 1, 0), Triple(0, -1, 0), Triple(0, 0, 1), Triple(0, 0, -1))
}
