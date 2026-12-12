package org.greengemcut.compiler

import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.Tone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    fun `duplicate designer is GC-E031 but several notes lines are fine`() {
        assertEquals(
            listOf("GC-E031"),
            codes(variant("gear      96", "gear      96\n    designer \"A\"\n    designer \"B\"")),
        )
        val result = compile(variant("gear      96", "gear      96\n    notes \"Eins\"\n    notes \"Zwei\""))
        assertEquals(emptyList(), result.diagnostics)
        assertEquals(listOf("Eins", "Zwei"), assertNotNull(result.gem).design.notes)
    }

    @Test
    fun `design date must be YYYY, YYYY-MM or a real YYYY-MM-DD`() {
        for (invalid in listOf("2026-13-01", "12.12.2026", "26", "2026-02-30", "2026-1-1")) {
            assertEquals(listOf("GC-E056"), codes(variant("gear      96", "gear      96\n    date \"$invalid\"")), invalid)
        }
        for (valid in listOf("2026", "2026-02", "2026-12-12", "2024-02-29")) {
            assertEquals(emptyList(), codes(variant("gear      96", "gear      96\n    date \"$valid\"")), valid)
        }
    }

    @Test
    fun `designer date and notes end up in the model`() {
        val result =
            compile(
                variant("gear      96", "gear      96\n    designer \"Alex Schmitt\"\n    date \"2026-12\"\n    notes \"Eins\""),
            )
        assertEquals(emptyList(), result.diagnostics)
        val design = assertNotNull(result.gem).design
        assertEquals("Alex Schmitt", design.designer)
        assertEquals("2026-12", design.date)
        assertEquals(listOf("Eins"), design.notes)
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
    fun `pavilion facets flatter than the critical angle of the material are reported`() {
        // Quartz: critical angle 40.4° (from the lowest refractive index 1.544).
        val flat = compile(variant("P1  angle 43.0  index 96  center", "P1  angle 38.0  index 96  center"))
        val warning = flat.diagnostics.single()
        assertEquals("GC-W020", warning.code)
        assertTrue(
            warning.message.contains("38,0°") && warning.message.contains("40,4°") && warning.message.contains("Quarz"),
            warning.message,
        )
        assertEquals("38.0", base.replace("angle 43.0", "angle 38.0").substring(warning.span!!.start, warning.span!!.end))
        assertNotNull(flat.gem, "only a warning: the stone is still built")

        // Just above the critical angle, with a denser material, or without material: no warning.
        assertEquals(emptyList(), codes(variant("P1  angle 43.0  index 96  center", "P1  angle 40.5  index 96  center")))
        assertEquals(
            emptyList(),
            codes(variant("P1  angle 43.0  index 96  center", "P1  angle 38.0  index 96  center").replace("quartz", "corundum")),
        )
        assertEquals(
            listOf("GC-W001"),
            codes(variant("P1  angle 43.0  index 96  center", "P1  angle 38.0  index 96  center").replace("    material  quartz\n", "")),
        )
    }

    @Test
    fun `girdle and crown facets are not checked against the critical angle`() {
        assertEquals(emptyList(), codes(variant("C1  angle 37.0  index 96  girdle", "C1  angle 30.0  index 96  girdle")))
    }

    @Test
    fun `a stone without any facet line is reported, not a crash`() {
        val empty = base.substringBefore("    pavilion {") + "    pavilion {\n    }\n    crown {\n    }\n}\n"
        assertEquals(listOf("GC-W012"), codes(empty))
        assertEquals(listOf("GC-W012"), codes(base.substringBefore("    pavilion {") + "}\n"))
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

class VarietyAndColorTest {
    private val base =
        """
        greencode 0.1
        stone "Probe" {
            material  quartz
            gear      96
            symmetry  8 mirror
            outline   round 10 mm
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

    private fun compile(stoneLines: String) =
        GreencodeCompiler.compile(SourceFile("probe.grcode", base.replace("    material  quartz", stoneLines.prependIndent("    "))))

    @Test
    fun `a variety after material keeps the optics of the material`() {
        val result = compile("material  amethyst")
        val gem = assertNotNull(result.gem)
        assertEquals(emptyList(), result.diagnostics)
        assertEquals("quartz", gem.material?.id)
        assertEquals("amethyst", gem.variety?.id)
        assertEquals("Amethyst (Quarz)", gem.materialLabelDe)
        assertNull(gem.color)
        assertEquals(BodyColor.Named(Hue.VIOLET), gem.bodyColor)
        assertEquals(compile("material  quartz").gem!!.measurements.caratWeight, gem.measurements.caratWeight)
    }

    @Test
    fun `the colour of the script wins over that of the variety`() {
        val gem = assertNotNull(compile("material  amethyst\ncolor     violet dark").gem)
        assertEquals(BodyColor.Named(Hue.VIOLET, Tone.DARK), gem.color)
        assertEquals(gem.color, gem.bodyColor)
        assertEquals(BodyColor.Exact(0x336699), compile("material  quartz\ncolor     \"#336699\"").gem?.color)
    }

    @Test
    fun `wrong colours are reported`() {
        val hue = compile("material  quartz\ncolor     violett").diagnostics.single()
        assertEquals("GC-E053", hue.code)
        assertTrue("Meinten Sie 'violet'?" in hue.message, hue.message)
        assertEquals(listOf("GC-E054"), compile("material  quartz\ncolor     violet darker").diagnostics.map { it.code })
        assertEquals(listOf("GC-E055"), compile("material  quartz\ncolor     \"violet\"").diagnostics.map { it.code })
        assertEquals(listOf("GC-W004"), compile("material  quartz\ncolor     colorless light").diagnostics.map { it.code })
        assertEquals(listOf("GC-E031"), compile("material  quartz\ncolor     blue\ncolor     red").diagnostics.map { it.code })
    }
}

/** Preform lines (specification §7.4): no GC-W011, but GC-W013 (still visible) and GC-W005 (with frosted). */
class PreformDiagnosticsTest {
    private fun compile(text: String) = GreencodeCompiler.compile(SourceFile("probe.grcode", text))

    /** V1 (preform, 45° at index 96) provides the meetpoint for P2 (with G1); cutting P2 removes V1 completely. */
    private val script =
        """
        greencode 0.1
        stone "Vorform" {
            material  quartz
            gear      96
            symmetry  8 mirror
            outline   round 10 mm
            pavilion {
                G1  angle 90.0  index 96, 6  girdle
                V1  angle 45.0  index 96     center  preform
                P2  angle 44.5  index 3      meet V1, G1
            }
            crown {
                C1  angle 38.0  index 96     girdle
                T   table ratio 56 %
            }
        }
        """.trimIndent()

    @Test
    fun `a preform that is cut away later gets no GC-W011 and no GC-W013, and meet on it works unchanged`() {
        val withPreform = compile(script)
        val withoutPreform = compile(script.replace(" preform", ""))
        // The example is clean: no message at all, so no dead line hides behind the comparison below.
        assertEquals(emptyList(), withPreform.diagnostics.map { it.code + " " + it.message })
        // Meet on the preform behaves exactly like on a normal facet: same codes except GC-W011.
        assertEquals(
            withoutPreform.diagnostics.map { it.code } - "GC-W011",
            withPreform.diagnostics.map { it.code },
            "with: " + withPreform.diagnostics.joinToString("\n") { it.code + " " + it.message } +
                "\nwithout: " + withoutPreform.diagnostics.joinToString("\n") { it.code + " " + it.message },
        )
        assertFalse(withPreform.diagnostics.any { it.code == "GC-W011" })
        assertFalse(withPreform.diagnostics.any { it.code == "GC-W013" })
        assertTrue(withoutPreform.diagnostics.any { it.code == "GC-W011" })
        // The preform is really gone from the finished stone.
        assertTrue(assertNotNull(withPreform.gem).facets.none { it.name == "V1" })
    }

    @Test
    fun `a preform still visible in the finished stone is GC-W013 at its name`() {
        val visible =
            script
                .replace("V1  angle 45.0  index 96     center  preform", "V1  angle 90.0  index 3      girdle  preform")
                .replace("P2  angle 44.5  index 3      meet V1, G1", "P1  angle 43.0  index 96     center")
        val result = compile(visible)
        val w013 = result.diagnostics.filter { it.code == "GC-W013" }
        assertEquals(1, w013.size, result.diagnostics.joinToString("\n") { it.code + " " + it.message })
        assertTrue(w013.single().message.contains("V1"), w013.single().message)
        assertTrue(assertNotNull(result.gem).facets.any { it.name == "V1" })
    }

    @Test
    fun `preform together with frosted is GC-W005`() {
        val result = compile(script.replace("center  preform", "center  preform frosted"))
        assertTrue(result.diagnostics.any { it.code == "GC-W005" }, result.diagnostics.joinToString("\n") { it.code })
    }
}

/** New outline shapes pear/marquise: symmetry limits (GC-E038) and length > width (GC-E058). */
class OutlineShapeDiagnosticsTest {
    private fun compile(text: String) = GreencodeCompiler.compile(SourceFile("probe.grcode", text))

    private fun stone(
        outline: String,
        symmetry: String? = null,
    ) = """
        greencode 0.1
        stone "Probe" {
            material quartz
            gear 96
            ${if (symmetry != null) "symmetry $symmetry" else ""}
            outline $outline
            pavilion {
                G1 angle 90.0 index 96 girdle
                P1 angle 43.0 index 96 center
            }
            crown {
                C1 angle 37.0 index 96 girdle
                T  table ratio 55 %
            }
        }
        """.trimIndent()

    private fun codes(text: String) = compile(text).diagnostics.map { it.code }

    @Test
    fun `marquise allows at most 2-fold symmetry, pear only 1-fold`() {
        assertFalse(codes(stone("marquise 14 x 7 mm", "2 mirror")).contains("GC-E038"))
        assertTrue(codes(stone("marquise 14 x 7 mm", "4")).contains("GC-E038"))
        assertFalse(codes(stone("pear 12 x 8 mm", "1 mirror")).contains("GC-E038"))
        assertTrue(codes(stone("pear 12 x 8 mm", "2")).contains("GC-E038"))
    }

    @Test
    fun `pear and marquise need length greater than width`() {
        assertEquals(listOf("GC-E058"), codes(stone("pear 8 x 8 mm")))
        assertEquals(listOf("GC-E058"), codes(stone("marquise 7 x 14 mm")))
        assertFalse(codes(stone("pear 12 x 8 mm")).contains("GC-E058"))
        assertFalse(codes(stone("marquise 14 x 7 mm")).contains("GC-E058"))
        // Round and oval are unaffected by the length check.
        assertFalse(codes(stone("oval 9 x 12 mm")).contains("GC-E058"))
    }
}
