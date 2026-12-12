package org.greengemcut.optimizer

import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.texts.UiLanguage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** 3×3 rotation matrix, row by row. */
data class Rotation(
    val m: DoubleArray,
) {
    init {
        require(m.size == 9)
    }

    operator fun times(v: Vec3) =
        Vec3(m[0] * v.x + m[1] * v.y + m[2] * v.z, m[3] * v.x + m[4] * v.y + m[5] * v.z, m[6] * v.x + m[7] * v.y + m[8] * v.z)

    operator fun times(other: Rotation): Rotation {
        val r = DoubleArray(9)
        for (i in 0 until 3) for (j in 0 until 3) r[i * 3 + j] = (0 until 3).sumOf { m[i * 3 + it] * other.m[it * 3 + j] }
        return Rotation(r)
    }

    fun transposed() = Rotation(doubleArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]))

    override fun equals(other: Any?) = other is Rotation && m.contentEquals(other.m)

    override fun hashCode() = m.contentHashCode()

    companion object {
        val IDENTITY = Rotation(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0))

        /** Half a turn around x: the crown (+z) points down (-z). */
        val UPSIDE_DOWN = Rotation(doubleArrayOf(1.0, 0.0, 0.0, 0.0, -1.0, 0.0, 0.0, 0.0, -1.0))

        fun aroundZ(degrees: Double): Rotation {
            val a = Math.toRadians(degrees)
            return Rotation(doubleArrayOf(cos(a), -sin(a), 0.0, sin(a), cos(a), 0.0, 0.0, 0.0, 1.0))
        }

        /** A rotation that turns +z into [axis] (shortest way). */
        fun zTo(axis: Vec3): Rotation {
            val u = axis.normalized()
            val c = u.z
            if (c > 1.0 - 1e-12) return IDENTITY
            if (c < -1.0 + 1e-12) return UPSIDE_DOWN
            val k = (Vec3.UNIT_Z cross u).normalized()
            val s = sqrt(1.0 - c * c)
            val t = 1.0 - c
            return Rotation(
                doubleArrayOf(
                    t * k.x * k.x + c,
                    t * k.x * k.y - s * k.z,
                    t * k.x * k.z + s * k.y,
                    t * k.x * k.y + s * k.z,
                    t * k.y * k.y + c,
                    t * k.y * k.z - s * k.x,
                    t * k.x * k.z - s * k.y,
                    t * k.y * k.z + s * k.x,
                    t * k.z * k.z + c,
                ),
            )
        }
    }
}

/** Where a stone sits in the rough: a point of the stone model `v` lies at `scale * rotation * v + offset`. */
data class Pose(
    val rotation: Rotation,
    val offset: Vec3,
    val scale: Double,
) {
    fun apply(v: Vec3): Vec3 = rotation * v * scale + offset
}

/** Which side of the stone faces the dop when the rough stone is photographed on it. */
enum class DopSide(
    val labelDe: String,
) {
    /** Usual order: the dop sits on the later crown side, the pavilion is cut first. */
    CROWN("Krone zum Dop (Pavillon zuerst)"),
    PAVILION("Pavillon zum Dop (Krone zuerst)"),
    ;

    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else OptimizerTexts.get("dopSide.$name.label")
}

