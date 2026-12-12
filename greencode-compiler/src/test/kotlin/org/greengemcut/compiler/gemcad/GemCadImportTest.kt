package org.greengemcut.compiler.gemcad

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** GemCad `.asc` import: round trips of the reference cuts, a hand-written file, encodings and the error cases. */
class GemCadImportTest {
    private val directory =
        File(System.getProperty("greengemcut.referenceCuts") ?: kotlin.test.fail("referenceCuts not set"))

    private fun compileReference(name: String) = GreencodeCompiler.compile(SourceFile(name, File(directory, name).readText()))

    private fun convert(
        text: String,
        name: String = "probe.asc",
        width: Double = 10.0,
    ) = GemCadImport.convert(text, name, ImportOptions(targetWidthMm = width))

    // --- Round trips -----------------------------------------------------------------------------------------------

    @Test
    fun `reference cuts 1, 2 and 5 survive the round trip within 0,1 percent`() {
        for (name in listOf("01-einfacher-rundschliff.grcode", "02-rundbrillant.grcode", "05-kissenschliff.grcode")) {
            val source = SourceFile(name, File(directory, name).readText())
            val gem = assertNotNull(compileReference(name).gem, name)
            val asc = AscWriter.write(source, gem)
            val result = convert(asc, name.removeSuffix(".grcode") + ".asc", width = gem.measurements.width)
            assertNull(result.report.firstOrNull { it.severity == Severity.ERROR }?.message, "$name: ${result.report}")
            val greencode = assertNotNull(result.greencode, name)
            val back = GreencodeCompiler.compile(SourceFile("back.grcode", greencode))
            assertFalse(back.hasErrors, "$name: ${back.diagnostics.map { it.code + " " + it.message }}")
            val backGem = assertNotNull(back.gem, name)
            val deviation = abs(backGem.measurements.volume - gem.measurements.volume) / gem.measurements.volume * 100.0
            assertTrue(deviation <= 0.1, "$name: volume deviation $deviation %")
            assertEquals(gem.facetCount, backGem.facetCount, name)
            assertEquals(gem.symmetry.toString(), backGem.symmetry.toString(), name)
            assertTrue(result.report.none { it.message.contains("weicht") || it.message.contains("deviat") }, "$name: ${result.report}")
        }
    }

    // --- Hand-written file ------------------------------------------------------------------------------------------

    @Test
    fun `hand-written file with wrapped line, digit name, headers and footnote`() {
        val text = File("src/test/resources/gemcad/handwritten.asc").readText()
        val result = convert(text, "handwritten.asc")
        assertNull(result.report.firstOrNull { it.severity == Severity.ERROR }?.message, result.report.toString())
        val greencode = assertNotNull(result.greencode)
        println(greencode)
        // First H line is the stone name, the second H and the F line become notes.
        assertTrue(greencode.contains("stone \"Handgeschriebener Stein\""), greencode)
        assertTrue(greencode.contains("notes \"Zweite Kopfzeile\""), greencode)
        assertTrue(greencode.contains("notes \"90° im Winkel messen\""), greencode)
        // The wrapped a-line was joined: G1 has all 16 indexes; the G note from the continuation line is a comment.
        assertTrue(greencode.contains("G1"), greencode)
        assertTrue(greencode.contains("GemCad: Kante polieren"), greencode)
        // The digit name "1" is invalid and becomes P-something (P1 is taken by the other pavilion line).
        assertTrue(Regex("P1(_\\d+)? +angle 44\\.5").containsMatchIn(greencode), greencode)
        // Symmetry 8 mirror is detected (all planes consist of whole orbits).
        assertTrue(greencode.contains("symmetry 8 mirror"), greencode)
        // Compiles cleanly.
        val back = GreencodeCompiler.compile(SourceFile("handwritten.grcode", greencode))
        assertFalse(back.hasErrors, back.diagnostics.map { it.code + " " + it.message }.toString())
    }

    // --- Encoding ----------------------------------------------------------------------------------------------------

    @Test
    fun `windows-1252 bytes and CRLF are read correctly`() {
        // The hand-written file as Windows-1252 (the ° in the footnote as the single byte 0xB0) with CRLF endings.
        val utf8 = File("src/test/resources/gemcad/handwritten.asc").readBytes()
        val out = ArrayList<Byte>()
        var i = 0
        while (i < utf8.size) {
            if (utf8[i] == 0xC2.toByte() && utf8[i + 1] == 0xB0.toByte()) {
                out += 0xB0.toByte() // ° as a single Windows-1252 byte
                i += 2
            } else if (utf8[i] == '\n'.code.toByte()) {
                out += '\r'.code.toByte()
                out += '\n'.code.toByte()
                i++
            } else {
                out += utf8[i++]
            }
        }
        val text = AscParser.decode(out.toByteArray())
        assertTrue(text.contains("90°"), text)
        val result = convert(text, "cp1252.asc")
        assertNull(result.report.firstOrNull { it.severity == Severity.ERROR }?.message, result.report.toString())
        assertTrue(assertNotNull(result.greencode).contains("notes \"90° im Winkel messen\""), result.greencode)
    }

    // --- Notes and special cases --------------------------------------------------------------------------------------

    @Test
    fun `culet is dropped with a note`() {
        val asc = baseAsc + "a 0.0 -4.0 96 n K\n"
        val result = convert(asc)
        assertTrue(result.report.any { it.message.contains("Kalette") || it.message.contains("culet") }, result.report.toString())
        assertNull(result.report.firstOrNull { it.severity == Severity.ERROR }?.message)
        assertFalse(Regex("\\bK\\b").containsMatchIn(assertNotNull(result.greencode)))
    }

