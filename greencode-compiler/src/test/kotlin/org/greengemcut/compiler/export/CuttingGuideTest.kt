package org.greengemcut.compiler.export

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.SourceFile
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
