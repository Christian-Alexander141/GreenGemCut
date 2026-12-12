package org.greengemcut.texts

import java.net.URLClassLoader
import java.nio.file.Files
import java.util.Locale
import java.util.MissingResourceException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextsTest {
    @AfterTest
    fun reset() {
        Texts.reset()
        System.clearProperty("greengemcut.language")
        Locale.setDefault(Locale.ENGLISH)
    }

    @Test
    fun `fromTag maps language tags`() {
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromTag("de"))
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromTag("de-DE"))
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromTag("DE"))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromTag("en"))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromTag("en-US"))
        assertNull(UiLanguage.fromTag("fr"))
        assertNull(UiLanguage.fromTag(null))
    }

    @Test
    fun `fromLocale is German only for de`() {
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromLocale(Locale.GERMANY))
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromLocale(Locale.GERMAN))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromLocale(Locale.US))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromLocale(Locale.FRANCE))
    }

    @Test
    fun `fromSystem uses the property when set and valid, otherwise the default locale`() {
        System.setProperty("greengemcut.language", "de")
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromSystem())
        System.setProperty("greengemcut.language", "en-US")
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromSystem())
        System.setProperty("greengemcut.language", "fr")
        Locale.setDefault(Locale.GERMANY)
        assertEquals(UiLanguage.GERMAN, UiLanguage.fromSystem())
        System.clearProperty("greengemcut.language")
        Locale.setDefault(Locale.US)
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromSystem())
    }

    @Test
    fun `number formats per language without grouping and rounds half up`() {
        Texts.use(UiLanguage.GERMAN)
        assertEquals("1,50", Texts.number(1.5, 2))
        assertEquals("0,13", Texts.number(0.125, 2))
        assertEquals("-2,0", Texts.number(-2.0, 1))
        assertEquals("1235", Texts.number(1234.5, 0))
        Texts.use(UiLanguage.ENGLISH)
        assertEquals("1.50", Texts.number(1.5, 2))
        assertEquals("0.13", Texts.number(0.125, 2))
        assertEquals("-2.0", Texts.number(-2.0, 1))
        assertEquals("1235", Texts.number(1234.5, 0))
    }

    @Test
    fun `dates are day first in german and iso in english`() {
        val date = java.time.LocalDate.of(2026, 3, 7)
        Texts.use(UiLanguage.GERMAN)
        assertEquals("07.03.2026", Texts.date(date))
        Texts.use(UiLanguage.ENGLISH)
        assertEquals("2026-03-07", Texts.date(date))
    }

    @Test
    fun `the bundle replaces placeholders and keeps apostrophes`() {
        Texts.use(UiLanguage.ENGLISH)
        val bundle = TextBundle("org.greengemcut.texts.testtexts", javaClass.classLoader)
        assertEquals("Hello World!", bundle.get("greeting", "World"))
        assertEquals("can't stop Bob", bundle.get("apostrophe", "Bob"))
        Texts.use(UiLanguage.GERMAN)
        assertEquals("Hallo Welt!", bundle.get("greeting", "Welt"))
    }

    @Test
    fun `placeholders inside an argument are not replaced again`() {
        Texts.use(UiLanguage.ENGLISH)
        val bundle = TextBundle("org.greengemcut.texts.testtexts", javaClass.classLoader)
        assertEquals("Hello {1} and Bob", bundle.get("two", "{1}", "Bob"))
        assertEquals("Hello Ann and {1}", bundle.get("two", "Ann"))
    }

    @Test
    fun `the check reports spaces that get lost and a backslash before a quote`() {
        val dir = Files.createTempDirectory("texts")
        try {
            val folder = Files.createDirectories(dir.resolve("org/greengemcut/texts"))
            // Written here instead of as a resource file: an editor would remove the space at the end of line 2.
            Files.writeString(
                folder.resolve("spacing.properties"),
                "lead= and\ntrail=Material: \nquote=say \\\\\"hi\\\\\"\nok=\\ and\\u0020\n",
            )
            Files.writeString(folder.resolve("spacing_de.properties"), "lead=und\ntrail=Material:\nquote=sag\nok=\\ und\\u0020\n")
            val problems =
                URLClassLoader(arrayOf(dir.toUri().toURL()), null).use { loader ->
                    TextBundleCheck.problems("org.greengemcut.texts.spacing", loader)
                }
            val text = problems.toString()
            assertTrue(problems.any { it.contains("spacing.properties:1: space right after '='") }, text)
            assertTrue(problems.any { it.contains("spacing.properties:2: space at the end of the line") }, text)
            assertTrue(problems.any { it.contains("key 'quote' in the English file shows a backslash") }, text)
            assertEquals(3, problems.size, text)
            assertFalse(problems.any { it.contains("_de") || it.contains("'ok'") }, text)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `the bundle does not fall back to the system locale`() {
        Locale.setDefault(Locale.GERMANY)
        Texts.use(UiLanguage.ENGLISH)
        val bundle = TextBundle("org.greengemcut.texts.testtexts", javaClass.classLoader)
        assertEquals("Hello World!", bundle.get("greeting", "World"))
    }

    @Test
    fun `a double argument is rejected`() {
        Texts.use(UiLanguage.ENGLISH)
        val bundle = TextBundle("org.greengemcut.texts.testtexts", javaClass.classLoader)
        assertFailsWith<IllegalArgumentException> { bundle.get("greeting", 1.5) }
    }

    @Test
    fun `an unknown key throws`() {
        Texts.use(UiLanguage.ENGLISH)
        val bundle = TextBundle("org.greengemcut.texts.testtexts", javaClass.classLoader)
        assertFailsWith<MissingResourceException> { bundle.get("gibts-nicht") }
    }

    @Test
    fun `the check reports missing keys and different placeholders`() {
        val loader = javaClass.classLoader
        assertTrue(TextBundleCheck.problems("org.greengemcut.texts.testtexts", loader).isEmpty())
        val problems = TextBundleCheck.problems("org.greengemcut.texts.broken", loader)
        assertTrue(problems.any { it.contains("only-en") && it.contains("German") }, problems.toString())
        assertTrue(problems.any { it.contains("only-de") && it.contains("English") }, problems.toString())
        assertTrue(problems.any { it.contains("placeholders") && it.contains("different placeholders") }, problems.toString())
    }
}
