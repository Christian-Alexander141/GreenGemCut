package org.greengemcut.optimizer

import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Cleavage
import org.greengemcut.materials.Material
import org.greengemcut.materials.Variety
import org.greengemcut.rough.RoughStone
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** What the cutter asked for in the cut wizard. */
data class CutRequest(
    /** Name of the stone, used in the script. */
    val name: String,
    val material: Material,
    val clarity: Clarity,
    /** The cut the cutter wants; null to take the best one for the rough. */
    val desired: CutFamily?,
    /** Minimum distance between the cut stone and the surface of the rough in mm. */
    val safetyMargin: Double = 0.25,
    /** Cuts the check compares; the desired cut is always included. */
    val families: Set<CutFamily> = CutFamily.entries.toSet(),
    /** Variety of [material], written after `material` instead of the material (e.g. `material amethyst`). */
    val variety: Variety? = null,
    /** Colour of the stone as far as known, written as `color`; null leaves it to the variety or material. */
    val color: BodyColor? = null,
)

/** How the desired cut compares with the best cut for the rough. */
enum class PlanOutcome {
    /** No wish: the recommended cut is used. */
    NO_WISH,

    /** The desired cut fits, and no other cut is clearly better. */
    DESIRED_FITS,

    /** Another cut is clearly better; the cutter decides whether to keep the desired cut. */
    BETTER_CUT_FOUND,

    /** The desired cut cannot be cut from this rough; the recommendation replaces it without asking. */
    DESIRED_NOT_FEASIBLE,

    /** No cut fits into the rough; the script is a skeleton that is not fitted. */
    NOTHING_FITS,
}

/** Result of the check in the cut wizard: what fits, what is recommended and why. */
class CutPlan internal constructor(
    val request: CutRequest,
    val rough: RoughStone,
    val outcome: PlanOutcome,
    /** The desired cut fitted into the rough; null without a wish or if it is not feasible. */
    val desired: CutSuggestion?,
    /** The best cut for this rough and clarity; null if nothing fits. */
    val recommended: CutSuggestion?,
    /** Why the recommendation is better, or why the desired cut is not feasible. */
    val reasons: List<String>,
    /** Hints for the cutter about clarity, material and the rough model. */
    val notes: List<String>,
    private val fallback: String?,
) {
    /** Whether the cutter has to choose between the desired and the recommended cut. */
    val needsDecision: Boolean get() = outcome == PlanOutcome.BETTER_CUT_FOUND

    /** The cut that is used; [keepDesired] only matters when [needsDecision]. Null if nothing fits. */
    fun chosen(keepDesired: Boolean = true): CutSuggestion? =
        when (outcome) {
            PlanOutcome.DESIRED_FITS -> desired
            PlanOutcome.BETTER_CUT_FOUND -> if (keepDesired) desired else recommended
            PlanOutcome.NO_WISH, PlanOutcome.DESIRED_NOT_FEASIBLE -> recommended
            PlanOutcome.NOTHING_FITS -> null
        }

    /**
     * The Greencode skeleton for the chosen cut: the complete cut fitted into the rough, headed by what the
     * cutter entered and why this cut was chosen.
     */
    fun script(keepDesired: Boolean = true): String {
        val chosen = chosen(keepDesired)
        val body = chosen?.script ?: checkNotNull(fallback)
        val wish = request.desired
        val decision =
            when (outcome) {
                PlanOutcome.NO_WISH -> "Kein Wunschschliff: Am besten passt ${chosen?.family?.subjectDe}."
                PlanOutcome.DESIRED_FITS -> "Wunschschliff: ${wish?.labelDe}, passt gut in den Rohstein."
                PlanOutcome.BETTER_CUT_FOUND ->
                    if (keepDesired) {
                        "Wunschschliff: ${wish?.labelDe}, beibehalten, obwohl ${recommended?.family?.subjectDe} besser passt."
                    } else {
                        "Wunschschliff: ${wish?.labelDe}, ersetzt durch ${recommended?.family?.objectDe}, der besser passt."
                    }
                PlanOutcome.DESIRED_NOT_FEASIBLE ->
                    "Wunschschliff: ${wish?.labelDe}, nicht machbar, automatisch ersetzt durch ${recommended?.family?.objectDe}."
                PlanOutcome.NOTHING_FITS -> "Kein Schliff passt in den Rohstein; das Gerüst ist nicht eingepasst."
            }
        val lines =
            buildList {
                add("Angelegt mit dem Schliff-Assistenten.")
                add("Reinheit: ${request.clarity.labelDe}.")
                add(decision)
                if (outcome == PlanOutcome.DESIRED_NOT_FEASIBLE || outcome == PlanOutcome.NOTHING_FITS) addAll(reasons)
                notes.forEach { add("Hinweis: $it") }
            }
        val header = lines.joinToString("\n") { "// $it" } + "\n"
        val materialLine = "    material  ${request.material.id}\n"
        val stoneLines =
            "    material  ${request.variety?.id ?: request.material.id}\n" +
                (request.color?.let { "    color     ${it.script}\n" } ?: "")
        return body.replaceFirst(GREENCODE_LINE, GREENCODE_LINE + header).replaceFirst(materialLine, stoneLines)
    }

    private companion object {
        const val GREENCODE_LINE = "greencode 0.1\n\n"
    }
}

