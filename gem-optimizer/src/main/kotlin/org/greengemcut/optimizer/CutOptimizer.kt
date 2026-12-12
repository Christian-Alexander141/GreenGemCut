package org.greengemcut.optimizer

import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.materials.Material
import org.greengemcut.optics.LightResult
import org.greengemcut.optics.LightSettings
import org.greengemcut.optics.LightTracer
import org.greengemcut.optics.OpticalStone
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.texts.Texts
import java.time.LocalDate
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.floor

/** What the search optimises and which cuts it may propose. */
data class OptimizerSettings(
    val material: Material,
    val families: Set<CutFamily> = CutFamily.entries.toSet(),
    /**
     * Light comes before weight: of all cuts whose light return is at most this share below the best one,
     * the heaviest is recommended.
     */
    val lightTolerance: Double = 0.05,
    /** Minimum distance between the cut stone and the surface of the rough in mm. */
    val safetyMargin: Double = 0.25,
    val dopSide: DopSide = DopSide.CROWN,
    /** Name for the generated scripts; defaults to the name of the rough stone. */
    val name: String? = null,
    /**
     * Names of the rough's x, y and z axes (e.g. length, width, height; see [EstimatedRough.axisNames]) for a rough
     * in [RoughFrame.FREE] that was estimated from its measurements: the position of the cut is then described in
     * these words instead of model coordinates.
     */
    val axisNames: List<String>? = null,
)

/** One proposed cut, ready to be saved as a Greencode script. */
class CutSuggestion(
    val family: CutFamily,
    val values: Map<String, Double>,
    val ratio: Double,
    /** Outline width in mm. */
    val width: Double,
    val script: String,
    val gem: GemModel,
    val light: LightResult,
    val caratWeight: Double,
    /** Share of the rough's volume that remains in the cut stone. */
    val yield: Double,
    /** Where the stone sits in the rough (model point v at `pose.apply(v)`). */
    val pose: Pose,
    /** Instructions for the cutter: orientation on the dop, heights. */
    val placement: List<String>,
    val recommended: Boolean,
)

class OptimizerResult(
    val rough: RoughStone,
    val material: Material,
    /** Recommended cut first, then the best cut of every other family by light return. */
    val suggestions: List<CutSuggestion>,
    val roughCarats: Double,
    val notes: List<String>,
)

/** Progress of a search: [fraction] from 0 to 1 and what is being done. */
fun interface OptimizerProgress {
    fun report(
        fraction: Double,
        text: String,
    )
}

/**
 * Finds the best cuts for a rough stone in two stages:
 *
 * 1. **Light per family:** every parameter set of a family is rated with the light simulation. This does not
 *    depend on the rough (light performance does not depend on size) and is cached per material.
 * 2. **Fitting:** the brightest parameter sets of each family are fitted into the rough as large as possible.
 *
 * The recommendation is the heaviest cut among those whose light return is within [OptimizerSettings.lightTolerance]
 * of the best one; for every other family its best compromise is listed as an alternative.
 */
object CutOptimizer {
    /**
     * Last header line of every generated script. The cut is computed from a model of the rough stone; a wrong
     * model or a wrong position on the dop can ruin a valuable stone, so the cutter has to check it.
     */
    val DISCLAIMER: String get() = OptimizerTexts.get("optimizer.disclaimer")

    /** Width of the templates during the search; the final size follows from the fit. */
    internal const val TEMPLATE_WIDTH = 10.0

    /** Parameter sets per family (and length ratio) that are fitted into the rough. */
    private const val FIT_CANDIDATES = 6

    /** Smallest tilt (degrees) and shift (mm) worth telling the cutter for a rough estimated from measurements. */
    private const val ESTIMATE_TILT = 10.0
    private const val ESTIMATE_SHIFT = 0.5

    private val COARSE_LIGHT = LightSettings(raysAcross = 28)

    private val lightCache = ConcurrentHashMap<Pair<CutFamily, Double>, List<RatedDesign>>()

    /** A parameter set with its light rating at the template size. */
    internal class RatedDesign(
        val family: CutFamily,
        val values: Map<String, Double>,
        val ratio: Double,
        val gem: GemModel,
        val light: LightResult,
    )

