package org.greengemcut.scan

import java.io.ByteArrayOutputStream

/**
 * Removes metadata (EXIF/GPS, XMP, IPTC, comments, timestamps) from photos **without re-encoding**:
 * the image data stays byte for byte identical, so there is no quality loss (ADR 0009: the EXIF rotation
 * is deliberately not applied anyway). Used before photos are saved into `rohsteine/<name>/`, so that
 * sharing a project with git does not upload the recording location (Aufgabe 24).
 *
 * Throws [IllegalArgumentException] if the structure cannot be read – such a photo is rejected,
 * never saved unchanged.
 */
object PhotoMetadata {
    /** [strip] for the raw bytes of a JPEG or PNG file. */
    fun strip(bytes: ByteArray): ByteArray =
        when {
            bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> stripJpeg(bytes)
            bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(PNG_SIGNATURE) -> stripPng(bytes)
            else -> throw IllegalArgumentException(ScanTexts.get("metadata.notPhoto"))
        }

    private val PNG_SIGNATURE =
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    private val ICC_PROFILE = "ICC_PROFILE\u0000".toByteArray(Charsets.ISO_8859_1)

    /**
     * JPEG: walk the segments from SOI. Keep APP0 (JFIF), APP2 only with the `ICC_PROFILE` marker,
     * APP14 (Adobe, affects color conversion) and all non-APP segments (DQT, DHT, SOF, DRI …).
     * Drop all other APPn (APP1 = Exif/XMP, APP13 = IPTC, …) and COM. From SOS copy the rest
     * unchanged up to and including EOI; everything after EOI (thumbnails, vendor appendices) is dropped.
     */
    private fun stripJpeg(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(bytes, 0, 2) // SOI
        var pos = 2
        while (pos < bytes.size) {
            if (bytes[pos] != 0xFF.toByte()) throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.markerExpected", pos))
            var markerPos = pos
            while (markerPos < bytes.size && bytes[markerPos] == 0xFF.toByte()) markerPos++
            if (markerPos >= bytes.size) throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.endsInMarker"))
            val marker = bytes[markerPos].toInt() and 0xFF
            if (marker == 0xD9 || marker == 0x01 || marker in 0xD0..0xD7) {
                // EOI before SOS or a stand-alone marker outside the scan data: no image data.
                throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.noSos"))
            }
            val lenPos = markerPos + 1
            if (lenPos + 2 > bytes.size) throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.segmentLengthMissing"))
            val length = ((bytes[lenPos].toInt() and 0xFF) shl 8) or (bytes[lenPos + 1].toInt() and 0xFF)
            if (length < 2 || lenPos + length > bytes.size) throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.segmentIncomplete"))
            val segmentEnd = lenPos + length
            when {
                marker == 0xDA -> {
                    // SOS: entropy-coded data follows. Copy through EOI, drop the rest.
                    out.write(bytes, pos, segmentEnd - pos)
                    val eoi = findEoi(bytes, segmentEnd)
                    out.write(bytes, segmentEnd, eoi + 2 - segmentEnd)
                    return out.toByteArray()
                }
                marker in 0xE0..0xEF -> {
                    val keep =
                        when (marker) {
                            0xE0 -> true // APP0 (JFIF)
                            0xE2 -> startsWith(bytes, lenPos + 2, ICC_PROFILE) // APP2 with ICC profile only
                            0xEE -> true // APP14 (Adobe)
                            else -> false
                        }
                    if (keep) out.write(bytes, pos, segmentEnd - pos)
                }
                marker == 0xFE -> {
                    // COM (comment): dropped.
                }
                else -> out.write(bytes, pos, segmentEnd - pos)
            }
            pos = segmentEnd
        }
        throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.noSos"))
    }

    /** First EOI (FF D9) at or after [from]; inside scan data FF is always stuffed or a RST marker, so this is the real end. */
    private fun findEoi(
        bytes: ByteArray,
        from: Int,
    ): Int {
        var i = from
        while (i + 1 < bytes.size) {
            if (bytes[i] == 0xFF.toByte() && bytes[i + 1] == 0xD9.toByte()) return i
            i++
        }
        throw IllegalArgumentException(ScanTexts.get("metadata.jpeg.noEoi"))
    }

    private fun startsWith(
        bytes: ByteArray,
        offset: Int,
        prefix: ByteArray,
    ): Boolean {
        if (offset + prefix.size > bytes.size) return false
        for (i in prefix.indices) {
            if (bytes[offset + i] != prefix[i]) return false
        }
        return true
    }

    /**
     * PNG: copy the chunks, but drop `eXIf`, `tEXt`, `zTXt`, `iTXt` and `tIME`.
     * Every kept chunk stays individually with its CRC; nothing is recalculated.
     */
    private fun stripPng(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(bytes, 0, 8) // signature
        var pos = 8
        while (pos < bytes.size) {
            if (pos + 8 > bytes.size) throw IllegalArgumentException(ScanTexts.get("metadata.png.chunkHeaderIncomplete"))
            val length = readInt(bytes, pos)
            if (length < 0 || pos + 12 + length > bytes.size) throw IllegalArgumentException(ScanTexts.get("metadata.png.chunkIncomplete"))
            val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
            val chunkEnd = pos + 12 + length
            if (type !in DROPPED_CHUNKS) out.write(bytes, pos, chunkEnd - pos)
            if (type == "IEND") return out.toByteArray()
            pos = chunkEnd
        }
        throw IllegalArgumentException(ScanTexts.get("metadata.png.noIend"))
    }

    private val DROPPED_CHUNKS = setOf("eXIf", "tEXt", "zTXt", "iTXt", "tIME")

    private fun readInt(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
}
