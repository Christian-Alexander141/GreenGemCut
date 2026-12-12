package org.greengemcut.optics

import org.greengemcut.geometry.Vec3
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Optics of the stone for [GemRenderer], per colour channel (red, green, blue).
 *
 * [refractiveIndex] differs per channel by the dispersion of the material, which splits white light into
 * colours ("fire"). [absorption] in 1/mm gives the body colour: light that travels the distance d inside the
 * stone keeps exp(-absorption · d) of its brightness (Beer–Lambert law).
 */
class RenderOptics(
    val refractiveIndex: DoubleArray,
    val absorption: DoubleArray,
) {
    init {
        require(refractiveIndex.size == 3 && absorption.size == 3) { OpticsTexts.get("channel.count") }
        require(refractiveIndex.all { it > 1.0 }) { OpticsTexts.get("stone.refractiveIndex") }
        require(absorption.all { it >= 0.0 }) { OpticsTexts.get("channel.absorption") }
    }

    val hasDispersion: Boolean get() = refractiveIndex[0] != refractiveIndex[1] || refractiveIndex[1] != refractiveIndex[2]

    companion object {
        /** Wavelengths in µm that stand for the red, green and blue channel. */
        private val WAVELENGTHS = doubleArrayOf(0.610, 0.550, 0.465)

        /** Wavelength of the sodium D line in µm, at which gemmological tables give the refractive index. */
        private const val SODIUM_D = 0.5893

        /** Fraunhofer B and G lines in µm: gemmological dispersion is n(G) − n(B). */
        private const val LINE_B = 0.6867
        private const val LINE_G = 0.4308

        /**
         * Optics from table values: [refractiveIndex] at the sodium D line, [dispersion] between the B and G lines,
         * and the body colour [colorRgb] (sRGB, 0xRRGGBB) as seen through [colorPathMm] of the stone; null for a
         * colourless stone. The channels follow Cauchy's formula n(λ) = A + B / λ².
         */
        fun of(
            refractiveIndex: Double,
            dispersion: Double,
            colorRgb: Int?,
            colorPathMm: Double,
        ): RenderOptics {
            val b = dispersion / (1.0 / (LINE_G * LINE_G) - 1.0 / (LINE_B * LINE_B))
            val a = refractiveIndex - b / (SODIUM_D * SODIUM_D)
            val indices = DoubleArray(3) { a + b / (WAVELENGTHS[it] * WAVELENGTHS[it]) }
            val absorption =
                DoubleArray(3) { channel ->
                    if (colorRgb == null) {
                        0.0
                    } else {
                        val value = ((colorRgb shr (16 - 8 * channel)) and 0xFF) / 255.0
                        val transmission = srgbToLinear(value).coerceIn(MIN_TRANSMISSION, 1.0)
                        -ln(transmission) / colorPathMm
                    }
                }
            return RenderOptics(indices, absorption)
        }

        private const val MIN_TRANSMISSION = 0.002

        internal fun srgbToLinear(value: Double): Double = if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

        internal fun linearToSrgb(value: Double): Double = if (value <= 0.0031308) value * 12.92 else 1.055 * value.pow(1.0 / 2.4) - 0.055
    }
}

/**
 * An orthographic view: rays run along -[towardsViewer]; the pixel ([originX], [originY]) looks at [center],
 * [scale] pixels are one millimetre, [right] and [up] are the screen axes in model coordinates.
 */
class RenderView(
    val center: Vec3,
    val right: Vec3,
    val up: Vec3,
    val towardsViewer: Vec3,
    val scale: Double,
    val originX: Double,
    val originY: Double,
)

/** An image in sRGB with alpha (0xAARRGGBB, row by row); alpha is the share of the pixel the stone covers. */
class RenderedImage(
    val width: Int,
    val height: Int,
    val argb: IntArray,
)

/**
 * How carefully [GemRenderer] works. [PREVIEW] leaves out work that does not show while dragging (fire at low
 * dispersion, long total-internal-reflection paths); [FINAL] does not; [REFERENCE] does everything at full
 * precision, to check that the shortcuts do not change the picture.
 */
