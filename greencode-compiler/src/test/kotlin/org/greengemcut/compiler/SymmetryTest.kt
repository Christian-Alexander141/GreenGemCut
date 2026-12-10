package org.greengemcut.compiler

import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals

class SymmetryTest {
    @Test
    fun `orbit without mirror repeats the index around the gear`() {
        assertEquals(listOf(3, 27, 51, 75), Symmetry(4, mirror = false).orbit(3, 96))
    }

    @Test
    fun `mirror adds the mirror images`() {
        assertEquals(listOf(3, 9, 15, 21, 27, 33, 39, 45, 51, 57, 63, 69, 75, 81, 87, 93), Symmetry(8, mirror = true).orbit(3, 96))
        assertEquals(listOf(12, 36, 60, 84), Symmetry(2, mirror = true).orbit(12, 96))
    }

    @Test
    fun `facets on a mirror line are not doubled and index 0 is written as the gear size`() {
        assertEquals(listOf(12, 24, 36, 48, 60, 72, 84, 96), Symmetry(8, mirror = true).orbit(96, 96))
        assertEquals(listOf(12, 24, 36, 48, 60, 72, 84, 96), Symmetry(8, mirror = true).orbit(0, 96))
        assertEquals(listOf(24, 48, 72, 96), Symmetry(4, mirror = false).orbit(96, 96))
    }

    @Test
    fun `no symmetry keeps the single index`() {
        assertEquals(listOf(7), Symmetry(1, mirror = false).orbit(7, 96))
    }

    @Test
    fun `mirror lines next to a facet`() {
        val step = 2 * PI / 96
        // Index 3 between the mirror lines through 0 and 6: both twins (93 and 9) are equally near.
        assertEquals(listOf(0.0, 6 * step), Symmetry(8, mirror = true).mirrorBisectors(3, 96).sorted())
        // Index 3 in a 4-fold stone: the twin across 0 (index 93) is nearer than the one across 12 (index 21).
        assertEquals(listOf(0.0), Symmetry(4, mirror = true).mirrorBisectors(3, 96))
        // Index 24 in a 1-fold mirrored stone lies at right angles to the mirror line: both halves count.
        assertEquals(listOf(0.0, 48 * step), Symmetry(1, mirror = true).mirrorBisectors(24, 96).sorted())
        // On a mirror line of a 1-fold stone there is no twin.
        assertEquals(emptyList(), Symmetry(1, mirror = true).mirrorBisectors(96, 96))
        // Without mirror symmetry there are no twins.
        assertEquals(emptyList(), Symmetry(8, mirror = false).mirrorBisectors(3, 96))
    }
}
