package org.greengemcut.scan

import boofcv.alg.distort.brown.LensDistortionBrown
import boofcv.struct.calib.CameraPinholeBrown
import georegression.struct.point.Point2D_F64
import org.greengemcut.geometry.Vec3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CameraTest {
    private val brown =
        CameraPinholeBrown(2).apply {
            fsetK(1650.0, 1640.0, 0.5, 1003.0, 748.0, 2000, 1500)
            fsetRadial(-0.08, 0.03)
            fsetTangential(0.001, -0.0005)
        }
    private val camera = CameraModel.from(brown, 2000, 1500)

    @Test
    fun `projection agrees with BoofCV`() {
        val distort = LensDistortionBrown(brown).distort_F64(false, true)
        val expected = Point2D_F64()
        val pixel = DoubleArray(2)
        for (x in -5..5) {
            for (y in -4..4) {
                val nx = x * 0.06
                val ny = y * 0.06
                distort.compute(nx, ny, expected)
                assertTrue(camera.project(nx * 200, ny * 200, 200.0, pixel))
                assertEquals(expected.x, pixel[0], 1e-9)
                assertEquals(expected.y, pixel[1], 1e-9)
            }
        }
    }

    @Test
    fun `normalized coordinates invert the projection`() {
        val pixel = DoubleArray(2)
        val back = DoubleArray(2)
        for (u in 0..2000 step 250) {
            for (v in 0..1500 step 250) {
                camera.normalized(u.toDouble(), v.toDouble(), back)
                assertTrue(camera.project(back[0], back[1], 1.0, pixel))
                assertEquals(u.toDouble(), pixel[0], 1e-6)
                assertEquals(v.toDouble(), pixel[1], 1e-6)
            }
        }
    }

    @Test
    fun `rigid motions compose and invert`() {
        val a = SyntheticScene.lookAt(Vec3(100.0, -50.0, 80.0), Vec3(0.0, 0.0, 20.0), 0.2)
        val b = RigidMotion.fromAxes(Vec3(0.0, 1.0, 0.0), Vec3(-1.0, 0.0, 0.0), Vec3(0.0, 0.0, 1.0), Vec3(1.0, 2.0, 3.0))
        val p = Vec3(3.0, -7.0, 11.0)
        val composed = b.then(a).apply(p)
        val stepwise = a.apply(b.apply(p))
        assertEquals(0.0, composed.distanceTo(stepwise), 1e-9)
        assertEquals(0.0, a.inverse().apply(a.apply(p)).distanceTo(p), 1e-9)
    }
}
