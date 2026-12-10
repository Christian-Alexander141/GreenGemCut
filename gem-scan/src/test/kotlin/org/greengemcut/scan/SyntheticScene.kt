package org.greengemcut.scan

import org.greengemcut.geometry.Vec3
import java.awt.image.BufferedImage
import java.util.Random
import java.util.stream.IntStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A scene as in the photo instructions, for tests: the scan sheet on a bright table, a stand in the middle, a dop
 * standing on it, wax at its end and an ellipsoid as rough stone. Rendered by ray casting with a known camera.
 */
internal class SyntheticScene(
    /** Semi-axes of the stone before turning it about z by [stoneTurn] degrees. */
    val semiAxes: Vec3 = Vec3(6.0, 4.5, 4.0),
    val stoneTurn: Double = 20.0,
    /** Where the dop axis meets the sheet. */
    val dopX: Double = 0.6,
    val dopY: Double = -0.4,
    val dopRadius: Double = 3.0,
    val standHalf: Double = 12.0,
    val standHeight: Double = 22.0,
    /** Height of the end of the dop above the sheet. */
    val dopTop: Double = 50.0,
    val waxRadius: Double = 3.9,
    /** The wax runs down the dop as a cone this long. */
    val waxBelow: Double = 2.0,
    val waxAbove: Double = 0.6,
    /** How far the stone sinks into the wax. */
    val sink: Double = 0.4,
    val printScale: Double = 1.0,
) {
    val stoneCenter = Vec3(dopX, dopY, dopTop + semiAxes.z - sink)
    private val pixelsPerMm = 8.0
    private val sheet = ScanSheet.raster(pixelsPerMm, withText = false)
    private val sheetPixels =
        ByteArray(
            sheet.width * sheet.height,
        ).also { sheet.raster.getDataElements(0, 0, sheet.width, sheet.height, it) }
    private val cosTurn = cos(Math.toRadians(stoneTurn))
    private val sinTurn = sin(Math.toRadians(stoneTurn))
    private val light = Vec3(0.3, -0.4, 1.0).normalized()

    /** Height of the end of the bare dop shank: where the wax begins. */
    val shankTop: Double get() = dopTop - waxBelow

    /** Volume of the stone above the height [z]. */
    fun stoneVolumeAbove(z: Double): Double {
        val c = semiAxes.z
        val h0 = (z - stoneCenter.z).coerceIn(-c, c)
        return PI * semiAxes.x * semiAxes.y * ((c - h0) - (c * c * c - h0 * h0 * h0) / (3 * c * c))
    }

    /** Half extents of the stone along the sheet's x and y axes. */
    val halfExtentX: Double get() = sqrt(semiAxes.x.pow(2) * cosTurn * cosTurn + semiAxes.y.pow(2) * sinTurn * sinTurn)
    val halfExtentY: Double get() = sqrt(semiAxes.x.pow(2) * sinTurn * sinTurn + semiAxes.y.pow(2) * cosTurn * cosTurn)

    fun render(
        camera: CameraModel,
        pose: RigidMotion,
        seed: Long,
    ): BufferedImage {
        val image = BufferedImage(camera.width, camera.height, BufferedImage.TYPE_3BYTE_BGR)
        val inverse = pose.inverse()
        val eye = inverse.translation
        val rows = arrayOfNulls<IntArray>(camera.height)
        IntStream.range(0, camera.height).parallel().forEach { v ->
            val random = Random(seed * 100_003 + v)
            val row = IntArray(camera.width)
            val ray = DoubleArray(2)
            val colour = DoubleArray(3)
            for (u in 0 until camera.width) {
                var r = 0.0
                var g = 0.0
                var b = 0.0
                for (s in 0 until 4) {
                    camera.normalized(u + 0.25 + 0.5 * (s % 2), v + 0.25 + 0.5 * (s / 2), ray)
                    val direction = inverse.rotate(Vec3(ray[0], ray[1], 1.0)).normalized()
                    trace(eye, direction, colour)
                    r += colour[0]
                    g += colour[1]
                    b += colour[2]
                }

                fun channel(value: Double) = ((value / 4 + random.nextGaussian() * 0.006) * 255).roundToInt().coerceIn(0, 255)
                row[u] = (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
            }
            rows[v] = row
        }
        for (v in 0 until camera.height) image.setRGB(0, v, camera.width, 1, rows[v], 0, camera.width)
        return image
    }

    private fun trace(
        o: Vec3,
        d: Vec3,
        out: DoubleArray,
    ) {
        var best = Double.POSITIVE_INFINITY
        var kind = 0
        var normal = Vec3(0.0, 0.0, 1.0)
        // Stone: ellipsoid turned about z
        run {
            val px = o.x - stoneCenter.x
            val py = o.y - stoneCenter.y
            val pz = o.z - stoneCenter.z
            val lx = (cosTurn * px + sinTurn * py) / semiAxes.x
            val ly = (-sinTurn * px + cosTurn * py) / semiAxes.y
            val lz = pz / semiAxes.z
            val dx = (cosTurn * d.x + sinTurn * d.y) / semiAxes.x
            val dy = (-sinTurn * d.x + cosTurn * d.y) / semiAxes.y
            val dz = d.z / semiAxes.z
            val a = dx * dx + dy * dy + dz * dz
            val b = 2 * (lx * dx + ly * dy + lz * dz)
            val c = lx * lx + ly * ly + lz * lz - 1
            val disc = b * b - 4 * a * c
            if (disc >= 0) {
                val t = (-b - sqrt(disc)) / (2 * a)
                if (t > 0 && t < best) {
                    best = t
                    kind = 1
                    val hx = lx + t * dx
                    val hy = ly + t * dy
                    val hz = lz + t * dz
                    val gx = hx / semiAxes.x
                    val gy = hy / semiAxes.y
                    normal = Vec3(cosTurn * gx - sinTurn * gy, sinTurn * gx + cosTurn * gy, hz / semiAxes.z).normalized()
                }
            }
        }

        // Dop and wax: vertical cylinders
        fun cylinder(
            radius: Double,
            z0: Double,
            z1: Double,
            id: Int,
        ) {
            val px = o.x - dopX
            val py = o.y - dopY
            val a = d.x * d.x + d.y * d.y
            if (a < 1e-12) return
            val b = 2 * (px * d.x + py * d.y)
            val c = px * px + py * py - radius * radius
            val disc = b * b - 4 * a * c
            if (disc < 0) return
            val t = (-b - sqrt(disc)) / (2 * a)
            val z = o.z + t * d.z
            if (t > 0 && t < best && z in z0..z1) {
                best = t
                kind = id
                normal = Vec3(px + t * d.x, py + t * d.y, 0.0).normalized()
            }
        }
        cylinder(dopRadius, standHeight, dopTop, 2)
        cylinder(waxRadius, dopTop, dopTop + waxAbove, 3)
        // Wax cone from the dop surface up to the full wax radius
        run {
            val z0 = dopTop - waxBelow
            val slope = (waxRadius - dopRadius) / waxBelow
            val base = dopRadius - slope * z0
            val px = o.x - dopX
            val py = o.y - dopY
            val q = base + slope * o.z
            val a = d.x * d.x + d.y * d.y - slope * slope * d.z * d.z
            val b = 2 * (px * d.x + py * d.y - slope * d.z * q)
            val c = px * px + py * py - q * q
            val disc = b * b - 4 * a * c
            if (disc < 0 || abs(a) < 1e-12) return@run
            for (sign in listOf(-1.0, 1.0)) {
                val t = (-b + sign * sqrt(disc)) / (2 * a)
                val z = o.z + t * d.z
                if (t > 0 && t < best && z in z0..dopTop) {
                    val x = px + t * d.x
                    val y = py + t * d.y
                    val r = sqrt(x * x + y * y)
                    best = t
                    kind = 3
                    normal = Vec3(x / r, y / r, -slope).normalized()
                    break
                }
            }
        }
        // Top of the wax
        if (abs(d.z) > 1e-12) {
            val t = (dopTop + waxAbove - o.z) / d.z
            if (t > 0 && t < best) {
                val x = o.x + t * d.x - dopX
                val y = o.y + t * d.y - dopY
                if (x * x + y * y <= waxRadius * waxRadius) {
                    best = t
                    kind = 3
                    normal = Vec3(0.0, 0.0, 1.0)
                }
            }
        }
        // Stand: box
        run {
            val lo = doubleArrayOf(-standHalf, -standHalf, 0.0)
            val hi = doubleArrayOf(standHalf, standHalf, standHeight)
            val oo = doubleArrayOf(o.x, o.y, o.z)
            val dd = doubleArrayOf(d.x, d.y, d.z)
            var tNear = Double.NEGATIVE_INFINITY
            var tFar = Double.POSITIVE_INFINITY
            var axis = 0
            for (i in 0..2) {
                if (abs(dd[i]) < 1e-12) {
                    if (oo[i] < lo[i] || oo[i] > hi[i]) return@run
                    continue
                }
                var t1 = (lo[i] - oo[i]) / dd[i]
                var t2 = (hi[i] - oo[i]) / dd[i]
                if (t1 > t2) t1 = t2.also { t2 = t1 }
                if (t1 > tNear) {
                    tNear = t1
                    axis = i
                }
                tFar = min(tFar, t2)
            }
            if (tNear <= tFar && tNear > 0 && tNear < best) {
                best = tNear
                kind = 4
                normal = Vec3(if (axis == 0) -d.x else 0.0, if (axis == 1) -d.y else 0.0, if (axis == 2) -d.z else 0.0).normalized()
            }
        }
        // Sheet and table at z = 0
        if (best == Double.POSITIVE_INFINITY && d.z < 0) {
            val t = -o.z / d.z
            val x = o.x + t * d.x
            val y = o.y + t * d.y
            val px = (ScanSheet.CENTER_X + x / printScale) * pixelsPerMm
            val py = (ScanSheet.PAGE_HEIGHT - ScanSheet.CENTER_Y - y / printScale) * pixelsPerMm
            val paper =
                if (px >= 0 && py >= 0 && px < sheet.width - 1 && py < sheet.height - 1) {
                    bilinear(px - 0.5, py - 0.5)
                } else {
                    0.97
                }
            val shade = 0.9 + 0.05 * (y / 150.0).coerceIn(-1.0, 1.0)
            val value = 0.05 + paper * 0.85 * shade
            out[0] = value
            out[1] = value
            out[2] = value * 0.98
            return
        }
        val diffuse = max(0.0, normal dot light)
        when (kind) {
            0 -> {
                out[0] = 0.92
                out[1] = 0.92
                out[2] = 0.93
            }
            1 -> {
                val reflect = d - normal * (2 * (d dot normal))
                val specular = max(0.0, reflect dot light).pow(30) * 0.5
                val f = 0.3 + 0.7 * diffuse
                out[0] = 0.22 * f + specular
                out[1] = 0.48 * f + specular
                out[2] = 0.30 * f + specular
            }
            2 -> {
                val f = 0.45 + 0.35 * diffuse
                out[0] = 0.55 * f
                out[1] = 0.56 * f
                out[2] = 0.58 * f
            }
            3 -> {
                val f = 0.4 + 0.6 * diffuse
                out[0] = 0.42 * f
                out[1] = 0.16 * f
                out[2] = 0.12 * f
            }
            else -> {
                val f = 0.45 + 0.55 * diffuse
                out[0] = 0.55 * f
                out[1] = 0.42 * f
                out[2] = 0.28 * f
            }
        }
    }

    private fun bilinear(
        x: Double,
        y: Double,
    ): Double {
        val ix = x.toInt().coerceIn(0, sheet.width - 2)
        val iy = y.toInt().coerceIn(0, sheet.height - 2)
        val tx = (x - ix).coerceIn(0.0, 1.0)
        val ty = (y - iy).coerceIn(0.0, 1.0)

        fun at(
            i: Int,
            j: Int,
        ) = (sheetPixels[j * sheet.width + i].toInt() and 0xff) / 255.0
        val top = at(ix, iy) * (1 - tx) + at(ix + 1, iy) * tx
        val bottom = at(ix, iy + 1) * (1 - tx) + at(ix + 1, iy + 1) * tx
        return top * (1 - ty) + bottom * ty
    }

    companion object {
        /** A camera like a phone's main camera, scaled down to [width] × [height] pixels. */
        fun phoneCamera(
            width: Int = 2000,
            height: Int = 1500,
        ) = CameraModel(width, height, 0.85 * width, 0.85 * width, 0.0, width / 2.0 + 7, height / 2.0 - 5, doubleArrayOf(-0.07, 0.025))

        /**
         * Camera positions in rings around the stone as in the instructions: elevation in degrees, number of photos,
         * distance in mm from the stone. Each camera looks at a point on the dop axis below the stone.
         */
        fun poses(
            scene: SyntheticScene,
            rings: List<Triple<Double, Int, Double>> = listOf(Triple(12.0, 12, 210.0), Triple(55.0, 10, 210.0), Triple(78.0, 4, 220.0)),
        ): List<RigidMotion> =
            buildList {
                rings.forEachIndexed { ring, (elevation, count, distance) ->
                    for (n in 0 until count) {
                        val azimuth = 2 * PI * (n + 0.37 * ring) / count
                        val e = Math.toRadians(elevation)
                        val stone = scene.stoneCenter
                        val eye =
                            Vec3(
                                stone.x + distance * cos(e) * cos(azimuth),
                                stone.y + distance * cos(e) * sin(azimuth),
                                stone.z + distance * sin(e),
                            )
                        val target = Vec3(scene.dopX, scene.dopY, stone.z * (0.55 + 0.25 * ring / 2.0))
                        val roll = Math.toRadians(7.0 * sin(3.1 * n + ring))
                        add(lookAt(eye, target, roll))
                    }
                }
            }

        fun lookAt(
            eye: Vec3,
            target: Vec3,
            roll: Double,
        ): RigidMotion {
            val forward = (target - eye).normalized()
            var right = (forward cross Vec3(0.0, 0.0, 1.0)).normalized()
            var down = forward cross right
            val c = cos(roll)
            val s = sin(roll)
            val r2 = right * c + down * s
            val d2 = down * c - right * s
            right = r2
            down = d2
            val rotation = doubleArrayOf(right.x, right.y, right.z, down.x, down.y, down.z, forward.x, forward.y, forward.z)
            val motion = RigidMotion(rotation, Vec3(0.0, 0.0, 0.0))
            return RigidMotion(rotation, -motion.apply(eye))
        }
    }
}
