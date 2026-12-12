package org.greengemcut.geometry.faceting

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Support functions of the outlines (specification §5), especially the new marquise and pear. */
class OutlineTest {
    private val marquise = Outline.Marquise(length = 14.0, width = 7.0)
    private val pear = Outline.Pear(length = 12.0, width = 8.0)

    @Test
    fun `support on the axes is half length and half width`() {
        for (outline in listOf(marquise, pear)) {
            assertEquals(outline.length / 2.0, outline.support(0.0), 1e-12)
            assertEquals(outline.length / 2.0, outline.support(PI), 1e-12)
            assertEquals(outline.width / 2.0, outline.support(PI / 2.0), 1e-12)
            assertEquals(outline.width / 2.0, outline.support(-PI / 2.0), 1e-12)
        }
    }

    @Test
    fun `marquise is symmetric to both axes, pear only to the x axis`() {
        for (k in 1 until 500) {
            val theta = 2.0 * PI * k / 1000.0
            assertEquals(marquise.support(theta), marquise.support(-theta), 1e-12)
            assertEquals(marquise.support(theta), marquise.support(PI - theta), 1e-12)
            assertEquals(pear.support(theta), pear.support(-theta), 1e-12)
        }
        // The pear tip is at +x: support differs between +x and −x directions off the axis.
        assertTrue(pear.support(PI / 4.0) != pear.support(3.0 * PI / 4.0))
    }

    /** 2000 exact boundary points of the marquise: the arcs of both circles between the tips. */
    private fun marquiseBoundaryPoints(): List<Pair<Double, Double>> {
        val a = marquise.length / 2.0
        val b = marquise.width / 2.0
        val r = (a * a + b * b) / (2.0 * b)
        val tipAngle = atan2(r - b, a)
        val points = ArrayList<Pair<Double, Double>>()
        for (k in 0..2000) {
            val phi = tipAngle + (PI - 2.0 * tipAngle) * k / 2000.0
            val upper = r * cos(phi) to -(r - b) + r * sin(phi)
            points += upper
            points += upper.first to -upper.second
        }
        return points
    }

    /** 2000 exact boundary points of the pear: the round semicircle and the two tip arcs. */
    private fun pearBoundaryPoints(): List<Pair<Double, Double>> {
        val length = pear.length
        val b = pear.width / 2.0
        val xc = -length / 2.0 + b
        val a = length / 2.0 - xc
        val r = (a * a + b * b) / (2.0 * b)
        val points = ArrayList<Pair<Double, Double>>()
        for (k in 0..1000) {
            val psi = PI / 2.0 + PI * k / 1000.0
            points += (xc + b * cos(psi)) to (b * sin(psi))
        }
        val tipAngle = atan2(r - b, a)
        for (k in 0..1000) {
            val phi = tipAngle + (PI / 2.0 - tipAngle) * k / 1000.0
            val upper = (xc + r * cos(phi)) to (-(r - b) + r * sin(phi))
            points += upper
            points += upper.first to -upper.second
        }
        return points
    }

    @Test
    fun `marquise support matches the exact maximum over its arcs and tips on 2000 directions`() {
        val a = marquise.length / 2.0
        val b = marquise.width / 2.0
        val r = (a * a + b * b) / (2.0 * b)
        val points = marquiseBoundaryPoints()
        for (k in 0..2000) {
            val theta = 2.0 * PI * k / 2000.0
            val dirX = cos(theta)
            val dirY = sin(theta)
            // Closed-form support: tips plus the arc points C + r·dir that lie inside the other disk.
            var exact = a * abs(dirX)
            for (cy in listOf(r - b, -(r - b))) {
                val px = r * dirX
                val py = cy + r * dirY
                val insideOther = px * px + (py + cy) * (py + cy) <= r * r + 1e-9
                if (insideOther) exact = maxOf(exact, px * dirX + py * dirY)
            }
            assertEquals(exact, marquise.support(theta), 1e-9, "theta=$theta")
            // Convexity: no boundary point lies beyond the support in any direction.
            for ((x, y) in points) {
                assertTrue(marquise.support(theta) >= x * dirX + y * dirY - 1e-9, "theta=$theta point=($x, $y)")
            }
        }
    }

    @Test
    fun `pear support matches the exact maximum over its arcs and tip on 2000 directions`() {
        val length = pear.length
        val b = pear.width / 2.0
        val xc = -length / 2.0 + b
        val a = length / 2.0 - xc
        val r = (a * a + b * b) / (2.0 * b)
        val points = pearBoundaryPoints()
        for (k in 0..2000) {
            val theta = 2.0 * PI * k / 2000.0
            val dirX = cos(theta)
            val dirY = sin(theta)
            // Closed-form support: round semicircle (left half), tip arcs, tip point.
            val tipAngle = atan2(r - b, a) // arc of the tip part runs from here to ±90°
            var exact = Double.NEGATIVE_INFINITY
            if (dirX <= 0.0) {
                exact = maxOf(exact, xc * dirX + b)
            } else {
                // Flat edges at x = xc and the tip point.
                exact = maxOf(exact, xc * dirX + b * abs(dirY), length / 2.0 * dirX)
                // Tip arc: the circle maximiser is on the arc only for |theta| in [tipAngle, 90°].
                if (abs(dirY) >= sin(tipAngle) - 1e-12) {
                    exact = maxOf(exact, xc * dirX + r - (r - b) * abs(dirY))
                }
            }
            assertEquals(exact, pear.support(theta), 1e-9, "theta=$theta")
            for ((x, y) in points) {
                assertTrue(pear.support(theta) >= x * dirX + y * dirY - 1e-9, "theta=$theta point=($x, $y)")
            }
        }
    }

    @Test
    fun `support stays within the axis values`() {
        for (k in 0..2000) {
            val theta = 2.0 * PI * k / 2000.0
            assertTrue(marquise.support(theta) <= marquise.length / 2.0 + 1e-12)
            assertTrue(pear.support(theta) <= pear.length / 2.0 + 1e-12)
            assertTrue(pear.support(theta) >= 0.0)
        }
    }
}
