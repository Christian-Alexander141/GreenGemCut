package org.greengemcut.lang

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParserTest {
    private val complete =
        """
        greencode 0.1

        stone "Probe" {
            material  quartz
            gear      96
            symmetry  8 mirror
            outline   oval 14 x 10 mm
            girdle    2 %

            pavilion {
                G1  angle 90.0  index 96, 6  girdle
                P1  angle 43°   index 96     center
                P2  angle 44.5  index 3      meet P1, G1
                P3  angle 40    index 12     level 1.2 mm
                P4  angle 41    index 18     depth 4.5 mm
            }

            crown {
                T   table ratio 55 %
            }
        }
        """.trimIndent()

    private fun parse(text: String) = GreencodeParser.parse(text)

    private fun codes(text: String) = parse(text).diagnostics.map { it.code }

    @Test
    fun `complete file is parsed into the syntax tree`() {
        val result = parse(complete)
        assertEquals(emptyList(), result.diagnostics)

        assertEquals("0.1", result.file.header?.version)
        val stone = assertNotNull(result.file.stone)
        assertEquals("Probe", stone.name)
        assertEquals(
            listOf(
                MaterialProperty("quartz", stone.properties[0].span),
                GearProperty(96, stone.properties[1].span),
                SymmetryProperty(8, true, stone.properties[2].span),
                OutlineProperty(OutlineShape.OVAL, listOf(14.0, 10.0), stone.properties[3].span),
                GirdleProperty(2.0, LengthUnit.PERCENT, stone.properties[4].span),
            ),
            stone.properties,
        )

        val (pavilion, crown) = stone.tiers
        assertEquals(TierKind.PAVILION, pavilion.kind)
        assertEquals(listOf("G1", "P1", "P2", "P3", "P4"), pavilion.facets.map { it.name })
        assertEquals(listOf(96, 6), pavilion.facets[0].indexes.map { it.value })
        assertEquals(listOf(90.0, 43.0, 44.5, 40.0, 41.0), pavilion.facets.map { it.angle })

        val cuts = pavilion.facets.map { it.cut }
        assertIs<GirdleCut>(cuts[0])
        assertIs<CenterCut>(cuts[1])
        assertEquals(listOf("P1", "G1"), assertIs<MeetCut>(cuts[2]).targets.map { it.name })
        assertEquals(1.2, assertIs<LevelCut>(cuts[3]).millimetres)
        assertEquals(4.5, assertIs<DepthCut>(cuts[4]).millimetres)

        val table = crown.facets.single()
        assertEquals(TierKind.CROWN, crown.kind)
        assertEquals(55.0, assertIs<TableCut>(table.cut).percent)
    }

    @Test
    fun `spans point at the source text`() {
        val result = parse(complete)
        val facet =
            result.file.stone!!
                .tiers[0]
                .facets[2]
        assertEquals("P2", complete.substring(facet.nameSpan.start, facet.nameSpan.end))
        assertEquals("meet P1, G1", complete.substring(facet.cut.span.start, facet.cut.span.end))
        assertEquals("44.5", complete.substring(facet.angleSpan!!.start, facet.angleSpan!!.end))
    }

    @Test
    fun `parser recovers after an error and reports every broken line`() {
        val broken =
            complete
                .replace("angle 43°", "angle 43,5")
                .replace("index 12     level 1.2 mm", "index 12")
        val result = parse(broken)

        assertEquals(listOf("GC-E020", "GC-E023"), result.diagnostics.map { it.code })
        // Lines after the errors are still in the tree.
        val names =
            result.file.stone!!
                .tiers
                .flatMap { tier -> tier.facets.map { it.name } }
        assertTrue("P4" in names && "T" in names, names.toString())
    }

    @Test
    fun `error positions are reported as line and column`() {
        val text = "greencode 0.1\nstone \"A\" {\n    gear 96\n    glitter 3\n}"
        val result = parse(text)
        val diagnostic = result.diagnostics.single()
        assertEquals("GC-E011", diagnostic.code)
        assertEquals(Position(4, 5), SourceFile("a.grcode", text).position(diagnostic.span!!.start))
        assertTrue(diagnostic.format(SourceFile("a.grcode", text)).startsWith("a.grcode:4:5: Fehler GC-E011: "))
    }

    @Test
    fun `missing header is reported`() {
        assertEquals(listOf("GC-E004"), codes("stone \"A\" { gear 96 }"))
    }

    @Test
    fun `facet outside a tier block gets a hint`() {
        assertEquals(listOf("GC-E010"), codes("greencode 0.1\nstone \"A\" {\n    P1 angle 43 index 96 center\n}"))
    }

    @Test
    fun `keywords cannot be facet names`() {
        assertEquals(
            listOf("GC-E016"),
            codes("greencode 0.1\nstone \"A\" {\n    pavilion {\n        table angle 43 index 96 center\n    }\n}"),
        )
    }

    @Test
    fun `missing closing brace is reported`() {
        assertEquals(listOf("GC-E024"), codes("greencode 0.1\nstone \"A\" {\n    gear 96\n"))
    }

    @Test
    fun `second dimension is required for oval and rectangle`() {
        assertEquals(listOf("GC-E014"), codes("greencode 0.1\nstone \"A\" {\n    outline oval 14 mm\n}"))
    }

    @Test
    fun `index must be a whole number`() {
        assertEquals(
            listOf("GC-E026"),
            codes("greencode 0.1\nstone \"A\" {\n    pavilion {\n        P1 angle 43 index 9.5 center\n    }\n}"),
        )
    }

    @Test
    fun `empty input does not crash`() {
        val result = parse("")
        assertEquals(listOf("GC-E004", "GC-E006"), result.diagnostics.map { it.code })
    }

    @Test
    fun `frosted is parsed optionally at the end of a facet line`() {
        val text =
            """
            greencode 0.1
            stone "A" {
                gear 96
                outline round 10 mm
                pavilion {
                    G1 angle 90.0 index 96 girdle frosted
                    P1 angle 43.0 index 96 center
                }
                crown {
                    T table ratio 55 % frosted
                }
            }
            """.trimIndent()
        val result = parse(text)
        assertEquals(emptyList(), result.diagnostics.map { it.code })
        val facets =
            result.file.stone!!
                .tiers
                .flatMap { it.facets }
        val g1 = facets.first { it.name == "G1" }
        assertTrue(g1.frosted)
        val frostedSpan = assertNotNull(g1.frostedSpan)
        assertEquals("frosted", text.substring(frostedSpan.start, frostedSpan.end))
        assertTrue(text.substring(g1.span.start, g1.span.end).endsWith("frosted"))
        val p1 = facets.first { it.name == "P1" }
        assertFalse(p1.frosted)
        assertEquals(null, p1.frostedSpan)
        assertTrue(facets.first { it.name == "T" }.frosted)
    }

    @Test
    fun `frosted on the next line does not belong to the facet line`() {
        val result = parse(tier("P1 angle 43.0 index 96 center\n        frosted"))
        val p1 =
            result.file.stone!!
                .tiers
                .flatMap { it.facets }
                .single()
        assertFalse(p1.frosted)
        assertEquals(null, p1.frostedSpan)
        // The lone `frosted` starts a new statement and is a keyword, not a facet name.
        assertTrue("GC-E016" in result.diagnostics.map { it.code })
    }

    @Test
    fun `frosted in the wrong place is a syntax error`() {
        // Before the cut spec: GC-E023 (no cut spec found).
        assertTrue("GC-E023" in codes(tier("P1 angle 43.0 index 96 frosted center")))
        // Doubled: the second `frosted` starts a new statement and is a keyword, not a facet name: GC-E016.
        assertTrue("GC-E016" in codes(tier("P1 angle 43.0 index 96 center frosted frosted")))
        // In the stone properties: GC-E011 (unknown item).
        assertTrue("GC-E011" in codes(stone("frosted")))
    }

    private fun tier(line: String) =
        "greencode 0.1\nstone \"A\" {\n    gear 96\n    outline round 10 mm\n    pavilion {\n        $line\n    }\n}"

    private fun stone(line: String) = "greencode 0.1\nstone \"A\" {\n    $line\n    gear 96\n}"
}