/** The figures of a cut that the decision between desired and recommended cut looks at. */
internal data class Candidate(
    val family: CutFamily,
    val lightReturn: Double,
    val carats: Double,
    /** Outline width in mm. */
    val width: Double,
) {
    constructor(suggestion: CutSuggestion) :
        this(suggestion.family, suggestion.light.lightReturn, suggestion.caratWeight, suggestion.width)
}

/** When a cut is feasible and when another one is clearly better. */
internal object PlanRules {
    /** Narrower stones cannot sensibly be faceted. */
    const val MIN_WIDTH = 1.0

    /** A recommendation at least this much heavier is clearly better. */
    const val CLEARLY_HEAVIER = 1.05

    /** A recommendation with at least this much more light return (absolute share) is clearly better. */
    const val CLEARLY_BRIGHTER = 0.02

    fun decide(
        desiredFamily: CutFamily?,
        desired: Candidate?,
        recommended: Candidate?,
        clarity: Clarity,
    ): Pair<PlanOutcome, List<String>> {
        if (recommended == null) return PlanOutcome.NOTHING_FITS to listOf("Kein Schliff passt mit dem Sicherheitsabstand in den Rohstein.")
        if (recommended.width < MIN_WIDTH) {
            return PlanOutcome.NOTHING_FITS to
                listOf(
                    "Der größte mögliche Stein wäre nur ${two(
                        recommended.width,
                    )} mm breit; so klein lässt er sich nicht sinnvoll facettieren.",
                )
        }
        if (desiredFamily == null) return PlanOutcome.NO_WISH to emptyList()
        if (desired == null) {
            return PlanOutcome.DESIRED_NOT_FEASIBLE to
                listOf("${desiredFamily.subjectDe.capitalized()} passt mit dem Sicherheitsabstand nicht in diesen Rohstein.")
        }
        if (desired.width < MIN_WIDTH) {
            return PlanOutcome.DESIRED_NOT_FEASIBLE to
                listOf(
                    "${desiredFamily.subjectDe.capitalized()} wäre in diesem Rohstein nur ${two(desired.width)} mm breit; " +
                        "so klein lässt er sich nicht sinnvoll facettieren.",
                )
        }
        if (recommended.family == desired.family) return PlanOutcome.DESIRED_FITS to emptyList()

        val reasons = ArrayList<String>()
        if (desired.family == CutFamily.STEP && clarity.showsInStepCut) {
            reasons += "Treppenschliffe zeigen Einschlüsse deutlich. Bei Reinheit ${clarity.code} verbirgt " +
                "${recommended.family.subjectDe} sie besser."
        }
        if (recommended.carats >= desired.carats * CLEARLY_HEAVIER) {
            reasons +=
                "${recommended.family.subjectDe.capitalized()} wird ${percent(recommended.carats / desired.carats - 1.0)} % schwerer."
        }
        if (recommended.lightReturn >= desired.lightReturn + CLEARLY_BRIGHTER) {
            reasons += "${recommended.family.subjectDe.capitalized()} wirft deutlich mehr Licht zurück."
        }
        if (reasons.isEmpty()) return PlanOutcome.DESIRED_FITS to emptyList()
        reasons +=
            "${recommended.family.labelDe}: ${two(recommended.carats)} ct, Lichtrückgabe ${percent(recommended.lightReturn)} %; " +
            "${desired.family.labelDe}: ${two(desired.carats)} ct, Lichtrückgabe ${percent(desired.lightReturn)} %."
        return PlanOutcome.BETTER_CUT_FOUND to reasons
    }

    private fun two(value: Double) = String.format(Locale.GERMANY, "%.2f", value)

    private fun percent(value: Double) = String.format(Locale.GERMANY, "%.0f", value * 100.0)

    private fun String.capitalized() = replaceFirstChar { it.uppercase() }
}

