package org.greengemcut.viewer

import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.MaterialDatabase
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
    fun `the stone is drawn in the colour chosen in the view on a white background`() {
        val image = GemImages.view(ReferenceCuts.brilliant, Camera.of(StandardView.CROWN), 300, 300, GemStyle(color = GemColor.EMERALD))
        assertEquals(Color.WHITE, pixel(image, 3, 3))
        val center = pixel(image, 150, 150)
        assertTrue(center.green > center.red && center.green > center.blue, "emerald green expected, got $center")
    }

    @Test
    fun `without a chosen colour the stone shows the colour of its script, variety or material`() {
        val amethyst = ReferenceCuts.brilliant.copy(variety = MaterialDatabase.builtIn.resolve("amethyst")!!.variety)
        val violet = pixel(GemImages.view(amethyst, Camera.of(StandardView.CROWN), 300, 300), 150, 150)
        assertTrue(violet.blue > violet.green && violet.red > violet.green, "violet expected, got $violet")

        val blue = ReferenceCuts.brilliant.copy(color = BodyColor.Named(Hue.BLUE))
        val center = pixel(GemImages.view(blue, Camera.of(StandardView.CROWN), 300, 300), 150, 150)
        assertTrue(center.blue > center.red && center.blue > center.green, "blue expected, got $center")

        // Plain quartz is colourless: drawn light grey-blue.
        val quartz = pixel(GemImages.view(ReferenceCuts.brilliant, Camera.of(StandardView.CROWN), 300, 300), 150, 150)
        assertTrue(quartz.blue >= quartz.red && quartz.red > 100, "light grey-blue expected, got $quartz")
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
