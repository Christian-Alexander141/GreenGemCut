package org.greengemcut.optics

import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A convex stone for the ray tracer: the planes of its facets (outward unit normals, mm) and its corners.
 * Model coordinates as everywhere in GreenGemCut: z is the stone axis with the crown up.
 */
class OpticalStone(
    val planes: List<Plane>,
    vertices: List<Vec3>,
    /** Per plane: cut but not polished (frosted). Empty means no frosted plane. */
    frosted: List<Boolean> = emptyList(),
) {
    init {
        require(planes.size >= 4) { OpticsTexts.get("stone.facets") }
        require(vertices.isNotEmpty()) { OpticsTexts.get("stone.corners") }
        require(frosted.isEmpty() || frosted.size == planes.size) { OpticsTexts.get("stone.frosted") }
    }

    /** Centre and radius of a sphere around the stone; the rays are spread over its cross-section. */
    val center: Vec3 = vertices.fold(Vec3.ZERO) { sum, v -> sum + v } * (1.0 / vertices.size)
    val radius: Double = vertices.maxOf { it.distanceTo(center) }

    internal val nx = DoubleArray(planes.size) { planes[it].normal.x }
    internal val ny = DoubleArray(planes.size) { planes[it].normal.y }
    internal val nz = DoubleArray(planes.size) { planes[it].normal.z }
    internal val offsets = DoubleArray(planes.size) { planes[it].offset }

    /** Frosted flags per plane; all false when no frosted list was given. */
    internal val frostedPlanes: BooleanArray = BooleanArray(planes.size) { frosted.getOrElse(it) { false } }
}

/** A viewing direction: the stone tilted by [degrees] towards [azimuthDegrees] (0 = towards +x). */
data class Tilt(
    val degrees: Double,
    val azimuthDegrees: Double = 0.0,
) {
    /** Unit vector from the stone to the viewer. */
    val towardsViewer: Vec3
        get() {
            val t = Math.toRadians(degrees)
            val a = Math.toRadians(azimuthDegrees)
            return Vec3(sin(t) * cos(a), sin(t) * sin(a), cos(t))
        }
}

/**
 * How the stone is lit and looked at.
 *
 * The lighting model is a bright sky above the stone (brightness falling off with the cosine towards the horizon,
 * nothing from below) with the viewer's head blocking a cone around the viewing direction. This is the usual
 * model for comparing cuts: a stone is bright if light entering from above is reflected back up, and dark where
 * it leaks out through the pavilion ("window") or only shows the viewer's head.
 */
data class LightSettings(
    /** Rays per side of the square grid laid over the stone, per tilt. */
    val raysAcross: Int = 64,
    val tilts: List<Tilt> = DEFAULT_TILTS,
    /** Half opening angle of the viewer's head shadow. */
    val headHalfAngleDegrees: Double = 15.0,
    /** Paths are followed until less than this share of the light is left, or for [maxBounces] reflections. */
    val minWeight: Double = 0.002,
    val maxBounces: Int = 24,
) {
    companion object {
        /** Straight from above, and tilted by 10° and 20° to all sides – as when a stone is turned in the hand. */
        val DEFAULT_TILTS =
            listOf(Tilt(0.0)) +
                listOf(0.0, 90.0, 180.0, 270.0).map { Tilt(10.0, it) } +
                listOf(45.0, 135.0, 225.0, 315.0).map { Tilt(20.0, it) }

        /** Fewer rays for searches that evaluate many cuts; the ranking stays the same. */
        val FAST = LightSettings(raysAcross = 40)
    }
}

/** Result of [LightTracer.evaluate]; all values are shares between 0 and 1, averaged over the stone's face-up area. */
data class LightResult(
    /** Brightness seen by the viewer: the main measure of light performance ("Lichtrückgabe"). */
    val lightReturn: Double,
    /** Light that leaves the stone downwards or sideways below the horizon: windows and dark leakage. */
    val leakage: Double,
    /** Light that ends in the viewer's head shadow: gives contrast, too much makes the stone look dark. */
    val headShadow: Double,
)

/** Brightness per ray of one view, row by row, [size] × [size]; NaN where the ray misses the stone. */
class LightImage(
    val size: Int,
    val brightness: FloatArray,
)

