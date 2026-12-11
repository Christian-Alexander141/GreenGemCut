package org.greengemcut.optimizer

import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.rough.VoxelGrid
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CutOptimizerTest {
    private val quartz = MaterialDatabase.builtIn.find("quartz")!!

    @Test
    fun `the linear program finds the optimum of a small problem`() {
        // max x + y subject to x <= 3, y <= 2, x + 2y <= 6
        val x =
            LinearProgram.maximize(
                doubleArrayOf(1.0, 1.0),
                arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 2.0)),
                doubleArrayOf(3.0, 2.0, 6.0),
            )

        assertNotNull(x)
        assertEquals(3.0, x[0], 1e-9)
        assertEquals(1.5, x[1], 1e-9)
    }

    @Test
    fun `a simple round fills a box as far as its width allows`() {
        val rough = RoughStone("Würfel", box(half = 10.0, height = 20.0), RoughFrame.ON_DOP)
        val gem = CutOptimizer.compile(script(CutFamily.SIMPLE_ROUND))!!
        val shape = StoneShape(gem)
        val fitter = Fitter(rough, margin = 0.25)

        val pose = fitter.bestPlacement(shape, fold = 8, side = DopSide.CROWN)!!

        // Width across the octagon's flats is 10 mm at scale 1: flats against the box faces give (10 - 0.25) / 5.
        // Cell centres sit half a cell inside the box, so the hull is that much smaller.
        val expected = (10.0 - 0.05 - 0.25) / 5.0
        assertEquals(expected, pose.scale, 0.01)
        assertTrue(fitter.fitsExactly(shape, pose))
    }

    @Test
    fun `the optimizer proposes cuts that fit the rough and compile`() {
        val rough = RoughStone("Ei", ellipsoid(8.0, 5.5, 6.0), RoughFrame.ON_DOP)
        val settings = OptimizerSettings(quartz, families = setOf(CutFamily.SIMPLE_ROUND, CutFamily.OVAL))

        val started = System.nanoTime()
        val result = CutOptimizer.optimize(rough, settings)
        println("Suche: ${(System.nanoTime() - started) / 1_000_000} ms")

        assertEquals(2, result.suggestions.size)
        val recommended = result.suggestions.first()
        assertTrue(recommended.recommended)
        for (suggestion in result.suggestions) {
            println(
                "${suggestion.family.labelDe}: ${suggestion.width} mm, ${suggestion.caratWeight} ct, Licht ${suggestion.light.lightReturn}",
            )
            assertNotNull(CutOptimizer.compile(suggestion.script), "script compiles")
            assertTrue(suggestion.script.contains("// Lichtrückgabe"))
            assertTrue(suggestion.script.contains("Markierung am Dop"))
            assertTrue(suggestion.script.contains("// ${CutOptimizer.DISCLAIMER}"), "the cutter is told to check the suggestion")
            assertTrue(suggestion.yield in 0.05..0.9, "yield ${suggestion.yield}")
            // Every corner of the final stone lies inside the rough with the safety margin.
            val corners = suggestion.gem.facets.flatMap { it.vertices }
            val unscaled = suggestion.pose.copy(scale = 1.0)
            assertTrue(corners.all { rough.grid.containsWithMargin(unscaled.apply(it), 0.2) }, "${suggestion.family} fits")
        }
        // Light first: no alternative is clearly brighter than the recommendation.
        val bestLight = result.suggestions.maxOf { it.light.lightReturn }
        assertTrue(recommended.light.lightReturn >= bestLight * 0.93)
    }

    @Test
    fun `an elongated rough gives a heavier oval than a round stone`() {
        val rough = RoughStone("Länglich", ellipsoid(9.0, 5.0, 5.0), RoughFrame.ON_DOP)
        val settings = OptimizerSettings(quartz, families = setOf(CutFamily.SIMPLE_ROUND, CutFamily.OVAL))

        val result = CutOptimizer.optimize(rough, settings)

        val oval = result.suggestions.first { it.family == CutFamily.OVAL }
        val round = result.suggestions.first { it.family == CutFamily.SIMPLE_ROUND }
        assertTrue(oval.caratWeight > round.caratWeight * 1.2, "oval ${oval.caratWeight} ct, round ${round.caratWeight} ct")
        assertTrue(oval.ratio > 1.2)
    }

    @Test
    fun `the oval template keeps the culet depth on all main facets`() {
        // tan(P) * distance is the same for the flank (index 24) and the tip (index 96).
        val flank = 41.0
        val tip = CutFamily.sameDepth(flank, 5.0, 6.65)
        assertEquals(kotlin.math.tan(Math.toRadians(flank)) * 5.0, kotlin.math.tan(Math.toRadians(tip)) * 6.65, 1e-9)
        assertTrue(cos(Math.toRadians(tip)) > cos(Math.toRadians(flank)))
    }

    private fun script(family: CutFamily) =
        family.script("Test", "quartz", CutOptimizer.TEMPLATE_WIDTH, 1.0, mapOf("pavilion" to 42.0, "crown" to 36.0, "table" to 56.0))

    /** Box of cells: |x|, |y| <= half, 0 <= z <= height (dop frame). */
    private fun box(
        half: Double,
        height: Double,
    ): VoxelGrid {
        val cell = 0.1
        val n = (2 * half / cell).toInt()
        val grid = VoxelGrid(Vec3(-half, -half, 0.0), cell, n, n, (height / cell).toInt())
        for (k in 0 until grid.nz) for (j in 0 until n) grid.fillRow(0, n, j, k)
        return grid
    }

    /** Ellipsoid with half-axes a (x), b (y), c (z), standing on z = 0. */
    private fun ellipsoid(
        a: Double,
        b: Double,
        c: Double,
    ): VoxelGrid {
        val cell = 0.08
        val nx = (2 * a / cell).toInt() + 2
        val ny = (2 * b / cell).toInt() + 2
        val nz = (2 * c / cell).toInt() + 2
        val grid = VoxelGrid(Vec3(-nx * cell / 2, -ny * cell / 2, 0.0), cell, nx, ny, nz)
        for (k in 0 until nz) {
            for (j in 0 until ny) {
                for (i in 0 until nx) {
                    val p = grid.cellCenter(i, j, k)
                    val z = p.z - c
                    if (p.x * p.x / (a * a) + p.y * p.y / (b * b) + z * z / (c * c) <= 1.0) grid[i, j, k] = true
                }
            }
        }
        return grid
    }
}