/** Shape of a compiled stone for fitting: its corners and points spread over its surface (model coordinates). */
internal class StoneShape(
    gem: GemModel,
) {
    val vertices: List<Vec3> = dedupe(gem.facets.filter { it.kind != FacetKind.RAW }.flatMap { it.vertices })
    val crownHeight: Double = vertices.maxOf { it.z }
    val pavilionDepth: Double = -vertices.minOf { it.z }

    /** Corners, points along the edges and inside the facets, at most [SAMPLE_SPACING] mm apart. */
    val surfaceSamples: List<Vec3> =
        buildList {
            addAll(vertices)
            for (facet in gem.facets) {
                val corners = facet.vertices
                for (i in corners.indices) {
                    val a = corners[i]
                    val b = corners[(i + 1) % corners.size]
                    val steps = (a.distanceTo(b) / SAMPLE_SPACING).toInt()
                    for (s in 1 until steps) add(a + (b - a) * (s.toDouble() / steps))
                }
                // Fan from the first corner: sample each triangle on a regular pattern.
                for (i in 1 until corners.size - 1) {
                    val a = corners[0]
                    val b = corners[i]
                    val c = corners[i + 1]
                    val steps = (max(a.distanceTo(b), a.distanceTo(c)) / SAMPLE_SPACING).toInt()
                    for (u in 1 until steps) {
                        for (w in 1 until steps - u) {
                            add(a + (b - a) * (u.toDouble() / steps) + (c - a) * (w.toDouble() / steps))
                        }
                    }
                }
            }
        }

    /** Support function: largest `normal · (rotation * v)` over the corners. */
    fun support(
        rotation: Rotation,
        normal: Vec3,
    ): Double {
        // n · (R v) = (Rᵀ n) · v
        val local = rotation.transposed() * normal
        var best = Double.NEGATIVE_INFINITY
        for (v in vertices) {
            val value = local.x * v.x + local.y * v.y + local.z * v.z
            if (value > best) best = value
        }
        return best
    }

    private companion object {
        /** In model units of the template (10 mm wide): about 0.1 mm on the stone, finer than the margin. */
        const val SAMPLE_SPACING = 0.15

        fun dedupe(points: List<Vec3>): List<Vec3> {
            val result = ArrayList<Vec3>()
            for (p in points) if (result.none { it.distanceTo(p) < 1e-6 }) result += p
            return result
        }
    }
}

/**
 * Fits stones into a rough stone: the largest scale for a given orientation is a linear program over the
 * planes of the rough's convex hull; the result is then checked against the exact cell model (with hollows)
 * and shrunk if needed.
 */
