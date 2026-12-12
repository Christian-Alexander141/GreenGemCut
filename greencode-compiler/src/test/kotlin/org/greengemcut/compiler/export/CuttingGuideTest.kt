package org.greengemcut.compiler.export

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.SourceFile
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The cutting guide: one step per facet line of the script, in script order, plus its Markdown rendering. */
class CuttingGuideTest {
    private val directory =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))

    private val referenceCuts =
        listOf(
            "01-einfacher-rundschliff.grcode",
            "02-rundbrillant.grcode",
            "03-treppenschliff.grcode",
            "04-ovalschliff.grcode",
            "05-kissenschliff.grcode",
            "06-navette.grcode",
            "07-tropfen.grcode",
        )

    private fun compileFile(name: String) = GreencodeCompiler.compile(SourceFile(name, File(directory, name).readText()))

    private fun compileText(text: String) = GreencodeCompiler.compile(SourceFile("inline.grcode", text))

    @Test
    fun `reference cut 01 builds the expected guide`() {
        val result = compileFile("01-einfacher-rundschliff.grcode")
        val guide = assertNotNull(CuttingGuideBuilder.build(result))

        assertEquals(listOf(1, 2, 3, 4), guide.steps.map { it.number })
        assertEquals(listOf("G1", "P1", "C1", "T"), guide.steps.map { it.name })
        assertEquals(listOf("Rondiste", "Pavillon", "Krone", "Tafel"), guide.steps.map { it.tierLabel })
        assertEquals(listOf(90.0, 43.0, 37.0, null), guide.steps.map { it.angle })
        assertEquals(
            listOf("bis zur Rondiste", "bis zur Mitte", "bis zur Rondiste", "Tafel 55 % der Breite"),
            guide.steps.map { it.cut },
        )
        assertEquals(listOf(8, 8, 8, 1), guide.steps.map { it.facetCount })

        val p1 = guide.steps[1]
        assertEquals(listOf(96, 12, 24, 36, 48, 60, 72, 84), p1.indexes)
        val table = guide.steps[3]
        assertTrue(table.indexes.isEmpty())
    }

    @Test
    fun `all reference cuts give one step per facet line and cover all facets`() {
        for (name in referenceCuts) {
            val result = compileFile(name)
            val guide = assertNotNull(CuttingGuideBuilder.build(result), name)
            val stone = assertNotNull(GreencodeParser.parse(result.source.text).file.stone, name)
            val facetLines = stone.tiers.sumOf { it.facets.size }
            assertEquals(facetLines, guide.steps.size, name)
            assertEquals(assertNotNull(result.gem, name).facetCount, guide.steps.sumOf { it.facetCount }, name)
        }
    }

    @Test
    fun `depth and level cuts get their German text`() {
        // Treppenschliff (reference cut 03): depth on the girdle, level in pavilion and crown.
        val text = File(directory, "03-treppenschliff.grcode").readText()
        val result = compileText(text)
        assertNotNull(result.gem) { result.diagnostics.joinToString("\n") { it.toString() } }
        val guide = assertNotNull(CuttingGuideBuilder.build(result))
        val cutByName = guide.steps.associate { it.name to it.cut }
        assertEquals("Abstand 5,87 mm zur Steinmitte", cutByName.getValue("G2"))
        assertEquals("1,2 mm unter der Rondiste", cutByName.getValue("P2"))
        assertEquals("0,5 mm über der Rondiste", cutByName.getValue("C2"))
    }

    @Test
    fun `meet cut names its target facets`() {
        // Rundbrillant (reference cut 02): meet in pavilion and crown.
        val text = File(directory, "02-rundbrillant.grcode").readText()
        val result = compileText(text)
        assertNotNull(result.gem) { result.diagnostics.joinToString("\n") { it.toString() } }
        val guide = assertNotNull(CuttingGuideBuilder.build(result))
        val cutByName = guide.steps.associate { it.name to it.cut }
        assertEquals("Treffpunkt P1, G1", cutByName.getValue("P2"))
        assertEquals("Treffpunkt C1, T", cutByName.getValue("C2"))
        assertEquals("Treffpunkt C1, G1", cutByName.getValue("C3"))
    }

    @Test
    fun `script with syntax errors yields no guide`() {
        val result = compileText("greencode 0.1\nstone \"Kaputt\" {\n    pavilion {\n")
        assertNull(result.gem)
        assertNull(CuttingGuideBuilder.build(result))
    }

    @Test
    fun `markdown of reference cut 01 has the exact table`() {
        val guide = assertNotNull(CuttingGuideBuilder.build(compileFile("01-einfacher-rundschliff.grcode")))
        val markdown = CuttingGuideMarkdown.write(guide)

        assertTrue(markdown.startsWith("# Schleifanleitung: Einfacher Rundschliff\n"), markdown.take(100))
        assertTrue(
            markdown.contains("Material: Quarz · Teilscheibe: 96 · Symmetrie: 8 mirror"),
            markdown.lineSequence().take(5).joinToString("\n"),
        )
        assertTrue(markdown.contains("| Nr. | Etage | Facette | Winkel | Index | Schnittvorgabe | Anzahl |"))
        assertTrue(markdown.contains("|---:|---|---|---:|---|---|---:|"))
        assertTrue(markdown.contains("| 1 | Rondiste | G1 | 90,00° | 96-12-24-36-48-60-72-84 | bis zur Rondiste | 8 |"))
        assertTrue(markdown.contains("| 2 | Pavillon | P1 | 43,00° | 96-12-24-36-48-60-72-84 | bis zur Mitte | 8 |"))
        assertTrue(markdown.contains("| 4 | Tafel | T | – | – | Tafel 55 % der Breite | 1 |"))
        assertTrue(markdown.contains("## Maße\n\n```text\n"))
    }

    @Test
    fun `frosted lines are marked in the markdown`() {
        val base = File(directory, "01-einfacher-rundschliff.grcode").readText()
        val result = compileText(base.replace("center", "center frosted"))
        val guide = assertNotNull(CuttingGuideBuilder.build(result))
        val markdown = CuttingGuideMarkdown.write(guide)
        assertTrue(
            markdown.contains("| 2 | Pavillon | P1 | 43,00° | 96-12-24-36-48-60-72-84 | bis zur Mitte, mattiert – nicht polieren | 8 |"),
            markdown,
        )
        assertTrue(markdown.contains("Mattierte Facetten nach dem Vorpolieren nicht polieren: P1."), markdown)
        // Without frosted there is no note.
        val plain = CuttingGuideMarkdown.write(assertNotNull(CuttingGuideBuilder.build(compileFile("01-einfacher-rundschliff.grcode"))))
        assertTrue(!plain.contains("mattiert"), plain)
    }

    @Test
    fun `pipes in the stone name are escaped`() {
        val base = File(directory, "01-einfacher-rundschliff.grcode").readText()
        val result = compileText(base.replace("Einfacher Rundschliff", "Rohr | Test"))
        assertNotNull(result.gem)
        val markdown = CuttingGuideMarkdown.write(assertNotNull(CuttingGuideBuilder.build(result)))
        assertTrue(markdown.contains("# Schleifanleitung: Rohr \\| Test"), markdown.take(100))
    }
}

