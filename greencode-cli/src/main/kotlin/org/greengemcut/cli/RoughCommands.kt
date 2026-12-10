package org.greengemcut.cli

import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.CutOptimizer
import org.greengemcut.optimizer.DopSide
import org.greengemcut.optimizer.OptimizerProgress
import org.greengemcut.optimizer.OptimizerSettings
import org.greengemcut.rough.MeshImport
import org.greengemcut.rough.RoughFile
import org.greengemcut.rough.RoughStone
import org.greengemcut.scan.PhotoScan
import org.greengemcut.scan.PhotoSource
import org.greengemcut.scan.ScanException
import org.greengemcut.scan.ScanProgress
import org.greengemcut.scan.ScanSettings
import org.greengemcut.scan.ScanSheet
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.io.path.absolute
import kotlin.io.path.createDirectories
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText

/** The commands from rough stone to cut: `scanbogen`, `scan` and `optimize`. */
internal class RoughCommands(
    private val out: PrintStream,
    private val err: PrintStream,
) {
    // --- scanbogen ---------------------------------------------------------------------------------------------

    fun scanSheet(args: List<String>): Int {
        var target = Path.of("scanbogen.pdf")
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--out", "-o" -> target = Path.of(args.getOrNull(++i) ?: return usage("Nach $arg fehlt die Datei."))
                else -> return usage("Unbekannte Option: $arg")
            }
            i++
        }
        return write {
            target.absolute().parent?.createDirectories()
            target.writeBytes(ScanSheet.pdf())
            out.println("Geschrieben: $target")
            out.println("In Originalgröße drucken (100 %) und die 150-mm-Linie nachmessen.")
        }
    }

    // --- scan ------------------------------------------------------------------------------------------------

    fun scan(args: List<String>): Int {
        val inputs = ArrayList<Path>()
        var target: Path? = null
        var name: String? = null
        var line = ScanSheet.CHECK_LINE_LENGTH
        var dop: Double? = null
        var wax = ScanSettings.DEFAULT_WAX_LIMIT
        var control: Path? = null
        var i = 0
        while (i < args.size) {
            val arg = args[i]

            fun value() = args.getOrNull(++i)
            when (arg) {
                "--out", "-o" -> target = Path.of(value() ?: return usage("Nach $arg fehlt die Datei."))
                "--name" -> name = value() ?: return usage("Nach $arg fehlt der Name.")
                "--linie" -> line = number(value()) ?: return usage("Nach $arg fehlt die gemessene Länge in mm, z. B. 149,5.")
                "--dop" -> dop = number(value()) ?: return usage("Nach $arg fehlt der Durchmesser des Dops in mm.")
                "--kitt" -> wax = number(value()) ?: return usage("Nach $arg fehlt die Höhe der Kittgrenze in mm.")
                "--kontrolle" -> control = Path.of(value() ?: return usage("Nach $arg fehlt das Verzeichnis."))
                else -> {
                    if (arg.startsWith("-")) return usage("Unbekannte Option: $arg")
                    inputs.add(Path.of(arg))
                }
            }
            i++
        }
        if (inputs.isEmpty()) return usage("Aufruf: greencode scan <fotoordner | fotos …> [--out <rohstein.rough.json>] [optionen]")
        val photos =
            try {
                inputs.flatMap { input ->
                    when {
                        input.isDirectory() -> PhotoSource.folder(input)
                        input.isRegularFile() -> listOf(PhotoSource.file(input))
                        else -> throw ScanException("Nicht gefunden: $input")
                    }
                }
            } catch (e: ScanException) {
                err.println(e.message)
                return GreencodeCli.EXIT_IO
            } catch (e: IOException) {
                err.println("Fotos nicht lesbar: ${e.message}")
                return GreencodeCli.EXIT_IO
            }
        val first = inputs.first().absolute()
        val baseName = name ?: (if (first.isDirectory()) first.name else first.parent?.name ?: "rohstein")
        val file = target ?: (if (first.isDirectory()) first else first.parent).resolve("$baseName.${RoughFile.EXTENSION}")
        val settings = ScanSettings(name = baseName, checkLineLength = line, dopDiameter = dop, waxLimit = wax)
        out.println("${photos.size} Fotos werden ausgewertet …")
        val result =
            try {
                PhotoScan.scan(photos, settings, ScanProgress { fraction, text -> progress(fraction, text) })
            } catch (e: ScanException) {
                err.println()
                err.println("Scan nicht möglich: ${e.message}")
                return GreencodeCli.EXIT_ERRORS
            }
        err.println()
        for (photo in result.photos) {
            val status = if (photo.used) "verwendet" else "nicht verwendet"
            val error = photo.reprojectionError?.let { ", Fehler ${format(it, 2)} px" } ?: ""
            out.println("  ${photo.name}: $status, ${photo.markers} Markierungen$error${photo.note?.let { " – $it" } ?: ""}")
        }
        val stone = result.stone
        out.println("Rohstein „${stone.name}“:")
        for ((key, value) in stone.info) out.println("  $key: $value")
        stone.grid.occupiedBox()?.let { (low, high) ->
            out.println(
                "  Maße über der Kittgrenze: ${format(high.x - low.x, 2)} × ${format(high.y - low.y, 2)} × " +
                    "${format(high.z, 2)} mm, Volumen ${format(stone.volume, 1)} mm³",
            )
        }
        for (note in result.notes) out.println("Hinweis: $note")
        return write {
            file.absolute().parent?.createDirectories()
            file.writeText(RoughFile.write(stone))
            out.println("Geschrieben: $file")
            control?.let { directory ->
                directory.createDirectories()
                for (photo in photos) {
                    val image = result.controlImage(photo.name, photo.load()) ?: continue
                    PhotoScan.writePng(image, directory.resolve(photo.name.substringBeforeLast('.') + "-kontrolle.png"))
                }
                out.println("Kontrollbilder: $directory")
            }
        }
    }

    // --- optimize ----------------------------------------------------------------------------------------------

    fun optimize(args: List<String>): Int {
        var input: Path? = null
        var materialName: String? = null
        var directory: Path? = null
        var families = CutFamily.entries.toSet()
        var tolerance = 5.0
        var margin = 0.25
        var dopSide = DopSide.CROWN
        var all = false
        var i = 0
        while (i < args.size) {
            val arg = args[i]

            fun value() = args.getOrNull(++i)
            when (arg) {
                "--material", "-m" -> materialName = value() ?: return usage("Nach $arg fehlt das Material, z. B. quartz.")
                "--out", "-o" -> directory = Path.of(value() ?: return usage("Nach $arg fehlt das Verzeichnis."))
                "--familien" -> {
                    val list = value() ?: return usage("Nach $arg fehlen die Schliff-Familien.")
                    families =
                        list
                            .split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map {
                                family(
                                    it,
                                ) ?: return usage("Unbekannte Schliff-Familie '$it'. Möglich: ${FAMILIES.keys.joinToString()}.")
                            }.toSet()
                }
                "--toleranz" -> tolerance = number(value()) ?: return usage("Nach $arg fehlt die Licht-Toleranz in Prozent.")
                "--abstand" -> margin = number(value()) ?: return usage("Nach $arg fehlt der Sicherheitsabstand in mm.")
                "--dop-seite" ->
                    dopSide =
                        when (value()?.lowercase(Locale.ROOT)) {
                            "krone" -> DopSide.CROWN
                            "pavillon" -> DopSide.PAVILION
                            else -> return usage("Nach $arg folgt 'krone' oder 'pavillon'.")
                        }
                "--alle" -> all = true
                else -> {
                    if (arg.startsWith("-")) return usage("Unbekannte Option: $arg")
                    if (input != null) return usage("Bitte nur einen Rohstein angeben.")
                    input = Path.of(arg)
                }
            }
            i++
        }
        if (input == null || materialName == null) {
            return usage("Aufruf: greencode optimize <rohstein.${RoughFile.EXTENSION} | rohstein.stl> --material <material> [optionen]")
        }
        val material =
            MaterialDatabase.builtIn.find(materialName)
                ?: return usage(
                    "Unbekanntes Material '$materialName'. Bekannt sind z. B.: ${MaterialDatabase.builtIn.materials.joinToString {
                        it.id
                    }}.",
                )
        val rough = readRough(input) ?: return GreencodeCli.EXIT_IO
        val settings =
            OptimizerSettings(
                material = material,
                families = families,
                lightTolerance = tolerance / 100,
                safetyMargin = margin,
                dopSide = dopSide,
            )
        out.println("Rohstein „${rough.name}“: ${format(rough.caratWeight(material), 2)} ct ${material.nameDe}")
        val result = CutOptimizer.optimize(rough, settings, OptimizerProgress { fraction, text -> progress(fraction, text) })
        err.println()
        for (note in result.notes) out.println("Hinweis: $note")
        if (result.suggestions.isEmpty()) {
            err.println("Kein Schliff passt in diesen Rohstein.")
            return GreencodeCli.EXIT_ERRORS
        }
        out.println()
        out.println(String.format(Locale.GERMANY, "  %-24s %8s %8s %8s %7s", "Schliff", "Licht", "Gewicht", "Ausbeute", "Breite"))
        for (suggestion in result.suggestions) {
            out.println(
                String.format(
                    Locale.GERMANY,
                    "%s %-24s %7.1f %% %6.2f ct %6.1f %% %5.2f mm",
                    if (suggestion.recommended) "→" else " ",
                    suggestion.family.labelDe,
                    suggestion.light.lightReturn * 100,
                    suggestion.caratWeight,
                    suggestion.yield * 100,
                    suggestion.width,
                ),
            )
        }
        out.println("→ empfohlen (Lichtleistung vor Gewicht)")
        val target = directory ?: input.absolute().parent
        val chosen = if (all) result.suggestions else result.suggestions.take(1)
        return write {
            target.createDirectories()
            for (suggestion in chosen) {
                val file =
                    target.resolve(
                        "${fileName(rough.name)}-${fileName(suggestion.family.labelDe)}.${GreencodeLanguage.FILE_EXTENSION}",
                    )
                file.writeText(suggestion.script)
                out.println("Geschrieben: $file")
            }
            val recommended = result.suggestions.first()
            for (line in recommended.placement) out.println("  $line")
        }
    }

    private fun readRough(input: Path): RoughStone? {
        if (!Files.isRegularFile(input)) {
            err.println("Datei nicht gefunden: $input")
            return null
        }
        val name = input.name.substringBefore('.')
        return try {
            when {
                input.name.endsWith(".${RoughFile.EXTENSION}", ignoreCase = true) -> RoughFile.read(input.readText())
                input.name.endsWith(".stl", ignoreCase = true) -> MeshImport.roughStone(name, MeshImport.readStl(input.readBytes()))
                else -> {
                    err.println("Unbekanntes Format: ${input.name} (erwartet .${RoughFile.EXTENSION} oder .stl)")
                    null
                }
            }
        } catch (e: IOException) {
            err.println("Datei kann nicht gelesen werden: ${e.message}")
            null
        } catch (e: IllegalArgumentException) {
            err.println("${input.name}: ${e.message}")
            null
        }
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    private var lastProgress = ""

    private fun progress(
        fraction: Double,
        text: String,
    ) {
        val line = "\r[${"#".repeat((fraction * 20).toInt().coerceIn(0, 20)).padEnd(20)}] $text"
        if (line == lastProgress) return
        lastProgress = line
        err.print(line.padEnd(90))
        err.flush()
    }

    private fun usage(message: String): Int {
        err.println(message)
        return GreencodeCli.EXIT_USAGE
    }

    private fun write(block: () -> Unit): Int =
        try {
            block()
            GreencodeCli.EXIT_OK
        } catch (e: IOException) {
            err.println("Fehler beim Schreiben: ${e.message}")
            GreencodeCli.EXIT_IO
        }

    /** A number with a decimal comma or point. */
    private fun number(text: String?): Double? = text?.replace(',', '.')?.toDoubleOrNull()

    private fun format(
        value: Double,
        decimals: Int,
    ) = String.format(Locale.GERMANY, "%.${decimals}f", value)

    private fun family(name: String): CutFamily? =
        FAMILIES[name.lowercase(Locale.ROOT)] ?: CutFamily.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /** A file name from a label: letters, digits and dashes. */
    private fun fileName(label: String): String =
        label
            .lowercase(Locale.GERMANY)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "schliff" }

    companion object {
        val FAMILIES =
            linkedMapOf(
                "rund" to CutFamily.SIMPLE_ROUND,
                "brillant" to CutFamily.BRILLIANT,
                "oval" to CutFamily.OVAL,
                "kissen" to CutFamily.CUSHION,
                "treppe" to CutFamily.STEP,
            )
    }
}
