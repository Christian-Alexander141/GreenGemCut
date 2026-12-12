package org.greengemcut.scan

import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoughFilesTest {
    @TempDir
    lateinit var folder: Path

    @Test
    fun `the ignore file is created in the stone folder`() {
        RoughFiles.ensureIgnoreFile(folder)

        val ignore = folder.resolve(".gitignore")
        assertTrue(Files.exists(ignore))
        assertEquals(RoughFiles.IGNORE_FILE_CONTENT, ignore.readText())
        assertTrue(RoughFiles.IGNORE_FILE_CONTENT.contains("*.jpg"))
        assertTrue(RoughFiles.IGNORE_FILE_CONTENT.contains("kontrolle/"))
    }

    @Test
    fun `the comment follows the language, the patterns stay the same`() {
        Texts.use(UiLanguage.ENGLISH)

        val content = RoughFiles.IGNORE_FILE_CONTENT

        assertTrue(content.startsWith("# Created by GreenGemCut:"))
        assertTrue(content.contains(RoughFiles.IGNORE_PATTERNS))
        assertTrue(content.contains("*.jpg"))
        assertTrue(content.contains("kontrolle/"))
    }

    @AfterTest
    fun resetLanguage() {
        Texts.reset()
    }

    @Test
    fun `an existing ignore file is not overwritten`() {
        val ignore = folder.resolve(".gitignore")
        Files.writeString(ignore, "# meine eigene Datei\n")

        RoughFiles.ensureIgnoreFile(folder)

        assertEquals("# meine eigene Datei\n", ignore.readText())
    }
}
