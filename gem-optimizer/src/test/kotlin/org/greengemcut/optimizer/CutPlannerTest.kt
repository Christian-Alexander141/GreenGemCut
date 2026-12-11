package org.greengemcut.optimizer

import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.materials.Tone
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CutPlannerTest {
    private val quartz = MaterialDatabase.builtIn.find("quartz")!!
    private val topaz = MaterialDatabase.builtIn.find("topaz")!!

    // --- Rough stone from measurements ---

    @Test
    fun `the fill of a superellipsoid matches the known shapes`() {
        assertEquals(PI / 6, RoughEstimate.fill(2.0), 1e-9, "ellipsoid")
        assertEquals(1.0 / 6, RoughEstimate.fill(1.0), 1e-9, "octahedron")
        assertTrue(RoughEstimate.fill(40.0) > 0.95, "approaches the box")
        assertEquals(3.5, RoughEstimate.exponentFor(RoughEstimate.fill(3.5)), 1e-6)
    }

    @Test
    fun `without a weight the rough is an ellipsoid of the measured size`() {
        val estimate = RoughEstimate.stone("Kiesel", RoughMeasurements(12.0, 9.0, 7.0), quartz)

        assertEquals(2.0, estimate.exponent)
        assertEquals(PI / 6 * 12.0 * 9.0 * 7.0, estimate.stone.volume, PI / 6 * 756.0 * 0.02)
        val (low, high) = estimate.stone.grid.occupiedBox()!!
        assertEquals(12.0, high.x - low.x, 0.3)
        assertEquals(9.0, high.y - low.y, 0.3)
        assertEquals(7.0, high.z - low.z, 0.3)
        assertTrue(
            estimate.stone.info
                .getValue("Maße")
                .startsWith("12,0 × 9,0 × 7,0"),
        )
    }

    @Test
    fun `a weight makes the model as heavy as the stone`() {
        val measurements = RoughMeasurements(10.0, 8.0, 6.0)
        val carats = quartz.caratWeight(0.7 * measurements.boxVolume)

        val estimate = RoughEstimate.stone("Kantig", measurements.copy(caratWeight = carats), quartz)

        assertTrue(estimate.exponent > 2.5, "fuller than an ellipsoid: ${estimate.exponent}")
        assertEquals(carats, estimate.stone.caratWeight(quartz), carats * 0.02)
    }

    @Test
    fun `a weight the box cannot hold is rejected`() {
        val measurements = RoughMeasurements(5.0, 5.0, 5.0)
        val tooHeavy = RoughEstimate.maxCarats(measurements, quartz) * 1.1

        val error =
            assertFailsWith<IllegalArgumentException> {
                RoughEstimate.stone("Zu schwer", measurements.copy(caratWeight = tooHeavy), quartz)
            }
        assertTrue(error.message!!.contains("höchstens"), error.message)
    }

    @Test
    fun `a weight too light for an estimate is rejected`() {
        val measurements = RoughMeasurements(10.0, 10.0, 10.0)
        val minimum = RoughEstimate.minCarats(measurements, quartz)
        assertEquals(RoughEstimate.maxCarats(measurements, quartz) / 6, minimum, 0.01, "double pyramid fills a sixth")

        val error =
            assertFailsWith<IllegalArgumentException> {
                RoughEstimate.stone("Zu leicht", measurements.copy(caratWeight = 0.5), quartz)
            }
        assertTrue(error.message!!.contains("mindestens"), error.message)
        val shown = Math.round(minimum * 100) / 100.0
        assertEquals(1.0, RoughEstimate.stone("Knapp", measurements.copy(caratWeight = shown), quartz).exponent, 0.05)
    }

    // --- Decision between desired and recommended cut ---

    private fun candidate(
        family: CutFamily,
        light: Double = 0.6,
        carats: Double = 2.0,
        width: Double = 8.0,
    ) = Candidate(family, light, carats, width)

    @Test
    fun `without a wish the recommendation is taken`() {
        val (outcome, _) = PlanRules.decide(null, null, candidate(CutFamily.BRILLIANT), Clarity.VS)
        assertEquals(PlanOutcome.NO_WISH, outcome)
    }

    @Test
    fun `the desired cut stays when it is the best one`() {
        val brilliant = candidate(CutFamily.BRILLIANT)
        assertEquals(PlanOutcome.DESIRED_FITS, PlanRules.decide(CutFamily.BRILLIANT, brilliant, brilliant, Clarity.VS).first)
    }

    @Test
    fun `a slightly better cut is not worth a question`() {
        val (outcome, _) =
            PlanRules.decide(
                CutFamily.BRILLIANT,
                candidate(CutFamily.BRILLIANT, light = 0.60, carats = 2.00),
                candidate(CutFamily.CUSHION, light = 0.61, carats = 2.06),
                Clarity.VS,
            )
        assertEquals(PlanOutcome.DESIRED_FITS, outcome)
    }

    @Test
    fun `a clearly heavier cut leads to a question`() {
        val (outcome, reasons) =
            PlanRules.decide(
                CutFamily.BRILLIANT,
                candidate(CutFamily.BRILLIANT, carats = 2.0),
                candidate(CutFamily.OVAL, carats = 2.6),
                Clarity.VS,
            )
        assertEquals(PlanOutcome.BETTER_CUT_FOUND, outcome)
        assertTrue(reasons.any { it.contains("30 % schwerer") }, reasons.toString())
        assertTrue(reasons.last().contains("2,60 ct"), "figures of both cuts")
    }

    @Test
    fun `a step cut with inclusions leads to a question even when it is heavier`() {
        val (outcome, reasons) =
            PlanRules.decide(
                CutFamily.STEP,
                candidate(CutFamily.STEP, carats = 3.0),
                candidate(CutFamily.CUSHION, carats = 2.5),
                Clarity.SI,
            )
        assertEquals(PlanOutcome.BETTER_CUT_FOUND, outcome)
        assertTrue(reasons.first().contains("Einschlüsse"))
    }

    @Test
    fun `the desired cut is replaced only when it is not feasible`() {
        val recommended = candidate(CutFamily.BRILLIANT)

        val missing = PlanRules.decide(CutFamily.OVAL, null, recommended, Clarity.VS)
        assertEquals(PlanOutcome.DESIRED_NOT_FEASIBLE, missing.first)
        assertTrue(missing.second.single().contains("passt mit dem Sicherheitsabstand nicht"))

        val tiny = PlanRules.decide(CutFamily.OVAL, candidate(CutFamily.OVAL, width = 0.8), recommended, Clarity.VS)
        assertEquals(PlanOutcome.DESIRED_NOT_FEASIBLE, tiny.first)
        assertTrue(tiny.second.single().contains("0,80 mm"))
    }

    @Test
    fun `nothing fits when even the best stone is too small`() {
        assertEquals(PlanOutcome.NOTHING_FITS, PlanRules.decide(CutFamily.OVAL, null, null, Clarity.VS).first)
        assertEquals(
            PlanOutcome.NOTHING_FITS,
            PlanRules.decide(null, null, candidate(CutFamily.BRILLIANT, width = 0.6), Clarity.VS).first,
        )
    }

    // --- The whole check ---

    @Test
    fun `the wizard asks before replacing a step cut in an included stone`() {
        val estimate = RoughEstimate.stone("Bergkristall", RoughMeasurements(11.0, 9.0, 7.0), quartz)
        val request =
            CutRequest(
                "Bergkristall",
                quartz,
                Clarity.P1,
                desired = CutFamily.STEP,
                families = setOf(CutFamily.STEP, CutFamily.BRILLIANT),
            )

        val started = System.nanoTime()
        val plan = CutPlanner.plan(estimate.stone, request, EstimatedRough.AXIS_NAMES, estimate.notes)
        println("Prüfung: ${(System.nanoTime() - started) / 1_000_000} ms, ${plan.outcome}, ${plan.reasons}")

        assertEquals(PlanOutcome.BETTER_CUT_FOUND, plan.outcome)
        assertTrue(plan.needsDecision)
        assertEquals(CutFamily.STEP, plan.chosen(keepDesired = true)?.family)
        assertEquals(CutFamily.BRILLIANT, plan.chosen(keepDesired = false)?.family)

        val kept = plan.script(keepDesired = true)
        val switched = plan.script(keepDesired = false)
        for (script in listOf(kept, switched)) {
            assertNotNull(CutOptimizer.compile(script), "the skeleton compiles:\n$script")
            assertTrue(script.contains("// Angelegt mit dem Schliff-Assistenten."))
            assertTrue(script.contains("// Reinheit: P1"))
            assertTrue(script.contains("Modell aus Maßen geschätzt"))
            assertTrue(script.contains("// Die Steinachse (Tafel bis Kalette) liegt entlang der "), script)
            assertTrue(script.contains("// ${CutOptimizer.DISCLAIMER}"))
        }
        assertTrue(kept.contains("beibehalten, obwohl der Rundbrillant besser passt"))
        assertTrue(switched.contains("ersetzt durch den Rundbrillanten, der besser passt"))
        assertTrue(switched.contains("outline   round"))
    }

    @Test
    fun `a tiny rough gives a skeleton that is not fitted`() {
        val estimate = RoughEstimate.stone("Splitter", RoughMeasurements(0.9, 0.8, 0.6), quartz)
        val request = CutRequest("Splitter", quartz, Clarity.VS, desired = CutFamily.BRILLIANT, families = setOf(CutFamily.BRILLIANT))

        val plan = CutPlanner.plan(estimate.stone, request, EstimatedRough.AXIS_NAMES)

        assertEquals(PlanOutcome.NOTHING_FITS, plan.outcome)
        assertNull(plan.chosen())
        val script = plan.script()
        assertNotNull(CutOptimizer.compile(script), script)
        assertTrue(script.contains("// Nicht eingepasst"))
        assertTrue(script.contains("Kein Schliff passt in den Rohstein"))
    }

    @Test
    fun `variety and colour go into the script`() {
        val estimate = RoughEstimate.stone("Amethyst", RoughMeasurements(0.9, 0.8, 0.6), quartz)
        val amethyst = quartz.variety("amethyst")
        val request =
            CutRequest(
                "Amethyst",
                quartz,
                Clarity.VS,
                desired = CutFamily.BRILLIANT,
                families = setOf(CutFamily.BRILLIANT),
                variety = amethyst,
                color = BodyColor.Named(Hue.VIOLET, Tone.DARK),
            )

        val script = CutPlanner.plan(estimate.stone, request, EstimatedRough.AXIS_NAMES).script()

        assertTrue(script.contains("    material  amethyst\n    color     violet dark\n"), script)
        val gem = assertNotNull(CutOptimizer.compile(script), script)
        assertEquals(amethyst, gem.variety)
        assertEquals(BodyColor.Named(Hue.VIOLET, Tone.DARK), gem.color)
    }

    @Test
    fun `material and clarity add hints for the cutter`() {
        val estimate = RoughEstimate.stone("Topas", RoughMeasurements(9.0, 9.0, 7.0), topaz)
        val request = CutRequest("Topas", topaz, Clarity.P2, desired = null, families = setOf(CutFamily.BRILLIANT))

        val plan = CutPlanner.plan(estimate.stone, request, EstimatedRough.AXIS_NAMES, estimate.notes)

        assertEquals(PlanOutcome.NO_WISH, plan.outcome)
        assertTrue(plan.notes.any { it.contains("spaltet vollkommen") }, plan.notes.toString())
        assertTrue(plan.notes.any { it.contains("Cabochon") })
        assertTrue(plan.script().contains("// Hinweis: Topas spaltet vollkommen"))
    }
}