/** Design metadata (`designer`, `date`, `notes`) in the Markdown and the printable HTML guide. */
class CuttingGuideDesignTest {
    private val script =
        """
        greencode 0.1
        stone "Probe" {
            material  quartz
            gear      96
            symmetry  8 mirror
            outline   round 10 mm
            designer  "Alex Schmitt"
            date      "2026-12-12"
            notes     "Für kleine Steine unter 6 mm."
            notes     "Rondiste matt lassen."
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

    private fun guide(text: String = script) =
        assertNotNull(CuttingGuideBuilder.build(GreencodeCompiler.compile(SourceFile("probe.grcode", text))))

    @Test
    fun `markdown shows the design line under the name and the notes before the table`() {
        val markdown = CuttingGuideMarkdown.write(guide())
        assertTrue(markdown.contains("Entwurf: Alex Schmitt · 12.12.2026\n"), markdown.lineSequence().take(4).joinToString("\n"))
        assertTrue(markdown.contains("## Hinweise\n\nFür kleine Steine unter 6 mm.\n\nRondiste matt lassen.\n"), markdown)
        // Notes come before the facet table.
        assertTrue(markdown.indexOf("## Hinweise") < markdown.indexOf("| Nr. |"))
    }

    @Test
    fun `markdown in english shows the design line and the notes in english`() {
        Texts.use(UiLanguage.ENGLISH)
        try {
            val markdown = CuttingGuideMarkdown.write(guide())
            assertTrue(markdown.contains("Design: Alex Schmitt · 2026-12-12\n"), markdown.lineSequence().take(4).joinToString("\n"))
            // The notes come from the script and stay as written; only the heading is translated.
            assertTrue(markdown.contains("## Notes\n\nFür kleine Steine unter 6 mm.\n"), markdown)
        } finally {
            Texts.reset()
        }
    }

    @Test
    fun `partial date stays as written and missing parts are left out`() {
        val partial = guide(script.replace("date      \"2026-12-12\"", "date      \"2026-12\"").replace("designer  \"Alex Schmitt\"\n", ""))
        assertTrue(CuttingGuideMarkdown.write(partial).contains("Entwurf: 2026-12\n"))
        val onlyDesigner =
            guide(
                script
                    .replace(
                        "date      \"2026-12-12\"\n",
                        "",
                    ).replace("notes     \"Für kleine Steine unter 6 mm.\"\n", "")
                    .replace("notes     \"Rondiste matt lassen.\"\n", ""),
            )
        val markdown = CuttingGuideMarkdown.write(onlyDesigner)
        assertTrue(markdown.contains("Entwurf: Alex Schmitt\n"), markdown.lineSequence().take(4).joinToString("\n"))
        assertTrue(!markdown.contains("Hinweise"), markdown)
    }

    @Test
    fun `without design metadata there is no design line and no notes section`() {
        val withoutDesign = script.lineSequence().filterNot { "designer" in it || "date " in it || "notes " in it }.joinToString("\n")
        val plain = guide(withoutDesign)
        val markdown = CuttingGuideMarkdown.write(plain)
        assertTrue(!markdown.contains("Entwurf"), markdown.lineSequence().take(4).joinToString("\n"))
        assertTrue(!markdown.contains("Hinweise"), markdown)
    }

    @Test
    fun `html shows the design line and the notes as paragraphs`() {
        val html = CuttingGuideHtml.write(guide())
        assertTrue(
            html.contains("<p class=\"meta\">Entwurf: Alex Schmitt · 12.12.2026</p>"),
            html.lineSequence().take(60).joinToString("\n"),
        )
        assertTrue(html.contains("<h2>Hinweise</h2>"), html)
        assertTrue(html.contains("<p>Für kleine Steine unter 6 mm.</p>"), html)
        assertTrue(html.contains("<p>Rondiste matt lassen.</p>"), html)
        assertTrue(html.indexOf("<h2>Hinweise</h2>") < html.indexOf("<table>"), html)
    }
}

/** Preform lines in the cutting guide: own section label, count 0, note under the table (specification §7.4). */
class PreformGuideTest {
    private val script =
        """
        greencode 0.1
        stone "Probe" {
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

    private fun guide() = assertNotNull(CuttingGuideBuilder.build(GreencodeCompiler.compile(SourceFile("probe.grcode", script))))

    @Test
    fun `preform step has its own label, count zero and the note appears under the table`() {
        val guide = guide()
        val v1 = guide.steps.single { it.name == "V1" }
        assertEquals("Vorform", v1.tierLabel)
        assertEquals(0, v1.facetCount)
        assertTrue(v1.preform)

        val markdown = CuttingGuideMarkdown.write(guide)
        assertTrue(markdown.contains("| 2 | Vorform | V1 |"), markdown)
        assertTrue(markdown.contains("Vorform (wird später ganz weggeschliffen): V1."), markdown)
        assertTrue(markdown.indexOf("Vorform (wird später") > markdown.indexOf("| 5 | Tafel |"), markdown)

        val html = CuttingGuideHtml.write(guide)
        assertTrue(html.contains("<td>Vorform</td><td>V1</td>"), html)
        assertTrue(html.contains("Vorform (wird später ganz weggeschliffen): V1."), html)
    }

    @Test
    fun `preform labels and note in english`() {
        Texts.use(UiLanguage.ENGLISH)
        try {
            val guide = guide()
            assertEquals("Preform", guide.steps.single { it.name == "V1" }.tierLabel)
            val markdown = CuttingGuideMarkdown.write(guide)
            assertTrue(markdown.contains("| 2 | Preform | V1 |"), markdown)
            assertTrue(markdown.contains("Preform (cut away completely later): V1."), markdown)
        } finally {
            Texts.reset()
        }
    }
}
