package org.greengemcut.cli

import org.greengemcut.compiler.CompilationResult
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.compiler.export.CuttingGuideBuilder
import org.greengemcut.compiler.export.CuttingGuideMarkdown
import org.greengemcut.compiler.export.JsonExport
import org.greengemcut.compiler.export.ObjExport
import org.greengemcut.compiler.export.StlExport
import org.greengemcut.compiler.export.Summary
import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.lang.format
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import org.greengemcut.viewer.GemImages
import org.greengemcut.viewer.PrintableGuide
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import javax.imageio.ImageIO
import kotlin.io.path.absolute
import kotlin.io.path.createDirectories
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    exitProcess(GreencodeCli(out = System.out, err = System.err).run(args))
}

/** Command line entry point. Kept free of [System] access so it can be tested directly. */
class GreencodeCli(
    private val out: PrintStream,
    private val err: PrintStream,
) {
    fun run(args: Array<String>): Int {
        // --lang may stand anywhere and is taken out of the arguments before the command is evaluated (ADR 0018).
        Texts.reset()
        val rest = ArrayList<String>()
        var i = 0
        while (i < args.size) {
            val arg = args[i]
            val value =
                when {
                    arg == "--lang" -> args.getOrNull(++i)
                    arg.startsWith("--lang=") -> arg.removePrefix("--lang=")
                    else -> {
                        rest.add(arg)
                        i++
                        continue
                    }
                }
            if (value == null) {
                err.println(CliTexts.get("error.langMissing"))
                return EXIT_USAGE
            }
            val language = UiLanguage.fromTag(value)
            if (language == null) {
                // The error text appears in the system language: Texts was just reset to fromSystem().
                err.println(CliTexts.get("error.lang", value))
                return EXIT_USAGE
            }
            Texts.use(language)
            i++
        }
        val commandArgs = rest.toTypedArray()
        if (commandArgs.isEmpty()) {
            err.println(usage())
            return EXIT_USAGE
        }
        return when (val command = commandArgs.first()) {
            "--help", "-h" -> {
                out.println(usage())
                EXIT_OK
            }

            "--version" -> {
                out.println(versionLine())
                EXIT_OK
            }

            "check" -> {
                check(commandArgs.drop(1))
            }

            "build" -> {
                build(commandArgs.drop(1))
            }

            "import" -> {
                ImportCommand(out, err).run(commandArgs.drop(1))
            }

            "scanbogen", "scan-sheet" -> {
                RoughCommands(out, err).scanSheet(commandArgs.drop(1))
            }

            "scan" -> {
                RoughCommands(out, err).scan(commandArgs.drop(1))
            }

            "optimize" -> {
                RoughCommands(out, err).optimize(commandArgs.drop(1))
            }

            else -> {
                val key = if (command.startsWith("-")) "error.unknownOption" else "error.unknownCommand"
                err.println(CliTexts.get(key, command))
                err.println(CliTexts.get("error.helpHint"))
                EXIT_USAGE
            }
        }
    }

    internal fun versionLine(): String = "greencode ${BuildInfo.version} (${GreencodeLanguage.NAME} ${GreencodeLanguage.VERSION})"

    // --- check ------------------------------------------------------------------------------------------------

    private fun check(args: List<String>): Int {
        val file = args.singleOrNull() ?: return usageError(CliTexts.get("usage.check", GreencodeLanguage.FILE_EXTENSION))
        val result = compile(file) ?: return EXIT_IO
        printDiagnostics(result)
        if (!result.hasErrors) out.println(CliTexts.get("check.ok", result.source.name))
        return if (result.hasErrors) EXIT_ERRORS else EXIT_OK
    }

    // --- build ------------------------------------------------------------------------------------------------

    private fun build(args: List<String>): Int {
        var file: String? = null
        var outDir: String? = null
        // Format with the name it was chosen by: the output file name follows that name (guide -> .guide.html).
        val formats = LinkedHashMap<ExportFormat, String>()
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--export", "-e" -> {
                    val value = args.getOrNull(++i) ?: return usageError(CliTexts.get("usage.missingExport", arg))
                    for (name in value.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                        val format =
                            ExportFormat.parse(name)
                                ?: return usageError(
                                    CliTexts.get(
                                        "error.unknownFormat",
                                        name,
                                        ExportFormat.entries.joinToString { it.name(Texts.language) },
                                    ),
                                )
                        formats[format] = name
                    }
                }

                "--out", "-o" -> {
                    outDir = args.getOrNull(++i) ?: return usageError(CliTexts.get("usage.missingDir", arg))
                }

                else -> {
                    if (arg.startsWith("-")) return usageError(CliTexts.get("error.unknownOption", arg))
                    if (file != null) return usageError(CliTexts.get("error.oneFile"))
                    file = arg
                }
            }
            i++
        }
        if (file ==
            null
        ) {
            return usageError(
                CliTexts.get(
                    "usage.build",
                    GreencodeLanguage.FILE_EXTENSION,
                    ExportFormat.entries.joinToString(",") { it.name(Texts.language) },
                ),
            )
        }
        if (formats.isEmpty()) formats[ExportFormat.HTML] = ExportFormat.HTML.name(Texts.language)

        val result = compile(file) ?: return EXIT_IO
        printDiagnostics(result)
        val gem = result.gem ?: return EXIT_ERRORS
        out.print(Summary.write(gem))

        val input = Path.of(file)
        val directory = outDir?.let { Path.of(it) } ?: input.absolute().parent
        val baseName = input.name.substringBeforeLast('.')
        return try {
            directory.createDirectories()
            for ((format, usedName) in formats) {
                val target = directory.resolve("$baseName.${format.fileSuffix(usedName)}")
                when (format) {
                    ExportFormat.HTML -> target.writeText(HtmlExport.write(gem))
                    ExportFormat.JSON -> target.writeText(JsonExport.write(gem))
                    ExportFormat.OBJ -> target.writeText(ObjExport.write(gem))
                    ExportFormat.STL -> target.writeText(StlExport.write(gem))
                    ExportFormat.PNG -> ImageIO.write(GemImages.overview(gem), "png", target.toFile())
                    ExportFormat.GUIDE ->
                        when (val outcome = PrintableGuide.render(result)) {
                            is PrintableGuide.Outcome.Page -> target.writeText(outcome.html)
                            is PrintableGuide.Outcome.Failed -> {
                                err.println(CliTexts.get("build.guideFailed", outcome.message))
                                return EXIT_ERRORS
                            }
                        }

                    ExportFormat.GUIDE_MD -> {
                        val guide =
                            CuttingGuideBuilder.build(result)
                                ?: run {
                                    err.println(CliTexts.get("build.guideFailed", CliTexts.get("build.guideNoGeometry")))
                                    return EXIT_ERRORS
                                }
                        target.writeText(CuttingGuideMarkdown.write(guide))
                    }
                }
                out.println(CliTexts.get("io.written", target))
            }
            EXIT_OK
        } catch (e: IOException) {
            err.println(CliTexts.get("io.writeError", e.message))
            EXIT_IO
        }
    }

    // --- helpers ----------------------------------------------------------------------------------------------

    private fun compile(file: String): CompilationResult? {
        val path = Path.of(file)
        if (!Files.isRegularFile(path)) {
            err.println(CliTexts.get("io.fileNotFound", file))
            return null
        }
        val text =
            try {
                path.readText()
            } catch (e: IOException) {
                err.println(CliTexts.get("io.unreadable", e.message))
                return null
            }
        return GreencodeCompiler.compile(SourceFile(file, text))
    }

    private fun printDiagnostics(result: CompilationResult) {
        for (diagnostic in result.diagnostics) err.println(diagnostic.format(result.source))
        val errors = result.diagnostics.count { it.severity == Severity.ERROR }
        val warnings = result.diagnostics.size - errors
        if (result.diagnostics.isNotEmpty()) err.println(CliTexts.get("diag.summary", errors, warnings))
    }

    private fun usageError(message: String): Int {
        err.println(message)
        return EXIT_USAGE
    }

    private fun usage(): String = CliTexts.get("usage.text")

    companion object {
        const val EXIT_OK = 0
        const val EXIT_ERRORS = 1
        const val EXIT_USAGE = 2
        const val EXIT_IO = 3
    }
}

