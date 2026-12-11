package org.greengemcut.scan

import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoCheckTest {
    private fun syntheticPhoto(
        width: Int,
        height: Int,
    ): BufferedImage {
        val scene = SyntheticScene()
        val camera = SyntheticScene.phoneCamera(width, height)
        return scene.render(camera, SyntheticScene.poses(scene).first(), 1L)
    }

    private fun whiteImage(
        width: Int,
        height: Int,
    ): BufferedImage {
        val image = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
        val g = image.createGraphics()
        try {
            g.color = java.awt.Color.WHITE
            g.fillRect(0, 0, width, height)
        } finally {
            g.dispose()
        }
        return image
    }

    private fun downscale(
        image: BufferedImage,
        maxLongSide: Int,
    ): BufferedImage {
        val scale = maxLongSide.toDouble() / maxOf(image.width, image.height)
        val w = (image.width * scale).toInt()
        val h = (image.height * scale).toInt()
        val small = BufferedImage(w, h, BufferedImage.TYPE_3BYTE_BGR)
        val g: Graphics2D = small.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.drawImage(image, 0, 0, w, h, null)
        } finally {
            g.dispose()
        }
        return small
    }

    @Test
    fun `a usable photo of the sheet passes the check`() {
        val photo = syntheticPhoto(2000, 1500)

        val result = PhotoCheck.check(photo)

        assertTrue(result.usable, result.message)
        assertTrue(result.markers >= Calibration.MIN_MARKERS, "markers ${result.markers}")
        assertEquals("Bogen erkannt (${result.markers} Markierungen).", result.message)
    }

    @Test
    fun `a photo without the sheet is rejected with the needed marker count`() {
        val result = PhotoCheck.check(whiteImage(3000, 2000))

        assertFalse(result.usable)
        assertTrue(result.message.contains("mindestens ${Calibration.MIN_MARKERS}"), result.message)
    }

    @Test
    fun `a small photo is rejected as too small`() {
        val result = PhotoCheck.check(whiteImage(800, 600))

        assertFalse(result.usable)
        assertTrue(result.message.contains("zu klein (800 × 600 px)"), result.message)
    }

    @Test
    fun `runtime on a 4000x3000 phone photo`() {
        val photo = syntheticPhoto(4000, 3000)

        val start = System.nanoTime()
        val result = PhotoCheck.check(photo)
        val fullMs = (System.nanoTime() - start) / 1_000_000

        // Downscaling to a long side of 2000 px must not change the recognition.
        val small = downscale(photo, 2000)
        val smallResult = PhotoCheck.check(small)

        assertEquals(result.usable, smallResult.usable)
        assertEquals(result.markers, smallResult.markers)
        assertTrue(fullMs < 60_000, "check took $fullMs ms")
    }
}