data class RenderSettings(
    /** Rays per pixel side where a pixel is smoothed. */
    val samples: Int = 2,
    /**
     * Smooths only pixels that differ visibly from a neighbour (facet edges, outline, sparkles): the others are
     * flat and get one ray. Without it every pixel gets [samples] × [samples] rays.
     */
    val adaptive: Boolean = true,
    /** Difference in screen brightness (0 to 1) to a neighbour from which a pixel is smoothed. */
    val edgeThreshold: Double = 0.025,
    /** A path is followed until less than this share of its light is left, or for [maxBounces] reflections. */
    val minWeight: Double = 0.004,
    val maxBounces: Int = 16,
    /**
     * Red, green and blue take separate paths only if their refractive indices differ by at least this much.
     * Below it the fire is too faint to see (quartz, beryl, topaz) and one path serves all three channels.
     */
    val minFireSpread: Double = 0.009,
    /** Uses the precomputed table of the studio light; false evaluates it exactly for every ray. */
    val lightTable: Boolean = true,
) {
    init {
        require(samples in 1..8) { OpticsTexts.get("render.samples") }
    }

    companion object {
        /**
         * Quick picture while the stone is turned: one ray per pixel, no adaptive smoothing, and it leaves out
         * fire at low dispersion and long total-reflection paths (they only show in the final picture).
         */
        val PREVIEW = RenderSettings(samples = 1, adaptive = false, minFireSpread = 0.009, maxBounces = 16)

        /** The smooth picture after letting go: full fire and reflection depth. */
        val FINAL = RenderSettings(minFireSpread = 0.0, maxBounces = 32)

        /** Everything at full precision; slow, for tests. */
        val REFERENCE =
            RenderSettings(samples = 4, adaptive = false, minWeight = 0.0005, maxBounces = 32, minFireSpread = 0.0, lightTable = false)
    }
}

/**
 * Renders a faceted stone as it would look in a photo studio, to give the cutter an impression of the finished
 * stone.
 *
 * Every ray from the viewer is refracted into the stone, reflected inside (total internal reflection or Fresnel
 * reflection) and leaves it again, separately for red, green and blue, so that dispersion shows as fire. Light
 * loses brightness on its way through the stone by the body colour. Where a ray leaves, it sees [StudioLight],
 * which is fixed to the viewer: turning the stone makes it sparkle like when turning it under a lamp.
 *
 * Not modelled: double refraction, pleochroism, inclusions, polish marks and colour zoning.
 * Frosted (unpolished) facets are an approximation: they scatter the diffuse studio light and do not refract
 * (see [Tracer]); stones without frosted facets are rendered exactly as before.
 */
object GemRenderer {
    /** Studio brightness that maps to about 75 % on screen. */
    private const val EXPOSURE = 1.5

    /**
     * Renders [width] × [height] pixels. First every pixel gets one ray through its centre; then, with
     * [RenderSettings.adaptive], pixels at visible edges are smoothed with more rays. Rows are rendered in parallel;
     * returns null as soon as [cancelled] says so.
     */
    fun render(
        stone: OpticalStone,
        optics: RenderOptics,
        view: RenderView,
        width: Int,
        height: Int,
        settings: RenderSettings = RenderSettings.FINAL,
        cancelled: () -> Boolean = { false },
    ): RenderedImage? {
        require(width > 0 && height > 0) { OpticsTexts.get("render.image") }
        val tracer = Tracer(stone, optics, view, settings)
        val argb = IntArray(width * height)
        if (settings.adaptive && settings.samples > 1) {
            // Pass 1: one ray per pixel, kept in screen brightness to find the edges.
            val screen = FloatArray(3 * width * height)
            val hit = BooleanArray(width * height)
            IntStream.range(0, height).parallel().forEach { row ->
                if (cancelled()) return@forEach
                val rgb = DoubleArray(3)
                for (column in 0 until width) {
                    val index = row * width + column
                    if (!tracer.trace(column + 0.5, row + 0.5, rgb)) continue
                    hit[index] = true
                    for (c in 0 until 3) screen[3 * index + c] = toneMap(rgb[c]).toFloat()
                }
            }
            if (cancelled()) return null
            // Pass 2: smooth where a neighbour differs, keep the rest.
            val threshold = settings.edgeThreshold.toFloat()
            IntStream.range(0, height).parallel().forEach { row ->
                if (cancelled()) return@forEach
                val rgb = DoubleArray(3)
                for (column in 0 until width) {
                    val index = row * width + column
                    if (isEdge(screen, hit, width, height, column, row, threshold)) {
                        argb[index] = tracer.pixel(column, row, settings.samples, rgb)
                    } else if (hit[index]) {
                        argb[index] =
                            (0xFF shl 24) or
                            (channel(screen[3 * index].toDouble()) shl 16) or
                            (channel(screen[3 * index + 1].toDouble()) shl 8) or
                            channel(screen[3 * index + 2].toDouble())
                    }
                }
            }
        } else {
            IntStream.range(0, height).parallel().forEach { row ->
                if (cancelled()) return@forEach
                val rgb = DoubleArray(3)
                for (column in 0 until width) argb[row * width + column] = tracer.pixel(column, row, settings.samples, rgb)
            }
        }
        if (cancelled()) return null
        return RenderedImage(width, height, argb)
    }

