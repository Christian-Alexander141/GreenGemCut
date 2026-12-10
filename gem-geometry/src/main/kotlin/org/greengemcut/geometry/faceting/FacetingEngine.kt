package org.greengemcut.geometry.faceting

import org.greengemcut.geometry.ConvexPolyhedron
import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Tag of faces that still belong to the raw block (i.e. were never cut). */
const val RAW_BLOCK_TAG = -1

enum class ProblemKind(
    val isError: Boolean,
) {
    /** The facet line removes nothing. */
    NO_EFFECT(false),

    /** All facets of the line were removed again by later facets. */
    REMOVED_LATER(false),

    /** Parts of the raw block are left; the stone is not closed. */
    RAW_BLOCK_REMAINS(false),

    /** `meet`: the named facets do not touch, so there is no meet point. */
    MEET_TARGETS_DO_NOT_TOUCH(true),

    /** `meet`: the named facets keep touching however deep the facet is cut. */
    MEET_NOT_REACHED(true),

    /** `center` is impossible for vertical (90°) facets. */
    CENTER_VERTICAL(true),

    /** `level`: the stone does not reach this height. */
    LEVEL_OUTSIDE_STONE(true),

    /** `table ratio`: the requested table size cannot be reached. */
    TABLE_RATIO_UNREACHABLE(true),

    /** The facet line cuts away the whole stone. */
    STONE_EMPTY(true),
}

/** A problem found while cutting; [stepIndex] refers to the list of steps passed to [FacetingEngine.run]. */
data class StepProblem(
    val stepIndex: Int,
    val kind: ProblemKind,
)

data class FacetingResult(
    val stone: ConvexPolyhedron,
    /** Plane of every facet instance that was cut, by tag. */
    val planes: Map<Int, Plane>,
    /** Centre points on the axis (z coordinate) established by `center` cuts. */
    val centers: Map<Tier, Double>,
    val problems: List<StepProblem>,
    /** Tolerance used for geometric comparisons, relative to the stone size. */
    val tolerance: Double,
)

/**
 * Cuts a stone step by step: starts from a large raw block and clips it with the plane of every facet.
 * The engine knows nothing about Greencode syntax; the compiler translates facet lines into [CutStep]s.
 */