/**
 * Backward ray tracer for convex faceted stones: rays start at the viewer, are refracted into the stone,
 * reflected inside (total internal reflection or Fresnel reflection) and refracted out again. Where a ray leaves,
 * it sees the environment of [LightSettings]. Absorption, colour and dispersion are not modelled yet.
 */
object LightTracer {
    fun evaluate(
        stone: OpticalStone,
        refractiveIndex: Double,
        settings: LightSettings = LightSettings(),
    ): LightResult {
        require(refractiveIndex > 1.0) { OpticsTexts.get("stone.refractiveIndex") }
        var light = 0.0
        var leak = 0.0
        var head = 0.0
        var hits = 0
        val acc = DoubleArray(3)
        for (tilt in settings.tilts) {
            forEachRay(stone, tilt, settings.raysAcross) { _, origin, direction ->
                if (trace(stone, refractiveIndex, settings, tilt.towardsViewer, origin, direction, acc)) {
                    light += acc[0]
                    leak += acc[1]
                    head += acc[2]
                    hits++
                }
            }
        }
        if (hits == 0) return LightResult(0.0, 0.0, 0.0)
        return LightResult(light / hits, leak / hits, head / hits)
    }

    /** The brightness of every ray for one view, e.g. to show where a stone is bright, dark or see-through. */
    fun image(
        stone: OpticalStone,
        refractiveIndex: Double,
        tilt: Tilt = Tilt(0.0),
        size: Int = 200,
        settings: LightSettings = LightSettings(),
    ): LightImage {
        val pixels = FloatArray(size * size) { Float.NaN }
        val acc = DoubleArray(3)
        forEachRay(stone, tilt, size) { index, origin, direction ->
            if (trace(stone, refractiveIndex, settings, tilt.towardsViewer, origin, direction, acc)) {
                pixels[index] = acc[0].toFloat()
            }
        }
        return LightImage(size, pixels)
    }

    /**
     * Parallel rays towards the stone on a square grid across its bounding sphere, seen from [tilt].
     * Grid row 0 is at the top of the view (+w), column 0 on the left (-u).
     */
    private inline fun forEachRay(
        stone: OpticalStone,
        tilt: Tilt,
        across: Int,
        action: (index: Int, origin: Vec3, direction: Vec3) -> Unit,
    ) {
        val towardsViewer = tilt.towardsViewer
        val (u, w) = basis(towardsViewer)
        val start = stone.center + towardsViewer * (stone.radius * 2.0)
        val step = 2.0 * stone.radius / across
        val direction = -towardsViewer
        for (row in 0 until across) {
            val b = stone.radius - (row + 0.5) * step
            for (column in 0 until across) {
                val a = -stone.radius + (column + 0.5) * step
                action(row * across + column, start + u * a + w * b, direction)
            }
        }
    }

    /** Two unit vectors perpendicular to [normal] and to each other: right and up in the view. */
    private fun basis(normal: Vec3): Pair<Vec3, Vec3> {
        // Right is +x projected into the view plane, so that a view from above shows x to the right and y up.
        val helper = if (abs(normal.x) < 0.9) Vec3.UNIT_X else Vec3.UNIT_Y
        val right = (helper - normal * (helper dot normal)).normalized()
        return Pair(right, normal cross right)
    }

