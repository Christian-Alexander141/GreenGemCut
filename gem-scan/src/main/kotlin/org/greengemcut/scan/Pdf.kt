package org.greengemcut.scan

import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.Charset

/**
 * Writes a one-page PDF with filled boxes, polygons, lines and text in the standard Helvetica fonts. Enough for the
 * scan sheet, without a PDF library. Coordinates in mm from the bottom left corner of the page.
 */
internal object Pdf {
    private const val POINTS_PER_MM = 72.0 / 25.4
    private val WIN_ANSI: Charset = Charset.forName("windows-1252")

    fun write(
        shapes: List<SheetShape>,
        widthMm: Double,
        heightMm: Double,
    ): ByteArray {
        val content = StringBuilder()
        content.append("q ${n(POINTS_PER_MM)} 0 0 ${n(POINTS_PER_MM)} 0 0 cm\n")
        for (shape in shapes) {
            val gray = n(shape.gray)
            when (shape) {
                is SheetShape.Box -> content.append("$gray g ${n(shape.x)} ${n(shape.y)} ${n(shape.width)} ${n(shape.height)} re f\n")
                is SheetShape.Line ->
                    content.append(
                        "$gray G ${n(shape.width)} w ${n(shape.x1)} ${n(shape.y1)} m ${n(shape.x2)} ${n(shape.y2)} l S\n",
                    )
                is SheetShape.Polygon -> {
                    content.append("$gray g ")
                    shape.points.forEachIndexed { index, (x, y) -> content.append("${n(x)} ${n(y)} ${if (index == 0) "m" else "l"} ") }
                    content.append("h f\n")
                }
                is SheetShape.Text -> {
                    val font = if (shape.bold) "F2" else "F1"
                    content.append("BT /$font ${n(shape.size)} Tf $gray g ${n(shape.x)} ${n(shape.y)} Td (${text(shape.text)}) Tj ET\n")
                }
            }
        }
        content.append("Q\n")
        val stream = content.toString().toByteArray(Charsets.US_ASCII)

        val out = ByteArrayOutputStream()
        val offsets = ArrayList<Int>()

        fun obj(body: String) {
            offsets += out.size()
            out.write("${offsets.size} 0 obj\n$body\nendobj\n".toByteArray(Charsets.US_ASCII))
        }
        out.write("%PDF-1.4\n%âãÏÓ\n".toByteArray(Charsets.ISO_8859_1))
        obj("<< /Type /Catalog /Pages 2 0 R >>")
        obj("<< /Type /Pages /Kids [3 0 R] /Count 1 >>")
        obj(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${n(widthMm * POINTS_PER_MM)} ${n(heightMm * POINTS_PER_MM)}] " +
                "/Resources << /Font << /F1 5 0 R /F2 6 0 R >> >> /Contents 4 0 R >>",
        )
        offsets += out.size()
        out.write("4 0 obj\n<< /Length ${stream.size} >>\nstream\n".toByteArray(Charsets.US_ASCII))
        out.write(stream)
        out.write("endstream\nendobj\n".toByteArray(Charsets.US_ASCII))
        obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>")
        obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>")
        val xref = out.size()
        val table = StringBuilder("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
        for (offset in offsets) table.append(String.format(java.util.Locale.ROOT, "%010d 00000 n \n", offset))
        table.append("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        out.write(table.toString().toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
    }

    /** A number in PDF syntax: at most 4 decimals, no exponent. */
    private fun n(value: Double): String =
        BigDecimal(value)
            .setScale(4, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()

    /** A string literal in WinAnsi encoding; anything outside printable ASCII as an octal escape. */
    private fun text(value: String): String {
        val builder = StringBuilder()
        for (byte in value.toByteArray(WIN_ANSI)) {
            val code = byte.toInt() and 0xff
            when {
                code == '('.code || code == ')'.code || code == '\\'.code -> builder.append('\\').append(code.toChar())
                code in 32..126 -> builder.append(code.toChar())
                else -> builder.append('\\').append(String.format(java.util.Locale.ROOT, "%03o", code))
            }
        }
        return builder.toString()
    }
}
