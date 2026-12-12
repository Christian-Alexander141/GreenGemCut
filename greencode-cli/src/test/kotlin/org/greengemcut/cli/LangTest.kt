package org.greengemcut.cli

import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Language tests of the CLI (ADR 0018, Aufgabe 27): `--lang`, English names, English help and HTML. */
class LangTest {
    @TempDir
    lateinit var directory: Path

    // run() with --lang en leaves the language on English; other tests in this JVM expect German.
    @AfterTest
    fun reset() = Texts.reset()

    private val stone =
        """
        greencode 0.1
        stone "Lang-Probe" {
            material quartz
            gear 96
            symmetry 8 mirror
            outline round 10 mm
            pavilion {
                G1 angle 90 index 96 girdle
                P1 angle 43 index 96 center
            }
            crown {
                C1 angle 37 index 96 girdle
                T table ratio 55 %
            }
        }
        """.trimIndent()

    private fun run(vararg args: String): Pair<Int, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = GreencodeCli(PrintStream(out, true), PrintStream(err, true)).run(args.toList().toTypedArray())
        return code to (out.toString() + err.toString())
    }

    private fun script(
        name: String = "probe.grcode",
        text: String = stone,
    ): Path = directory.resolve(name).also { it.writeText(text) }

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.cli.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the descriptions in both helps start in the same column`() {
        for (lang in listOf("de", "en")) {
            val (_, help) = run("--lang", lang, "--help")
            for (line in help.lines()) {
                val match = Regex("^(\\s+\\S.*?\\S)(\\s{2,})\\S").find(line) ?: continue
                assertEquals(32, match.groupValues[1].length + match.groupValues[2].length, "$lang: '$line'")
            }
        }
    }

    @Test
    fun `an unknown cut family lists the names of the current language`() {
        val (_, german) = run("optimize", "--familien", "xyz")
        assertTrue(german.contains("Möglich: rund, brillant, oval, kissen, treppe."), german)
        val (_, english) = run("--lang", "en", "optimize", "--families", "xyz")
        assertTrue(english.contains("Possible: round, brilliant, oval, cushion, step."), english)
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/cli/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `lang en check prints english diagnostics`() {
        // Pavilion angle 38° is below the critical angle of quartz: GC-W020 in English.
        val file = script(text = stone.replace("P1 angle 43", "P1 angle 38"))
        val (code, output) = run("--lang", "en", "check", file.toString())
        assertEquals(GreencodeCli.EXIT_OK, code, output)
        assertTrue(output.contains("warning GC-W020"), output)
        assertTrue(output.contains("critical angle"), output)
        assertTrue(output.contains(": OK."), output)
    }

    @Test
    fun `invalid lang value is a usage error in the system language`() {
        val (code, output) = run("--lang", "xx", "check", "egal.grcode")
        assertEquals(GreencodeCli.EXIT_USAGE, code)
        assertTrue(output.contains("--lang 'xx'"), output) // test JVM is German
    }

    @Test
    fun `english help has no umlauts and mentions lang`() {
        val (code, output) = run("--lang", "en", "--help")
        assertEquals(GreencodeCli.EXIT_OK, code)
        assertTrue(output.contains("Usage: greencode <command>"), output.take(200))
        assertTrue(output.contains("--lang de|en"), "help mentions --lang")
        assertTrue(output.contains("scan-sheet"), "English command name")
        assertFalse(output.any { it in "äöüÄÖÜß" }, "umlauts in the English help")
    }

    @Test
    fun `german help is unchanged and mentions lang`() {
        val (code, output) = run("--help")
        assertEquals(GreencodeCli.EXIT_OK, code)
        assertTrue(output.contains("Aufruf: greencode <befehl> [optionen]"), output.take(200))
        assertTrue(output.contains("scanbogen [--out <datei.pdf>]"), "German command name")
        assertTrue(output.contains("--lang de|en"), "help mentions --lang")
    }

    @Test
    fun `import command is listed in both helps`() {
        val (_, german) = run("--lang", "de", "--help")
        assertTrue(german.contains("import <datei.asc>"), german)
        val (_, english) = run("--lang", "en", "--help")
        assertTrue(english.contains("import <file.asc>"), english)
    }

    @Test
    fun `the english command scan-sheet works and writes scan-sheet style names on request`() {
        val target = directory.resolve("sheet.pdf")
        val (code, output) = run("scan-sheet", "--out", target.toString(), "--lang", "en")
        assertEquals(GreencodeCli.EXIT_OK, code, output)
        assertTrue(target.exists())
        assertTrue(output.contains("Print at original size (100 %)"), output)
    }

    @Test
    fun `english option names are accepted`() {
        // scan: --line, --wax, --check-images reach the photo listing (empty folder -> English "no photos").
        val folder = directory.resolve("leer").createDirectories()
        val (scanCode, scanOut) = run("--lang", "en", "scan", folder.toString(), "--line", "150", "--wax", "3", "--check-images", "k")
        assertEquals(GreencodeCli.EXIT_IO, scanCode)
        assertTrue(scanOut.contains("contains no photos"), scanOut)
        // optimize: --families, --tolerance, --margin, --dop-side, --all parse; the missing file is the English IO error.
        val (optCode, optOut) =
            run(
                "optimize",
                directory.resolve("gibtsnicht.stl").toString(),
                "-m",
                "quartz",
                "--families",
                "round,oval",
                "--tolerance",
                "5",
                "--margin",
                "0.25",
                "--dop-side",
                "crown",
                "--all",
                "--lang=en",
            )
        assertEquals(GreencodeCli.EXIT_IO, optCode)
        assertTrue(optOut.contains("File not found"), optOut)
    }

    @Test
    fun `english export format names choose english file names`() {
        val file = script()
        val (code, output) = run("--lang", "en", "build", file.toString(), "--export", "guide,guide-md")
        assertEquals(GreencodeCli.EXIT_OK, code, output)
        assertTrue(directory.resolve("probe.guide.html").exists(), "guide -> .guide.html")
        assertTrue(directory.resolve("probe.guide.md").exists(), "guide-md -> .guide.md")
        assertFalse(directory.resolve("probe.anleitung.html").exists())
        // German names still work and keep their file names.
        val (codeDe, outputDe) = run("build", file.toString(), "--export", "anleitung,anleitung-md")
        assertEquals(GreencodeCli.EXIT_OK, codeDe, outputDe)
        assertTrue(directory.resolve("probe.anleitung.html").exists())
        assertTrue(directory.resolve("probe.anleitung.md").exists())
    }

    @Test
    fun `html export in english has lang en and no external resources`() {
        val file = script()
        val (code, output) = run("--lang", "en", "build", file.toString())
        assertEquals(GreencodeCli.EXIT_OK, code, output)
        val html = directory.resolve("probe.html").readText()
        assertTrue(html.contains("""<html lang="en">"""), html.take(100))
        assertTrue(html.contains("cut emulator"), "English viewer texts from the dictionary")
        assertFalse(html.contains("Perspektive"), "no German viewer texts")
        assertFalse(Regex("""(src|href)\s*=\s*["']?(https?:)?//""").containsMatchIn(html), "no external resources")
        // German by default
        run("build", file.toString())
        val htmlDe = directory.resolve("probe.html").readText()
        assertTrue(htmlDe.contains("""<html lang="de">"""), htmlDe.take(100))
        assertTrue(htmlDe.contains("Schliff-Emulator"), "German viewer texts")
    }

    @Test
    fun `embedded json has the english material name as nameEn`() {
        val file = script()
        val (code, output) = run("--lang", "en", "build", file.toString(), "--export", "html")
        assertEquals(GreencodeCli.EXIT_OK, code, output)
        val html = directory.resolve("probe.html").readText()
        // "name" stays German, "nameEn" is English (quotes are not escaped inside the script element).
        assertTrue(html.contains("\"name\": \"Quarz\", \"nameEn\": \"Quartz\""), "nameEn in the embedded JSON")
        assertTrue(html.contains("window.GEM_DATA"), "JSON is embedded")
    }
}