class FacetingEngine(
    private val settings: FacetingSettings,
) {
    private val scale = max(settings.outline.length, settings.outline.width)
    private val tolerance = 1e-9 * scale
    private val incidenceTolerance = 1e-8 * scale

    fun run(steps: List<CutStep>): FacetingResult {
        val half = 3.0 * scale
        var stone = ConvexPolyhedron.box(Vec3(-half, -half, -half), Vec3(half, half, half), RAW_BLOCK_TAG)
        val planes = LinkedHashMap<Int, Plane>()
        val centers = HashMap<Tier, Double>()
        val groupTags = HashMap<Int, Set<Int>>()
        val problems = ArrayList<StepProblem>()
        val effectiveSteps = HashSet<Int>()

        for ((stepIndex, step) in steps.withIndex()) {
            groupTags[step.group] = step.instances.mapTo(HashSet()) { it.tag }
            var anyEffect = false
            var failed: ProblemKind? = null

            for (orbit in step.orbits) {
                val orbitPlanes =
                    when (val rule = step.rule) {
                        is CutRule.Depth -> orbit.map { Plane(it.normal, rule.distance) }
                        CutRule.Girdle -> orbit.map { Plane(it.normal, girdleOffset(stone, step.tier, it.normal)) }
                        is CutRule.Level ->
                            levelPlanes(stone, step.tier, orbit, rule.height)
                                ?: run {
                                    failed = ProblemKind.LEVEL_OUTSIDE_STONE
                                    null
                                }
                        CutRule.Center ->
                            centerPlanes(stone, step.tier, orbit, centers)
                                ?: run {
                                    failed = ProblemKind.CENTER_VERTICAL
                                    null
                                }
                        is CutRule.Meet -> meetPlanes(stone, orbit, rule.targetGroups.map { groupTags[it].orEmpty() }) { failed = it }
                        is CutRule.TableRatio ->
                            tablePlane(stone, rule.ratio)?.let { listOf(it) }
                                ?: run {
                                    failed = ProblemKind.TABLE_RATIO_UNREACHABLE
                                    null
                                }
                    } ?: break

                for ((instance, plane) in orbit.zip(orbitPlanes)) {
                    if (stone.maxAlong(plane.normal) - plane.offset > tolerance) anyEffect = true
                    stone = stone.clip(plane, instance.tag, tolerance)
                    planes[instance.tag] = plane
                }
                if (stone.isEmpty) {
                    failed = ProblemKind.STONE_EMPTY
                    break
                }
            }

            failed?.let {
                problems += StepProblem(stepIndex, it)
                return FacetingResult(stone, planes, centers, problems, tolerance)
            }
            if (anyEffect) effectiveSteps += stepIndex else problems += StepProblem(stepIndex, ProblemKind.NO_EFFECT)
        }

        val remainingTags = stone.tags
        for ((stepIndex, step) in steps.withIndex()) {
            if (stepIndex in effectiveSteps && step.instances.none { it.tag in remainingTags }) {
                problems += StepProblem(stepIndex, ProblemKind.REMOVED_LATER)
            }
        }
        if (RAW_BLOCK_TAG in remainingTags) problems += StepProblem(steps.lastIndex.coerceAtLeast(0), ProblemKind.RAW_BLOCK_REMAINS)
        return FacetingResult(stone, planes, centers, problems, tolerance)
    }

    // --- girdle ---------------------------------------------------------------------------------------------------

    private fun referenceHeight(tier: Tier) = if (tier == Tier.CROWN) settings.girdleThickness else 0.0

    /**
     * Offset of a plane with [normal] that touches the girdle outline at the girdle level of [tier].
     * Vertical (girdle) facets use the target outline; all others use the girdle already cut, if any.
     */
    private fun girdleOffset(
        stone: ConvexPolyhedron,
        tier: Tier,
        normal: Vec3,
    ): Double {
        val horizontal = sqrt(normal.x * normal.x + normal.y * normal.y)
        val azimuth = atan2(normal.y, normal.x)
        val z = referenceHeight(tier)
        val vertical = abs(normal.z) < 1e-12
        val hasGirdle = !vertical && stone.faces.any { it.tag != RAW_BLOCK_TAG && abs(it.plane.normal.z) < 1e-12 }
        val support =
            if (hasGirdle) {
                stone.sectionSupport(z, normal.x / horizontal, normal.y / horizontal, tolerance) ?: settings.outline.support(azimuth)
            } else {
                settings.outline.support(azimuth)
            }
        return horizontal * support + normal.z * z
    }

    /** Planes that touch the current cross-section of the stone [height] mm away from the girdle level of [tier]. */
    private fun levelPlanes(
        stone: ConvexPolyhedron,
        tier: Tier,
        orbit: List<FacetInstance>,
        height: Double,
    ): List<Plane>? {
        val z = if (tier == Tier.CROWN) referenceHeight(tier) + height else referenceHeight(tier) - height
        return orbit.map { instance ->
            val normal = instance.normal
            val horizontal = sqrt(normal.x * normal.x + normal.y * normal.y)
            if (horizontal < 1e-12) return null
            val support = stone.sectionSupport(z, normal.x / horizontal, normal.y / horizontal, tolerance) ?: return null
            Plane(normal, horizontal * support + normal.z * z)
        }
    }

    // --- center ---------------------------------------------------------------------------------------------------

    private fun centerPlanes(
        stone: ConvexPolyhedron,
        tier: Tier,
        orbit: List<FacetInstance>,
        centers: MutableMap<Tier, Double>,
    ): List<Plane>? {
        if (orbit.any { abs(it.normal.z) < 1e-12 }) return null
        val centerZ =
            centers.getOrPut(tier) {
                // The first centre cut of a tier reaches the girdle; where it meets the axis becomes the centre point.
                val first = orbit.first().normal
                girdleOffset(stone, tier, first) / first.z
            }
        return orbit.map { Plane(it.normal, it.normal.z * centerZ) }
    }

    // --- meet -----------------------------------------------------------------------------------------------------

    /**
     * Mirror-symmetric facets: the facet meets its mirror twin on the contact edge of the target groups,
     * so the meet point lies on the mirror line between the two. If several twins are equally near,
     * the deepest of their meet points wins. Without mirror twins see [meetByBisection].
     */
    private fun meetPlanes(
        stone: ConvexPolyhedron,
        orbit: List<FacetInstance>,
        targets: List<Set<Int>>,
        onFailure: (ProblemKind) -> Unit,
    ): List<Plane>? {
        val first = orbit.first()
        if (first.mirrorBisectors.isEmpty()) return meetByBisection(stone, orbit, targets, onFailure)

        val (edges, points) = contacts(stone, targets)
        val candidates = ArrayList<Vec3>()
        for (azimuth in first.mirrorBisectors) {
            val along = Vec3(cos(azimuth), sin(azimuth), 0.0)
            val across = Vec3(-sin(azimuth), cos(azimuth), 0.0)

            fun onMirrorLine(p: Vec3) = (along dot p) >= -tolerance
            for ((p, q) in edges) {
                val sp = across dot p
                val sq = across dot q
                when {
                    abs(sp) <= tolerance && onMirrorLine(p) -> candidates += p
                    abs(sq) <= tolerance && onMirrorLine(q) -> candidates += q
                    (sp < 0) != (sq < 0) -> (p + (q - p) * (sp / (sp - sq))).takeIf(::onMirrorLine)?.let { candidates += it }
                }
            }
            for (p in points) if (abs(across dot p) <= tolerance && onMirrorLine(p)) candidates += p
        }
        if (candidates.isEmpty()) {
            onFailure(ProblemKind.MEET_TARGETS_DO_NOT_TOUCH)
            return null
        }
        val offset = candidates.minOf { first.normal dot it }
        return orbit.map { Plane(it.normal, offset) }
    }

    /** Edges and isolated vertices of [stone] that lie on a face of every target group. */
    private fun contacts(
        stone: ConvexPolyhedron,
        targets: List<Set<Int>>,
    ): Pair<List<Pair<Vec3, Vec3>>, List<Vec3>> {
        val facesPerTarget = targets.map { tags -> stone.faces.filter { it.tag in tags } }
        if (facesPerTarget.any { it.isEmpty() }) return emptyList<Pair<Vec3, Vec3>>() to emptyList()

        fun onAllOthers(v: Vec3) = facesPerTarget.drop(1).all { faces -> faces.any { abs(it.plane.distance(v)) <= incidenceTolerance } }
        val edges = ArrayList<Pair<Vec3, Vec3>>()
        val points = ArrayList<Vec3>()
        for (face in facesPerTarget.first()) {
            val vertices = face.vertices
            for (i in vertices.indices) {
                val a = vertices[i]
                val b = vertices[(i + 1) % vertices.size]
                val aOn = onAllOthers(a)
                if (aOn && onAllOthers(b)) {
                    edges += a to b
                } else if (aOn) {
                    points += a
                }
            }
        }
        return edges to points
    }

    /**
     * Without mirror symmetry: the deepest cut of [orbit] at which the target groups still share a point.
     * The shared points shrink monotonically while cutting deeper, so bisection converges.
     */
    private fun meetByBisection(
        stone: ConvexPolyhedron,
        orbit: List<FacetInstance>,
        targets: List<Set<Int>>,
        onFailure: (ProblemKind) -> Unit,
    ): List<Plane>? {
        fun cut(offset: Double) = orbit.fold(stone) { s, instance -> s.clip(Plane(instance.normal, offset), instance.tag, tolerance) }

        var high = stone.maxAlong(orbit.first().normal)
        if (!targetsMeet(stone, targets)) {
            onFailure(ProblemKind.MEET_TARGETS_DO_NOT_TOUCH)
            return null
        }
        var low = high - 4.0 * scale
        if (targetsMeet(cut(low), targets)) {
            onFailure(ProblemKind.MEET_NOT_REACHED)
            return null
        }
        repeat(200) {
            if (high - low <= tolerance * 1e-3) return@repeat
            val middle = (low + high) / 2.0
            if (targetsMeet(cut(middle), targets)) high = middle else low = middle
        }
        return orbit.map { Plane(it.normal, high) }
    }

    /** True if some vertex of [stone] lies on a face of every target group. */
    private fun targetsMeet(
        stone: ConvexPolyhedron,
        targets: List<Set<Int>>,
    ): Boolean {
        val facesPerTarget = targets.map { tags -> stone.faces.filter { it.tag in tags } }
        if (facesPerTarget.any { it.isEmpty() }) return false
        return facesPerTarget.first().any { face ->
            face.vertices.any { vertex ->
                facesPerTarget.drop(1).all { faces -> faces.any { abs(it.plane.distance(vertex)) <= incidenceTolerance } }
            }
        }
    }

    // --- table ----------------------------------------------------------------------------------------------------

    private fun tablePlane(
        stone: ConvexPolyhedron,
        ratio: Double,
    ): Plane? {
        val up = Vec3.UNIT_Z
        val target = ratio * stone.extentAlong(Vec3.UNIT_Y)

        fun tableWidth(height: Double): Double {
            val cut = stone.clip(Plane(up, height), TABLE_PROBE_TAG, tolerance)
            val table = cut.faces.firstOrNull { it.tag == TABLE_PROBE_TAG } ?: return 0.0
            return table.vertices.maxOf { it.y } - table.vertices.minOf { it.y }
        }

        var high = stone.maxAlong(up)
        var low = settings.girdleThickness
        if (ratio <= 0.0 || low >= high || tableWidth(low) < target) return null
        repeat(200) {
            if (high - low <= tolerance * 1e-3) return@repeat
            val middle = (low + high) / 2.0
            if (tableWidth(middle) > target) low = middle else high = middle
        }
        return Plane(up, (low + high) / 2.0)
    }

    private companion object {
        const val TABLE_PROBE_TAG = Int.MIN_VALUE
    }
}
