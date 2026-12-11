package org.greengemcut.compiler.export

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The cutting guide as a self-contained, printable HTML page (A4). */
class CuttingGuideHtmlTest {
    private val directory =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))

    private fun compileFile(name: String) = GreencodeCompiler.compile(SourceFile(name, File(directory, name).readText()))

    private fun compileText(text: String) = GreencodeCompiler.compile(SourceFile("inline.grcode", text))

    private val guide01 = assertNotNull(CuttingGuideBuilder.build(compileFile("01-einfacher-rundschliff.grcode")))

    @Test
    fun `reference cut 01 renders a self-contained printable page`() {
        val html = CuttingGuideHtml.write(guide01)

        assertTrue(html.contains("<meta charset=\"utf-8\">"), html.take(200))
        assertTrue(html.contains(HTML_PAGE_CSP), "Content Security Policy from ADR 0012")
        assertTrue(html.contains("<table"), "facet table")
        assertTrue(html.contains("<thead"), "repeating table head for print")
        // Index column stays left-aligned: long index lists wrap and read better left-aligned.
        assertTrue(html.contains("<th>Index</th>"), "index header without num class")
        assertFalse(html.contains("<th class=\"num\">Index</th>"))
        assertTrue(html.contains("P1"))
        assertTrue(html.contains("43,00°"))
        assertTrue(html.contains("96-12-24-36-48-60-72-84"))
        assertTrue(html.contains("bis zur Mitte"))
        assertTrue(html.contains("@page { size: A4; margin: 15mm }"), "A4 print CSS")
        assertTrue(html.contains("Erstellt mit GreenGemCut"))
        assertFalse(html.contains("<script"), "no JavaScript on the printable page")
        assertFalse(html.contains("http://") || html.contains("https://"), "no URLs: nothing is fetched from the network")
    }

    @Test
    fun `overview png is embedded as data uri`() {
        val html = CuttingGuideHtml.write(guide01, byteArrayOf(1, 2, 3))

        assertTrue(html.contains("data:image/png;base64,AQID"), html.lineSequence().first { it.contains("data:image") })
        assertTrue(html.contains("alt=\"Krone, Seite, Pavillon und Perspektive\""))
    }

    @Test
    fun `stone name is html escaped`() {
        val base = File(directory, "01-einfacher-rundschliff.grcode").readText()
        val result = compileText(base.replace("\"Einfacher Rundschliff\"", "\"Probe <b>&\\\"\""))
        val guide = assertNotNull(CuttingGuideBuilder.build(result))
        val html = CuttingGuideHtml.write(guide)

        assertFalse(html.contains("<b>"), "raw markup from the script name must not appear")
        assertTrue(html.contains("Probe &lt;b&gt;&amp;&quot;"), html.lineSequence().first { it.contains("Probe") })
    }

    @Test
    fun `frosted line gets the cut suffix and the note`() {
        val base = File(directory, "01-einfacher-rundschliff.grcode").readText()
        val result = compileText(base.replace("center", "center frosted"))
        val guide = assertNotNull(CuttingGuideBuilder.build(result))
        val html = CuttingGuideHtml.write(guide)

        assertTrue(html.contains("bis zur Mitte, mattiert – nicht polieren"), html)
        assertTrue(html.contains("Mattierte Facetten nach dem Vorpolieren nicht polieren: P1."), html)
    }
}