    /** True if the pixel lies on the outline or differs visibly from one of its four neighbours. */
    private fun isEdge(
        screen: FloatArray,
        hit: BooleanArray,
        width: Int,
        height: Int,
        column: Int,
        row: Int,
        threshold: Float,
    ): Boolean {
        val index = row * width + column

        fun differs(other: Int): Boolean {
            if (hit[index] != hit[other]) return true
            if (!hit[index]) return false
            for (c in 0 until 3) {
                if (abs(screen[3 * index + c] - screen[3 * other + c]) > threshold) return true
            }
            return false
        }
        return (column > 0 && differs(index - 1)) ||
            (column < width - 1 && differs(index + 1)) ||
            (row > 0 && differs(index - width)) ||
            (row < height - 1 && differs(index + width))
    }

    /** Film-like curve: bright light approaches white without a hard cut, then sRGB encoding. */
    internal fun toneMap(linear: Double): Double = RenderOptics.linearToSrgb(1.0 - exp(-EXPOSURE * linear))

    internal fun channel(value: Double): Int = (value * 255.0 + 0.5).toInt().coerceIn(0, 255)
}

/** Follows rays for one picture; safe to use from several threads. */
private class Tracer(
    private val stone: OpticalStone,
    private val optics: RenderOptics,
    private val view: RenderView,
    private val settings: RenderSettings,
) {
    private val light = StudioLight(view, settings.lightTable)
    private val nx = stone.nx
    private val ny = stone.ny
    private val nz = stone.nz
    private val offsets = stone.offsets
    private val planes = nx.size

    /** Rays run against the viewing direction. */
    private val dx = -view.towardsViewer.x
    private val dy = -view.towardsViewer.y
    private val dz = -view.towardsViewer.z

    /** Start of the ray through the view centre, far enough in front of the stone. */
    private val baseX: Double
    private val baseY: Double
    private val baseZ: Double

    private val absorbs = optics.absorption.any { it > 0.0 }
    private val fire = optics.refractiveIndex[2] - optics.refractiveIndex[0] >= settings.minFireSpread

    private val frosted = stone.frostedPlanes
    private val hasFrosted = frosted.any { it }

    /** Mean studio light over the hemisphere of each plane's outward normal; only computed when there is a frosted plane. */
    private val planeIrradiance: DoubleArray?

    /** Mean of [planeIrradiance] over all planes (the "glow" a frosted facet transmits). */
    private val glow: Double

    init {
        if (hasFrosted) {
            val e = DoubleArray(planes) { i -> hemisphereIrradiance(nx[i], ny[i], nz[i]) }
            planeIrradiance = e
            glow = e.average()
        } else {
            planeIrradiance = null
            glow = 0.0
        }
    }

    init {
        // Rays start in the plane through the view centre perpendicular to the view, moved towards the viewer.
        val t = view.towardsViewer
        val offset = view.center - stone.center
        val shift = offset - t * (offset dot t)
        val base = stone.center + shift + t * (stone.radius * 4.0)
        baseX = base.x
        baseY = base.y
        baseZ = base.z
    }

    /** The pixel as 0xAARRGGBB, from [samples] × [samples] rays; alpha is the share of rays that hit the stone. */
    fun pixel(
        column: Int,
        row: Int,
        samples: Int,
        rgb: DoubleArray,
    ): Int {
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var hits = 0
        for (sy in 0 until samples) {
            for (sx in 0 until samples) {
                if (trace(column + (sx + 0.5) / samples, row + (sy + 0.5) / samples, rgb)) {
                    r += rgb[0]
                    g += rgb[1]
                    b += rgb[2]
                    hits++
                }
            }
        }
        if (hits == 0) return 0
        val alpha = hits.toDouble() / (samples * samples)
        return (GemRenderer.channel(alpha) shl 24) or
            (GemRenderer.channel(GemRenderer.toneMap(r / hits)) shl 16) or
            (GemRenderer.channel(GemRenderer.toneMap(g / hits)) shl 8) or
            GemRenderer.channel(GemRenderer.toneMap(b / hits))
    }

    /**
     * Follows the ray through the screen point ([px], [py]) for each colour channel; false if it misses the stone.
     * Fills [rgb] with linear brightness.
     */
    fun trace(
        px: Double,
        py: Double,
        rgb: DoubleArray,
    ): Boolean {
        val a = (px - view.originX) / view.scale
        val b = (view.originY - py) / view.scale
        val right = view.right
        val up = view.up
        val ox = baseX + right.x * a + up.x * b
        val oy = baseY + right.y * a + up.y * b
        val oz = baseZ + right.z * a + up.z * b

        var tIn = Double.NEGATIVE_INFINITY
        var tOut = Double.POSITIVE_INFINITY
        var entry = -1
        for (i in 0 until planes) {
            val dot = nx[i] * dx + ny[i] * dy + nz[i] * dz
            val distance = offsets[i] - (nx[i] * ox + ny[i] * oy + nz[i] * oz)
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

        val hx = ox + dx * tIn
        val hy = oy + dy * tIn
        val hz = oz + dz * tIn
        val mx = nx[entry]
        val my = ny[entry]
        val mz = nz[entry]
        val cosI = -(mx * dx + my * dy + mz * dz)

        // A ray hitting a frosted facet from outside: no glare, no refraction, no fire – just diffuse studio light
        // reflected, plus the average studio light transmitted through the stone.
        if (hasFrosted && frosted[entry]) {
            val e = planeIrradiance!![entry]
            for (c in 0 until 3) {
                rgb[c] = FROST_REFLECT * e + FROST_GLOW * glow * exp(-optics.absorption[c] * FROST_PATH_RADII * stone.radius)
            }
            return true
        }

        val glare = light.radiance(dx + 2.0 * cosI * mx, dy + 2.0 * cosI * my, dz + 2.0 * cosI * mz)

        if (!fire) {
            // Too little dispersion to see: one path for all channels, with the index of green.
            val n = optics.refractiveIndex[1]
            val r = fresnel(1.0, n, cosI, sqrt(1.0 - (1.0 - cosI * cosI) / (n * n)))
            inside(n, hx, hy, hz, entry, cosI, rgb, 0, 2)
            for (c in 0 until 3) rgb[c] = r * glare + (1.0 - r) * rgb[c]
            return true
        }
        for (c in 0 until 3) {
            val n = optics.refractiveIndex[c]
            val r = fresnel(1.0, n, cosI, sqrt(1.0 - (1.0 - cosI * cosI) / (n * n)))
            inside(n, hx, hy, hz, entry, cosI, rgb, c, c)
            rgb[c] = r * glare + (1.0 - r) * rgb[c]
        }
        return true
    }

    /**
     * Light that reaches the viewer through the entry point: refraction into the stone, then reflections inside
     * until the light has left or is too weak. Writes the channels [first]..[last] of [result]; they share the path
     * and differ only by absorption.
     */
    private fun inside(
        n: Double,
        startX: Double,
        startY: Double,
        startZ: Double,
        entry: Int,
        cosI: Double,
        result: DoubleArray,
        first: Int,
        last: Int,
    ) {
        val mx = nx[entry]
        val my = ny[entry]
        val mz = nz[entry]
        val eta = 1.0 / n
        val cosT = sqrt(1.0 - eta * eta * (1.0 - cosI * cosI))
        val k = eta * cosI - cosT
        var rx = eta * dx + k * mx
        var ry = eta * dy + k * my
        var rz = eta * dz + k * mz
        val length = sqrt(rx * rx + ry * ry + rz * rz)
        rx /= length
        ry /= length
        rz /= length
        var px = startX
        var py = startY
        var pz = startZ

        var w0 = 1.0
        var w1 = 1.0
        var w2 = 1.0
        var l0 = 0.0
        var l1 = 0.0
        var l2 = 0.0
        val absorption = optics.absorption

        var bounce = 0
        while (bounce < settings.maxBounces) {
            var tExit = Double.POSITIVE_INFINITY
            var exit = -1
            for (i in 0 until planes) {
                val dot = nx[i] * rx + ny[i] * ry + nz[i] * rz
                if (dot <= 1e-12) continue
                val t = (offsets[i] - (nx[i] * px + ny[i] * py + nz[i] * pz)) / dot
                if (t < tExit) {
                    tExit = t
                    exit = i
                }
            }
            if (exit < 0) break
            if (tExit < 0.0) tExit = 0.0
            px += rx * tExit
            py += ry * tExit
            pz += rz * tExit
            if (absorbs) {
                w0 *= exp(-absorption[0] * tExit)
                w1 *= exp(-absorption[1] * tExit)
                w2 *= exp(-absorption[2] * tExit)
            }
            // A ray inside hitting a frosted facet: no total reflection, no mirror reflection – it ends here with
            // the diffuse studio light behind that facet.
            if (hasFrosted && frosted[exit]) {
                val e = planeIrradiance!![exit]
                l0 += w0 * (FROST_TRANSMIT * e + FROST_SCATTER * glow * exp(-absorption[0] * FROST_PATH_RADII * stone.radius))
                l1 += w1 * (FROST_TRANSMIT * e + FROST_SCATTER * glow * exp(-absorption[1] * FROST_PATH_RADII * stone.radius))
                l2 += w2 * (FROST_TRANSMIT * e + FROST_SCATTER * glow * exp(-absorption[2] * FROST_PATH_RADII * stone.radius))
                break
            }
            val strongest =
                when {
                    first == last && first == 0 -> w0
                    first == last && first == 1 -> w1
                    first == last -> w2
                    else -> max(w0, max(w1, w2))
                }
            if (strongest < settings.minWeight) break

            val ex = nx[exit]
            val ey = ny[exit]
            val ez = nz[exit]
            val cosInside = ex * rx + ey * ry + ez * rz
            val sinT2Out = n * n * (1.0 - cosInside * cosInside)
            if (sinT2Out < 1.0) {
                val cosOut = sqrt(1.0 - sinT2Out)
                val reflectance = fresnel(n, 1.0, cosInside, cosOut)
                val kOut = n * cosInside - cosOut
                var outX = n * rx - kOut * ex
                var outY = n * ry - kOut * ey
                var outZ = n * rz - kOut * ez
                val outLength = sqrt(outX * outX + outY * outY + outZ * outZ)
                outX /= outLength
                outY /= outLength
                outZ /= outLength
                val seen = light.radiance(outX, outY, outZ) * (1.0 - reflectance)
                l0 += w0 * seen
                l1 += w1 * seen
                l2 += w2 * seen
                w0 *= reflectance
                w1 *= reflectance
                w2 *= reflectance
            }
            rx -= 2.0 * cosInside * ex
            ry -= 2.0 * cosInside * ey
            rz -= 2.0 * cosInside * ez
            bounce++
        }
        if (first <= 0 && last >= 0) result[0] = l0
        if (first <= 1 && last >= 1) result[1] = l1
        if (first <= 2 && last >= 2) result[2] = l2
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

    /**
     * Mean studio light over the hemisphere of the outward normal (nx, ny, nz): E = Σ L(ω)·max(0, n·ω) / Σ max(0, n·ω)
     * over [FROST_SAMPLES] fixed Fibonacci-sphere directions.
     */
    private fun hemisphereIrradiance(
        nx: Double,
        ny: Double,
        nz: Double,
    ): Double {
        val n = Vec3(nx, ny, nz)
        val helper = if (abs(nz) < 0.9) Vec3.UNIT_Z else Vec3.UNIT_X
        val t = (n cross helper).normalized()
        val b = n cross t
        var numerator = 0.0
        var denominator = 0.0
        for (k in 0 until FROST_SAMPLES) {
            val z = 1.0 - 2.0 * (k + 0.5) / FROST_SAMPLES
            val r = sqrt(1.0 - z * z)
            val phi = k * 2.399963229728653 // golden angle
            val wx = t.x * (r * cos(phi)) + b.x * (r * sin(phi)) + nx * z
            val wy = t.y * (r * cos(phi)) + b.y * (r * sin(phi)) + ny * z
            val wz = t.z * (r * cos(phi)) + b.z * (r * sin(phi)) + nz * z
            val weight = max(0.0, z) // n·ω, in the local frame n is the z-axis
            numerator += light.radiance(wx, wy, wz) * weight
            denominator += weight
        }
        return numerator / denominator
    }

    private companion object {
        /** Approximation for the look of a frosted (unpolished) facet: this share of the studio light above it is reflected diffusely. */
        const val FROST_REFLECT = 0.15

        /** Share of the average studio light (glow) that a frosted facet shows when hit from outside. */
        const val FROST_GLOW = 0.75

        /** Share of the studio light behind a frosted facet that passes through it when hit from inside. */
        const val FROST_TRANSMIT = 0.35

        /** Share of the glow that a frosted facet scatters back into the stone (this light travels on and gets the body colour). */
        const val FROST_SCATTER = 0.6

        /** Path length of the scattered light as a multiple of the stone radius – about the distance the body colour is calibrated for. */
        const val FROST_PATH_RADII = 3.0

        /** Fixed directions on the hemisphere for the frosted-light average. */
        const val FROST_SAMPLES = 1024
    }
}

/**
 * The light around the stone, fixed to the viewer like a photo studio around a camera: a ring of soft boxes
 * in front of the stone (brighter from the upper left), the dark camera with the viewer's head in the middle,
 * and a dim backdrop behind the stone. The dark and bright areas make the facets flash when the stone turns.
 *
 * With [useTable] the brightness comes from a table computed once ([StudioTable]), which saves the angle
 * functions for every ray; otherwise it is evaluated exactly ([exact]).
 */
class StudioLight(
    view: RenderView,
    private val useTable: Boolean = true,
) {
    private val right = view.right
    private val up = view.up
    private val towards = view.towardsViewer

    /** Brightness seen in model direction ([x], [y], [z]), a unit vector pointing away from the stone. */
    fun radiance(
        x: Double,
        y: Double,
        z: Double,
    ): Double {
        val vx = x * right.x + y * right.y + z * right.z
        val vy = x * up.x + y * up.y + z * up.z
        val vz = x * towards.x + y * towards.y + z * towards.z
        return if (useTable) StudioTable.lookup(vx, vy, vz) else exact(vx, vy, vz)
    }

    companion object {
        private const val HEAD_DEGREES = 9.0
        private const val HEAD = 0.015
        private const val BACKDROP = 0.05
        private const val BACKDROP_TOP = 0.05
        private const val FILL = 0.22
        private const val BOX = 1.15
        private const val RING_INNER = 16.0
        private const val RING_OUTER = 64.0
        private const val SECTOR = 40.0
        private const val BOX_WIDTH = 26.0
        private const val BOX_START = 7.0
        private const val KEY_STRENGTH = 0.35
        private const val KEY_X = -0.6
        private const val KEY_Y = 0.8

        /** Brightness in view direction ([vx] right, [vy] up, [vz] towards the viewer), a unit vector. */
        fun exact(
            vx: Double,
            vy: Double,
            vz: Double,
        ): Double {
            if (vz <= 0.0) {
                // Behind the stone: backdrop, a little lighter at the top.
                return BACKDROP + BACKDROP_TOP * max(0.0, vy)
            }
            val fromAxis = Math.toDegrees(acos(vz.coerceAtMost(1.0)))
            val around = Math.toDegrees(atan2(vy, vx))
            // Light from the upper left is stronger, from the lower right weaker.
            val key = 1.0 + KEY_STRENGTH * ((vx * KEY_X + vy * KEY_Y) / sqrt(vx * vx + vy * vy).coerceAtLeast(1e-9))
            val fill = FILL * (0.4 + 0.6 * vz)
            val inRing = edge(fromAxis - RING_INNER) * edge(RING_OUTER - fromAxis)
            val sector = ((around - BOX_START) % SECTOR + SECTOR) % SECTOR
            val inBox = edge(sector) * edge(BOX_WIDTH - sector)
            val lit = fill * key + inRing * inBox * BOX * key
            // The camera and the viewer's head, with a soft rim.
            val head = edge(HEAD_DEGREES - fromAxis)
            return lit + (HEAD - lit) * head
        }

        /** Soft edge over 2°: 0 outside, 1 inside. */
        private fun edge(degreesInside: Double): Double = (degreesInside / 2.0 + 0.5).coerceIn(0.0, 1.0)
    }
}

/**
 * [StudioLight.exact] for all directions as a table in octahedral layout: the sphere of directions is folded
 * onto a square, so every direction has a cell and neighbouring directions have neighbouring cells. The light is
 * fixed to the viewer, so one table serves every picture; looking up is a few additions and a bilinear blend.
 */
internal object StudioTable {
    const val SIZE = 512

    private val values: FloatArray by lazy {
        val table = FloatArray(SIZE * SIZE)
        IntStream.range(0, SIZE).parallel().forEach { row ->
            for (column in 0 until SIZE) {
                val u = column.toDouble() / (SIZE - 1) * 2.0 - 1.0
                val v = row.toDouble() / (SIZE - 1) * 2.0 - 1.0
                var x = u
                var y = v
                val z = 1.0 - abs(u) - abs(v)
                if (z < 0.0) {
                    x = (1.0 - abs(v)) * sign(u)
                    y = (1.0 - abs(u)) * sign(v)
                }
                val length = sqrt(x * x + y * y + z * z)
                table[row * SIZE + column] = StudioLight.exact(x / length, y / length, z / length).toFloat()
            }
        }
        table
    }

    /** Brightness in view direction ([vx], [vy], [vz]); the vector need not be normalised. */
    fun lookup(
        vx: Double,
        vy: Double,
        vz: Double,
    ): Double {
        val sum = abs(vx) + abs(vy) + abs(vz)
        if (sum <= 0.0) return 0.0
        var u = vx / sum
        var v = vy / sum
        if (vz < 0.0) {
            val fu = (1.0 - abs(v)) * sign(u)
            val fv = (1.0 - abs(u)) * sign(v)
            u = fu
            v = fv
        }
        val fx = (u * 0.5 + 0.5) * (SIZE - 1)
        val fy = (v * 0.5 + 0.5) * (SIZE - 1)
        val x0 = fx.toInt().coerceIn(0, SIZE - 2)
        val y0 = fy.toInt().coerceIn(0, SIZE - 2)
        val tx = (fx - x0).coerceIn(0.0, 1.0)
        val ty = (fy - y0).coerceIn(0.0, 1.0)
        val table = values
        val i = y0 * SIZE + x0
        val top = table[i] + (table[i + 1] - table[i]) * tx
        val bottom = table[i + SIZE] + (table[i + SIZE + 1] - table[i + SIZE]) * tx
        return top + (bottom - top) * ty
    }

    /** sign() that is +1 at 0, so that the fold stays defined on the axes. */
    private fun sign(value: Double): Double = if (value >= 0.0) 1.0 else -1.0
}