enum class ExportFormat(
    val extension: String,
    /** English name (ADR 0018); the German name stays valid as an alias. */
    val nameEn: String = extension,
) {
    HTML("html"),
    JSON("json"),
    OBJ("obj"),
    STL("stl"),

    /** Picture with the four standard views (crown, side, pavilion, perspective). */
    PNG("png"),

    /** Printable cutting guide: a self-contained HTML page (A4) with the four views embedded as PNG. */
    GUIDE("anleitung", "guide"),

    /** Cutting guide as Markdown: one row per facet line of the script, in cutting order. */
    GUIDE_MD("anleitung-md", "guide-md"),
    ;

    /** The name in [language] (ADR 0018). */
    fun name(language: UiLanguage): String = if (language == UiLanguage.GERMAN) extension else nameEn

    /**
     * File suffix for an export chosen by [usedName]: `anleitung` → `anleitung.html`, `guide` → `guide.html`
     * (the file name follows the name the format was chosen with).
     */
    fun fileSuffix(usedName: String): String =
        when (this) {
            GUIDE -> if (usedName.equals(nameEn, ignoreCase = true)) "guide.html" else "anleitung.html"
            GUIDE_MD -> if (usedName.equals(nameEn, ignoreCase = true)) "guide.md" else "anleitung.md"
            else -> extension
        }

    companion object {
        fun parse(name: String): ExportFormat? =
            entries.firstOrNull { it.extension.equals(name, ignoreCase = true) || it.nameEn.equals(name, ignoreCase = true) }
    }
}

internal object BuildInfo {
    val version: String by lazy {
        val properties = Properties()
        BuildInfo::class.java.getResourceAsStream("/greencode-cli.properties")?.use(properties::load)
        properties.getProperty("version") ?: "dev"
    }
}
