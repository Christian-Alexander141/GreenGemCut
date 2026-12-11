package org.greengemcut.scan

import org.greengemcut.geometry.Vec3
import org.greengemcut.rough.RoughFrame
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PhotoScanTest {
    private fun photos(
        scene: SyntheticScene,
        camera: CameraModel = SyntheticScene.phoneCamera(),
        poses: List<RigidMotion> = SyntheticScene.poses(scene),
    ): List<PhotoSource> =
        poses.mapIndexed { n, pose ->
            val image by lazy { scene.render(camera, pose, n.toLong()) }
            PhotoSource("foto-${n + 1}.png") { image }
        }

    /** Checks position and size of the scanned stone against the scene, within [tolerance] mm. */
    private fun assertMatches(
        scene: SyntheticScene,
        result: ScanResult,
        tolerance: Double,
    ) {
        val stone = result.stone
        assertEquals(RoughFrame.ON_DOP, stone.frame)
        val kitt = result.stoneToSheet.apply(Vec3(0.0, 0.0, 0.0))
        // Dop axis and Kittgrenze
        assertEquals(scene.dopX, kitt.x, tolerance, "Dop axis x")
        assertEquals(scene.dopY, kitt.y, tolerance, "Dop axis y")
        assertEquals(scene.shankTop + result.settings.waxLimit, kitt.z, 1.5 * tolerance, "Kittgrenze")
        assertTrue(result.dopTilt < 0.5, "Tilt ${result.dopTilt}")
        assertEquals(2 * scene.dopRadius, assertNotNull(result.dopDiameter), tolerance, "Dop diameter")
        // Size: the stone frame's x axis points to the arrow (sheet +y), its y axis to sheet -x
        val hull = stone.hull
        assertEquals(scene.halfExtentY, hull.maxAlong(Vec3(1.0, 0.0, 0.0)) + (kitt.y - scene.dopY), tolerance, "+x")
        assertEquals(scene.halfExtentY, -hull.minAlong(Vec3(1.0, 0.0, 0.0)) - (kitt.y - scene.dopY), tolerance, "-x")
        assertEquals(scene.halfExtentX, hull.maxAlong(Vec3(0.0, 1.0, 0.0)) - (kitt.x - scene.dopX), tolerance, "+y")
        assertEquals(scene.halfExtentX, -hull.minAlong(Vec3(0.0, 1.0, 0.0)) + (kitt.x - scene.dopX), tolerance, "-y")
        val top = kitt.z + hull.maxAlong(Vec3(0.0, 0.0, 1.0))
        assertEquals(scene.stoneCenter.z + scene.semiAxes.z, top, 1.5 * tolerance, "Top")
        // Volume above the Kittgrenze that was found
        val expected = scene.stoneVolumeAbove(kitt.z)
        assertTrue(abs(stone.volume / expected - 1) < 0.03, "Volume ${stone.volume} instead of $expected")
    }

    @Test
    fun `synthetic photos give the stone in its true size on the dop axis`() {
        val scene = SyntheticScene()
        val result = PhotoScan.scan(photos(scene), ScanSettings(name = "Test"))
        assertEquals(26, result.photos.count { it.used })
        assertTrue(result.reprojectionError < 0.3, "Reprojection error ${result.reprojectionError}")
        assertMatches(scene, result, 0.08)
        assertEquals("Test", result.stone.name)
        assertTrue(
            result.stone.info
                .getValue("Quelle")
                .contains("26 von 26"),
        )

        // Another Kittgrenze cuts the same model lower
        val lower = result.withWaxLimit(2.0)
        val kitt = lower.stoneToSheet.apply(Vec3(0.0, 0.0, 0.0))
        assertEquals(result.stoneToSheet.apply(Vec3(0.0, 0.0, -1.0)).z, kitt.z, 1e-9)
        assertTrue(lower.stone.volume > result.stone.volume)

        // The check image shows the outlines on the photo
        val photo = photos(scene).first().load()
        val check = assertNotNull(result.controlImage("foto-1.png", photo))
        assertEquals(photo.width, check.width)
    }

    @Test
    fun `a sheet printed smaller is corrected by the measured check line`() {
        val scene = SyntheticScene(semiAxes = Vec3(7.0, 3.6, 3.2), stoneTurn = -35.0, dopX = -1.2, dopY = 0.8, printScale = 0.97)
        val camera = SyntheticScene.phoneCamera(1600, 1200)
        val poses =
            SyntheticScene.poses(scene, listOf(Triple(12.0, 9, 190.0), Triple(58.0, 8, 190.0), Triple(80.0, 3, 200.0)))
        val result = PhotoScan.scan(photos(scene, camera, poses), ScanSettings(checkLineLength = 150.0 * 0.97, dopDiameter = 6.0))
        assertMatches(scene, result, 0.12)
        assertTrue(result.notes.any { it.contains("97,0 %") }, result.notes.toString())
    }

    @Test
    fun `something far thicker than a dop is rejected instead of measured`() {
        val up = Vec3(0.0, 0.0, 1.0)
        val dop = DopAxis(Vec3(0.0, 0.0, 22.0), up, 3.0, 28.0)
        assertEquals(dop, PhotoScan.plausibleDop(dop))
        // Like a hand holding the dop sideways into the picture: the "dop" would be 51 mm thick.
        val hand = DopAxis(Vec3(0.0, 0.0, 22.0), up, 25.4, 28.0)
        val error = assertFailsWith<ScanException> { PhotoScan.plausibleDop(hand) }
        assertTrue(error.message!!.contains("Kein Dop auf dem Kreuz erkannt"), error.message)
        assertTrue(error.message!!.contains("51 mm"), error.message)
    }

    @Test
    fun `photos without the sheet are rejected with a reason`() {
        val blank = (1..8).map { n -> PhotoSource("leer-$n.jpg") { BufferedImage(640, 480, BufferedImage.TYPE_3BYTE_BGR) } }
        val error = assertFailsWith<ScanException> { PhotoScan.scan(blank) }
        assertTrue(error.message!!.contains("Zu wenige brauchbare Fotos"), error.message)
    }
}