    fun optimize(
        rough: RoughStone,
        settings: OptimizerSettings,
        progress: OptimizerProgress = OptimizerProgress { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): OptimizerResult {
        val material = settings.material
        val refractiveIndex = (material.refractiveIndex.min + material.refractiveIndex.max) / 2
        val notes = ArrayList<String>()

        // Stage 1: light per family.
        progress.report(0.0, OptimizerTexts.get("progress.lightFamilies"))
        val families = settings.families.toList()
        val rated =
            families
                .mapIndexed { i, family ->
                    checkCancelled(cancelled)
                    val designs = lightMap(family, material, refractiveIndex, cancelled)
                    progress.report(0.4 * (i + 1) / families.size, OptimizerTexts.get("progress.lightFamily", family.label(Texts.language)))
                    designs
                }.flatten()
        require(rated.isNotEmpty()) { OptimizerTexts.get("optimizer.noDesigns") }

        // Stage 2: fit the brightest designs of each family (all length ratios) into the rough.
        val fitter = Fitter(rough, settings.safetyMargin)
        val candidates =
            rated
                .groupBy { it.family }
                .flatMap { (family, designs) ->
                    val best = designs.sortedByDescending { it.light.lightReturn }.take(FIT_CANDIDATES)
                    best.flatMap { design -> family.ratios.map { ratio -> design to ratio } }
                }
        val done = AtomicInteger()
        val fitted =
            candidates
                .parallelStream()
                .map { (design, ratio) ->
                    checkCancelled(cancelled)
                    val gem = if (ratio == design.ratio) design.gem else compileTemplate(design.family, design.values, ratio, material)
                    val result =
                        gem?.let { model ->
                            val shape = StoneShape(model)
                            fitter.bestPlacement(shape, design.family.fold, settings.dopSide)?.let { pose ->
                                Fitted(design, ratio, model, shape, pose)
                            }
                        }
                    progress.report(
                        0.4 + 0.45 * done.incrementAndGet() / candidates.size,
                        OptimizerTexts.get("progress.fit", design.family.label(Texts.language)),
                    )
                    result
                }.toList()
                .filterNotNull()
        if (fitted.isEmpty()) {
            return OptimizerResult(
                rough,
                material,
                emptyList(),
                rough.caratWeight(material),
                listOf(OptimizerTexts.get("optimizer.nothingFits")),
            )
        }

        // Selection: light first, then weight.
        val bestLight = fitted.maxOf { it.design.light.lightReturn }
        val pool = fitted.filter { it.design.light.lightReturn >= bestLight * (1 - settings.lightTolerance) }
        val recommended = pool.maxBy { it.weight(material) }
        val alternatives =
            fitted
                .filter { it.design.family != recommended.design.family }
                .groupBy { it.design.family }
                .map { (_, list) ->
                    val familyBest = list.maxOf { it.design.light.lightReturn }
                    list.filter { it.design.light.lightReturn >= familyBest * (1 - settings.lightTolerance) }.maxBy { it.weight(material) }
                }.sortedByDescending { it.design.light.lightReturn }

        progress.report(0.85, OptimizerTexts.get("progress.suggestions"))
        val name = settings.name ?: rough.name
        val suggestions =
            (listOf(recommended) + alternatives).mapIndexedNotNull { i, candidate ->
                checkCancelled(cancelled)
                finish(candidate, fitter, rough, settings, name, refractiveIndex, bestLight, recommended = i == 0).also {
                    progress.report(0.85 + 0.15 * (i + 1) / (alternatives.size + 1), OptimizerTexts.get("progress.suggestions"))
                }
            }
        dopAxisNote(rough, settings.dopSide)?.let { notes += it }
        notes += OptimizerTexts.get("optimizer.marginNote", Texts.number(settings.safetyMargin, 2))
        return OptimizerResult(rough, material, suggestions, rough.caratWeight(material), notes)
    }

    /** The note that the stone lies on the dop axis, if the rough is in the dop frame. */
    internal fun dopAxisNote(
        rough: RoughStone,
        dopSide: DopSide,
    ): String? =
        if (rough.frame == RoughFrame.ON_DOP) {
            OptimizerTexts.get("optimizer.dopNote", dopSide.label(Texts.language))
        } else {
            null
        }

    /** Light ratings of all parameter sets of [family] for [material], brightest first (cached). */
    internal fun lightMap(
        family: CutFamily,
        material: Material,
        refractiveIndex: Double,
        cancelled: () -> Boolean = { false },
    ): List<RatedDesign> =
        lightCache.getOrPut(family to refractiveIndex) {
            val ratio = family.ratios[family.ratios.size / 2]
            val grid =
                family.parameters[0].values.flatMap { p ->
                    family.parameters[1].values.flatMap { c ->
                        family.parameters[2].values.map { t ->
                            mapOf(CutFamily.PAVILION to p, CutFamily.CROWN to c, CutFamily.TABLE to t)
                        }
                    }
                }
            val coarse =
                grid
                    .parallelStream()
                    .map { values ->
                        checkCancelled(cancelled)
                        compileTemplate(family, values, ratio, material)?.let { gem ->
                            RatedDesign(family, values, ratio, gem, LightTracer.evaluate(optical(gem), refractiveIndex, COARSE_LIGHT))
                        }
                    }.toList()
                    .filterNotNull()
            // The best ones again with more rays, so that the ranking among them is reliable.
            coarse
                .sortedByDescending { it.light.lightReturn }
                .take(FIT_CANDIDATES * 3)
                .parallelStream()
                .map {
                    RatedDesign(
                        it.family,
                        it.values,
                        it.ratio,
                        it.gem,
                        LightTracer.evaluate(optical(it.gem), refractiveIndex, LightSettings.FAST),
                    )
                }.toList()
                .sortedByDescending { it.light.lightReturn }
        }

    private class Fitted(
        val design: RatedDesign,
        val ratio: Double,
        val gem: GemModel,
        val shape: StoneShape,
        val pose: Pose,
    ) {
        fun weight(material: Material): Double = material.caratWeight(gem.measurements.volume * pose.scale * pose.scale * pose.scale)
    }

    /** Final size, exact check against the rough, script with comments, full light rating. */
    private fun finish(
        candidate: Fitted,
        fitter: Fitter,
        rough: RoughStone,
        settings: OptimizerSettings,
        name: String,
        refractiveIndex: Double,
        bestLight: Double,
        recommended: Boolean,
    ): CutSuggestion? {
        val family = candidate.design.family
        val pose = fitter.shrinkToFit(candidate.shape, candidate.pose) ?: return null
        // Round the width down to 0.01 mm; the stone then shrinks slightly around the same centre.
        val width = floor(TEMPLATE_WIDTH * pose.scale * 100.0) / 100.0
        if (width <= 0.0) return null
        val finalPose = pose.copy(scale = width / TEMPLATE_WIDTH)
        val material = settings.material
        val draft = family.script(name, material.id, width, candidate.ratio, candidate.design.values)
        val gem = compile(draft) ?: return null
        val light = LightTracer.evaluate(optical(gem), refractiveIndex)
        val carats = gem.measurements.caratWeight ?: material.caratWeight(gem.measurements.volume)
        val yieldShare = gem.measurements.volume / rough.volume
        val placement = placementText(rough, finalPose, candidate.shape, settings.dopSide, settings.axisNames)
        val header =
            header(rough, settings, family, candidate.design.values, candidate.ratio, light, bestLight, carats, yieldShare, placement)
        val script = family.script(name, material.id, width, candidate.ratio, candidate.design.values, header)
        return CutSuggestion(
            family,
            candidate.design.values,
            candidate.ratio,
            width,
            script,
            gem,
            light,
            carats,
            yieldShare,
            finalPose,
            placement,
            recommended,
        )
    }

    private fun placementText(
        rough: RoughStone,
        pose: Pose,
        shape: StoneShape,
        side: DopSide,
        axisNames: List<String>?,
    ): List<String> {
        val scale = pose.scale
        if (rough.frame == RoughFrame.ON_DOP) {
            // Direction of the dop mark (rough +x) in the stone's own frame, as an index position (gear 96).
            val mark = pose.rotation.transposed() * Vec3.UNIT_X
            val degrees = (Math.toDegrees(atan2(mark.y, mark.x)) + 360.0) % 360.0
            val index = (degrees / 360.0 * 96.0).let { if (it < 0.05) 96.0 else it }
            val girdle = pose.offset.z
            val (table, culet) =
                if (side == DopSide.CROWN) {
                    girdle - shape.crownHeight * scale to girdle + shape.pavilionDepth * scale
                } else {
                    girdle + shape.crownHeight * scale to girdle - shape.pavilionDepth * scale
                }
            return listOf(
                OptimizerTexts.get("placement.mark", one(index)),
                OptimizerTexts.get("placement.heights", two(table), two(girdle), two(culet)),
            )
        }
        val axis = pose.rotation * Vec3.UNIT_Z
        if (axisNames != null && axisNames.size == 3) {
            // A model estimated from measurements is only as exact as the caliper and the assumed shape: small
            // tilts and shifts found in it say nothing about the real stone and are left out.
            val components = listOf(axis.x, axis.y, axis.z)
            val main = components.indices.maxBy { abs(components[it]) }
            val tilt = Math.toDegrees(acos(abs(components[main]).coerceAtMost(1.0)))
            val centre = rough.grid.occupiedBox()?.let { (low, high) -> (low + high) * 0.5 } ?: Vec3.ZERO
            val shift = (pose.offset - centre).length
            return listOf(
                OptimizerTexts.get("placement.axisAlong", axisNames[main]) +
                    (
                        if (tilt >=
                            ESTIMATE_TILT
                        ) {
                            OptimizerTexts.get("placement.axisTilt", one(tilt))
                        } else {
                            OptimizerTexts.get("placement.axisEnd")
                        }
                    ),
                if (shift < ESTIMATE_SHIFT) {
                    OptimizerTexts.get("placement.girdleMiddle")
                } else {
                    OptimizerTexts.get("placement.girdleShift", two(shift))
                },
            )
        }
        return listOf(
            OptimizerTexts.get("placement.axisModel", two(axis.x), two(axis.y), two(axis.z)),
            OptimizerTexts.get("placement.girdleModel", two(pose.offset.x), two(pose.offset.y), two(pose.offset.z)),
        )
    }

    private fun header(
        rough: RoughStone,
        settings: OptimizerSettings,
        family: CutFamily,
        values: Map<String, Double>,
        ratio: Double,
        light: LightResult,
        bestLight: Double,
        carats: Double,
        yieldShare: Double,
        placement: List<String>,
    ): String {
        val date = Texts.date(LocalDate.now())
        val language = Texts.language
        val parameters =
            family.parameters.joinToString(", ") { "${it.label(language)} ${one(values.getValue(it.id))} ${it.unit}" } +
                if (family.ratios.size > 1) OptimizerTexts.get("header.ratio", two(ratio)) else ""
        return buildList {
            add(OptimizerTexts.get("header.auto", date, family.label(language), rough.name))
            add(
                OptimizerTexts.get(
                    "header.rough",
                    two(rough.caratWeight(settings.material)),
                    settings.material.displayName(language),
                    rough.info.entries
                        .joinToString(", ") { "${it.key} ${it.value}" }
                        .trimEnd(' ', ','),
                ),
            )
            add(OptimizerTexts.get("header.design", parameters))
            add(
                OptimizerTexts.get(
                    "header.light",
                    percent(light.lightReturn),
                    percent(bestLight),
                    percent(light.leakage),
                    two(carats),
                    percent(yieldShare),
                ),
            )
            addAll(placement)
            add(OptimizerTexts.get("header.margin", two(settings.safetyMargin)))
            add(DISCLAIMER)
        }.joinToString("\n") { "// $it" }
    }

    private fun compileTemplate(
        family: CutFamily,
        values: Map<String, Double>,
        ratio: Double,
        material: Material,
    ): GemModel? = compile(family.script("Entwurf", material.id, TEMPLATE_WIDTH, ratio, values))

    /** Compiles a generated script; null unless it yields a closed stone without errors or useless facets. */
    internal fun compile(script: String): GemModel? {
        val result = GreencodeCompiler.compile(SourceFile("vorschlag.grcode", script))
        val gem = result.gem ?: return null
        if (result.diagnostics.any { it.severity == Severity.ERROR || it.code == "GC-W010" || it.code == "GC-W011" }) return null
        if (gem.facets.any { it.kind == FacetKind.RAW }) return null
        return gem
    }

    internal fun optical(gem: GemModel): OpticalStone =
        OpticalStone(
            gem.facets.map { Plane(it.normal, it.normal dot it.vertices.first()) },
            gem.facets.flatMap { it.vertices },
        )

    private fun checkCancelled(cancelled: () -> Boolean) {
        if (cancelled()) throw CancellationException(OptimizerTexts.get("optimizer.cancelled"))
    }

    private fun one(value: Double) = Texts.number(value, 1)

    private fun two(value: Double) = Texts.number(value, 2)

    private fun percent(value: Double) = Texts.number(value * 100.0, 0)
}
