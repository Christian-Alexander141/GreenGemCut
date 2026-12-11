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
        if (args.isEmpty()) {
            err.println(usage())
            return EXIT_USAGE
        }
        return when (val command = args.first()) {
            "--help", "-h" -> {
                out.println(usage())
                EXIT_OK
            }

            "--version" -> {
                out.println(versionLine())
                EXIT_OK
            }

            "check" -> {
                check(args.drop(1))
            }

            "build" -> {
                build(args.drop(1))
            }

            "scanbogen" -> {
                RoughCommands(out, err).scanSheet(args.drop(1))
            }

            "scan" -> {
                RoughCommands(out, err).scan(args.drop(1))
            }

            "optimize" -> {
                RoughCommands(out, err).optimize(args.drop(1))
            }

            else -> {
                err.println(if (command.startsWith("-")) "Unbekannte Option: $command" else "Unbekannter Befehl: $command")
                err.println("Hilfe: greencode --help")
                EXIT_USAGE
            }
        }
    }

    internal fun versionLine(): String = "greencode ${BuildInfo.version} (${GreencodeLanguage.NAME} ${GreencodeLanguage.VERSION})"

    // --- check ------------------------------------------------------------------------------------------------

    private fun check(args: List<String>): Int {
        val file = args.singleOrNull() ?: return usageError("Aufruf: greencode check <datei.${GreencodeLanguage.FILE_EXTENSION}>")
        val result = compile(file) ?: return EXIT_IO
        printDiagnostics(result)
        if (!result.hasErrors) out.println("${result.source.name}: in Ordnung.")
        return if (result.hasErrors) EXIT_ERRORS else EXIT_OK
    }

    // --- build ------------------------------------------------------------------------------------------------

    private fun build(args: List<String>): Int {
        var file: String? = null
        var outDir: String? = null
        val formats = LinkedHashSet<ExportFormat>()
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--export", "-e" -> {
                    val value = args.getOrNull(++i) ?: return usageError("Nach $arg fehlt das Format, z. B. '$arg obj'.")
                    for (name in value.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                        formats +=
                            ExportFormat.parse(name)
                                ?: return usageError(
                                    "Unbekanntes Format '$name'. Möglich: ${ExportFormat.entries.joinToString { it.extension }}.",
                                )
                    }
                }

                "--out", "-o" -> {
                    outDir = args.getOrNull(++i) ?: return usageError("Nach $arg fehlt das Verzeichnis.")
                }

                else -> {
                    if (arg.startsWith("-")) return usageError("Unbekannte Option: $arg")
                    if (file != null) return usageError("Bitte nur eine Datei angeben.")
                    file = arg
                }
            }
            i++
        }
        if (file ==
            null
        ) {
            return usageError(
                "Aufruf: greencode build <datei.${GreencodeLanguage.FILE_EXTENSION}> [--export html,json,obj,stl,png,anleitung,anleitung-md] [--out <verzeichnis>]",
            )
        }
        if (formats.isEmpty()) formats += ExportFormat.HTML

        val result = compile(file) ?: return EXIT_IO
        printDiagnostics(result)
        val gem = result.gem ?: return EXIT_ERRORS
        out.print(Summary.write(gem))

        val input = Path.of(file)
        val directory = outDir?.let { Path.of(it) } ?: input.absolute().parent
        val baseName = input.name.substringBeforeLast('.')
        return try {
            directory.createDirectories()
            for (format in formats) {
                val target = directory.resolve("$baseName.${format.fileSuffix}")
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
                                err.println("Schleifanleitung nicht möglich: ${outcome.message}")
                                return EXIT_ERRORS
                            }
                        }

                    ExportFormat.GUIDE_MD -> {
                        val guide =
                            CuttingGuideBuilder.build(result)
                                ?: run {
                                    err.println("Schleifanleitung nicht möglich: Das Skript hat keine fehlerfreie Geometrie.")
                                    return EXIT_ERRORS
                                }
                        target.writeText(CuttingGuideMarkdown.write(guide))
                    }
                }
                out.println("Geschrieben: $target")
            }
            EXIT_OK
        } catch (e: IOException) {
            err.println("Fehler beim Schreiben: ${e.message}")
            EXIT_IO
        }
    }

    // --- helpers ----------------------------------------------------------------------------------------------

    private fun compile(file: String): CompilationResult? {
        val path = Path.of(file)
        if (!Files.isRegularFile(path)) {
            err.println("Datei nicht gefunden: $file")
            return null
        }
        val text =
            try {
                path.readText()
            } catch (e: IOException) {
                err.println("Datei kann nicht gelesen werden: ${e.message}")
                return null
            }
        return GreencodeCompiler.compile(SourceFile(file, text))
    }

    private fun printDiagnostics(result: CompilationResult) {
        for (diagnostic in result.diagnostics) err.println(diagnostic.format(result.source))
        val errors = result.diagnostics.count { it.severity == Severity.ERROR }
        val warnings = result.diagnostics.size - errors
        if (result.diagnostics.isNotEmpty()) err.println("$errors Fehler, $warnings Warnungen")
    }

    private fun usageError(message: String): Int {
        err.println(message)
        return EXIT_USAGE
    }

    private fun usage(): String =
        """
        Aufruf: greencode <befehl> [optionen]

        Befehle:
          check <datei>                 Greencode-Skript prüfen
          build <datei> [optionen]      Skript prüfen, Stein berechnen und exportieren
            --export, -e <formate>      html, json, obj, stl, png, anleitung, anleitung-md (kommagetrennt; Standard: html)
            --out, -o <verzeichnis>     Zielverzeichnis (Standard: neben der Datei)

        Vom Rohstein zum Schliff:
          scanbogen [--out <datei.pdf>] Scanbogen zum Ausdrucken schreiben (Standard: scanbogen.pdf)
          scan <fotoordner> [optionen]  Rohstein aus Handyfotos auf dem Scanbogen berechnen
            --out, -o <datei>           Zieldatei (Standard: <ordner>.rough.json neben dem Ordner)
            --name <text>               Name des Rohsteins (Standard: Name des Ordners)
            --linie <mm>                gemessene Länge der 150-mm-Linie, falls der Drucker skaliert hat
            --dop <mm>                  Durchmesser des Dops (hilft beim Finden und dient als Kontrolle)
            --kitt <mm>                 Kittgrenze über dem Ende des Dop-Schafts (Standard: 3)
            --kontrolle <verzeichnis>   Kontrollbilder mit erkannten Umrissen schreiben
          optimize <rohstein> --material <material> [optionen]
                                        besten Schliff suchen und als Greencode speichern;
                                        Rohstein als .rough.json (aus scan) oder .stl
            --out, -o <verzeichnis>     Zielverzeichnis (Standard: neben dem Rohstein)
            --familien <liste>          rund, brillant, oval, kissen, treppe (Standard: alle)
            --toleranz <prozent>        so viel weniger Licht als der beste Schliff ist erlaubt,
                                        wenn der Stein dafür schwerer wird (Standard: 5)
            --abstand <mm>              Sicherheitsabstand zur Oberfläche des Rohsteins (Standard: 0,25)
            --dop-seite krone|pavillon  welche Seite am Dop sitzt (Standard: krone)
            --alle                      alle Vorschläge speichern, nicht nur den empfohlenen

        Optionen:
          --help, -h                    Diese Hilfe anzeigen
          --version                     Version anzeigen

        Greencode-Dateien haben die Endung .${GreencodeLanguage.FILE_EXTENSION}.
        Die HTML-Datei zeigt den Stein in 3D und lässt sich in jedem Browser öffnen;
        das PNG-Bild zeigt Krone, Seite, Pavillon und Perspektive.
        Schleifanleitung: „anleitung“ schreibt eine druckbare HTML-Seite (A4, im Browser mit Strg+P)
        mit Bild der vier Ansichten, „anleitung-md“ dieselbe Tabelle als Markdown.
        """.trimIndent()

    companion object {
        const val EXIT_OK = 0
        const val EXIT_ERRORS = 1
        const val EXIT_USAGE = 2
        const val EXIT_IO = 3
    }
}

enum class ExportFormat(
    val extension: String,
    val fileSuffix: String = extension,
) {
    HTML("html"),
    JSON("json"),
    OBJ("obj"),
    STL("stl"),

    /** Picture with the four standard views (crown, side, pavilion, perspective). */
    PNG("png"),

    /** Printable cutting guide: a self-contained HTML page (A4) with the four views embedded as PNG. */
    GUIDE("anleitung", "anleitung.html"),

    /** Cutting guide as Markdown: one row per facet line of the script, in cutting order. */
    GUIDE_MD("anleitung-md", "anleitung.md"),
    ;

    companion object {
        fun parse(name: String): ExportFormat? = entries.firstOrNull { it.extension.equals(name, ignoreCase = true) }
    }
}

internal object BuildInfo {
    val version: String by lazy {
        val properties = Properties()
        BuildInfo::class.java.getResourceAsStream("/greencode-cli.properties")?.use(properties::load)
        properties.getProperty("version") ?: "dev"
    }
}
