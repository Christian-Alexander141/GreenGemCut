package org.greengemcut.geometry.faceting

import org.greengemcut.geometry.Vec3
import org.greengemcut.geometry.eulerCharacteristic
import kotlin.math.PI
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val EPS = 1e-6

class FacetingEngineTest {
    private var nextTag = 0

    /** One orbit with a facet at each of the given [indexes] on a 96 gear. */
    private fun orbit(
        tier: Tier,
        angle: Double,
        indexes: List<Int>,
        mirrorBisectors: (Int) -> List<Int> = { emptyList() },
    ) = indexes.map { index ->
        FacetInstance(
            nextTag++,
            FacetOrientation.normal(tier, angle, FacetOrientation.azimuth(index, 96)),
            mirrorBisectors(index).map { FacetOrientation.azimuth(it, 96) },
        )
    }

    private fun every(
        step: Int,
        start: Int = 0,
    ) = (start until 96 step step).toList()

    private fun step(
        group: Int,
        tier: Tier,
        rule: CutRule,
        vararg orbits: List<FacetInstance>,
    ) = CutStep(group, tier, orbits.toList(), rule)

    private val round = FacetingSettings(Outline.Round(10.0), girdleThickness = 0.2)

    /** Reference cut 1 built directly from cut steps. */
    private fun simpleRound(): Pair<List<CutStep>, FacetingResult> {
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, every(12))),
                step(1, Tier.PAVILION, CutRule.Center, orbit(Tier.PAVILION, 43.0, every(12))),
                step(2, Tier.CROWN, CutRule.Girdle, orbit(Tier.CROWN, 37.0, every(12))),
                step(3, Tier.CROWN, CutRule.TableRatio(0.55), listOf(FacetInstance(nextTag++, Vec3.UNIT_Z))),
            )
        return steps to FacetingEngine(round).run(steps)
    }

    @Test
    fun `simple round cut matches the hand calculation`() {
        val (_, result) = simpleRound()
        val stone = result.stone
        val culet = 5.0 * tan(Math.toRadians(43.0))
        val crown = 2.25 * tan(Math.toRadians(37.0))

        assertEquals(emptyList(), result.problems)
        assertEquals(-culet, stone.minAlong(Vec3.UNIT_Z), EPS)
        assertEquals(-culet, result.centers.getValue(Tier.PAVILION), EPS)
        assertEquals(0.2 + crown, stone.maxAlong(Vec3.UNIT_Z), EPS)
        assertEquals(10.0, stone.extentAlong(Vec3.UNIT_X), EPS)
        assertEquals(25, stone.faces.size)

        // Octagon with inradius r has area 8·tan(22.5°)·r²: pyramid + prism + frustum.
        fun area(r: Double) = 8.0 * tan(PI / 8.0) * r * r
        val frustum = crown / 3.0 * (area(5.0) + area(2.75) + kotlin.math.sqrt(area(5.0) * area(2.75)))
        assertEquals(area(5.0) * culet / 3.0 + area(5.0) * 0.2 + frustum, stone.volume(), 1e-6)
        assertEquals(2, eulerCharacteristic(stone, result.tolerance * 100))
    }

    @Test
    fun `every vertex lies inside every facet plane`() {
        val (_, result) = simpleRound()
        for (vertex in result.stone.vertices(result.tolerance)) {
            for (plane in result.planes.values) assertTrue(plane.distance(vertex) <= 1e-7, "$vertex outside $plane")
        }
    }

    @Test
    fun `meet with mirror symmetry runs through the meet point on the mirror line`() {
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, every(6))),
                step(1, Tier.PAVILION, CutRule.Center, orbit(Tier.PAVILION, 43.0, every(12))),
                step(
                    2,
                    Tier.PAVILION,
                    CutRule.Meet(listOf(1, 0)),
                    orbit(Tier.PAVILION, 44.5, every(6, start = 3)) { listOf(it - 3, it + 3) },
                ),
            )
        val result = FacetingEngine(round).run(steps)
        // No crown yet, so the top of the raw block is still there.
        assertEquals(listOf(StepProblem(2, ProblemKind.RAW_BLOCK_REMAINS)), result.problems)

        // The lower girdle facet at index 3 passes through the point where main facet 96 touches the girdle.
        val lowerGirdle = steps[2].instances.first()
        assertEquals(lowerGirdle.normal dot Vec3(5.0, 0.0, 0.0), result.planes.getValue(lowerGirdle.tag).offset, EPS)
        assertEquals(16 + 8 + 16, result.stone.faces.count { it.tag != RAW_BLOCK_TAG })
    }

    @Test
    fun `meet without mirror symmetry cuts as deep as the targets still touch`() {
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, every(6))),
                step(1, Tier.PAVILION, CutRule.Center, orbit(Tier.PAVILION, 43.0, every(12))),
                step(2, Tier.PAVILION, CutRule.Meet(listOf(1, 0)), orbit(Tier.PAVILION, 44.5, every(6, start = 3))),
            )
        val result = FacetingEngine(round).run(steps)
        assertEquals(listOf(StepProblem(2, ProblemKind.RAW_BLOCK_REMAINS)), result.problems)
        val lowerGirdle = steps[2].instances.first()
        assertEquals(lowerGirdle.normal dot Vec3(5.0, 0.0, 0.0), result.planes.getValue(lowerGirdle.tag).offset, EPS)
    }

    @Test
    fun `meet of facets that do not touch is an error`() {
        val (steps, _) = simpleRound()
        val meet = step(4, Tier.CROWN, CutRule.Meet(listOf(1, 3)), orbit(Tier.CROWN, 20.0, every(12, start = 6)))
        val result = FacetingEngine(round).run(steps + meet)
        assertEquals(listOf(StepProblem(4, ProblemKind.MEET_TARGETS_DO_NOT_TOUCH)), result.problems)
    }

    @Test
    fun `level puts the top edge of a row at the given height`() {
        val settings = FacetingSettings(Outline.Rectangle(11.0, 8.0), girdleThickness = 0.2)
        val sides = listOf(0, 24, 48, 72)
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, sides)),
                step(1, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 52.0, sides)),
                step(2, Tier.PAVILION, CutRule.Level(1.2), orbit(Tier.PAVILION, 44.0, sides)),
                step(3, Tier.PAVILION, CutRule.Level(2.6), orbit(Tier.PAVILION, 40.0, sides)),
            )
        val result = FacetingEngine(settings).run(steps)

        for ((stepIndex, height) in listOf(2 to 1.2, 3 to 2.6)) {
            for (instance in steps[stepIndex].instances) {
                val face = result.stone.faces.single { it.tag == instance.tag }
                assertEquals(-height, face.vertices.maxOf { it.z }, EPS)
            }
        }
        // The last row closes the pavilion in a keel: 1.2 / tan 52° + 1.4 / tan 44° in from the long side, then 40°.
        val keelInset = 4.0 - 1.2 / tan(Math.toRadians(52.0)) - 1.4 / tan(Math.toRadians(44.0))
        assertEquals(-(2.6 + keelInset * tan(Math.toRadians(40.0))), result.stone.minAlong(Vec3.UNIT_Z), EPS)
    }

    @Test
    fun `level beyond the stone is an error`() {
        val sides = listOf(0, 24, 48, 72)
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, sides)),
                step(1, Tier.PAVILION, CutRule.Center, orbit(Tier.PAVILION, 45.0, sides)),
                step(2, Tier.PAVILION, CutRule.Level(20.0), orbit(Tier.PAVILION, 30.0, sides)),
            )
        val result = FacetingEngine(round).run(steps)
        assertEquals(listOf(StepProblem(2, ProblemKind.LEVEL_OUTSIDE_STONE)), result.problems)
    }

    @Test
    fun `facet that removes nothing gets a warning`() {
        val (steps, _) = simpleRound()
        val again = step(4, Tier.CROWN, CutRule.Girdle, orbit(Tier.CROWN, 37.0, every(12)))
        val result = FacetingEngine(round).run(steps + again)
        assertEquals(listOf(StepProblem(4, ProblemKind.NO_EFFECT)), result.problems)
    }

    @Test
    fun `facet removed by a later facet gets a warning`() {
        val (steps, _) = simpleRound()
        // A horizontal cut at the top of the girdle removes the crown entirely.
        val lowTable = step(4, Tier.CROWN, CutRule.Depth(0.2), listOf(FacetInstance(nextTag++, Vec3.UNIT_Z)))
        val result = FacetingEngine(round).run(steps + lowTable)
        assertTrue(StepProblem(2, ProblemKind.REMOVED_LATER) in result.problems, result.problems.toString())
    }

    @Test
    fun `stone without crown keeps parts of the raw block`() {
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, every(12))),
                step(1, Tier.PAVILION, CutRule.Center, orbit(Tier.PAVILION, 43.0, every(12))),
            )
        val result = FacetingEngine(round).run(steps)
        assertEquals(listOf(StepProblem(1, ProblemKind.RAW_BLOCK_REMAINS)), result.problems)
    }

    @Test
    fun `cutting away the whole stone stops with an error`() {
        val steps =
            listOf(
                step(0, Tier.PAVILION, CutRule.Girdle, orbit(Tier.PAVILION, 90.0, every(12))),
                // x ≤ −1 and −x ≤ −1 leave nothing.
                step(1, Tier.PAVILION, CutRule.Depth(-1.0), orbit(Tier.PAVILION, 90.0, listOf(0, 48))),
            )
        val result = FacetingEngine(round).run(steps)
        assertEquals(listOf(StepProblem(1, ProblemKind.STONE_EMPTY)), result.problems)
    }

    @Test
    fun `table ratio that the crown cannot reach is an error`() {
        val (steps, _) = simpleRound()
        val withHugeTable = steps.dropLast(1) + step(3, Tier.CROWN, CutRule.TableRatio(1.2), listOf(FacetInstance(nextTag++, Vec3.UNIT_Z)))
        val result = FacetingEngine(round).run(withHugeTable)
        assertEquals(listOf(StepProblem(3, ProblemKind.TABLE_RATIO_UNREACHABLE)), result.problems)
    }
}