internal class Fitter(
    val rough: RoughStone,
    /** Minimum distance between the stone and the surface of the rough in mm. */
    val margin: Double,
) {
    private val planes: List<Plane> = rough.hullPlanes
    private val normals = planes.map { it.normal }
    private val offsets = DoubleArray(planes.size) { planes[it].offset - margin }

    /** A reduced set of planes for coarse searches: an upper bound of the true scale. */
    private val coarse: List<Int> = planes.indices.filter { it % 4 == 0 }

    /**
     * Largest scale with the stone axis on the dop axis (rough z), rotated by [degrees]; null if it does not fit.
     * The stone may only move along the axis.
     */
    fun fitOnDop(
        shape: StoneShape,
        side: DopSide,
        degrees: Double,
        exact: Boolean = true,
    ): Pose? {
        val rotation = Rotation.aroundZ(degrees) * (if (side == DopSide.CROWN) Rotation.UPSIDE_DOWN else Rotation.IDENTITY)
        val indices = if (exact) planes.indices.toList() else coarse
        val a = Array(indices.size) { i -> doubleArrayOf(shape.support(rotation, normals[indices[i]]), normals[indices[i]].z) }
        val b = DoubleArray(indices.size) { offsets[indices[it]] }
        val x = LinearProgram.maximize(doubleArrayOf(1.0, 0.0), a, b) ?: return null
        if (x[0] <= 0.0) return null
        return Pose(rotation, Vec3(0.0, 0.0, x[1]), x[0])
    }

    /** Largest scale with the stone axis along [axis], rotated by [degrees] about it; free position. */
    fun fitFree(
        shape: StoneShape,
        axis: Vec3,
        degrees: Double,
        exact: Boolean = true,
    ): Pose? {
        val rotation = Rotation.zTo(axis) * Rotation.aroundZ(degrees)
        val indices = if (exact) planes.indices.toList() else coarse
        val a =
            Array(indices.size) { i ->
                val n = normals[indices[i]]
                doubleArrayOf(shape.support(rotation, n), n.x, n.y, n.z)
            }
        val b = DoubleArray(indices.size) { offsets[indices[it]] }
        val x = LinearProgram.maximize(doubleArrayOf(1.0, 0.0, 0.0, 0.0), a, b) ?: return null
        if (x[0] <= 0.0) return null
        return Pose(rotation, Vec3(x[1], x[2], x[3]), x[0])
    }

    /** Whether all surface samples of the placed stone keep [margin] from the rough's surface (cell model). */
    fun fitsExactly(
        shape: StoneShape,
        pose: Pose,
    ): Boolean = shape.surfaceSamples.all { rough.grid.containsWithMargin(pose.apply(it), margin) }

    /** Shrinks [pose] until it passes [fitsExactly]; keeps position and orientation. Null if nothing fits. */
    fun shrinkToFit(
        shape: StoneShape,
        pose: Pose,
    ): Pose? {
        if (fitsExactly(shape, pose)) return pose
        var low = 0.0
        var high = pose.scale
        repeat(24) {
            val mid = (low + high) / 2
            if (fitsExactly(shape, pose.copy(scale = mid))) low = mid else high = mid
        }
        return if (low > 0.0) pose.copy(scale = low) else null
    }

    /** Best placement: on the dop, rotations over one symmetry period; otherwise any direction. */
    fun bestPlacement(
        shape: StoneShape,
        fold: Int,
        side: DopSide,
    ): Pose? =
        if (rough.frame == RoughFrame.ON_DOP) {
            bestOnDop(shape, fold, side)
        } else {
            bestFree(shape, fold)
        }

    private fun bestOnDop(
        shape: StoneShape,
        fold: Int,
        side: DopSide,
    ): Pose? {
        val period = 360.0 / fold
        val coarseStep = 3.0
        val starts = (0 until (period / coarseStep).toInt().coerceAtLeast(1)).map { it * coarseStep }
        val ranked = starts.mapNotNull { degrees -> fitOnDop(shape, side, degrees, exact = false)?.let { degrees to it.scale } }
        val best =
            ranked.sortedByDescending { it.second }.take(3).mapNotNull { (degrees, _) ->
                (-4..4).mapNotNull { fitOnDop(shape, side, degrees + it * coarseStep / 8, exact = true) }.maxByOrNull { it.scale }
            }
        return best.maxByOrNull { it.scale }
    }

    private fun bestFree(
        shape: StoneShape,
        fold: Int,
    ): Pose? {
        val period = 360.0 / fold
        val axes = fibonacciSphere(160)
        val rotations = (0 until 6).map { it * period / 6 }
        val coarseResults =
            axes.flatMap { axis ->
                rotations.mapNotNull { degrees -> fitFree(shape, axis, degrees, exact = false)?.let { Triple(axis, degrees, it.scale) } }
            }
        val refined =
            coarseResults.sortedByDescending { it.third }.take(4).mapNotNull { (axis, degrees, _) ->
                var bestAxis = axis
                var bestDegrees = degrees
                var bestPose = fitFree(shape, axis, degrees) ?: return@mapNotNull null
                var step = 6.0
                while (step > 0.4) {
                    var improved = false
                    for (candidate in neighbours(bestAxis, step)) {
                        for (dr in listOf(-step, 0.0, step)) {
                            val pose = fitFree(shape, candidate, bestDegrees + dr) ?: continue
                            if (pose.scale > bestPose.scale + 1e-9) {
                                bestPose = pose
                                bestAxis = candidate
                                bestDegrees += dr
                                improved = true
                            }
                        }
                    }
                    if (!improved) step /= 2
                }
                bestPose
            }
        return refined.maxByOrNull { it.scale }
    }

    private fun neighbours(
        axis: Vec3,
        degrees: Double,
    ): List<Vec3> {
        val helper = if (abs(axis.x) < 0.9) Vec3.UNIT_X else Vec3.UNIT_Y
        val u = (axis cross helper).normalized()
        val w = axis cross u
        val t = Math.tan(Math.toRadians(degrees))
        return listOf(
            axis,
            (axis + u * t).normalized(),
            (axis - u * t).normalized(),
            (axis + w * t).normalized(),
            (axis - w * t).normalized(),
        )
    }

    private fun fibonacciSphere(count: Int): List<Vec3> {
        val golden = PI * (3.0 - sqrt(5.0))
        return (0 until count).map { i ->
            val z = 1.0 - 2.0 * (i + 0.5) / count
            val r = sqrt(1.0 - z * z)
            Vec3(r * cos(golden * i), r * sin(golden * i), z)
        }
    }
}
