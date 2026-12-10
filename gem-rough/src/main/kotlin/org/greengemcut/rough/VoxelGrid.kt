package org.greengemcut.rough

import org.greengemcut.geometry.Vec3
import java.util.BitSet
import kotlin.math.floor

/**
 * Which parts of a box of space belong to a body, in cubic cells ("voxels") with edge length [cellSize] in mm.
 * Cell (i, j, k) covers `origin + (i, j, k) * cellSize` up to `origin + (i + 1, j + 1, k + 1) * cellSize`.
 */
class VoxelGrid(
    val origin: Vec3,
    val cellSize: Double,
    val nx: Int,
    val ny: Int,
    val nz: Int,
) {
    init {
        require(cellSize > 0.0) { "Cell size must be positive" }
        require(nx > 0 && ny > 0 && nz > 0) { "Grid must not be empty" }
        require(nx.toLong() * ny * nz <= Int.MAX_VALUE) { "Grid too large" }
    }

    private val bits = BitSet(nx * ny * nz)

    fun index(
        i: Int,
        j: Int,
        k: Int,
    ): Int = (k * ny + j) * nx + i

    operator fun get(
        i: Int,
        j: Int,
        k: Int,
    ): Boolean = i in 0 until nx && j in 0 until ny && k in 0 until nz && bits[index(i, j, k)]

    operator fun set(
        i: Int,
        j: Int,
        k: Int,
        value: Boolean,
    ) {
        bits[index(i, j, k)] = value
    }

    /** Sets the cells `i0 until i1` of row (j, k). */
    fun fillRow(
        i0: Int,
        i1: Int,
        j: Int,
        k: Int,
    ) {
        if (i1 > i0) bits.set(index(i0.coerceAtLeast(0), j, k), index(i1.coerceAtMost(nx), j, k))
    }

    val occupiedCells: Int get() = bits.cardinality()

    /** Volume of all occupied cells in mm³. */
    val volume: Double get() = occupiedCells * cellSize * cellSize * cellSize

    fun cellCenter(
        i: Int,
        j: Int,
        k: Int,
    ) = Vec3(origin.x + (i + 0.5) * cellSize, origin.y + (j + 0.5) * cellSize, origin.z + (k + 0.5) * cellSize)

    /** Whether the cell containing [point] is occupied; false outside the grid. */
    fun contains(point: Vec3): Boolean {
        val i = floor((point.x - origin.x) / cellSize).toInt()
        val j = floor((point.y - origin.y) / cellSize).toInt()
        val k = floor((point.z - origin.z) / cellSize).toInt()
        return get(i, j, k)
    }

    /**
     * Whether [point] lies inside with at least about [margin] mm of material around it: the point itself and
     * 26 points at distance [margin] around it (along the axes, the face and the space diagonals) are inside.
     */
    fun containsWithMargin(
        point: Vec3,
        margin: Double,
    ): Boolean {
        if (!contains(point)) return false
        if (margin <= 0.0) return true
        for (direction in AROUND) if (!contains(point + direction * margin)) return false
        return true
    }

    /** Cell index range `[min, max]` of the occupied cells along x, y and z, or null if the grid is empty. */
    fun occupiedBounds(): IntArray? {
        if (bits.isEmpty) return null
        var minI = nx
        var minJ = ny
        var minK = nz
        var maxI = -1
        var maxJ = -1
        var maxK = -1
        var index = bits.nextSetBit(0)
        while (index >= 0) {
            val i = index % nx
            val j = (index / nx) % ny
            val k = index / (nx * ny)
            if (i < minI) minI = i
            if (i > maxI) maxI = i
            if (j < minJ) minJ = j
            if (j > maxJ) maxJ = j
            if (k < minK) minK = k
            if (k > maxK) maxK = k
            index = bits.nextSetBit(index + 1)
        }
        return intArrayOf(minI, maxI, minJ, maxJ, minK, maxK)
    }

    /** Leftmost and rightmost occupied cell of row (j, k), or null if the row is empty. */
    fun rowExtent(
        j: Int,
        k: Int,
    ): IntRange? {
        val start = index(0, j, k)
        val first = bits.nextSetBit(start)
        if (first < 0 || first >= start + nx) return null
        val last = bits.previousSetBit(start + nx - 1)
        return (first - start)..(last - start)
    }

    /**
     * The box (min and max corner, mm) around all occupied cells, taken as cubes. Unlike the hull through the cell
     * centres it is not smaller than the body on average: use it for reporting sizes.
     */
    fun occupiedBox(): Pair<Vec3, Vec3>? {
        val b = occupiedBounds() ?: return null
        return Pair(
            origin + Vec3(b[0] * cellSize, b[2] * cellSize, b[4] * cellSize),
            origin + Vec3((b[1] + 1) * cellSize, (b[3] + 1) * cellSize, (b[5] + 1) * cellSize),
        )
    }

    /** A copy cut down to the occupied cells plus [padding] empty cells on every side. */
    fun cropped(padding: Int = 1): VoxelGrid {
        val b = occupiedBounds() ?: return this
        val i0 = b[0] - padding
        val j0 = b[2] - padding
        val k0 = b[4] - padding
        val result =
            VoxelGrid(
                Vec3(origin.x + i0 * cellSize, origin.y + j0 * cellSize, origin.z + k0 * cellSize),
                cellSize,
                b[1] - b[0] + 1 + 2 * padding,
                b[3] - b[2] + 1 + 2 * padding,
                b[5] - b[4] + 1 + 2 * padding,
            )
        var index = bits.nextSetBit(0)
        while (index >= 0) {
            val i = index % nx
            val j = (index / nx) % ny
            val k = index / (nx * ny)
            result[i - i0, j - j0, k - k0] = true
            index = bits.nextSetBit(index + 1)
        }
        return result
    }

    /** Run lengths of alternating empty and occupied cells in index order, starting with an empty run. */
    fun runs(): IntArray {
        val result = ArrayList<Int>()
        val total = nx * ny * nz
        var position = 0
        var occupied = false
        while (position < total) {
            val next = if (occupied) bits.nextClearBit(position) else bits.nextSetBit(position).let { if (it < 0) total else it }
            val end = next.coerceAtMost(total)
            result += end - position
            position = end
            occupied = !occupied
        }
        return result.toIntArray()
    }

    /** Restores the cells from [runs] as produced by [runs]. */
    fun fillFromRuns(runs: IntArray) {
        bits.clear()
        var position = 0
        var occupied = false
        for (run in runs) {
            require(run >= 0 && position + run <= nx * ny * nz) { "Invalid run lengths" }
            if (occupied && run > 0) bits.set(position, position + run)
            position += run
            occupied = !occupied
        }
        require(position == nx * ny * nz) { "Run lengths do not cover the grid" }
    }

    private companion object {
        val AROUND: List<Vec3> =
            buildList {
                for (x in -1..1) {
                    for (y in -1..1) {
                        for (z in -1..1) {
                            if (x != 0 || y != 0 || z != 0) add(Vec3(x.toDouble(), y.toDouble(), z.toDouble()).normalized())
                        }
                    }
                }
            }
    }
}
