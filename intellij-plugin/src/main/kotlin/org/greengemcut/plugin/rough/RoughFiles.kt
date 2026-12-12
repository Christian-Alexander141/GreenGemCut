package org.greengemcut.plugin.rough

import com.intellij.openapi.vfs.VirtualFile
import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.rough.MeshImport
import org.greengemcut.rough.RoughFile
import org.greengemcut.rough.RoughStone
import org.greengemcut.texts.Texts
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.io.path.name
import kotlin.io.path.readBytes

/** Files around rough stones: which files are rough stones, how to read them, where to save cuts. */
internal object RoughFiles {
    /** Whether [file] holds a rough stone that the cut search can read. */
    fun isRough(file: VirtualFile?): Boolean = file != null && !file.isDirectory && isRoughName(file.name)

    fun isRoughName(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".${RoughFile.EXTENSION}") || lower.endsWith(".stl")
    }

    /** Reads a rough stone file; throws [IllegalArgumentException] with a localized message if it is not valid. */
    fun read(path: Path): RoughStone = read(path.name, path.readBytes())

    /** Reads a rough stone from the content of a file called [fileName]; see [read]. */
    fun read(
        fileName: String,
        content: ByteArray,
    ): RoughStone =
        if (fileName.lowercase(Locale.ROOT).endsWith(".${RoughFile.EXTENSION}")) {
            RoughFile.read(content.decodeToString())
        } else {
            MeshImport.roughStone(fileName.substringBefore('.'), MeshImport.readStl(content))
        }

    /** A file name made of lower-case letters, digits and dashes. */
    fun fileName(label: String): String =
        label
            .lowercase(Locale.GERMANY)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { message("rough.fileName.fallback") }

    /** A path for a new script in [directory] that does not overwrite an existing file. */
    fun newScript(
        directory: Path,
        roughName: String,
        cutName: String,
    ): Path {
        val base = "${fileName(roughName)}-${fileName(cutName)}"
        var candidate = directory.resolve("$base.${GreencodeLanguage.FILE_EXTENSION}")
        var number = 2
        while (Files.exists(candidate)) {
            candidate = directory.resolve("$base-${number++}.${GreencodeLanguage.FILE_EXTENSION}")
        }
        return candidate
    }

    /** Parses a number with decimal comma or point; null if empty or invalid. */
    fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    fun format(
        value: Double,
        decimals: Int,
    ): String = Texts.number(value, decimals)
}
