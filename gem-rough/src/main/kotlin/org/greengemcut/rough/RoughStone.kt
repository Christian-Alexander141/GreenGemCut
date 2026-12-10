package org.greengemcut.rough

import org.greengemcut.geometry.ConvexPolyhedron
import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.Material

/** How the coordinates of a rough stone relate to the faceting machine. */
enum class RoughFrame {
    /**
     * The stone sits on a dop. The z axis is the dop axis, pointing from the dop into the stone; z = 0 is the
     * wax limit, below which nothing may be planned. The x axis points to the reference mark on the dop.
     * A cut planned in this frame keeps its axis on the dop axis, as on the machine.
     */
    ON_DOP,

    /** Coordinates as captured (e.g. from a 3D scanner); the cut may be placed in any direction. */
    FREE,
}

/**
 * A rough stone: its shape as a [grid] of cells (exact, including hollows) and as a convex [hull] (fast, used
 * to fit cuts). Coordinates in mm, see [frame].
 *
 * [info] holds lines for the user about where the model comes from (e.g. number of photos, accuracy).
 */
class RoughStone(
    val name: String,
    val grid: VoxelGrid,
    val frame: RoughFrame,
    /** Diameter of the dop in mm, if the stone sits on one. */
    val dopDiameter: Double? = null,
    val info: Map<String, String> = emptyMap(),
) {
    /** Volume in mm³. */
    val volume: Double get() = grid.volume

    /** Weight in carat for [material] (1 ct = 0.2 g). */
    fun caratWeight(material: Material): Double = volume / 1000.0 * material.density * 5.0

    /**
     * Planes of the exact convex hull of the cell centres, outward normals: every cell centre of the stone
     * satisfies `n · p <= offset`.
     */
    val hullPlanes: List<Plane> by lazy { ConvexHull.planes(grid) }

    /** The convex hull as a polyhedron, e.g. for display. */
    val hull: ConvexPolyhedron by lazy { ConvexHull.polyhedron(grid, hullPlanes) }
}

/**
 * Exact convex hull of the cell centres of a voxel body. Cell centres lie on a lattice, so all decisions
 * (which side of a face a point lies on) are made in exact integer arithmetic; many points in one plane,
 * as on the flat faces of a crystal, cause no rounding problems.
 */
internal object ConvexHull {
    fun planes(grid: VoxelGrid): List<Plane> {
        val lattice = extremeCells(grid)
        require(lattice.size >= 4) { "The rough stone is too small" }
        val faces = hull(lattice)

        fun position(cell: IntArray) = grid.cellCenter(cell[0], cell[1], cell[2])
        val planes = LinkedHashMap<List<Long>, Plane>()
        for (face in faces) {
            val a = lattice[face[0]]
            val b = lattice[face[1]]
            val c = lattice[face[2]]
            val n = cross(a, b, c)
            val g = gcd(gcd(kotlin.math.abs(n[0]), kotlin.math.abs(n[1])), kotlin.math.abs(n[2]))
            val key = listOf(n[0] / g, n[1] / g, n[2] / g, (n[0] * a[0] + n[1] * a[1] + n[2] * a[2]) / g)
            planes.getOrPut(key) {
                val normal = Vec3(n[0].toDouble(), n[1].toDouble(), n[2].toDouble()).normalized()
                Plane(normal, normal dot position(a))
            }
        }
        return planes.values.toList()
    }

    fun polyhedron(
        grid: VoxelGrid,
        planes: List<Plane>,
    ): ConvexPolyhedron {
        val bounds = grid.occupiedBounds() ?: return ConvexPolyhedron.EMPTY
        val h = grid.cellSize
        val min = grid.origin + Vec3(bounds[0] * h, bounds[2] * h, bounds[4] * h) - Vec3(h, h, h)
        val max = grid.origin + Vec3((bounds[1] + 1) * h, (bounds[3] + 1) * h, (bounds[5] + 1) * h) + Vec3(h, h, h)
        var body = ConvexPolyhedron.box(min, max, 0)
        for (plane in planes) body = body.clip(plane, 0, h * 1e-4)
        return body
    }

    /**
     * Cells that can lie on the convex hull: per layer the outermost cells of each row, reduced to the corners
     * of the 2D hull of the layer.
     */
    private fun extremeCells(grid: VoxelGrid): List<IntArray> {
        val result = ArrayList<IntArray>()
        for (k in 0 until grid.nz) {
            val layer = ArrayList<IntArray>()
            for (j in 0 until grid.ny) {
                val extent = grid.rowExtent(j, k) ?: continue
                layer += intArrayOf(extent.first, j)
                if (extent.last != extent.first) layer += intArrayOf(extent.last, j)
            }
            for (p in hull2d(layer)) result += intArrayOf(p[0], p[1], k)
        }
        return result
    }

