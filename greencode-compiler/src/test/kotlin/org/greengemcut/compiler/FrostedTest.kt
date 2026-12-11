package org.greengemcut.compiler

import org.greengemcut.lang.SourceFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** `frosted` marks the facets of a line as matt; the geometry must stay exactly the same. */
class FrostedTest {
    private val script =
        """
        greencode 0.1
        stone "Rundschliff" {
            material quartz
            gear 96
            symmetry 8 mirror
            outline round 10 mm
            pavilion {
                G1 angle 90.0 index 96 girdle
                P1 angle 43.0 index 96 center
            }
            crown {
                C1 angle 37.0 index 96 girdle
                T table ratio 55 %
            }
        }
        """.trimIndent()

    private fun compile(text: String) = GreencodeCompiler.compile(SourceFile("frosted.grcode", text))

    @Test
    fun `frosted marks all facets of the line and nothing else`() {
        val frosted = script.replace("center", "center frosted")
        val gem = assertNotNull(compile(frosted).gem)
        assertEquals(8, gem.facets.count { it.name == "P1" && it.frosted })
        assertEquals(0, gem.facets.count { it.name != "P1" && it.frosted })
        assertEquals(25, gem.facetCount)
    }

    @Test
    fun `frosted does not change the geometry`() {
        val plain = assertNotNull(compile(script).gem)
        val frosted = script.replace("center", "center frosted")
        val withFrosted = assertNotNull(compile(frosted).gem)
        assertEquals(plain.facetCount, withFrosted.facetCount)
        assertEquals(plain.measurements.volume, withFrosted.measurements.volume, 1e-9)
        assertEquals(
            plain.facets.map { it.name to it.kind to it.vertices },
            withFrosted.facets.map { it.name to it.kind to it.vertices },
        )
    }
}