    /**
     * Follows one ray. Returns false if it misses the stone; otherwise fills [result] with the brightness it sees,
     * the share leaking downwards and the share ending in the head shadow.
     */
    private fun trace(
        stone: OpticalStone,
        n: Double,
        settings: LightSettings,
        up: Vec3,
        origin: Vec3,
        direction: Vec3,
        result: DoubleArray,
    ): Boolean {
        val planes = stone.planes.size
        val nx = stone.nx
        val ny = stone.ny
        val nz = stone.nz
        val offsets = stone.offsets

        // Entry point: the latest entering plane, if it comes before the earliest leaving plane.
        var tIn = Double.NEGATIVE_INFINITY
        var tOut = Double.POSITIVE_INFINITY
        var entry = -1
        for (i in 0 until planes) {
            val dot = nx[i] * direction.x + ny[i] * direction.y + nz[i] * direction.z
            val distance = offsets[i] - (nx[i] * origin.x + ny[i] * origin.y + nz[i] * origin.z)
            if (abs(dot) < 1e-12) {
                if (distance < 0.0) return false
                continue
            }
            val t = distance / dot
            if (dot < 0.0) {
                if (t > tIn) {
                    tIn = t
                    entry = i
                }
            } else if (t < tOut) {
                tOut = t
            }
        }
        if (entry < 0 || tIn >= tOut) return false

        val cosHead = cos(Math.toRadians(settings.headHalfAngleDegrees))
        var light = 0.0
        var leak = 0.0
        var head = 0.0

        fun see(
            dx: Double,
            dy: Double,
            dz: Double,
            weight: Double,
        ) {
            val towardsUp = dx * up.x + dy * up.y + dz * up.z
            when {
                towardsUp >= cosHead -> head += weight
                towardsUp > 0.0 -> light += weight * towardsUp
                else -> leak += weight
            }
        }

        // Refraction into the stone at the entry facet (normal against the ray).
        var px = origin.x + direction.x * tIn
        var py = origin.y + direction.y * tIn
        var pz = origin.z + direction.z * tIn
        var dx = direction.x
        var dy = direction.y
        var dz = direction.z
        val mx = nx[entry]
        val my = ny[entry]
        val mz = nz[entry]
        val cosI = -(mx * dx + my * dy + mz * dz)
        val eta = 1.0 / n
        val sinT2 = eta * eta * (1.0 - cosI * cosI)
        val cosT = sqrt(1.0 - sinT2)
        val r = fresnel(1.0, n, cosI, cosT)
        // Light reflected off the surface (glare).
        see(dx + 2.0 * cosI * mx, dy + 2.0 * cosI * my, dz + 2.0 * cosI * mz, r)
        val k = eta * cosI - cosT
        dx = eta * dx + k * mx
        dy = eta * dy + k * my
        dz = eta * dz + k * mz
        val length = sqrt(dx * dx + dy * dy + dz * dz)
        dx /= length
        dy /= length
        dz /= length
        var weight = 1.0 - r

        var bounce = 0
        while (weight >= settings.minWeight && bounce < settings.maxBounces) {
            // Next facet the ray reaches from inside.
            var tExit = Double.POSITIVE_INFINITY
            var exit = -1
            for (i in 0 until planes) {
                val dot = nx[i] * dx + ny[i] * dy + nz[i] * dz
                if (dot <= 1e-12) continue
                val t = (offsets[i] - (nx[i] * px + ny[i] * py + nz[i] * pz)) / dot
                if (t < tExit) {
                    tExit = t
                    exit = i
                }
            }
            if (exit < 0) break
            if (tExit < 0.0) tExit = 0.0
            px += dx * tExit
            py += dy * tExit
            pz += dz * tExit
            val ex = nx[exit]
            val ey = ny[exit]
            val ez = nz[exit]
            val cosInside = ex * dx + ey * dy + ez * dz
            val sinT2Out = n * n * (1.0 - cosInside * cosInside)
            if (sinT2Out < 1.0) {
                val cosOut = sqrt(1.0 - sinT2Out)
                val reflectance = fresnel(n, 1.0, cosInside, cosOut)
                val kOut = n * cosInside - cosOut
                var ox = n * dx - kOut * ex
                var oy = n * dy - kOut * ey
                var oz = n * dz - kOut * ez
                val outLength = sqrt(ox * ox + oy * oy + oz * oz)
                ox /= outLength
                oy /= outLength
                oz /= outLength
                see(ox, oy, oz, weight * (1.0 - reflectance))
                weight *= reflectance
            }
            // Total internal reflection, or the reflected part of a partial reflection.
            dx -= 2.0 * cosInside * ex
            dy -= 2.0 * cosInside * ey
            dz -= 2.0 * cosInside * ez
            bounce++
        }
        result[0] = light
        result[1] = leak
        result[2] = head
        return true
    }

    /** Reflectance of unpolarised light at a boundary from index [n1] to [n2]. */
    private fun fresnel(
        n1: Double,
        n2: Double,
        cosI: Double,
        cosT: Double,
    ): Double {
        val rs = (n1 * cosI - n2 * cosT) / (n1 * cosI + n2 * cosT)
        val rp = (n1 * cosT - n2 * cosI) / (n1 * cosT + n2 * cosI)
        return 0.5 * (rs * rs + rp * rp)
    }
}
