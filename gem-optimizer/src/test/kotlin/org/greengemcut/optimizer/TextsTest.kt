package org.greengemcut.optimizer

import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.rough.VoxelGrid
import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The language files of gem-optimizer (ADR 0018): pair complete, English samples, identical Greencode de/en. */
class TextsTest {
    private val quartz = MaterialDatabase.builtIn.find("quartz")!!

    @AfterTest
    fun reset() = Texts.reset()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.optimizer.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/optimizer/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `a reason of the cut search is english in english`() {
        val recommended = Candidate(CutFamily.BRILLIANT, 0.50, 2.0, 8.0)
        val desired = Candidate(CutFamily.STEP, 0.40, 1.0, 8.0)
        Texts.use(UiLanguage.ENGLISH)
        val (outcome, reasons) = PlanRules.decide(CutFamily.STEP, desired, recommended, Clarity.SI)
        assertEquals(PlanOutcome.BETTER_CUT_FOUND, outcome)
        assertTrue(reasons.any { it.contains("returns clearly more light") }, reasons.toString())
        assertTrue(reasons.any { it.contains("round brilliant: 2.00 ct, light return 50 %") }, reasons.toString())
        assertEquals("round brilliant", CutFamily.BRILLIANT.label(UiLanguage.ENGLISH))
        assertEquals("step cut", CutFamily.STEP.label(UiLanguage.ENGLISH))
        Texts.use(UiLanguage.GERMAN)
        val (_, reasonsDe) = PlanRules.decide(CutFamily.STEP, desired, recommended, Clarity.SI)
        assertTrue(reasonsDe.any { it.contains("wirft deutlich mehr Licht zurück") }, reasonsDe.toString())
        assertTrue(reasonsDe.any { it.contains("Rundbrillant: 2,00 ct, Lichtrückgabe 50 %") }, reasonsDe.toString())
        assertEquals("Rundbrillant", CutFamily.BRILLIANT.label(UiLanguage.GERMAN))
    }

    @Test
    fun `the generated greencode is identical in german and english except for comments and both compile`() {
        val rough = RoughStone("Ei", ellipsoid(8.0, 5.5, 6.0), RoughFrame.ON_DOP)
        val settings = OptimizerSettings(quartz, families = setOf(CutFamily.SIMPLE_ROUND))

        Texts.use(UiLanguage.GERMAN)
        val scriptDe =
            CutOptimizer
                .optimize(rough, settings)
                .suggestions
                .first()
                .script
        Texts.use(UiLanguage.ENGLISH)
        val scriptEn =
            CutOptimizer
                .optimize(rough, settings)
                .suggestions
                .first()
                .script

        fun withoutComments(script: String) =
            script
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("//") }
                .map { it.substringBefore("//").trimEnd() }
                .toList()

        assertEquals(withoutComments(scriptDe), withoutComments(scriptEn))
        assertTrue(scriptDe.contains("// Lichtrückgabe"), "German comment")
        assertTrue(scriptEn.contains("// Light return"), "English comment")
        assertNotNull(CutOptimizer.compile(scriptDe), "German script compiles")
        assertNotNull(CutOptimizer.compile(scriptEn), "English script compiles")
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
                    if ((p.x / a) * (p.x / a) + (p.y / b) * (p.y / b) + (p.z / c) * (p.z / c) <= 1.0) grid[i, j, k] = true
                }
            }
        }
        return grid
    }
}
