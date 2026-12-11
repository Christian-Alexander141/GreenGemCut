package org.greengemcut.materials

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BodyColorTest {
    private val builtIn = MaterialDatabase.builtIn

    @Test
    fun `colours are read as hue with tone or as colour code`() {
        assertEquals(BodyColor.Named(Hue.VIOLET), BodyColor.parse("violet"))
        assertEquals(BodyColor.Named(Hue.BLUE, Tone.DARK), BodyColor.parse("blue dark"))
        assertEquals(BodyColor.Exact(0x7C42B8), BodyColor.parse("#7c42b8"))
        assertEquals(BodyColor.Exact(0x7C42B8), BodyColor.parse("\"#7C42B8\""))
        assertFailsWith<IllegalArgumentException> { BodyColor.parse("lila") }
        assertFailsWith<IllegalArgumentException> { BodyColor.parse("violet darker") }
        assertFailsWith<IllegalArgumentException> { BodyColor.parse("#7C42") }
        assertNull(BodyColor.parseHex("7C42B8"))
    }

    @Test
    fun `German names and Greencode spelling`() {
        assertEquals("dunkelviolett", BodyColor.Named(Hue.VIOLET, Tone.DARK).labelDe)
        assertEquals("hellblau", BodyColor.Named(Hue.BLUE, Tone.LIGHT).labelDe)
        assertEquals("grün", BodyColor.Named(Hue.GREEN).labelDe)
        // Colourless and black have no tone.
        assertEquals("farblos", BodyColor.Named(Hue.COLORLESS, Tone.DARK).labelDe)
        assertEquals("colorless", BodyColor.Named(Hue.COLORLESS, Tone.DARK).script)
        assertEquals("violet dark", BodyColor.Named(Hue.VIOLET, Tone.DARK).script)
        assertEquals("violet", BodyColor.Named(Hue.VIOLET).script)
        assertEquals("\"#7C42B8\"", BodyColor.Exact(0x7C42B8).script)
        for (hue in Hue.entries) {
            for (tone in Tone.entries) {
                val color = BodyColor.Named(hue, tone)
                assertEquals(color.rgb, BodyColor.parse(color.script).rgb, color.script)
            }
        }
    }

    @Test
    fun `light tones are lighter and dark tones darker`() {
        fun brightness(rgb: Int) = ((rgb shr 16) and 0xFF) + ((rgb shr 8) and 0xFF) + (rgb and 0xFF)
        for (hue in Hue.entries.filter { it.hasTone }) {
            val light = brightness(BodyColor.Named(hue, Tone.LIGHT).rgb)
            val medium = brightness(BodyColor.Named(hue, Tone.MEDIUM).rgb)
            val dark = brightness(BodyColor.Named(hue, Tone.DARK).rgb)
            assertTrue(light > medium && medium > dark, "${hue.id}: $light $medium $dark")
        }
    }

    @Test
    fun `varieties name their material and bring a typical colour`() {
        val amethyst = assertNotNull(builtIn.resolve("Amethyst"))
        assertEquals("quartz", amethyst.material.id)
        assertEquals("Amethyst", amethyst.variety?.nameDe)
        assertEquals("Amethyst (Quarz)", amethyst.labelDe)
        assertEquals(BodyColor.Named(Hue.VIOLET), amethyst.typicalColor)
        assertEquals("smoky-quartz", builtIn.resolve("smoky-quartz")?.id)
        assertEquals("Rauchquarz", builtIn.resolve("smoky-quartz")?.variety?.nameDe)

        val quartz = assertNotNull(builtIn.resolve("quartz"))
        assertNull(quartz.variety)
        assertEquals(BodyColor.Named(Hue.COLORLESS), quartz.typicalColor)
        // An alias is the material itself, not a variety.
        assertNull(builtIn.resolve("olivine")?.variety)
        assertTrue("amethyst" in builtIn.names)
    }

    @Test
    fun `every variety has a unique id and a colour`() {
        val ids = builtIn.materials.flatMap { it.varieties.map { v -> v.id } }
        assertEquals(ids.size, ids.toSet().size, "variety ids must be unique")
        assertTrue(ids.none { id -> builtIn.materials.any { it.id == id } }, "variety ids must differ from material ids")
        for (material in builtIn.materials) {
            for (variety in material.varieties) assertNotNull(variety.color, variety.id)
        }
        assertTrue(assertNotNull(builtIn.find("quartz")).varieties.size >= 5)
    }

    @Test
    fun `a material file with a wrong colour is rejected with the place of the error`() {
        val error =
            assertFailsWith<IllegalArgumentException> {
                MaterialDatabase.parse(
                    """
                    { "schemaVersion": 1, "materials": [ {
                      "id": "glass", "name": { "de": "Glas", "en": "Glass" },
                      "refractiveIndex": { "min": 1.5, "max": 1.5 }, "birefringence": 0, "dispersion": 0.01,
                      "hardnessMohs": 5.5, "density": 2.5, "cleavage": "none", "opticCharacter": "isotropic",
                      "varieties": [ { "id": "green-glass", "name": { "de": "Grünglas", "en": "Green glass" }, "color": "greenish" } ]
                    } ] }
                    """.trimIndent(),
                )
            }
        assertTrue(error.message!!.contains("green-glass") && error.message!!.contains("greenish"), error.message)
    }
}