class ColorPropertyTest {
    private fun stone(line: String) = "greencode 0.1\nstone \"A\" {\n    $line\n    gear 96\n}"

    private fun color(line: String): ColorProperty? =
        GreencodeParser
            .parse(stone(line))
            .file.stone
            ?.properties
            ?.filterIsInstance<ColorProperty>()
            ?.singleOrNull()

    @Test
    fun `color takes a hue, an optional tone or a colour code`() {
        assertEquals("violet", color("color violet")?.hue)
        assertEquals(null, color("color violet")?.tone)
        assertEquals("dark", color("color violet dark")?.tone)
        assertEquals("#7C42B8", color("color \"#7C42B8\"")?.code)
    }

    @Test
    fun `a missing colour is a syntax error and the next line still counts`() {
        val result = GreencodeParser.parse(stone("color"))
        assertEquals(listOf("GC-E028"), result.diagnostics.map { it.code })
        assertTrue(
            result.file.stone!!
                .properties
                .any { it is GearProperty },
        )
    }
}

class DesignPropertyTest {
    private fun stone(lines: String) = "greencode 0.1\nstone \"A\" {\n$lines\n    gear 96\n}"

    private fun properties(lines: String) =
        GreencodeParser
            .parse(stone(lines))
            .file.stone!!
            .properties

