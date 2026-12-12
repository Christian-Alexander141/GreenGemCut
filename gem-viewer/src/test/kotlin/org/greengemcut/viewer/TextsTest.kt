package org.greengemcut.viewer

import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The language files of gem-viewer (ADR 0018): pair complete, English samples, no umlauts in the base file. */
class TextsTest {
    @AfterTest
    fun reset() = Texts.reset()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.viewer.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/viewer/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `view and colour labels follow the language`() {
        Texts.use(UiLanguage.ENGLISH)
        assertEquals("Crown", StandardView.CROWN.label(UiLanguage.ENGLISH))
        assertEquals("Pavilion", StandardView.PAVILION.label(UiLanguage.ENGLISH))
        assertEquals("Side", StandardView.SIDE.label(UiLanguage.ENGLISH))
        assertEquals("Perspective", StandardView.PERSPECTIVE.label(UiLanguage.ENGLISH))
        assertEquals("Colorless", GemColor.COLORLESS.label(UiLanguage.ENGLISH))
        assertEquals("Emerald green", GemColor.EMERALD.label(UiLanguage.ENGLISH))
        assertEquals("Krone", StandardView.CROWN.label(UiLanguage.GERMAN))
        assertEquals("Farblos", GemColor.COLORLESS.label(UiLanguage.GERMAN))
        assertEquals("The script has no error-free geometry.", ViewerTexts.get("guide.noGeometry"))
    }
}
