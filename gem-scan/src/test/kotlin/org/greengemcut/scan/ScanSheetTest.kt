package org.greengemcut.scan

import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScanSheetTest {
    @Test
    fun `markers stay out of the free square and off each other`() {
        val markers = ScanSheet.markers
        assertEquals(37, markers.size)
        assertEquals(markers.indices.toList(), markers.map { it.id })
        for (marker in markers) {
            val corners = (0..3).map { marker.corner(it) }
            val outside = corners.all { max(abs(it[0]), abs(it[1])) >= ScanSheet.FREE_HALF_WIDTH - 1e-9 }
            val inside = corners.all { max(abs(it[0]), abs(it[1])) <= ScanSheet.FREE_HALF_WIDTH + 1e-9 }
            assertTrue(outside || !inside, "Marker ${marker.id} lies in the free square")
            // All corners on the page with a margin
            for (c in corners) {
                assertTrue(ScanSheet.CENTER_X + c[0] in 10.0..ScanSheet.PAGE_WIDTH - 10.0)
                assertTrue(ScanSheet.CENTER_Y + c[1] in 50.0..ScanSheet.PAGE_HEIGHT - 8.0)
            }
        }
        for (a in markers) {
            for (b in markers) {
                if (a === b) continue
                val apart = abs(a.left - b.left) >= ScanSheet.MARKER_SIZE + 5.9 || abs(a.top - b.top) >= ScanSheet.MARKER_SIZE + 5.9
                assertTrue(apart, "Markers ${a.id} and ${b.id} too close")
            }
        }
    }

    @Test
    fun `pdf has a valid structure`() {
        val pdf = ScanSheet.pdf()
        val text = String(pdf, Charsets.ISO_8859_1)
        assertTrue(text.startsWith("%PDF-1.4"))
        assertTrue(text.trimEnd().endsWith("%%EOF"))
        val xref =
            text
                .substringAfterLast("startxref\n")
                .trim()
                .removeSuffix("%%EOF")
                .trim()
                .toInt()
        assertTrue(text.startsWith("xref", xref))
        // Every object offset in the table points at its object
        val entries =
            text
                .substring(xref)
                .lines()
                .drop(3)
                .takeWhile { it.endsWith(" n ") }
        assertEquals(6, entries.size)
        entries.forEachIndexed { n, entry ->
            val offset = entry.substring(0, 10).toInt()
            assertTrue(text.startsWith("${n + 1} 0 obj", offset), "Object ${n + 1}")
        }
        // A4 in points and umlauts in WinAnsi
        assertTrue(text.contains("/MediaBox [0 0 595.2756 841.8898]"))
        assertTrue(text.contains("f\\374r Rohsteine"))
    }

    @Test
    fun `all markers are found in a straight picture of the sheet`() {
        val pixelsPerMm = 5.0
        val image = ScanSheet.raster(pixelsPerMm)
        val found = MarkerDetector().detect(image)
        assertEquals(ScanSheet.markers.map { it.id }.toSet(), found.map { it.id }.toSet())
        for (sighting in found) {
            val marker = ScanSheet.marker(sighting.id)!!
            for (c in 0..3) {
                val expected = marker.corner(c)
                val x = (ScanSheet.CENTER_X + expected[0]) * pixelsPerMm
                val y = (ScanSheet.PAGE_HEIGHT - ScanSheet.CENTER_Y - expected[1]) * pixelsPerMm
                assertEquals(x, sighting.corners[2 * c], 0.6, "Marker ${sighting.id} corner $c x")
                assertEquals(y, sighting.corners[2 * c + 1], 0.6, "Marker ${sighting.id} corner $c y")
            }
        }
    }
}
