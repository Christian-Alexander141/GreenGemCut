package org.greengemcut.scan

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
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
    fun `an existing ignore file is not overwritten`() {
        val ignore = folder.resolve(".gitignore")
        Files.writeString(ignore, "# meine eigene Datei\n")

        RoughFiles.ensureIgnoreFile(folder)

        assertEquals("# meine eigene Datei\n", ignore.readText())
    }
}