    @Test
    fun `designer date and notes are parsed with their text`() {
        val properties = properties("    designer \"Alex Schmitt\"\n    date \"2026-12-12\"\n    notes \"Kleine Steine\"")
        assertEquals("Alex Schmitt", properties.filterIsInstance<DesignerProperty>().single().text)
        assertEquals("2026-12-12", properties.filterIsInstance<DateProperty>().single().text)
        assertEquals("Kleine Steine", properties.filterIsInstance<NotesProperty>().single().text)
    }

    @Test
    fun `notes may appear several times and keeps the file order`() {
        val result = GreencodeParser.parse(stone("    notes \"Eins\"\n    notes \"Zwei\"\n    notes \"Drei\""))
        assertEquals(emptyList(), result.diagnostics.map { it.code })
        assertEquals(
            listOf("Eins", "Zwei", "Drei"),
            result.file.stone!!
                .properties
                .filterIsInstance<NotesProperty>()
                .map { it.text },
        )
    }

    @Test
    fun `a missing string after designer date or notes is GC-E029`() {
        for (keyword in listOf("designer", "date", "notes")) {
            val result = GreencodeParser.parse(stone("    $keyword"))
            assertEquals(listOf("GC-E029"), result.diagnostics.map { it.code }, keyword)
        }
    }
}

class PreformTest {
    private fun tier(line: String) =
        "greencode 0.1\nstone \"A\" {\n    gear 96\n    outline round 10 mm\n    pavilion {\n        $line\n    }\n}"

    private fun facets(line: String) =
        GreencodeParser
            .parse(tier(line))
            .file.stone!!
            .tiers
            .single()
            .facets

    @Test
    fun `preform is parsed at the end of an angle line, in any order with frosted`() {
        val preform = facets("V1 angle 90.0 index 96 girdle preform").single()
        assertTrue(preform.preform)
        assertFalse(preform.frosted)
        assertEquals(
            "preform",
            tier("V1 angle 90.0 index 96 girdle preform").substring(preform.preformSpan!!.start, preform.preformSpan!!.end),
        )

        val both1 = facets("V1 angle 90.0 index 96 girdle preform frosted").single()
        assertTrue(both1.preform && both1.frosted)
        val both2 = facets("V1 angle 90.0 index 96 girdle frosted preform").single()
        assertTrue(both2.preform && both2.frosted)
    }

    @Test
    fun `preform on the next line is not part of the facet line`() {
        val decl = facets("V1 angle 90.0 index 96 girdle\n        preform").single()
        assertFalse(decl.preform)
    }

    @Test
    fun `preform on a table line is GC-E057`() {
        val result =
            GreencodeParser.parse(
                "greencode 0.1\nstone \"A\" {\n    gear 96\n    outline round 10 mm\n    crown {\n        T table ratio 55 % preform\n    }\n}",
            )
        assertEquals(listOf("GC-E057"), result.diagnostics.map { it.code })
    }
}

class OutlineShapeTest {
    private fun outline(line: String) =
        GreencodeParser
            .parse("greencode 0.1\nstone \"A\" {\n    gear 96\n    $line\n}")
            .file.stone!!
            .properties
            .filterIsInstance<OutlineProperty>()
            .single()

    @Test
    fun `pear and marquise take two dimensions`() {
        assertEquals(OutlineShape.PEAR, outline("outline pear 12 x 8 mm").shape)
        assertEquals(listOf(12.0, 8.0), outline("outline pear 12 x 8 mm").dimensions)
        assertEquals(OutlineShape.MARQUISE, outline("outline marquise 14 x 7 mm").shape)
        assertEquals(listOf(14.0, 7.0), outline("outline marquise 14 x 7 mm").dimensions)
    }
}
