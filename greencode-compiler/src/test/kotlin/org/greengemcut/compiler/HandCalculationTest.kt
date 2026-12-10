package org.greengemcut.compiler

import org.greengemcut.lang.SourceFile
import java.io.File
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Reference cut 1 against the hand calculation in section 11 of the specification. */
class HandCalculationTest {
    private val gem =
        assertNotNull(
            GreencodeCompiler
                .compile(
                    SourceFile(
                        "01-einfacher-rundschliff.grcode",
                        File(System.getProperty("greengemcut.referenceCuts"), "01-einfacher-rundschliff.grcode").readText(),
                    ),
                ).gem,
        )
    private val m = gem.measurements

    private fun tanDeg(degrees: Double) = tan(Math.toRadians(degrees))

    /** Area of a regular octagon with inradius [r]. */
    private fun octagon(r: Double) = 8.0 * tan(PI / 8.0) * r * r

    private val pavilion = 5.0 * tanDeg(43.0)
    private val crown = (5.0 - 2.75) * tanDeg(37.0)

    @Test
    fun `facet counts`() {
        assertEquals(25, gem.facetCount)
        assertEquals(8, gem.facetCount(FacetKind.PAVILION))
        assertEquals(8, gem.facetCount(FacetKind.GIRDLE))
        assertEquals(8, gem.facetCount(FacetKind.CROWN))
        assertEquals(1, gem.facetCount(FacetKind.TABLE))
    }

    @Test
    fun `main dimensions`() {
        assertEquals(10.0, m.length, 1e-9)
        assertEquals(10.0, m.width, 1e-9)
        assertEquals(pavilion, m.pavilionDepth, 1e-9)
        assertEquals(crown, m.crownHeight, 1e-9)
        assertEquals(pavilion + 0.2 + crown, m.totalHeight, 1e-9)
        assertEquals(0.55, m.tableRatio!!, 1e-9)
        assertEquals(46.626, m.pavilionDepthPercent, 0.001)
    }

    @Test
    fun `volume and weight`() {
        val a1 = octagon(5.0)
        val a2 = octagon(2.75)
        val volume = a1 * pavilion / 3.0 + a1 * 0.2 + crown / 3.0 * (a1 + a2 + sqrt(a1 * a2))
        assertEquals(volume, m.volume, 1e-6)
        assertEquals(232.06, m.volume, 0.005)
        assertEquals(volume / 1000.0 * 2.65 / 0.2, m.caratWeight!!, 1e-6)
    }

    @Test
    fun `facets have the angles and indexes of the script`() {
        val mains = gem.facets.filter { it.name == "P1" }
        assertEquals(listOf(12, 24, 36, 48, 60, 72, 84, 96), mains.map { it.index }.sortedBy { it })
        for (facet in mains) {
            assertEquals(43.0, facet.angle)
            // The facet is tilted against the girdle plane by the same angle as its normal against the axis.
            assertEquals(43.0, Math.toDegrees(kotlin.math.acos(-facet.normal.z)), 1e-9)
        }
    }
}
