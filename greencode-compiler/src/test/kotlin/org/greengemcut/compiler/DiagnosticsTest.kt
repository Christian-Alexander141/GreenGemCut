package org.greengemcut.compiler

import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiagnosticsTest {
    /** A small valid stone; tests replace single lines to provoke one finding each. */
    private val base =
        """
        greencode 0.1
        stone "Probe" {
            material  quartz
            gear      96
            symmetry  8 mirror
            outline   round 10 mm
            girdle    0.2 mm
            pavilion {
                G1  angle 90.0  index 96  girdle
                P1  angle 43.0  index 96  center
            }
            crown {
                C1  angle 37.0  index 96  girdle
                T   table ratio 55 %
            }
        }
        """.trimIndent()

    private fun compile(text: String) = GreencodeCompiler.compile(SourceFile("probe.grcode", text))

    private fun variant(
        old: String,
        new: String,
    ): String {
        check(old in base) { "'$old' not in base script" }
        return base.replace(old, new)
    }

    private fun codes(text: String) = compile(text).diagnostics.map { it.code }

    @Test
    fun `base script is clean`() {
        val result = compile(base)
        assertEquals(emptyList(), result.diagnostics)
        assertNotNull(result.gem)
    }

    @Test
    fun `unknown material suggests the closest name`() {
        val result = compile(variant("material  quartz", "material  quarz"))
        val diagnostic = result.diagnostics.single()
        assertEquals("GC-E040", diagnostic.code)
        assertTrue("Meinten Sie 'quartz'?" in diagnostic.message, diagnostic.message)
        assertNull(result.gem)
    }

    @Test
    fun `undefined meet target suggests an existing facet`() {
        val result = compile(variant("C1  angle 37.0  index 96  girdle", "C1  angle 37.0  index 96  meet P1, G2"))
        val diagnostic = result.diagnostics.single()
        assertEquals("GC-E050", diagnostic.code)
        assertTrue("Meinten Sie 'G1'?" in diagnostic.message, diagnostic.message)
    }

    @Test
    fun `meet target defined later is an error`() {
        assertEquals(listOf("GC-E050"), codes(variant("P1  angle 43.0  index 96  center", "P1  angle 43.0  index 96  meet G1, C1")))
    }

    @Test
    fun `meet needs two different facets`() {
        assertEquals(listOf("GC-E051"), codes(variant("C1  angle 37.0  index 96  girdle", "C1  angle 37.0  index 96  meet G1")))
        assertEquals(listOf("GC-E049"), codes(variant("C1  angle 37.0  index 96  girdle", "C1  angle 37.0  index 96  meet C1, G1")))
    }

    @Test
    fun `symmetry must divide the gear`() {
        assertEquals(listOf("GC-E035"), codes(variant("symmetry  8 mirror", "symmetry  7 mirror")))
    }

    @Test
    fun `symmetry must fit the outline`() {
        assertEquals(listOf("GC-E038"), codes(variant("outline   round 10 mm", "outline   oval 12 x 9 mm")))
    }

    @Test
    fun `missing gear and outline are reported together with facet errors`() {
        val text =
            variant("gear      96\n", "")
                .replace("outline   round 10 mm\n", "")
                .replace("C1  angle 37.0  index 96  girdle", "C1  angle 37.0  index 96  meet P1, X9")
        assertEquals(listOf("GC-E032", "GC-E036", "GC-E050"), codes(text).sorted())
    }

    @Test
    fun `range checks on facet lines`() {
        assertEquals(listOf("GC-E043"), codes(variant("P1  angle 43.0", "P1  angle 95.0")))
        assertEquals(listOf("GC-E044"), codes(variant("P1  angle 43.0  index 96  center", "P1  angle 90.0  index 96  center")))
        assertEquals(listOf("GC-E045"), codes(variant("P1  angle 43.0  index 96", "P1  angle 43.0  index 97")))
        assertEquals(listOf("GC-E046"), codes(variant("G1  angle 90.0  index 96  girdle", "G1  angle 90.0  index 96  depth 0 mm")))
        assertEquals(listOf("GC-E052"), codes(variant("C1  angle 37.0  index 96  girdle", "C1  angle 37.0  index 96  level 0 mm")))
        assertEquals(listOf("GC-E048"), codes(variant("ratio 55 %", "ratio 120 %")))
    }

    @Test
    fun `names and tables`() {
        assertEquals(listOf("GC-E041"), codes(variant("C1  angle 37.0", "P1  angle 37.0")))
        assertEquals(listOf("GC-E042"), codes(variant("T   table ratio 55 %", "T   table ratio 55 %\n        T2  table ratio 50 %")))
        assertEquals(
            listOf("GC-E047"),
            codes(variant("P1  angle 43.0  index 96  center", "P1  angle 43.0  index 96  center\n        T0  table ratio 50 %")),
        )
    }

    @Test
    fun `duplicate stone property`() {
        assertEquals(listOf("GC-E031"), codes(variant("gear      96", "gear      96\n    gear      120")))
    }

    @Test
    fun `unsupported language version`() {
        assertEquals(listOf("GC-E030"), codes(base.replace("greencode 0.1", "greencode 0.2")))
    }

    @Test
    fun `missing material is only a warning`() {
        val result = compile(variant("material  quartz\n", ""))
        assertEquals(listOf("GC-W001"), result.diagnostics.map { it.code })
        assertEquals(Severity.WARNING, result.diagnostics.single().severity)
        val gem = assertNotNull(result.gem)
        assertNull(gem.measurements.caratWeight)
    }

    @Test
    fun `index already covered by symmetry is a warning`() {
        assertEquals(listOf("GC-W002"), codes(variant("G1  angle 90.0  index 96", "G1  angle 90.0  index 96, 48")))
    }

    @Test
    fun `geometric problems are reported at the facet line`() {
        // Pavilion and table never touch.
        val noContact = variant("T   table ratio 55 %", "T   table ratio 55 %\n        C2  angle 20.0  index 6  meet P1, T")
        assertEquals(listOf("GC-E060"), codes(noContact))

        // The same facets again remove nothing.
        val twice = variant("T   table ratio 55 %", "T   table ratio 55 %\n        C9  angle 37.0  index 96  girdle")
        assertEquals(listOf("GC-W010"), codes(twice))

        // Without crown the raw block stays.
        val noCrown = base.substringBefore("    crown {") + "}\n"
        assertEquals(listOf("GC-W012"), codes(noCrown))
    }

    @Test
    fun `syntax errors stop before the semantic checks`() {
        val result = compile(variant("gear      96", "gear      96.5\n    symmetry 7"))
        assertEquals(listOf("GC-E026"), result.diagnostics.map { it.code })
        assertNull(result.gem)
    }

    @Test
    fun `messages carry positions`() {
        val result = compile(variant("material  quartz", "material  quarz"))
        val position =
            result.source.position(
                result.diagnostics
                    .single()
                    .span!!
                    .start,
            )
        assertEquals(3, position.line)
    }
}
