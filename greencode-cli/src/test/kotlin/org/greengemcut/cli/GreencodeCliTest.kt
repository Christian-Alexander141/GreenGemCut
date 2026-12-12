package org.greengemcut.cli

import org.greengemcut.lang.GreencodeLanguage
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GreencodeCliTest {
    private val out = ByteArrayOutputStream()
    private val err = ByteArrayOutputStream()
    private val cli = GreencodeCli(PrintStream(out, true), PrintStream(err, true))

    @TempDir
    lateinit var directory: Path

    private val stone =
        """
        greencode 0.1
        stone "CLI-Probe" {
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

    private fun script(
        name: String = "probe.grcode",
        text: String = stone,
    ): Path = directory.resolve(name).also { it.writeText(text) }

    @Test
    fun `version prints app and language version`() {
        val exitCode = cli.run(arrayOf("--version"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode)
        val printed = out.toString().trim()
        assertTrue(printed.startsWith("greencode "), printed)
        assertTrue(printed.endsWith("(${GreencodeLanguage.NAME} ${GreencodeLanguage.VERSION})"), printed)
        // The build injects the project version; the fallback "dev" would mean resource filtering is broken.
        assertTrue(!printed.contains("\${version}") && !printed.contains(" dev "), printed)
    }

    @Test
    fun `help is printed to stdout`() {
        val exitCode = cli.run(arrayOf("--help"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode)
        assertTrue(out.toString().contains("--version"))
    }

    @Test
    fun `no arguments prints usage to stderr`() {
        val exitCode = cli.run(emptyArray())

        assertEquals(GreencodeCli.EXIT_USAGE, exitCode)
        assertTrue(err.toString().contains("Aufruf: greencode"))
    }

    @Test
    fun `unknown option is rejected`() {
        val exitCode = cli.run(arrayOf("--gibtsnicht"))

        assertEquals(GreencodeCli.EXIT_USAGE, exitCode)
        assertTrue(err.toString().contains("--gibtsnicht"))
    }

    @Test
    fun `check accepts a valid script`() {
        val exitCode = cli.run(arrayOf("check", script().toString()))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        assertTrue(out.toString().contains("in Ordnung"))
    }

    @Test
    fun `check reports errors with position and exit code 1`() {
        val file = script(text = stone.replace("material quartz", "material quarz"))
        val exitCode = cli.run(arrayOf("check", file.toString()))

        assertEquals(GreencodeCli.EXIT_ERRORS, exitCode)
        val messages = err.toString()
        assertTrue(messages.contains("probe.grcode:3:5: Fehler GC-E040"), messages)
        assertTrue(messages.contains("1 Fehler, 0 Warnungen"), messages)
    }

    @Test
    fun `missing file is an IO error`() {
        val exitCode = cli.run(arrayOf("check", directory.resolve("gibtsnicht.grcode").toString()))

        assertEquals(GreencodeCli.EXIT_IO, exitCode)
        assertTrue(err.toString().contains("Datei nicht gefunden"))
    }

    @Test
    fun `build writes a self-contained html viewer by default`() {
        val exitCode = cli.run(arrayOf("build", script().toString()))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        assertTrue(out.toString().contains("Facetten:        25"))
        val html = directory.resolve("probe.html").readText()
        assertTrue(html.contains("window.GEM_DATA = {"), "stone data embedded")
        assertTrue(html.contains("\"name\": \"CLI-Probe\""))
        assertFalse(html.contains("src=\"viewer.js\""), "viewer must be inlined")
        assertTrue(html.contains("function visibleFacets()"), "viewer code inlined")
    }

    @Test
    fun `html export loads nothing from the internet`() {
        cli.run(arrayOf("build", script().toString()))

        val html = directory.resolve("probe.html").readText()
        assertTrue(html.contains("http-equiv=\"Content-Security-Policy\" content=\"${HtmlExport.CONTENT_SECURITY_POLICY}\""))
        assertTrue(HtmlExport.CONTENT_SECURITY_POLICY.startsWith("default-src 'none';"))
        assertFalse(Regex("""(src|href)\s*=\s*["']?(https?:)?//""").containsMatchIn(html), "no external resources")
        assertFalse(Regex("""\bimport\b.*\bfrom\b|importmap""").containsMatchIn(html), "no modules to fetch")
    }

    @Test
    fun `stone names cannot break out of the embedded script`() {
        cli.run(arrayOf("build", script(text = stone.replace("CLI-Probe", "</script><b>x</b>")).toString()))

        val html = directory.resolve("probe.html").readText()
        assertFalse(html.contains("</script><b>"), html.substringAfter("GEM_DATA").take(200))
        assertTrue(html.contains("\\u003c/script>\\u003cb>x\\u003c/b>"))
    }

    @Test
    fun `build exports several formats into an output directory`() {
        val target = directory.resolve("exporte")
        val exitCode = cli.run(arrayOf("build", script().toString(), "--export", "json,obj,stl", "--out", target.toString()))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        for (extension in listOf("json", "obj", "stl")) assertTrue(target.resolve("probe.$extension").exists(), extension)
        assertFalse(target.resolve("probe.html").exists())
        assertTrue(target.resolve("probe.json").readText().contains("\"format\": \"greengemcut-gem\""))
    }

    @Test
    fun `build exports a picture with the four views`() {
        val exitCode = cli.run(arrayOf("build", script().toString(), "--export", "png"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        val image = assertNotNull(ImageIO.read(directory.resolve("probe.png").toFile()), "PNG not readable")
        assertEquals(960, image.width)
        assertEquals(960, image.height)
    }

    @Test
    fun `build does not write files when the script has errors`() {
        val file = script(text = stone.replace("P1 angle 43 index 96 center", "P1 angle 43 index 96 meet G1, X"))
        val exitCode = cli.run(arrayOf("build", file.toString()))

        assertEquals(GreencodeCli.EXIT_ERRORS, exitCode)
        assertFalse(directory.resolve("probe.html").exists())
    }

    @Test
    fun `build exports a cutting guide as markdown`() {
        val exitCode = cli.run(arrayOf("build", script().toString(), "--export", "anleitung-md"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        val guide = directory.resolve("probe.anleitung.md").readText()
        assertTrue(guide.contains("# Schleifanleitung: CLI-Probe"), guide.take(200))
        assertTrue(guide.contains("| 2 | Pavillon | P1 | 43,00° | 96-12-24-36-48-60-72-84 | bis zur Mitte | 8 |"), guide)
        assertFalse(directory.resolve("probe.anleitung.html").exists())
    }

    @Test
    fun `build exports a printable cutting guide as html`() {
        val exitCode = cli.run(arrayOf("build", script().toString(), "--export", "anleitung"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        val html = directory.resolve("probe.anleitung.html").readText()
        assertTrue(html.contains("<meta charset=\"utf-8\">"), html.take(200))
        assertTrue(html.contains("<table"), html.take(500))
        assertTrue(html.contains("data:image/png;base64,"), "overview image embedded as data URI")
        assertTrue(html.contains("43,00°") && html.contains("96-12-24-36-48-60-72-84") && html.contains("bis zur Mitte"), html)
        assertFalse(html.contains("<script"), "no JavaScript on the printable page")
        assertFalse(html.contains("http://") || html.contains("https://"), "nothing is fetched from the network")
        assertFalse(directory.resolve("probe.anleitung.md").exists())
    }

    @Test
    fun `unknown export format is a usage error`() {
        val exitCode = cli.run(arrayOf("build", script().toString(), "--export", "dwg"))

        assertEquals(GreencodeCli.EXIT_USAGE, exitCode)
        assertTrue(err.toString().contains("Unbekanntes Format 'dwg'"))
    }

    private val asc =
        """
        GemCad 5.0
        g 96
        y 8 y
        I 1.544
        H CLI-Stein
        a 90.0 5.0 96 n G1 6 12 18 24 30 36 42 48
          54 60 66 72 78 84 90
        a -43.0 3.41 96 n P1 12 24 36 48 60 72 84
        a -44.5 3.49 3 n 1 15 27 39 51 63 75 87 93 81 69 57 45 33 21 9
        a 37.0 3.17 96 n C1 12 24 36 48 60 72 84
          6 18 30 42 54 66 78 90
        a 0.0 1.7 96 n T
        """.trimIndent()

    @Test
    fun `import converts an asc file to grcode`() {
        val file = directory.resolve("cli-stein.asc").also { it.writeText(asc) }

        val exitCode = cli.run(arrayOf("import", file.toString()))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        val target = directory.resolve("cli-stein.grcode")
        assertTrue(target.exists())
        val greencode = target.readText()
        assertTrue(greencode.contains("greencode 0.1"), greencode)
        assertTrue(greencode.contains("stone \"CLI-Stein\""), greencode)
        assertTrue(out.toString().contains("Geschrieben"), out.toString())
    }

    @Test
    fun `import writes to the output directory and scales to the width`() {
        val file = directory.resolve("cli-stein.asc").also { it.writeText(asc) }
        val outDir = directory.resolve("ausgabe")

        val exitCode = cli.run(arrayOf("import", file.toString(), "--out", outDir.toString(), "--width", "5"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode, err.toString())
        val greencode = outDir.resolve("cli-stein.grcode").readText()
        assertTrue(greencode.contains("outline round 5 mm"), greencode)
    }

    @Test
    fun `import refuses to overwrite without force`() {
        val file = directory.resolve("cli-stein.asc").also { it.writeText(asc) }
        assertEquals(GreencodeCli.EXIT_OK, cli.run(arrayOf("import", file.toString())), err.toString())

        val again = cli.run(arrayOf("import", file.toString()))

        assertEquals(GreencodeCli.EXIT_ERRORS, again)
        assertTrue(err.toString().contains("--force"), err.toString())
    }

    @Test
    fun `import force overwrites an existing grcode`() {
        val file = directory.resolve("cli-stein.asc").also { it.writeText(asc) }
        assertEquals(GreencodeCli.EXIT_OK, cli.run(arrayOf("import", file.toString())), err.toString())

        val forced = cli.run(arrayOf("import", file.toString(), "--force"))

        assertEquals(GreencodeCli.EXIT_OK, forced, err.toString())
    }

    @Test
    fun `import of an invalid asc file exits with errors and writes nothing`() {
        val file = directory.resolve("kaputt.asc").also { it.writeText("GemCad 5.0\ng 96\n") }

        val exitCode = cli.run(arrayOf("import", file.toString()))

        assertEquals(GreencodeCli.EXIT_ERRORS, exitCode)
        assertFalse(directory.resolve("kaputt.grcode").exists())
    }

    @Test
    fun `help lists the import command`() {
        val exitCode = cli.run(arrayOf("--help"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode)
        assertTrue(out.toString().contains("import <datei.asc>"), out.toString())
    }
}
