package org.greengemcut.viewer

import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GemImagesTest {
    private fun pixel(
        image: BufferedImage,
        x: Int,
        y: Int,
    ) = Color(image.getRGB(x, y))

    @Test
    fun `the stone is drawn in its colour on a white background`() {
        val image = GemImages.view(ReferenceCuts.brilliant, Camera.of(StandardView.CROWN), 300, 300)
        assertEquals(Color.WHITE, pixel(image, 3, 3))
        val center = pixel(image, 150, 150)
        assertTrue(center.green > center.red && center.green > center.blue, "emerald green expected, got $center")
    }

    @Test
    fun `the selected facet is highlighted`() {
        val gem = ReferenceCuts.brilliant
        val table = gem.facets.indexOfFirst { it.name == "T" }
        val image = BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.color = Color.WHITE
        g.fillRect(0, 0, 300, 300)
        val projection = GemProjection.of(gem, Camera.of(StandardView.CROWN), 300, 300)
        GemPainter.paint(g, gem, projection, GemStyle(), GemSelection(facet = table))
        g.dispose()
        val center = pixel(image, 150, 150)
        assertTrue(center.red > center.green && center.green > center.blue, "amber highlight expected, got $center")
    }

    @Test
    fun `the overview has four views`() {
        val image = GemImages.overview(ReferenceCuts.brilliant, tileSize = 200)
        assertEquals(400, image.width)
        assertEquals(400, image.height)
        // Every tile shows the stone in its middle.
        for ((x, y) in listOf(100 to 100, 300 to 100, 100 to 300, 300 to 300)) {
            assertTrue(pixel(image, x, y) != Color.WHITE, "tile at ($x, $y) is empty")
        }
    }
}
