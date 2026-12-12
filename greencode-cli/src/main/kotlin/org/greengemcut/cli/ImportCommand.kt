package org.greengemcut.cli

import org.greengemcut.compiler.gemcad.AscParser
import org.greengemcut.compiler.gemcad.GemCadImport
import org.greengemcut.compiler.gemcad.ImportOptions
import org.greengemcut.lang.Severity
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.absolute
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeText

/**
 * `greencode import <file.asc> [--out <dir>] [--width <mm>] [--force]`:
 * converts a GemCad `.asc` file to Greencode, writes `<name>.grcode` and prints the report.
 * Exit 0 = written, 1 = error.
 */
class ImportCommand(
    private val out: PrintStream,
    private val err: PrintStream,
) {
    fun run(args: List<String>): Int {
        var file: String? = null
        var outDir: String? = null
        var width = 10.0
        var force = false
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--out", "-o" -> outDir = args.getOrNull(++i) ?: return usageError(CliTexts.get("usage.missingDir", arg))
                "--width" -> {
                    val value = args.getOrNull(++i)?.toDoubleOrNull()
                    if (value == null ||
                        value <= 0.0
                    ) {
                        return usageError(CliTexts.get("usage.missingWidth", args.getOrNull(i - 1) ?: "--width"))
                    }
                    width = value
                }

                "--force" -> force = true

                else -> {
                    if (arg.startsWith("-")) return usageError(CliTexts.get("error.unknownOption", arg))
                    if (file != null) return usageError(CliTexts.get("error.oneFile"))
                    file = arg
                }
            }
            i++
        }
        if (file == null) return usageError(CliTexts.get("usage.import"))

        val input = Path.of(file)
        if (!Files.isRegularFile(input)) {
            err.println(CliTexts.get("io.fileNotFound", file))
            return GreencodeCli.EXIT_IO
        }
        val bytes =
            try {
                input.readBytes()
            } catch (e: IOException) {
                err.println(CliTexts.get("io.unreadable", e.message))
                return GreencodeCli.EXIT_IO
            }
        val result = GemCadImport.convert(AscParser.decode(bytes), input.name, ImportOptions(targetWidthMm = width))
        for (note in result.report) {
            val stream = if (note.severity == Severity.ERROR) err else out
            val key = if (note.severity == Severity.ERROR) "import.errorPrefix" else "import.notePrefix"
            stream.println(CliTexts.get(key, note.message))
        }
        val greencode = result.greencode ?: return GreencodeCli.EXIT_ERRORS

        val directory = outDir?.let { Path.of(it) } ?: input.absolute().parent
        val target = directory.resolve(input.name.substringBeforeLast('.') + ".grcode")
        if (target.exists() && !force) {
            err.println(CliTexts.get("import.exists", target, "--force"))
            return GreencodeCli.EXIT_ERRORS
        }
        try {
            directory.createDirectories()
            target.writeText(greencode)
        } catch (e: IOException) {
            err.println(CliTexts.get("io.writeError", e.message))
            return GreencodeCli.EXIT_IO
        }
        out.println(CliTexts.get("io.written", target))
        return GreencodeCli.EXIT_OK
    }

    private fun usageError(message: String): Int {
        err.println(message)
        return GreencodeCli.EXIT_USAGE
    }
}
