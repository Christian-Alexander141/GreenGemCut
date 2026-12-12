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
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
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
        var target = Path.of(CliTexts.get("file.scanSheet"))
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--out", "-o" -> target = Path.of(args.getOrNull(++i) ?: return usage(CliTexts.get("usage.missingFile", arg)))
                else -> return usage(CliTexts.get("error.unknownOption", arg))
            }
            i++
        }
        return write {
            target.absolute().parent?.createDirectories()
            target.writeBytes(ScanSheet.pdf())
            out.println(CliTexts.get("io.written", target))
            out.println(CliTexts.get("scanSheet.hint"))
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
                "--out", "-o" -> target = Path.of(value() ?: return usage(CliTexts.get("usage.missingFile", arg)))
                "--name" -> name = value() ?: return usage(CliTexts.get("usage.missingName", arg))
                "--linie", "--line" -> line = number(value()) ?: return usage(CliTexts.get("scan.lineValue", arg))
                "--dop" -> dop = number(value()) ?: return usage(CliTexts.get("scan.dopValue", arg))
                "--kitt", "--wax" -> wax = number(value()) ?: return usage(CliTexts.get("scan.waxValue", arg))
                "--kontrolle", "--check-images" -> control = Path.of(value() ?: return usage(CliTexts.get("usage.missingDir", arg)))
                else -> {
                    if (arg.startsWith("-")) return usage(CliTexts.get("error.unknownOption", arg))
                    inputs.add(Path.of(arg))
                }
            }
            i++
        }
        if (inputs.isEmpty()) return usage(CliTexts.get("usage.scan"))
        val photos =
            try {
                inputs.flatMap { input ->
                    when {
                        input.isDirectory() -> PhotoSource.folder(input)
                        input.isRegularFile() -> listOf(PhotoSource.file(input))
                        else -> throw ScanException(CliTexts.get("scan.notFound", input))
                    }
                }
            } catch (e: ScanException) {
                err.println(e.message)
                return GreencodeCli.EXIT_IO
            } catch (e: IOException) {
                err.println(CliTexts.get("scan.photosUnreadable", e.message))
                return GreencodeCli.EXIT_IO
            }
        val first = inputs.first().absolute()
        val baseName = name ?: (if (first.isDirectory()) first.name else first.parent?.name ?: CliTexts.get("scan.defaultName"))
        val file = target ?: (if (first.isDirectory()) first else first.parent).resolve("$baseName.${RoughFile.EXTENSION}")
        val settings = ScanSettings(name = baseName, checkLineLength = line, dopDiameter = dop, waxLimit = wax)
        out.println(CliTexts.get("scan.running", photos.size))
        val result =
            try {
                PhotoScan.scan(photos, settings, ScanProgress { fraction, text -> progress(fraction, text) })
            } catch (e: ScanException) {
                err.println()
                err.println(CliTexts.get("scan.failed", e.message))
                return GreencodeCli.EXIT_ERRORS
            }
        err.println()
        for (photo in result.photos) {
            val status = if (photo.used) CliTexts.get("scan.used") else CliTexts.get("scan.notUsed")
            val error = photo.reprojectionError?.let { CliTexts.get("scan.errorPx", format(it, 2)) } ?: ""
            out.println(
                "  ${photo.name}: $status, ${CliTexts.get("scan.markers", photo.markers)}$error${photo.note?.let { " – $it" } ?: ""}",
            )
        }
        val stone = result.stone
        out.println(CliTexts.get("scan.roughHead", stone.name))
        for ((key, value) in stone.info) out.println("  $key: $value")
        stone.grid.occupiedBox()?.let { (low, high) ->
            out.println(
                CliTexts.get(
                    "scan.sizeAboveWax",
                    format(high.x - low.x, 2),
                    format(high.y - low.y, 2),
                    format(high.z, 2),
                    format(stone.volume, 1),
                ),
            )
        }
        for (note in result.notes) out.println(CliTexts.get("note.hint", note))
        return write {
            file.absolute().parent?.createDirectories()
            file.writeText(RoughFile.write(stone))
            out.println(CliTexts.get("io.written", file))
            control?.let { directory ->
                directory.createDirectories()
                for (photo in photos) {
                    val image = result.controlImage(photo.name, photo.load()) ?: continue
                    PhotoScan.writePng(image, directory.resolve(photo.name.substringBeforeLast('.') + "-kontrolle.png"))
                }
                out.println(CliTexts.get("scan.controlImages", directory))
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
                "--material", "-m" -> materialName = value() ?: return usage(CliTexts.get("optimize.missingMaterial", arg))
                "--out", "-o" -> directory = Path.of(value() ?: return usage(CliTexts.get("usage.missingDir", arg)))
                "--familien", "--families" -> {
                    val list = value() ?: return usage(CliTexts.get("usage.missingFamilies", arg))
                    families =
                        list
                            .split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map {
                                family(
                                    it,
                                ) ?: return usage(
                                    CliTexts.get("optimize.unknownFamily", it, familyNames().joinToString()),
                                )
                            }.toSet()
                }
                "--toleranz", "--tolerance" -> tolerance = number(value()) ?: return usage(CliTexts.get("optimize.missingTolerance", arg))
                "--abstand", "--margin" -> margin = number(value()) ?: return usage(CliTexts.get("optimize.missingMargin", arg))
                "--dop-seite", "--dop-side" ->
                    dopSide =
                        when (value()?.lowercase(Locale.ROOT)) {
                            "krone", "crown" -> DopSide.CROWN
                            "pavillon", "pavilion" -> DopSide.PAVILION
                            else -> return usage(CliTexts.get("optimize.dopSideValue", arg))
                        }
                "--alle", "--all" -> all = true
                else -> {
                    if (arg.startsWith("-")) return usage(CliTexts.get("error.unknownOption", arg))
                    if (input != null) return usage(CliTexts.get("error.oneFile"))
                    input = Path.of(arg)
                }
            }
            i++
        }
        if (input == null || materialName == null) {
            return usage(CliTexts.get("usage.optimize", RoughFile.EXTENSION))
        }
        val material =
            MaterialDatabase.builtIn.find(materialName)
                ?: return usage(
                    CliTexts.get(
                        "optimize.unknownMaterial",
                        materialName,
                        MaterialDatabase.builtIn.materials.joinToString { it.id },
                    ),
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
        out.println(
            CliTexts.get("optimize.roughHead", rough.name, format(rough.caratWeight(material), 2), material.displayName(Texts.language)),
        )
        val result = CutOptimizer.optimize(rough, settings, OptimizerProgress { fraction, text -> progress(fraction, text) })
        err.println()
        for (note in result.notes) out.println(CliTexts.get("note.hint", note))
        if (result.suggestions.isEmpty()) {
            err.println(CliTexts.get("optimize.nothingFits"))
            return GreencodeCli.EXIT_ERRORS
        }
        out.println()
        val locale = Texts.language.locale
        out.println(
            String.format(
                locale,
                "  %-24s %8s %8s %8s %7s",
                CliTexts.get("table.cut"),
                CliTexts.get("table.light"),
                CliTexts.get("table.weight"),
                CliTexts.get("table.yield"),
                CliTexts.get("table.width"),
            ),
        )
        for (suggestion in result.suggestions) {
            out.println(
                String.format(
                    locale,
                    "%s %-24s %7.1f %% %6.2f ct %6.1f %% %5.2f mm",
                    if (suggestion.recommended) "→" else " ",
                    suggestion.family.label(Texts.language),
                    suggestion.light.lightReturn * 100,
                    suggestion.caratWeight,
                    suggestion.yield * 100,
                    suggestion.width,
                ),
            )
        }
        out.println(CliTexts.get("optimize.recommended"))
        val target = directory ?: input.absolute().parent
        val chosen = if (all) result.suggestions else result.suggestions.take(1)
        return write {
            target.createDirectories()
            for (suggestion in chosen) {
                val file =
                    target.resolve(
                        "${fileName(rough.name)}-${fileName(suggestion.family.label(Texts.language))}.${GreencodeLanguage.FILE_EXTENSION}",
                    )
                file.writeText(suggestion.script)
                out.println(CliTexts.get("io.written", file))
            }
            val recommended = result.suggestions.first()
            for (line in recommended.placement) out.println("  $line")
        }
    }

    private fun readRough(input: Path): RoughStone? {
        if (!Files.isRegularFile(input)) {
            err.println(CliTexts.get("io.fileNotFound", input))
            return null
        }
        val name = input.name.substringBefore('.')
        return try {
            when {
                input.name.endsWith(".${RoughFile.EXTENSION}", ignoreCase = true) -> RoughFile.read(input.readText())
                input.name.endsWith(".stl", ignoreCase = true) -> MeshImport.roughStone(name, MeshImport.readStl(input.readBytes()))
                else -> {
                    err.println(CliTexts.get("error.unknownFormatFile", input.name, RoughFile.EXTENSION))
                    null
                }
            }
        } catch (e: IOException) {
            err.println(CliTexts.get("io.unreadable", e.message))
            null
        } catch (e: IllegalArgumentException) {
            err.println(CliTexts.get("error.fileMessage", input.name, e.message))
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
            err.println(CliTexts.get("io.writeError", e.message))
            GreencodeCli.EXIT_IO
        }

    /** A number with a decimal comma or point. */
    private fun number(text: String?): Double? = text?.replace(',', '.')?.toDoubleOrNull()

    private fun format(
        value: Double,
        decimals: Int,
    ) = Texts.number(value, decimals)

    private fun family(name: String): CutFamily? {
        val key = name.lowercase(Locale.ROOT)
        return familyMap().entries.firstOrNull { it.key == key }?.value
            ?: CutFamily.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    /** The family names of the current language, for messages; both languages are accepted. */
    private fun familyNames(): List<String> = (if (Texts.language == UiLanguage.GERMAN) FAMILIES else FAMILIES_EN).keys.toList()

    /** German and English family names (ADR 0018); the names of the current language first. */
    private fun familyMap(): Map<String, CutFamily> =
        if (Texts.language == UiLanguage.GERMAN) FAMILIES + FAMILIES_EN else FAMILIES_EN + FAMILIES

    /** A file name from a label: letters, digits and dashes. */
    private fun fileName(label: String): String =
        label
            .lowercase(Locale.ROOT)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { CliTexts.get("fileName.fallback") }

    companion object {
        val FAMILIES =
            linkedMapOf(
                "rund" to CutFamily.SIMPLE_ROUND,
                "brillant" to CutFamily.BRILLIANT,
                "oval" to CutFamily.OVAL,
                "kissen" to CutFamily.CUSHION,
                "treppe" to CutFamily.STEP,
            )

        /** English names of the cut families (ADR 0018 glossary), valid in addition to the German ones. */
        val FAMILIES_EN =
            linkedMapOf(
                "round" to CutFamily.SIMPLE_ROUND,
                "brilliant" to CutFamily.BRILLIANT,
                "oval" to CutFamily.OVAL,
                "cushion" to CutFamily.CUSHION,
                "step" to CutFamily.STEP,
            )
    }
}
