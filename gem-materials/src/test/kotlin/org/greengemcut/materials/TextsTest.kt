package org.greengemcut.materials

import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The language files of gem-materials (ADR 0018): pair complete, English samples, no umlauts in the base file. */
class TextsTest {
    @AfterTest
    fun reset() = Texts.reset()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.materials.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/materials/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `colour names are english in english`() {
        Texts.use(UiLanguage.ENGLISH)
        assertEquals("dark violet", BodyColor.Named(Hue.VIOLET, Tone.DARK).label(UiLanguage.ENGLISH))
        assertEquals("blue", BodyColor.Named(Hue.BLUE, Tone.MEDIUM).label(UiLanguage.ENGLISH))
        assertEquals("dunkelviolett", BodyColor.Named(Hue.VIOLET, Tone.DARK).label(UiLanguage.GERMAN))
        val error = assertFailsWith<IllegalArgumentException> { BodyColor.parse("gruen") }
        assertTrue(error.message!!.startsWith("Unknown hue 'gruen'"), error.message)
    }

    @Test
    fun `a material file error is english in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val error = assertFailsWith<IllegalArgumentException> { MaterialDatabase.parse("{\"schemaVersion\": 2}") }
        assertTrue(error.message!!.contains("schemaVersion 1 expected"), error.message)
    }
}