    /** Corners of the convex hull of lattice points in the plane (Andrew's monotone chain), without collinear points. */
    private fun hull2d(points: List<IntArray>): List<IntArray> {
        val sorted = points.sortedWith(compareBy<IntArray> { it[0] }.thenBy { it[1] })
        if (sorted.size <= 2) return sorted

        fun cross(
            o: IntArray,
            a: IntArray,
            b: IntArray,
        ) = (a[0] - o[0]).toLong() * (b[1] - o[1]) - (a[1] - o[1]).toLong() * (b[0] - o[0])
        val lower = ArrayList<IntArray>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0) lower.removeAt(lower.size - 1)
            lower += p
        }
        val upper = ArrayList<IntArray>()
        for (p in sorted.asReversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0) upper.removeAt(upper.size - 1)
            upper += p
        }
        return lower.dropLast(1) + upper.dropLast(1)
    }

    /**
     * Triangles of the 3D convex hull of [points] (indices, counter-clockwise seen from outside), by Quickhull:
     * every point outside the hull is assigned to one face it lies above; the farthest point of a face is added
     * next, the faces it sees are replaced by a fan to their horizon, and their points are assigned to the new
     * faces or dropped as inside. Points on a face count as inside.
     */
    private fun hull(points: List<IntArray>): List<IntArray> {
        val corners = ArrayList<IntArray>()
        val outside = ArrayList<MutableList<Int>>()
        val alive = ArrayList<Boolean>()

        fun height(
            face: Int,
            point: Int,
        ): Long {
            val f = corners[face]
            return orient(points[f[0]], points[f[1]], points[f[2]], points[point])
        }

        fun assign(
            candidates: Iterable<Int>,
            faces: List<Int>,
        ) {
            for (point in candidates) {
                for (face in faces) {
                    if (height(face, point) > 0) {
                        outside[face] += point
                        break
                    }
                }
            }
        }

        val start = initialTetrahedron(points)
        val (a, b, c, d) = start

        fun addFace(
            p: Int,
            q: Int,
            r: Int,
        ): Int {
            corners.add(intArrayOf(p, q, r))
            outside.add(ArrayList())
            alive.add(true)
            return corners.size - 1
        }

        fun addOriented(
            p: Int,
            q: Int,
            r: Int,
            inside: Int,
        ) = if (orient(points[p], points[q], points[r], points[inside]) > 0) addFace(p, r, q) else addFace(p, q, r)
        val first = listOf(addOriented(a, b, c, d), addOriented(a, b, d, c), addOriented(a, c, d, b), addOriented(b, c, d, a))
        assign(points.indices.filter { it !in start }, first)

        val pending = ArrayDeque(first)
        val edges = HashSet<Long>()
        while (pending.isNotEmpty()) {
            val face = pending.removeFirst()
            if (!alive[face] || outside[face].isEmpty()) continue
            val apex = outside[face].maxBy { height(face, it) }

            val visible = (0 until corners.size).filter { alive[it] && height(it, apex) > 0 }
            edges.clear()
            for (v in visible) {
                val f = corners[v]
                for (e in 0 until 3) edges += edgeKey(f[e], f[(e + 1) % 3])
            }
            val orphans = ArrayList<Int>()
            val created = ArrayList<Int>()
            for (v in visible) {
                alive[v] = false
                for (point in outside[v]) if (point != apex) orphans += point
                outside[v] = ArrayList()
                val f = corners[v]
                for (e in 0 until 3) {
                    val from = f[e]
                    val to = f[(e + 1) % 3]
                    // A horizon edge belongs to exactly one visible face.
                    if (edgeKey(to, from) !in edges) created += addFace(from, to, apex)
                }
            }
            assign(orphans, created)
            pending += created
        }
        return corners.indices.filter { alive[it] }.map { corners[it] }
    }

    private fun initialTetrahedron(points: List<IntArray>): List<Int> {
        val a = points.indices.minBy { points[it][0] }
        val b = points.indices.maxBy { squaredDistance(points[it], points[a]) }
        val c =
            points.indices.maxBy {
                val n = cross(points[a], points[b], points[it])
                n[0] * n[0] + n[1] * n[1] + n[2] * n[2]
            }
        val d = points.indices.maxBy { kotlin.math.abs(orient(points[a], points[b], points[c], points[it])) }
        require(orient(points[a], points[b], points[c], points[d]) != 0L) { "The rough stone is flat" }
        return listOf(a, b, c, d)
    }

    private fun edgeKey(
        from: Int,
        to: Int,
    ): Long = (from.toLong() shl 32) or (to.toLong() and 0xffffffffL)

    private fun squaredDistance(
        p: IntArray,
        q: IntArray,
    ): Long {
        val dx = (p[0] - q[0]).toLong()
        val dy = (p[1] - q[1]).toLong()
        val dz = (p[2] - q[2]).toLong()
        return dx * dx + dy * dy + dz * dz
    }

    /** Normal (b - a) × (c - a) of triangle a, b, c. */
    private fun cross(
        a: IntArray,
        b: IntArray,
        c: IntArray,
    ): LongArray {
        val ux = (b[0] - a[0]).toLong()
        val uy = (b[1] - a[1]).toLong()
        val uz = (b[2] - a[2]).toLong()
        val vx = (c[0] - a[0]).toLong()
        val vy = (c[1] - a[1]).toLong()
        val vz = (c[2] - a[2]).toLong()
        return longArrayOf(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)
    }

    /** Positive if [p] lies on the side of triangle a, b, c its normal points to. */
    private fun orient(
        a: IntArray,
        b: IntArray,
        c: IntArray,
        p: IntArray,
    ): Long {
        val n = cross(a, b, c)
        return n[0] * (p[0] - a[0]) + n[1] * (p[1] - a[1]) + n[2] * (p[2] - a[2])
    }

    private tailrec fun gcd(
        a: Long,
        b: Long,
    ): Long = if (b == 0L) (if (a == 0L) 1L else a) else gcd(b, a % b)
}
