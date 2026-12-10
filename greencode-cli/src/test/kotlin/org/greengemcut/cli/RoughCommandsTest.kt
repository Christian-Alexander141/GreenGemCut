package org.greengemcut.cli

import org.greengemcut.rough.MeshImport
import org.greengemcut.rough.RoughFile
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoughCommandsTest {
    private val out = ByteArrayOutputStream()
    private val err = ByteArrayOutputStream()
    private val cli = GreencodeCli(PrintStream(out, true), PrintStream(err, true))

    @TempDir
    lateinit var directory: Path

    @Test
    fun `scanbogen writes a printable pdf`() {
        val target = directory.resolve("bogen.pdf")
        assertEquals(GreencodeCli.EXIT_OK, cli.run(arrayOf("scanbogen", "--out", target.toString())))
        assertTrue(String(target.readBytes(), Charsets.ISO_8859_1).startsWith("%PDF-1.4"))
        assertTrue(out.toString().contains("100 %"))
    }

    @Test
    fun `scan explains a folder without photos`() {
        val folder = directory.resolve("leer").createDirectories()
        folder.resolve("notiz.txt").writeText("kein Foto")
        assertEquals(GreencodeCli.EXIT_IO, cli.run(arrayOf("scan", folder.toString())))
        assertTrue(err.toString().contains("keine Fotos"), err.toString())
    }

    @Test
    fun `optimize finds a cut for an stl rough and saves the script`() {
        // An egg-shaped rough as text STL: 10 x 7 x 7 mm ellipsoid
        val stl = StringBuilder("solid ei\n")
        val rings = 24
        val steps = 32

        fun point(
            ring: Int,
            step: Int,
        ): String {
            val theta = Math.PI * ring / rings
            val phi = 2 * Math.PI * step / steps
            return "${5.0 * sin(theta) * cos(phi)} ${3.5 * sin(theta) * sin(phi)} ${3.5 * cos(theta)}"
        }
        for (ring in 0 until rings) {
            for (step in 0 until steps) {
                val a = point(ring, step)
                val b = point(ring + 1, step)
                val c = point(ring + 1, step + 1)
                val d = point(ring, step + 1)
                for (triangle in listOf(listOf(a, b, c), listOf(a, c, d))) {
                    stl.append(" facet normal 0 0 0\n  outer loop\n")
                    for (vertex in triangle) stl.append("   vertex $vertex\n")
                    stl.append("  endloop\n endfacet\n")
                }
            }
        }
        stl.append("endsolid ei\n")
        val rough = directory.resolve("ei.stl").also { it.writeText(stl.toString()) }
        // Sanity check of the test input itself
        assertTrue(MeshImport.roughStone("ei", MeshImport.readStl(rough.readBytes())).volume > 100.0)

        val target = directory.resolve("schliffe")
        val code =
            cli.run(
                arrayOf(
                    "optimize",
                    rough.toString(),
                    "--material",
                    "quartz",
                    "--familien",
                    "rund,oval",
                    "--out",
                    target.toString(),
                    "--alle",
                ),
            )
        assertEquals(GreencodeCli.EXIT_OK, code, err.toString())
        val scripts = target.listDirectoryEntries("*.grcode")
        assertEquals(2, scripts.size, out.toString())
        assertTrue(scripts.all { it.name.startsWith("ei-") })
        assertTrue(out.toString().contains("empfohlen"))
        // The saved script compiles without errors
        for (script in scripts) {
            val check = GreencodeCli(PrintStream(ByteArrayOutputStream()), PrintStream(ByteArrayOutputStream()))
            assertEquals(GreencodeCli.EXIT_OK, check.run(arrayOf("check", script.toString())), script.readText())
        }
        // Unknown family and material are explained
        assertEquals(GreencodeCli.EXIT_USAGE, cli.run(arrayOf("optimize", rough.toString(), "--material", "kryptonit")))
        assertEquals(GreencodeCli.EXIT_USAGE, cli.run(arrayOf("optimize", rough.toString(), "-m", "quartz", "--familien", "stern")))
        assertTrue(RoughFile.EXTENSION.isNotEmpty())
    }
}
