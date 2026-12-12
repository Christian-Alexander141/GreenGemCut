package org.greengemcut.compiler.export

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ExportsTest {
    private val gem =
        assertNotNull(
            GreencodeCompiler
                .compile(
                    SourceFile(
                        "export.grcode",
                        """
                        greencode 0.1
                        stone "Probe </script> \"Test\"" {
                            material quartz
                            gear 96
                            symmetry 8 mirror
                            outline round 10 mm
                            pavilion {
                                G1 angle 90 index 96 girdle
                                P1 angle 43 index 96 center
                            }
                            crown {
                                C1 angle 37 index 96 girdle
                                T table ratio 55 %
                            }
                        }
                        """.trimIndent(),
                    ),
                ).gem,
        )

    @Test
    fun `obj shares corners between facets and describes a closed body`() {
        val lines = ObjExport.write(gem).lines()
        val vertices = lines.count { it.startsWith("v ") }
        val faces = lines.filter { it.startsWith("f ") }
        val edges = faces.sumOf { it.split(' ').size - 1 } / 2
        assertEquals(gem.facets.size, faces.size)
        // Euler: V − E + F = 2 only holds if facets share their corners.
        assertEquals(2, vertices - edges + faces.size)
    }

    @Test
    fun `stl is a closed list of triangles`() {
        val stl = StlExport.write(gem)
        assertTrue(stl.startsWith("solid "))
        assertTrue(stl.trimEnd().endsWith("endsolid ${stl.lineSequence().first().removePrefix("solid ")}"))
        val triangles = gem.facets.sumOf { it.vertices.size - 2 }
        assertEquals(triangles, Regex("facet normal").findAll(stl).count())
        assertEquals(triangles * 3, Regex("vertex ").findAll(stl).count())
    }

    @Test
    fun `json has format, measurements and all facets and is safe inside html`() {
        val json = JsonExport.write(gem)
        assertTrue(json.contains("\"format\": \"greengemcut-gem\""))
        assertTrue(json.contains("\"version\": 1"))
        assertTrue(json.contains("\"facetCount\": 25"))
        // Plain quartz: no variety, its typical colour.
        assertTrue(json.contains("\"variety\": null"), json)
        assertTrue(
            json.contains("\"color\": { \"rgb\": \"#F2F5F8\", \"name\": \"farblos\", \"nameEn\": \"colorless\", \"fromScript\": false }"),
            json,
        )
        // German names stay in "name", the English name is added as "nameEn" (the format stays version 1).
        assertTrue(json.contains("\"material\": { \"id\": \"quartz\", \"name\": \"Quarz\", \"nameEn\": \"Quartz\""), json)
        assertEquals(25, Regex("\"kind\": ").findAll(json).count())
        assertFalse(json.contains("</script>"), "'<' must be escaped")
        assertTrue(json.contains("\\u003c/script> \\\"Test\\\""))
        // Numbers use a decimal point regardless of the system locale.
        assertFalse(Regex("\\d,\\d").containsMatchIn(json.substringAfter("\"measurements\"").substringBefore("\"facets\"")))
    }

    @Test
    fun `json marks frosted facets and omits the field for polished ones`() {
        val frostedScript =
            """
            greencode 0.1
            stone "Matt" {
                material quartz
                gear 96
                symmetry 8 mirror
                outline round 10 mm
                pavilion {
                    G1 angle 90 index 96 girdle frosted
                    P1 angle 43 index 96 center
                }
                crown {
                    C1 angle 37 index 96 girdle
                    T table ratio 55 %
                }
            }
            """.trimIndent()
        val frostedGem = assertNotNull(GreencodeCompiler.compile(SourceFile("matt.grcode", frostedScript)).gem)
        val json = JsonExport.write(frostedGem)
        assertEquals(frostedGem.facets.count { it.frosted }, Regex("\\\"frosted\\\": true").findAll(json).count())
        assertEquals(8, Regex("\\\"frosted\\\": true").findAll(json).count())
        // Polished stones do not get the field at all; the format stays version 1.
        assertFalse(JsonExport.write(gem).contains("frosted"))
        assertTrue(json.contains("\"version\": 1"))
    }

    @Test
    fun `summary lists the main figures in German`() {
        val summary = Summary.write(gem)
        assertTrue(summary.contains("Facetten:        25 (Pavillon 8, Rondiste 8, Krone 8, Tafel 1)"), summary)
        assertTrue(summary.contains("ct"), summary)
        assertTrue(summary.contains(" mm (17,0 %)"), summary)
    }
}

/** Design metadata in the JSON export: `designer`, `date` (as written) and `notes` (list), each omitted when absent. */
class JsonDesignTest {
    private val script =
        """
        greencode 0.1
        stone "Probe" {
            material quartz
            gear 96
            symmetry 8 mirror
            outline round 10 mm
            designer "Alex Schmitt"
            date "2026-12"
            notes "Eins"
            notes "Zwei"
            pavilion {
                G1 angle 90 index 96 girdle
                P1 angle 43 index 96 center
            }
            crown {
                C1 angle 37 index 96 girdle
                T table ratio 55 %
            }
        }
        """.trimIndent()

    private fun gem(text: String = script) = assertNotNull(GreencodeCompiler.compile(SourceFile("probe.grcode", text)).gem)

    @Test
    fun `json contains designer date and notes and stays version 1`() {
        val json = JsonExport.write(gem())
        assertTrue(json.contains("\"designer\": \"Alex Schmitt\",\n"), json.lineSequence().take(8).joinToString("\n"))
        assertTrue(json.contains("\"date\": \"2026-12\",\n"), json)
        assertTrue(json.contains("\"notes\": [\"Eins\", \"Zwei\"],\n"), json)
        assertTrue(json.contains("\"version\": 1"), json)
    }

    @Test
    fun `json without design metadata omits the fields`() {
        val withoutDesign = script.lineSequence().filterNot { "designer" in it || "date " in it || "notes " in it }.joinToString("\n")
        val plain = gem(withoutDesign)
        val json = JsonExport.write(plain)
        assertFalse(json.contains("designer"), json)
        assertFalse(json.contains("\"date\""), json)
        assertFalse(json.contains("notes"), json)
    }
}
