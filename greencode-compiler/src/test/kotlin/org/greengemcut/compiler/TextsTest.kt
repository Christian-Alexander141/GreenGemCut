package org.greengemcut.compiler

import org.greengemcut.compiler.export.CuttingGuideBuilder
import org.greengemcut.compiler.export.CuttingGuideHtml
import org.greengemcut.compiler.export.CuttingGuideMarkdown
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.SourceFile
import org.greengemcut.lang.format
import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The language files of greencode-compiler (ADR 0018): pair complete, English samples, English cutting guide. */
class TextsTest {
    @AfterTest
    fun reset() = Texts.reset()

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
                P1  angle 38.0  index 96  center
            }
            crown {
                C1  angle 37.0  index 96  girdle
                T   table ratio 55 %
            }
        }
        """.trimIndent()

    private val directory =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.compiler.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/compiler/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `a warning about the critical angle is english in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val result = GreencodeCompiler.compile(SourceFile("probe.grcode", base))
        val warning = result.diagnostics.single { it.code == "GC-W020" }
        assertTrue(warning.message.contains("critical angle"), warning.message)
        assertTrue(warning.message.contains("Quartz"), warning.message)
        assertTrue(warning.message.contains("38.0°") && warning.message.contains("40.4°"), warning.message)
        // Diagnostic.format: "warning GC-W020"
        assertTrue(warning.format(SourceFile("probe.grcode", base)).contains("warning GC-W020"))
    }

    @Test
    fun `spaces at the start and end of inserted texts survive loading`() {
        Texts.use(UiLanguage.GERMAN)
        assertEquals(" und ", CompilerTexts.get("meet.join"))
        assertEquals("Teilscheibe: ", CompilerTexts.get("guide.meta.gear"))
        val german = GreencodeCompiler.compile(SourceFile("probe.grcode", base.replace("material  quartz", "material  quarz")))
        assertEquals(
            "Unbekanntes Material 'quarz'. Meinten Sie 'quartz'?",
            german.diagnostics.single { it.code == "GC-E040" }.message,
        )
        Texts.use(UiLanguage.ENGLISH)
        assertEquals(" and ", CompilerTexts.get("meet.join"))
        assertEquals(" · ", CompilerTexts.get("guide.meta.separator"))
        val english = GreencodeCompiler.compile(SourceFile("probe.grcode", base.replace("material  quartz", "material  quarz")))
        assertEquals("Unknown material 'quarz'. Did you mean 'quartz'?", english.diagnostics.single { it.code == "GC-E040" }.message)
    }

    @Test
    fun `a syntax error is english in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val result = GreencodeParser.parse("greencode 0.1\n???\n")
        val diagnostic = result.diagnostics.first { it.code == "GC-E001" }
        assertTrue(diagnostic.message.startsWith("Unexpected character"), diagnostic.message)
    }

    @Test
    fun `the cutting guide is english in english as markdown and html`() {
        Texts.use(UiLanguage.ENGLISH)
        val result = GreencodeCompiler.compile(SourceFile("01.grcode", File(directory, "01-einfacher-rundschliff.grcode").readText()))
        val guide = assertNotNull(CuttingGuideBuilder.build(result))

        val markdown = CuttingGuideMarkdown.write(guide)
        assertTrue(markdown.startsWith("# Cutting instructions: "), markdown.lineSequence().first())
        assertTrue(markdown.contains("Material: Quartz · Index gear: 96 · Symmetry: 8 mirror"), markdown)
        assertTrue(markdown.contains("| No. | Section | Facet | Angle | Index | Cut rule | Count |"), markdown)
        assertTrue(
            markdown.contains("| 2 | Pavilion | P1 | 43.00° | 96-12-24-36-48-60-72-84 | to the center | 8 |"),
            markdown,
        )
        assertTrue(markdown.contains("## Measurements"), markdown)

        val html = CuttingGuideHtml.write(guide)
        assertTrue(html.contains("<html lang=\"en\">"), html.lineSequence().first { it.contains("html lang") })
        assertTrue(html.contains("<title>Cutting instructions: "), html)
        assertTrue(html.contains("<th class=\"num\">No.</th><th>Section</th>"), html)
    }
}
