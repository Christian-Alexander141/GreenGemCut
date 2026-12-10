package org.greengemcut.plugin.emulator

import org.greengemcut.plugin.emulator.TestScripts.ROUND
import org.greengemcut.plugin.emulator.TestScripts.lineStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FacetDeclarationsTest {
    private val declarations = FacetDeclarations.of(ROUND)

    @Test
    fun `span of a facet group starts on its line`() {
        val span = declarations.spanOf("P1")!!

        assertEquals(lineStart(ROUND, "P1  angle"), lineStart(ROUND, ROUND.substring(span.start, span.end)))
    }

    @Test
    fun `offsets anywhere on a facet line map to its group`() {
        val start = lineStart(ROUND, "C1  angle")
        val end = ROUND.indexOf('\n', start)

        assertEquals("C1", declarations.nameAt(start))
        assertEquals("C1", declarations.nameAt(end))
        assertEquals("T", declarations.nameAt(ROUND.indexOf("table ratio")))
    }

    @Test
    fun `lines without a facet map to no group`() {
        assertNull(declarations.nameAt(ROUND.indexOf("material")))
        assertNull(declarations.nameAt(ROUND.indexOf("// Einfacher")))
        assertNull(declarations.spanOf("X9"))
    }

    @Test
    fun `semantic errors do not hide the declarations`() {
        val broken = FacetDeclarations.of(ROUND.replace("quartz", "unobtainium"))

        assertEquals("G1", broken.nameAt(ROUND.indexOf("G1")))
    }

    @Test
    fun `syntax errors leave no declarations instead of failing`() {
        val broken = FacetDeclarations.of("greencode 0.1\nstone {")

        assertNull(broken.nameAt(5))
        assertNull(FacetDeclarations.EMPTY.nameAt(0))
    }
}
