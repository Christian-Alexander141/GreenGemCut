package org.greengemcut.scan

import boofcv.struct.calib.CameraPinholeBrown
import georegression.struct.se.Se3_F64
import org.greengemcut.geometry.Vec3
import kotlin.math.max

/**
 * A rotation followed by a translation: `p' = R·p + t`. [rotation] holds R row by row.
 */
class RigidMotion(
    val rotation: DoubleArray,
    val translation: Vec3,
) {
    init {
        require(rotation.size == 9) { "Rotation needs 9 entries" }
    }

    fun apply(p: Vec3): Vec3 {
        val r = rotation
        return Vec3(
            r[0] * p.x + r[1] * p.y + r[2] * p.z + translation.x,
            r[3] * p.x + r[4] * p.y + r[5] * p.z + translation.y,
            r[6] * p.x + r[7] * p.y + r[8] * p.z + translation.z,
        )
    }

    /** Only the rotation, for directions. */
    fun rotate(v: Vec3): Vec3 {
        val r = rotation
        return Vec3(r[0] * v.x + r[1] * v.y + r[2] * v.z, r[3] * v.x + r[4] * v.y + r[5] * v.z, r[6] * v.x + r[7] * v.y + r[8] * v.z)
    }

    /** First this motion, then [next]. */
    fun then(next: RigidMotion): RigidMotion {
        val a = next.rotation
        val b = rotation
        val r = DoubleArray(9)
        for (i in 0..2) {
            for (j in 0..2) r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j]
        }
        return RigidMotion(r, next.apply(translation))
    }

    fun inverse(): RigidMotion {
        val r = rotation
        val transposed = doubleArrayOf(r[0], r[3], r[6], r[1], r[4], r[7], r[2], r[5], r[8])
        val back = RigidMotion(transposed, Vec3(0.0, 0.0, 0.0))
        return RigidMotion(transposed, -back.apply(translation))
    }

    companion object {
        val IDENTITY = RigidMotion(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0), Vec3(0.0, 0.0, 0.0))

        /** The motion that maps (1,0,0), (0,1,0), (0,0,1) to [x], [y], [z] and the origin to [origin]. */
        fun fromAxes(
            x: Vec3,
            y: Vec3,
            z: Vec3,
            origin: Vec3,
        ) = RigidMotion(doubleArrayOf(x.x, y.x, z.x, x.y, y.y, z.y, x.z, y.z, z.z), origin)

        internal fun from(se: Se3_F64): RigidMotion {
            val r = se.R
            val rotation = DoubleArray(9) { r.get(it / 3, it % 3) }
            return RigidMotion(rotation, Vec3(se.T.x, se.T.y, se.T.z))
        }
    }
}

/**
 * Pinhole camera with radial and tangential lens distortion (Brown model, as calibrated by BoofCV) for photos of
 * [width] × [height] pixels. Camera frame: x to the right, y down, z forward. Pixel coordinates: pixel (i, j)
 * covers [i, i + 1) × [j, j + 1).
 */
class CameraModel(
    val width: Int,
    val height: Int,
    val fx: Double,
    val fy: Double,
    val skew: Double,
    val cx: Double,
    val cy: Double,
    val radial: DoubleArray = DoubleArray(0),
    val t1: Double = 0.0,
    val t2: Double = 0.0,
) {
    /**
     * Points further from the optical axis than the image corners (plus a margin) are not projected: there the
     * distortion polynomial is not valid any more and may fold back into the image.
     */
    private val maxRadius2: Double

    init {
        var largest = 0.0
        val ray = DoubleArray(2)
        for ((u, v) in listOf(0.0 to 0.0, width.toDouble() to 0.0, 0.0 to height.toDouble(), width.toDouble() to height.toDouble())) {
            normalized(u, v, ray)
            largest = max(largest, ray[0] * ray[0] + ray[1] * ray[1])
        }
        maxRadius2 = largest * 1.3 * 1.3
    }

    /** The larger focal length in pixels. */
    val focal: Double get() = max(fx, fy)

    /**
     * Pixel position of the camera-frame point (x, y, z), written to [out]. False if the point is behind the camera
     * or far outside the field of view.
     */
    fun project(
        x: Double,
        y: Double,
        z: Double,
        out: DoubleArray,
    ): Boolean {
        if (z <= 1e-9) return false
        val nx = x / z
        val ny = y / z
        val r2 = nx * nx + ny * ny
        if (r2 > maxRadius2) return false
        var sum = 0.0
        var power = r2
        for (k in radial) {
            sum += k * power
            power *= r2
        }
        val dx = nx * (1 + sum) + 2 * t1 * nx * ny + t2 * (r2 + 2 * nx * nx)
        val dy = ny * (1 + sum) + t1 * (r2 + 2 * ny * ny) + 2 * t2 * nx * ny
        out[0] = fx * dx + skew * dy + cx
        out[1] = fy * dy + cy
        return true
    }

    /** Undistorted normalized image coordinates (x/z, y/z) of the pixel position (u, v), written to [out]. */
    fun normalized(
        u: Double,
        v: Double,
        out: DoubleArray,
    ) {
        val dy = (v - cy) / fy
        val dx = (u - cx - skew * dy) / fx
        var x = dx
        var y = dy
        repeat(30) {
            val r2 = x * x + y * y
            var sum = 0.0
            var power = r2
            for (k in radial) {
                sum += k * power
                power *= r2
            }
            val tx = 2 * t1 * x * y + t2 * (r2 + 2 * x * x)
            val ty = t1 * (r2 + 2 * y * y) + 2 * t2 * x * y
            x = (dx - tx) / (1 + sum)
            y = (dy - ty) / (1 + sum)
        }
        out[0] = x
        out[1] = y
    }

    fun inside(
        u: Double,
        v: Double,
    ) = u >= 0 && v >= 0 && u < width && v < height

    companion object {
        internal fun from(
            brown: CameraPinholeBrown,
            width: Int,
            height: Int,
        ): CameraModel =
            CameraModel(
                width,
                height,
                brown.fx,
                brown.fy,
                brown.skew,
                brown.cx,
                brown.cy,
                brown.radial?.copyOf() ?: DoubleArray(0),
                brown.t1,
                brown.t2,
            )
    }
}

/** A photo whose camera and position are known: [pose] maps sheet coordinates (mm) to camera coordinates. */
class CalibratedPhoto(
    val name: String,
    val camera: CameraModel,
    val pose: RigidMotion,
    /** Mean distance in pixels between the detected marker corners and the corners computed from the calibration. */
    val reprojectionError: Double,
    val markerCount: Int,
) {
    /** Where the camera was, in sheet coordinates. */
    val position: Vec3 get() = pose.inverse().translation

    /** Pixel position of the sheet point [p]; null if it cannot be seen. */
    fun project(p: Vec3): DoubleArray? {
        val c = pose.apply(p)
        val out = DoubleArray(2)
        return if (camera.project(c.x, c.y, c.z, out)) out else null
    }
}
