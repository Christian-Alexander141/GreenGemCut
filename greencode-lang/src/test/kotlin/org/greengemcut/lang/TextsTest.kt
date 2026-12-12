package org.greengemcut.lang

import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The language files of greencode-lang (ADR 0018): pair complete, English without umlauts, English samples. */
class TextsTest {
    @AfterTest
    fun reset() = Texts.reset()

    private fun baseText(): String =
        javaClass.classLoader
            .getResourceAsStream("org/greengemcut/lang/texts.properties")!!
            .reader(Charsets.UTF_8)
            .readText()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.lang.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text = baseText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `a syntax error is english when the language is english`() {
        Texts.use(UiLanguage.ENGLISH)
        val result = GreencodeParser.parse("greencode 0.1\nstone \"X\" {\n    gear  xx\n}\n")
        val diagnostic = result.diagnostics.first { it.code == "GC-E025" }
        assertEquals("Number of index gear teeth expected, e.g. 'gear 96'.", diagnostic.message)
    }

    @Test
    fun `quotes in messages appear without a backslash`() {
        Texts.use(UiLanguage.GERMAN)
        val unterminated = GreencodeParser.parse("greencode 0.1\nstone \"X {\n")
        assertEquals("Zeichenkette ist nicht abgeschlossen: '\"' fehlt.", unterminated.diagnostics.first { it.code == "GC-E002" }.message)
        val color = GreencodeParser.parse("greencode 0.1\nstone \"X\" {\n    color 7\n}\n")
        val message = color.diagnostics.first { it.code == "GC-E028" }.message
        assertTrue(message.endsWith("oder 'color \"#7C42B8\"'."), message)
        Texts.use(UiLanguage.ENGLISH)
        val english = GreencodeParser.parse("greencode 0.1\nstone \"X\" {\n    color 7\n}\n")
        val text = english.diagnostics.first { it.code == "GC-E028" }.message
        assertTrue(text.endsWith("or 'color \"#7C42B8\"'."), text)
    }

    @Test
    fun `diagnostic format says error and warning in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val source = SourceFile("probe.grcode", "")
        val error = Diagnostic.error("GC-E001", "Unexpected character '?'.", null).format(source)
        assertTrue(error.startsWith("probe.grcode: error GC-E001: "), error)
        val warning = Diagnostic.warning("GC-W020", "some warning", null).format(source)
        assertTrue(warning.startsWith("probe.grcode: warning GC-W020: "), warning)
    }

    @Test
    fun `keyword docs are english in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val material = KeywordDocs.of("material")!!
        assertTrue(material.description.contains("material database"), material.description)
        assertEquals("material amethyst", material.example)
        // Stone names in examples are English in the English file.
        assertEquals("stone \"Round brilliant\" { … }", KeywordDocs.of("stone")!!.example)
    }
}
