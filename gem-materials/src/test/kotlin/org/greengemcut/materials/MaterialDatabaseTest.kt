package org.greengemcut.materials

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MaterialDatabaseTest {
    private val builtIn = MaterialDatabase.builtIn

    @Test
    fun `built-in database contains the common cutting materials`() {
        val ids = builtIn.materials.map { it.id }
        for (id in listOf(
            "quartz",
            "beryl",
            "corundum",
            "topaz",
            "tourmaline",
            "spinel",
            "peridot",
            "zircon",
            "diamond",
            "cubic-zirconia",
        )) {
            assertTrue(id in ids, "$id missing")
        }
        assertEquals(ids.size, ids.toSet().size, "ids must be unique")
    }

    @Test
    fun `materials are found by id and alias, ignoring case`() {
        assertEquals("quartz", builtIn.find("Quartz")?.id)
        assertEquals("quartz", builtIn.find("amethyst")?.id)
        assertEquals("beryl", builtIn.find("EMERALD")?.id)
        assertNull(builtIn.find("unobtainium"))
    }

    @Test
    fun `values are physically plausible`() {
        for (material in builtIn.materials) {
            assertTrue(material.refractiveIndex.min in 1.3..2.5, material.id)
            assertTrue(material.refractiveIndex.max >= material.refractiveIndex.min, material.id)
            assertTrue(material.density in 1.0..7.5, material.id)
            assertTrue(material.hardnessMohs in 1.0..10.0, material.id)
        }
    }

    @Test
    fun `critical angle and weight of quartz`() {
        val quartz = assertNotNull(builtIn.find("quartz"))
        // asin(1 / 1.544) = 40.37°
        assertEquals(40.366, quartz.criticalAngleDegrees, 0.001)
        // 1 cm³ quartz weighs 2.65 g = 13.25 ct
        assertEquals(13.25, quartz.caratWeight(1000.0), 1e-9)
    }

    @Test
    fun `own materials override built-in ones`() {
        val own =
            MaterialDatabase.parse(
                """
                {
                  "schemaVersion": 1,
                  "materials": [
                    {
                      "id": "quartz",
                      "name": { "de": "Bergkristall (Probe)", "en": "Rock crystal (sample)" },
                      "aliases": [],
                      "refractiveIndex": { "min": 1.5, "max": 1.6 },
                      "birefringence": 0.009,
                      "dispersion": 0.013,
                      "hardnessMohs": 7,
                      "density": 2.6,
                      "cleavage": "none",
                      "opticCharacter": "uniaxial"
                    }
                  ]
                }
                """.trimIndent(),
            )
        val database = builtIn.plus(own)
        assertEquals("Bergkristall (Probe)", database.find("quartz")?.nameDe)
        assertEquals(Cleavage.NONE, database.find("quartz")?.cleavage)
        assertEquals("beryl", database.find("beryl")?.id)
    }

    @Test
    fun `unknown schema version is rejected`() {
        assertFailsWith<IllegalArgumentException> { MaterialDatabase.parse("""{ "schemaVersion": 2, "materials": [] }""") }
    }

    @Test
    fun `missing fields are reported`() {
        val error =
            assertFailsWith<IllegalArgumentException> {
                MaterialDatabase.parse("""{ "schemaVersion": 1, "materials": [ { "id": "glass" } ] }""")
            }
        assertTrue(error.message!!.contains("glass"), error.message)
    }
}