    @Test
    fun `non-matching symmetry falls back to all indexes with a note`() {
        // P1 misses index 84, so its plane is not a whole 8-fold orbit.
        val asc = baseAsc.replace("a -43.0 3.41 96 12 24 36 48 60 72 84", "a -43.0 3.41 96 12 24 36 48 60 72")
        val result = convert(asc)
        assertTrue(result.report.any { it.severity == Severity.WARNING }, result.report.toString())
        val greencode = assertNotNull(result.greencode)
        assertFalse(greencode.contains("symmetry"), greencode)
        assertTrue(greencode.contains("index 96, 6") || greencode.contains("index 96"), greencode)
    }

    @Test
    fun `a plane removed later becomes a preform`() {
        // V1 (44°, larger distance) at the same indexes is cut away completely by P1 (43°). Its G instruction
        // becomes a comment, so `preform` must go before the comment, not into it.
        val asc =
            baseAsc.replace(
                "a -43.0 3.41 96 12 24 36 48 60 72 84",
                "a -44.0 3.5 96 12 24 36 48 60 72 84 n V1 G zuerst grob\na -43.0 3.41 96 12 24 36 48 60 72 84",
            )
        val result = convert(asc)
        assertNull(result.report.firstOrNull { it.severity == Severity.ERROR }?.message, result.report.toString())
        val greencode = assertNotNull(result.greencode)
        val v1Line = greencode.lineSequence().first { it.contains("V1") }
        assertTrue(v1Line.substringBefore("//").trimEnd().endsWith(" preform"), v1Line)
        assertTrue(v1Line.contains("// GemCad: zuerst grob"), v1Line)
        val compiled = GreencodeCompiler.compile(SourceFile("probe.grcode", greencode))
        assertFalse(compiled.diagnostics.any { it.code == "GC-W011" }, compiled.diagnostics.joinToString("\n") { it.message })
    }

    @Test
    fun `a plane with a fractional index is left out with a note`() {
        val result = convert(baseAsc + "a -45.0 3.6 12.5\n")
        val greencode = assertNotNull(result.greencode, result.report.toString())
        assertTrue(result.report.any { it.severity == Severity.WARNING && it.message.contains("12.5") }, result.report.toString())
        assertFalse(greencode.contains("angle 45"), greencode)
    }

    // --- Error cases ----------------------------------------------------------------------------------------------------

    private val baseAsc =
        """
        GemCad 5.0
        g 96
        y 8 y
        I 1.544
        H Probe
        a 90.0 5.0 96 6 12 18 24 30 36 42 48 54 60 66 72 78 84 90
        a -43.0 3.41 96 12 24 36 48 60 72 84
        a 37.0 3.17 96 12 24 36 48 60 72 84
        a 0.0 1.7 96
        """.trimIndent() + "\n"

    @Test
    fun `error cases abort the import`() {
        fun fails(
            text: String,
            label: String,
        ) {
            val result = convert(text, "x.asc")
            assertTrue(result.greencode == null, "$label: expected failure, got ${result.greencode?.take(80)}")
            assertTrue(result.report.any { it.severity == Severity.ERROR }, label)
        }
        fails(baseAsc.replaceFirst("GemCad 5.0", "Hallo"), "missing GemCad line")
        fails(baseAsc.replace("g 96", "g"), "missing gear value")
        fails(baseAsc.replace("g 96", "g abc"), "gear not a number")
        fails(baseAsc.replace("g 96", "g 0"), "gear zero")
        fails(baseAsc.replace("g 96", "g 1001"), "gear above 1000")
        fails(baseAsc.replace("g 96", "g -2147483648"), "gear Int.MIN_VALUE")
        fails(baseAsc.lineSequence().filterNot { it.startsWith("a ") }.joinToString("\n"), "no a lines")
        fails(baseAsc.replace("a 90.0", "a neunzig"), "angle not a number")
        fails(baseAsc.replace("I 1.544", "I hoch"), "refractive index not a number")
        fails(baseAsc.replace("y 8 y", "y acht y"), "symmetry not a number")
        // Not closed: pavilion and girdle only, the top stays open.
        fails(baseAsc.lineSequence().filterNot { it.startsWith("a 37") || it.startsWith("a 0.0") }.joinToString("\n") + "\n", "not closed")
        // No girdle.
        fails(baseAsc.lineSequence().filterNot { it.startsWith("a 90") }.joinToString("\n") + "\n", "no girdle")
        // Two tables.
        fails(baseAsc + "a 0.0 1.8 96\n", "two tables")
    }

    @Test
    fun `a file with too many facets is refused before the body is built`() {
        // 25 pavilion lines with all 96 indexes: 2400 facets plus the base file, above the limit of 2000.
        val allIndexes = (1..96).joinToString(" ")
        val crafted = baseAsc + (1..25).joinToString("") { "a -${30 + it}.0 3.5 96 $allIndexes\n" }
        val result = convert(crafted, "x.asc")
        assertNull(result.greencode)
        val parsed = assertNotNull(AscParser.parse(crafted).file)
        val facets = parsed.planes.sumOf { it.indexes.size }
        assertTrue(facets > GemCadImport.MAX_FACETS)
        assertEquals(
            listOf(GemCadTexts.get("error.tooManyFacets", facets, GemCadImport.MAX_FACETS)),
            result.report.filter { it.severity == Severity.ERROR }.map { it.message },
        )
    }
}
