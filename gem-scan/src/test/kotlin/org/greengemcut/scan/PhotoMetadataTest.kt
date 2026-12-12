package org.greengemcut.scan

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoMetadataTest {
    private fun jpegBytes(): ByteArray {
        val image = BufferedImage(64, 48, BufferedImage.TYPE_3BYTE_BGR)
        image.setRGB(10, 10, 0xFF3366)
        return ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
    }

    private fun pngBytes(): ByteArray {
        val image = BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB)
        image.setRGB(5, 5, 0xFF3366)
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    /** A JPEG segment: marker byte, 2-byte length (including the length bytes), payload. */
    private fun segment(
        marker: Int,
        payload: ByteArray,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0xFF)
        out.write(marker)
        val length = payload.size + 2
        out.write(length shr 8)
        out.write(length and 0xFF)
        out.write(payload)
        return out.toByteArray()
    }

    /** Inserts [segments] right after SOI. */
    private fun jpegWithSegments(vararg segments: ByteArray): ByteArray {
        val jpeg = jpegBytes()
        val out = ByteArrayOutputStream()
        out.write(jpeg, 0, 2)
        for (segment in segments) out.write(segment)
        out.write(jpeg, 2, jpeg.size - 2)
        return out.toByteArray()
    }

    private fun pngChunk(
        type: String,
        data: ByteArray,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(intBytes(data.size))
        val typeBytes = type.toByteArray(Charsets.ISO_8859_1)
        out.write(typeBytes)
        out.write(data)
        val crc = CRC32()
        crc.update(typeBytes)
        crc.update(data)
        out.write(intBytes(crc.value.toInt()))
        return out.toByteArray()
    }

    private fun intBytes(value: Int): ByteArray =
        byteArrayOf(
            (value shr 24).toByte(),
            (value shr 16).toByte(),
            (value shr 8).toByte(),
            value.toByte(),
        )

    /** Inserts chunks right before IEND. */
    private fun pngWithChunks(vararg chunks: ByteArray): ByteArray {
        val png = pngBytes()
        val iend = png.size - 12 // IEND: length 0, type, CRC
        assertEquals("IEND", String(png, iend + 4, 4, Charsets.ISO_8859_1))
        val out = ByteArrayOutputStream()
        out.write(png, 0, iend)
        for (chunk in chunks) out.write(chunk)
        out.write(png, iend, 12)
        return out.toByteArray()
    }

    private fun contains(
        haystack: ByteArray,
        needle: ByteArray,
    ): Boolean {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }

    private fun assertSamePixels(
        original: ByteArray,
        stripped: ByteArray,
    ) {
        val a = ImageIO.read(original.inputStream())
        val b = ImageIO.read(stripped.inputStream())
        assertEquals(a.width, b.width)
        assertEquals(a.height, b.height)
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                assertEquals(a.getRGB(x, y), b.getRGB(x, y), "pixel $x,$y")
            }
        }
    }

    @Test
    fun `a plain jpeg stays byte identical`() {
        val jpeg = jpegBytes()
        assertContentEquals(jpeg, PhotoMetadata.strip(jpeg))
    }

    @Test
    fun `jpeg exif iptc and comments are removed, jfif icc and adobe stay, pixels identical`() {
        val app1 =
            segment(
                0xE1,
                "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1) + "GPS".toByteArray() + ByteArray(64) { (it + 1).toByte() },
            )
        val app2Icc = segment(0xE2, "ICC_PROFILE\u0000".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(1, 1) + ByteArray(64))
        val app2Other = segment(0xE2, "OTHER\u0000".toByteArray(Charsets.ISO_8859_1) + ByteArray(8))
        val app13 = segment(0xED, "IPTC".toByteArray() + ByteArray(16))
        // APP14 (Adobe) is exactly 14 bytes long: "Adobe" plus version, flags and the transform byte (1 = YCbCr,
        // otherwise ImageIO refuses to read the file).
        val app14 = segment(0xEE, "Adobe".toByteArray(Charsets.ISO_8859_1) + ByteArray(6) + byteArrayOf(1))
        val com = segment(0xFE, "Kommentar".toByteArray())
        val original = jpegWithSegments(app1, app2Icc, app2Other, app13, app14, com)

        val stripped = PhotoMetadata.strip(original)

        assertFalse(contains(stripped, "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1)), "no APP1/Exif")
        assertFalse(contains(stripped, byteArrayOf(0xFF.toByte(), 0xE1.toByte())), "no APP1 marker")
        assertFalse(contains(stripped, byteArrayOf(0xFF.toByte(), 0xED.toByte())), "no APP13")
        assertFalse(contains(stripped, byteArrayOf(0xFF.toByte(), 0xFE.toByte())), "no COM")
        assertFalse(contains(stripped, "OTHER".toByteArray()), "APP2 without ICC_PROFILE dropped")
        assertTrue(contains(stripped, byteArrayOf(0xFF.toByte(), 0xE0.toByte())), "APP0 JFIF kept")
        assertTrue(contains(stripped, "ICC_PROFILE".toByteArray(Charsets.ISO_8859_1)), "APP2 ICC kept")
        assertTrue(contains(stripped, byteArrayOf(0xFF.toByte(), 0xEE.toByte())), "APP14 Adobe kept")
        assertSamePixels(original, stripped)
    }

    @Test
    fun `bytes after eoi are dropped`() {
        val jpeg = jpegBytes()
        val withGarbage = jpeg + "ZWEITBILD".toByteArray() + jpeg
        assertContentEquals(PhotoMetadata.strip(jpeg), PhotoMetadata.strip(withGarbage))
        val stripped = PhotoMetadata.strip(withGarbage)
        assertEquals(0xFF.toByte(), stripped[stripped.size - 2])
        assertEquals(0xD9.toByte(), stripped[stripped.size - 1])
    }

    @Test
    fun `png text and exif chunks are removed, pixels identical`() {
        val original =
            pngWithChunks(
                pngChunk("tEXt", "Kommentar\u0000Ort zu Hause".toByteArray(Charsets.UTF_8)),
                pngChunk("eXIf", "ExifGPS".toByteArray(Charsets.ISO_8859_1)),
                pngChunk("tIME", ByteArray(7)),
            )

        val stripped = PhotoMetadata.strip(original)

        assertFalse(contains(stripped, "tEXt".toByteArray(Charsets.ISO_8859_1)), "no tEXt")
        assertFalse(contains(stripped, "eXIf".toByteArray(Charsets.ISO_8859_1)), "no eXIf")
        assertFalse(contains(stripped, "tIME".toByteArray(Charsets.ISO_8859_1)), "no tIME")
        assertFalse(contains(stripped, "Ort zu Hause".toByteArray(Charsets.UTF_8)), "no text payload")
        assertTrue(contains(stripped, "IHDR".toByteArray(Charsets.ISO_8859_1)), "IHDR kept")
        assertTrue(contains(stripped, "IDAT".toByteArray(Charsets.ISO_8859_1)), "IDAT kept")
        assertTrue(contains(stripped, "IEND".toByteArray(Charsets.ISO_8859_1)), "IEND kept")
        assertSamePixels(original, stripped)
    }

    @Test
    fun `a plain png stays byte identical`() {
        val png = pngBytes()
        assertContentEquals(png, PhotoMetadata.strip(png))
    }

    @Test
    fun `garbage and truncated files are rejected`() {
        assertFailsWith<IllegalArgumentException> { PhotoMetadata.strip(ByteArray(0)) }
        assertFailsWith<IllegalArgumentException> { PhotoMetadata.strip("hallo welt".toByteArray()) }
        assertFailsWith<IllegalArgumentException> { PhotoMetadata.strip(jpegBytes().copyOf(20)) }
        assertFailsWith<IllegalArgumentException> {
            // Valid SOI, then a segment length that runs past the end.
            PhotoMetadata.strip(
                byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x7F.toByte(), 0x10.toByte(), 1, 2, 3),
            )
        }
        assertFailsWith<IllegalArgumentException> { PhotoMetadata.strip(pngBytes().copyOf(30)) }
    }
}