/**
 * The check behind the cut wizard: fits all cuts into the rough with [CutOptimizer], compares the desired cut
 * with the best one and decides whether the cutter has to be asked.
 *
 * - The desired cut is kept if it fits and no other cut is clearly better.
 * - If another cut is clearly better (heavier, brighter, or hides inclusions better), the cutter is asked.
 * - Only if the desired cut is not feasible is it replaced without asking.
 */
object CutPlanner {
    fun plan(
        rough: RoughStone,
        request: CutRequest,
        /** See [OptimizerSettings.axisNames]; set for a rough estimated from its measurements. */
        axisNames: List<String>? = null,
        /** Notes about the rough model, e.g. from [RoughEstimate]. */
        roughNotes: List<String> = emptyList(),
        progress: OptimizerProgress = OptimizerProgress { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): CutPlan {
        val families = request.families + listOfNotNull(request.desired)
        val settings =
            OptimizerSettings(
                material = request.material,
                families = families,
                safetyMargin = request.safetyMargin,
                name = request.name,
                axisNames = axisNames,
            )
        val result = CutOptimizer.optimize(rough, settings, progress, cancelled)
        val suggestions = result.suggestions

        // The optimizer's recommendation, unless it is a step cut for a stone whose inclusions it would show.
        val best = suggestions.firstOrNull()
        val recommended =
            if (best?.family == CutFamily.STEP && request.clarity.showsInStepCut) {
                suggestions.firstOrNull { it.family != CutFamily.STEP } ?: best
            } else {
                best
            }
        val desired = request.desired?.let { wish -> suggestions.firstOrNull { it.family == wish } }
        val (outcome, reasons) =
            PlanRules.decide(request.desired, desired?.let(::Candidate), recommended?.let(::Candidate), request.clarity)

        val notes =
            buildList {
                if (request.clarity.showsInStepCut) {
                    add(
                        "Einschlüsse vor dem Schleifen mit der Lupe orten und den Stein so legen, dass sie möglichst im weggeschliffenen Teil liegen.",
                    )
                }
                if (request.clarity.limitsLight) {
                    add(
                        "Bei Reinheit P2 und P3 bleibt die Lichtleistung eines Facettenschliffs begrenzt; oft ist ein Cabochon die bessere Wahl.",
                    )
                }
                if (request.material.cleavage == Cleavage.PERFECT) {
                    add("${request.material.nameDe} spaltet vollkommen: Die Tafel um einige Grad gegen die Spaltebene neigen.")
                }
                addAll(roughNotes)
                addAll(result.notes.filter { it.startsWith("Der Stein liegt auf der Dop-Achse") })
            }
        val fallback = if (outcome == PlanOutcome.NOTHING_FITS) fallbackScript(rough, request) else null
        return CutPlan(
            request,
            rough,
            outcome,
            desired.takeIf { outcome == PlanOutcome.DESIRED_FITS || outcome == PlanOutcome.BETTER_CUT_FOUND },
            recommended.takeIf { outcome != PlanOutcome.NOTHING_FITS },
            reasons,
            notes,
            fallback,
        )
    }

    /**
     * A skeleton when no cut fits: the brightest design of the desired cut (or a brilliant), as wide as the
     * rough allows without fitting. The cutter has to check the measurements and the safety margin.
     */
    private fun fallbackScript(
        rough: RoughStone,
        request: CutRequest,
    ): String {
        val family = request.desired ?: CutFamily.BRILLIANT
        val material = request.material
        val refractiveIndex = (material.refractiveIndex.min + material.refractiveIndex.max) / 2
        val values =
            CutOptimizer.lightMap(family, material, refractiveIndex).firstOrNull()?.values
                ?: family.parameters.associate { it.id to (it.min + it.max) / 2 }
        val ratio = family.ratios[family.ratios.size / 2]
        val across =
            rough.grid.occupiedBox()?.let { (low, high) -> min(high.x - low.x, (high.y - low.y)) } ?: PlanRules.MIN_WIDTH
        val width = floor(max(PlanRules.MIN_WIDTH, (across - 2 * request.safetyMargin) / ratio) * 100.0) / 100.0
        val header =
            listOf(
                "Nicht eingepasst: Maße und Sicherheitsabstand vor dem Schleifen prüfen.",
                CutOptimizer.DISCLAIMER,
            ).joinToString("\n") { "// $it" }
        return family.script(request.name, material.id, width, ratio, values, header)
    }
}
