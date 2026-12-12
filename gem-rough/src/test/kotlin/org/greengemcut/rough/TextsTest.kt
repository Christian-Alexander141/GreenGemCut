package org.greengemcut.rough

import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The language files of gem-rough (ADR 0018): pair complete, English samples, no umlauts in the base file. */
class TextsTest {
    @AfterTest
    fun reset() = Texts.reset()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.rough.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/rough/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `rough file messages follow the language`() {
        Texts.use(UiLanguage.ENGLISH)
        val root = assertFailsWith<IllegalArgumentException> { RoughFile.read("[]") }
        assertEquals("Rough stone file: JSON object expected.", root.message)
        val version = assertFailsWith<IllegalArgumentException> { RoughFile.read("""{"format":"greengemcut-rough","version":2}""") }
        assertEquals("Rough stone file version 2 is not supported.", version.message)
        Texts.use(UiLanguage.GERMAN)
        val de = assertFailsWith<IllegalArgumentException> { RoughFile.read("""{"format":"greengemcut-rough","version":2}""") }
        assertEquals("Rohstein-Datei Version 2 wird nicht unterstützt.", de.message)
        val stl = assertFailsWith<IllegalArgumentException> { MeshImport.readStl("hello".toByteArray(Charsets.US_ASCII)) }
        assertEquals("Keine STL-Datei: weder Binärformat noch Text mit 'solid'.", stl.message)
    }
}
