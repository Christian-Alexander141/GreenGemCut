package org.greengemcut.viewer

import org.greengemcut.compiler.FacetKind
import org.greengemcut.materials.MaterialDatabase
import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RealisticRenderingTest {
    private val size = 160

    private fun alpha(
        image: BufferedImage,
        x: Int,
        y: Int,
    ) = image.getRGB(x, y) ushr 24

    @Test
    fun `the picture lies exactly where the drawing shows the stone`() {
        val gem = ReferenceCuts.brilliant
        for (camera in listOf(
            Camera.of(StandardView.CROWN),
            Camera.of(StandardView.SIDE),
            Camera(yawDegrees = 23.0, pitchDegrees = 41.0),
        )) {
            val image = assertNotNull(RealisticRendering.render(gem, camera, size, size, samples = 1))
            val projection = GemProjection.of(gem, camera, size, size)
            var mismatches = 0
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val drawn = projection.facetAt(x + 0.5, y + 0.5) != null
                    val rendered = alpha(image, x, y) > 0
                    if (drawn != rendered) mismatches++
                }
            }
            // Only edge pixels may differ.
            assertTrue(mismatches < size * 2, "$camera: $mismatches pixels differ")
        }
    }

    @Test
    fun `the stone shows the colour of its variety unless another is chosen`() {
        val amethyst = ReferenceCuts.brilliant.copy(variety = MaterialDatabase.builtIn.resolve("amethyst")!!.variety)
        val violet = average(assertNotNull(RealisticRendering.render(amethyst, Camera.of(StandardView.CROWN), size, size)))
        assertTrue(violet.blue > violet.green && violet.red > violet.green, "violet expected, got $violet")

        val green =
            average(
                assertNotNull(
                    RealisticRendering.render(amethyst, Camera.of(StandardView.CROWN), size, size, GemStyle(color = GemColor.EMERALD)),
                ),
            )
        assertTrue(green.green > green.red && green.green > green.blue, "green expected, got $green")
    }

    @Test
    fun `open stones are not rendered`() {
        val closed = ReferenceCuts.brilliant
        assertTrue(RealisticRendering.canRender(closed))
        val open = closed.copy(facets = closed.facets.mapIndexed { i, f -> if (i == 0) f.copy(kind = FacetKind.RAW) else f })
        assertFalse(RealisticRendering.canRender(open))
        assertNull(RealisticRendering.render(open, Camera(), size, size))
    }

    @Test
    fun `the view renders the realistic picture in the background`() {
        val view = GemView()
        view.setSize(size, size)
        view.model = ReferenceCuts.brilliant
        view.realistic = true
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val deadline = System.currentTimeMillis() + 20_000
        while (!view.realisticPictureReady && System.currentTimeMillis() < deadline) {
            val g = image.createGraphics()
            view.paint(g)
            g.dispose()
            javax.swing.SwingUtilities.invokeAndWait { }
            Thread.sleep(20)
        }
        assertTrue(view.realisticPictureReady, "picture not ready in time")
        assertEquals(ReferenceCuts.brilliant, view.model)
    }

    private fun average(image: BufferedImage): Color {
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val argb = image.getRGB(x, y)
                if (argb ushr 24 < 255) continue
                r += (argb shr 16) and 0xFF
                g += (argb shr 8) and 0xFF
                b += argb and 0xFF
                n++
            }
        }
        return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }
}
