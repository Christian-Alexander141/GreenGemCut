package org.greengemcut.compiler

import org.greengemcut.geometry.Vec3
import org.greengemcut.geometry.faceting.CutRule
import org.greengemcut.geometry.faceting.CutStep
import org.greengemcut.geometry.faceting.FacetInstance
import org.greengemcut.geometry.faceting.FacetOrientation
import org.greengemcut.geometry.faceting.FacetingEngine
import org.greengemcut.geometry.faceting.FacetingResult
import org.greengemcut.geometry.faceting.FacetingSettings
import org.greengemcut.geometry.faceting.Outline
import org.greengemcut.geometry.faceting.ProblemKind
import org.greengemcut.geometry.faceting.RAW_BLOCK_TAG
import org.greengemcut.geometry.faceting.Tier
import org.greengemcut.lang.CenterCut
import org.greengemcut.lang.ColorProperty
import org.greengemcut.lang.DateProperty
import org.greengemcut.lang.DepthCut
import org.greengemcut.lang.DesignerProperty
import org.greengemcut.lang.Diagnostic
import org.greengemcut.lang.FacetDecl
import org.greengemcut.lang.GearProperty
import org.greengemcut.lang.GirdleCut
import org.greengemcut.lang.GirdleProperty
import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.LengthUnit
import org.greengemcut.lang.LevelCut
import org.greengemcut.lang.MaterialProperty
import org.greengemcut.lang.MeetCut
import org.greengemcut.lang.NotesProperty
import org.greengemcut.lang.OutlineProperty
import org.greengemcut.lang.OutlineShape
import org.greengemcut.lang.Property
import org.greengemcut.lang.SourceFile
import org.greengemcut.lang.Span
import org.greengemcut.lang.StoneDecl
import org.greengemcut.lang.SymmetryProperty
import org.greengemcut.lang.TableCut
import org.greengemcut.lang.TierKind
import org.greengemcut.lang.hasErrors
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.Material
import org.greengemcut.materials.MaterialChoice
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.materials.Tone
import org.greengemcut.texts.Texts
import java.time.DateTimeException
import java.time.LocalDate
import kotlin.math.max

data class CompilationResult(
    val source: SourceFile,
    val diagnostics: List<Diagnostic>,
    /** The compiled stone; null if errors prevented the geometry from being computed. */
    val gem: GemModel?,
) {
    val hasErrors: Boolean get() = diagnostics.hasErrors()
}

/** Translates a Greencode script into a [GemModel]: syntax, semantic checks, then geometry. */
object GreencodeCompiler {
    /** Girdle thickness if the script does not say: 2 % of the stone width. */
    const val DEFAULT_GIRDLE_PERCENT = 2.0

    fun compile(
        source: SourceFile,
        materials: MaterialDatabase = MaterialDatabase.builtIn,
    ): CompilationResult {
        val parsed = GreencodeParser.parse(source.text)
        val stone = parsed.file.stone
        // Semantic checks on a broken syntax tree mostly produce follow-up errors; report syntax errors first.
        if (parsed.diagnostics.hasErrors() || stone == null) return CompilationResult(source, parsed.diagnostics, null)

        val analyzer = Analyzer(stone, materials)
        parsed.file.header?.let { header ->
            if (header.version != GreencodeLanguage.VERSION) {
                analyzer.error(
                    "GC-E030",
                    CompilerTexts.get("GC-E030", header.version, GreencodeLanguage.VERSION),
                    header.span,
                )
            }
        }
        val gem = analyzer.analyze()
        return CompilationResult(source, parsed.diagnostics + analyzer.diagnostics, gem)
    }
}

private data class PlannedFacet(
    val decl: FacetDecl,
    val tier: Tier,
    val kind: FacetKind,
    val stepIndex: Int,
)

private data class TagInfo(
    val facet: PlannedFacet,
    val index: Int?,
)

private class Analyzer(
    private val stone: StoneDecl,
    private val materials: MaterialDatabase,
) {
    val diagnostics = mutableListOf<Diagnostic>()

    fun error(
        code: String,
        message: String,
        span: Span?,
    ) {
        diagnostics += Diagnostic.error(code, message, span)
    }

    fun warning(
        code: String,
        message: String,
        span: Span?,
    ) {
        diagnostics += Diagnostic.warning(code, message, span)
    }

    fun analyze(): GemModel? {
        val properties = uniqueProperties()
        val gear = gear(properties)
        val symmetry = symmetry(properties, gear)
        val outlineProperty = properties.firstOrNull { it is OutlineProperty } as OutlineProperty?
        val outline = outline(outlineProperty, symmetry)
        val girdleThickness = outline?.let { girdleThickness(properties, it) }
        val choice = material(properties)
        val material = choice?.material
        val color = color(properties)
        val design = design(properties)

        if (gear == null || outline == null || girdleThickness == null) {
            checkFacetsWithoutGeometry()
            return null
        }
        val (steps, tagInfo, planned) = planSteps(gear, symmetry)
        if (diagnostics.hasErrors()) return null

        val result = FacetingEngine(FacetingSettings(outline, girdleThickness)).run(steps)
        reportProblems(result, planned)
        if (diagnostics.hasErrors()) return null
        val gem = buildModel(result, tagInfo, choice, color, gear, symmetry, girdleThickness, design)
        checkPreforms(gem, planned)
        if (material != null) checkCriticalAngle(gem, planned, material)
        return gem
    }

    /**
     * Preform lines (specification §7.4): a preform that is still visible in the finished stone is GC-W013;
     * `preform` together with `frosted` is GC-W005 (the frosted surface is cut away with the preform).
     */
    private fun checkPreforms(
        gem: GemModel,
        planned: List<PlannedFacet>,
    ) {
        for (facet in planned) {
            val decl = facet.decl
            if (!decl.preform) continue
            if (decl.frosted) {
                warning("GC-W005", CompilerTexts.get("GC-W005", decl.name), decl.frostedSpan ?: decl.nameSpan)
            }
            if (gem.facets.any { it.name == decl.name && it.kind != FacetKind.RAW }) {
                warning("GC-W013", CompilerTexts.get("GC-W013", decl.name), decl.nameSpan)
            }
        }
    }

    // --- Material and optics ------------------------------------------------------------------------------------

    /**
     * Light that enters through the crown and meets a pavilion facet flatter than the critical angle is not
     * totally reflected but leaves the stone through the pavilion: the stone shows a dark window there.
     * Only facets that are still part of the finished stone count; girdle facets (90°) are not affected.
     */
    private fun checkCriticalAngle(
        gem: GemModel,
        planned: List<PlannedFacet>,
        material: Material,
    ) {
        val critical = material.criticalAngleDegrees
        val present = gem.facets.mapTo(HashSet()) { it.name }
        planned
            .filter { it.tier == Tier.PAVILION && it.kind == FacetKind.PAVILION }
            .distinctBy { it.decl.name }
            .forEach { facet ->
                val angle = facet.decl.angle ?: return@forEach
                if (angle < critical && facet.decl.name in present) {
                    warning(
                        "GC-W020",
                        CompilerTexts.get(
                            "GC-W020",
                            degrees(angle),
                            material.displayName(Texts.language),
                            degrees(critical),
                        ),
                        facet.decl.angleSpan ?: facet.decl.nameSpan,
                    )
                }
            }
    }

    private fun degrees(value: Double) = Texts.number(value, 1) + "°"

    // --- Stone properties ---------------------------------------------------------------------------------------

    private fun uniqueProperties(): List<Property> {
        val seen = HashMap<Class<*>, Property>()
        val result = mutableListOf<Property>()
        for (property in stone.properties) {
            // Exception to "each property only once" (specification section 5.2): notes may appear several times.
            if (property is NotesProperty) {
                result += property
            } else if (seen.putIfAbsent(property.javaClass, property) != null) {
                error("GC-E031", CompilerTexts.get("GC-E031"), property.span)
            } else {
                result += property
            }
        }
        return result
    }

    /** `designer`, `date` and all `notes` lines; an invalid date is GC-E056. */
    private fun design(properties: List<Property>): DesignInfo {
        val designer = properties.firstOrNull { it is DesignerProperty } as DesignerProperty?
        val date = properties.firstOrNull { it is DateProperty } as DateProperty?
        val notes = properties.filterIsInstance<NotesProperty>().map { it.text }
        if (date != null && !isValidDate(date.text)) {
            error("GC-E056", CompilerTexts.get("GC-E056"), date.span)
        }
        return DesignInfo(designer?.text, date?.text, notes)
    }

    /** YYYY, YYYY-MM or YYYY-MM-DD with a real calendar date. */
    private fun isValidDate(text: String): Boolean {
        val match = Regex("^(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?$").matchEntire(text) ?: return false
        val year = match.groupValues[1].toInt()
        val month = match.groupValues[2].toIntOrNull() ?: return true
        if (month !in 1..12) return false
        val day = match.groupValues[3].toIntOrNull() ?: return true
        return try {
            LocalDate.of(year, month, day)
            true
        } catch (_: DateTimeException) {
            false
        }
    }

    private fun gear(properties: List<Property>): Int? {
        val gear = properties.firstOrNull { it is GearProperty } as GearProperty?
        if (gear == null) {
            error("GC-E032", CompilerTexts.get("GC-E032"), stone.nameSpan)
            return null
        }
        if (gear.teeth !in 2..1000) {
            error("GC-E033", CompilerTexts.get("GC-E033"), gear.span)
            return null
        }
        return gear.teeth
    }

    private fun symmetry(
        properties: List<Property>,
        gear: Int?,
    ): Symmetry {
        val property = properties.firstOrNull { it is SymmetryProperty } as SymmetryProperty? ?: return Symmetry(1, false)
        if (property.fold < 1) {
            error("GC-E034", CompilerTexts.get("GC-E034"), property.span)
            return Symmetry(1, property.mirror)
        }
        if (gear != null && gear % property.fold != 0) {
            error(
                "GC-E035",
                CompilerTexts.get("GC-E035", property.fold, gear),
                property.span,
            )
            return Symmetry(1, property.mirror)
        }
        return Symmetry(property.fold, property.mirror)
    }

    private fun outline(
        property: OutlineProperty?,
        symmetry: Symmetry,
    ): Outline? {
        if (property == null) {
            error("GC-E036", CompilerTexts.get("GC-E036"), stone.nameSpan)
            return null
        }
        if (property.dimensions.any { it <= 0.0 }) {
            error("GC-E037", CompilerTexts.get("GC-E037"), property.span)
            return null
        }
        val maxFold =
            when (property.shape) {
                OutlineShape.ROUND -> Int.MAX_VALUE
                OutlineShape.SQUARE -> 4
                OutlineShape.OVAL, OutlineShape.RECTANGLE, OutlineShape.MARQUISE -> 2
                // The pear is only symmetric about the x axis (the mirror line through index 0).
                OutlineShape.PEAR -> 1
            }
        if (symmetry.fold > maxFold || (maxFold == 4 && symmetry.fold == 3)) {
            error(
                "GC-E038",
                CompilerTexts.get("GC-E038", symmetry.fold, property.shape.keyword, maxFold),
                property.span,
            )
        }
        val (a, b) = property.dimensions.first() to property.dimensions.last()
        if ((property.shape == OutlineShape.PEAR || property.shape == OutlineShape.MARQUISE) && a <= b) {
            error("GC-E058", CompilerTexts.get("GC-E058", property.shape.keyword), property.span)
        }
        return when (property.shape) {
            OutlineShape.ROUND -> Outline.Round(a)
            OutlineShape.OVAL -> Outline.Oval(a, b)
            OutlineShape.RECTANGLE -> Outline.Rectangle(a, b)
            OutlineShape.SQUARE -> Outline.Rectangle(a, a)
            OutlineShape.PEAR -> Outline.Pear(a, b)
            OutlineShape.MARQUISE -> Outline.Marquise(a, b)
        }
    }

    private fun girdleThickness(
        properties: List<Property>,
        outline: Outline,
    ): Double? {
        val property = properties.firstOrNull { it is GirdleProperty } as GirdleProperty?
        val thickness =
            when (property?.unit) {
                null -> GreencodeCompiler.DEFAULT_GIRDLE_PERCENT / 100.0 * outline.width
                LengthUnit.PERCENT -> property.value / 100.0 * outline.width
                LengthUnit.MILLIMETRE -> property.value
            }
        if (property != null && thickness >= outline.width) {
            error("GC-E039", CompilerTexts.get("GC-E039"), property.span)
            return null
        }
        return thickness
    }

    private fun material(properties: List<Property>): MaterialChoice? {
        val property = properties.firstOrNull { it is MaterialProperty } as MaterialProperty?
        if (property == null) {
            warning("GC-W001", CompilerTexts.get("GC-W001"), stone.nameSpan)
            return null
        }
        val choice = materials.resolve(property.id)
        if (choice == null) {
            val suggestion = closest(property.id, materials.names)?.let { CompilerTexts.get("suggestion", it) } ?: ""
            error("GC-E040", CompilerTexts.get("GC-E040", property.id, suggestion), property.span)
        }
        return choice
    }

    private fun color(properties: List<Property>): BodyColor? {
        val property = properties.firstOrNull { it is ColorProperty } as ColorProperty? ?: return null
        val code = property.code
        if (code != null) {
            val exact = BodyColor.parseHex(code)
            if (exact ==
                null
            ) {
                error("GC-E055", CompilerTexts.get("GC-E055", code), property.valueSpan)
            }
            return exact
        }
        val hueWord = property.hue ?: return null
        val hue = Hue.find(hueWord)
        if (hue == null) {
            val suggestion = closest(hueWord, Hue.entries.map { it.id })?.let { CompilerTexts.get("suggestion", it) } ?: ""
            error(
                "GC-E053",
                CompilerTexts.get("GC-E053", hueWord, suggestion, Hue.entries.joinToString(", ") { it.id }),
                property.valueSpan,
            )
        }
        val toneWord = property.tone
        val tone =
            if (toneWord == null) {
                Tone.MEDIUM
            } else {
                Tone.find(toneWord) ?: run {
                    error("GC-E054", CompilerTexts.get("GC-E054", toneWord), property.toneSpan)
                    null
                }
            }
        if (hue == null || tone == null) return null
        if (toneWord != null && !hue.hasTone) {
            warning("GC-W004", CompilerTexts.get("GC-W004", hue.id, toneWord), property.toneSpan)
        }
        return BodyColor.Named(hue, tone)
    }

    // --- Facet lines -------------------------------------------------------------------------------------------

    /** Checks names and references even if the stone properties are broken, so all errors show up at once. */
    private fun checkFacetsWithoutGeometry() {
        planSteps(gear = 96, symmetry = Symmetry(1, false), indexChecks = false)
    }

    private fun planSteps(
        gear: Int,
        symmetry: Symmetry,
        indexChecks: Boolean = true,
    ): Triple<List<CutStep>, Map<Int, TagInfo>, List<PlannedFacet>> {
        val steps = ArrayList<CutStep>()
        val tagInfo = HashMap<Int, TagInfo>()
        val planned = ArrayList<PlannedFacet>()
        val groupByName = HashMap<String, Int>()
        var nextTag = 0
        var tableSeen = false

        for (tierBlock in stone.tiers) {
            val tier = if (tierBlock.kind == TierKind.CROWN) Tier.CROWN else Tier.PAVILION
            for (decl in tierBlock.facets) {
                val previous = groupByName[decl.name]
                if (previous != null) {
                    error("GC-E041", CompilerTexts.get("GC-E041", decl.name), decl.nameSpan)
                    continue
                }
                val stepIndex = steps.size
                val cut = decl.cut
                val rule = cutRule(decl, tierBlock.kind, groupByName) ?: continue

                if (cut is TableCut) {
                    if (tableSeen) error("GC-E042", CompilerTexts.get("GC-E042"), decl.nameSpan)
                    tableSeen = true
                    val facet = PlannedFacet(decl, tier, FacetKind.TABLE, stepIndex)
                    val tag = nextTag++
                    tagInfo[tag] = TagInfo(facet, null)
                    steps += CutStep(stepIndex, tier, listOf(listOf(FacetInstance(tag, Vec3.UNIT_Z))), rule)
                    planned += facet
                    groupByName[decl.name] = stepIndex
                    continue
                }

                val angle = decl.angle ?: continue
                if (angle <= 0.0 || angle > 90.0) {
                    error("GC-E043", CompilerTexts.get("GC-E043"), decl.angleSpan)
                    continue
                }
                if (cut is CenterCut && angle == 90.0) {
                    error("GC-E044", CompilerTexts.get("GC-E044.long"), cut.span)
                    continue
                }
                val kind =
                    when {
                        angle == 90.0 -> FacetKind.GIRDLE
                        tier == Tier.CROWN -> FacetKind.CROWN
                        else -> FacetKind.PAVILION
                    }
                val facet = PlannedFacet(decl, tier, kind, stepIndex)
                val orbits = ArrayList<List<FacetInstance>>()
                val covered = HashSet<Int>()
                for (indexRef in decl.indexes) {
                    if (indexChecks && indexRef.value !in 0..gear) {
                        error("GC-E045", CompilerTexts.get("GC-E045", indexRef.value, gear), indexRef.span)
                        continue
                    }
                    val positions = symmetry.orbit(indexRef.value, gear)
                    if (positions.any { it in covered }) {
                        warning("GC-W002", CompilerTexts.get("GC-W002", indexRef.value), indexRef.span)
                        continue
                    }
                    covered += positions
                    orbits +=
                        positions.map { position ->
                            val tag = nextTag++
                            tagInfo[tag] = TagInfo(facet, position)
                            FacetInstance(
                                tag,
                                FacetOrientation.normal(tier, angle, FacetOrientation.azimuth(position, gear)),
                                symmetry.mirrorBisectors(position, gear),
                            )
                        }
                }
                if (orbits.isEmpty()) continue
                steps += CutStep(stepIndex, tier, orbits, rule)
                planned += facet
                groupByName[decl.name] = stepIndex
            }
        }
        return Triple(steps, tagInfo, planned)
    }

    private fun cutRule(
        decl: FacetDecl,
        tier: TierKind,
        groupByName: Map<String, Int>,
    ): CutRule? =
        when (val cut = decl.cut) {
            is CenterCut -> {
                CutRule.Center
            }

            is GirdleCut -> {
                CutRule.Girdle
            }

            is DepthCut -> {
                if (cut.millimetres <= 0.0) {
                    error("GC-E046", CompilerTexts.get("GC-E046"), cut.span)
                    null
                } else {
                    CutRule.Depth(cut.millimetres)
                }
            }

            is LevelCut -> {
                if (cut.millimetres <= 0.0) {
                    error("GC-E052", CompilerTexts.get("GC-E052"), cut.span)
                    null
                } else {
                    CutRule.Level(cut.millimetres)
                }
            }

            is TableCut -> {
                when {
                    tier != TierKind.CROWN -> {
                        error("GC-E047", CompilerTexts.get("GC-E047"), decl.span)
                        null
                    }

                    cut.percent <= 0.0 || cut.percent >= 100.0 -> {
                        error("GC-E048", CompilerTexts.get("GC-E048"), cut.span)
                        null
                    }

                    else -> {
                        CutRule.TableRatio(cut.percent / 100.0)
                    }
                }
            }

            is MeetCut -> {
                meetRule(decl, cut, groupByName)
            }
        }

    private fun meetRule(
        decl: FacetDecl,
        cut: MeetCut,
        groupByName: Map<String, Int>,
    ): CutRule? {
        var valid = true
        val groups = ArrayList<Int>()
        for (target in cut.targets) {
            val group = groupByName[target.name]
            when {
                target.name == decl.name -> {
                    error("GC-E049", CompilerTexts.get("GC-E049"), target.span)
                    valid = false
                }

                group == null -> {
                    val suggestion = closest(target.name, groupByName.keys)?.let { CompilerTexts.get("suggestion", it) } ?: ""
                    error("GC-E050", CompilerTexts.get("GC-E050", target.name, suggestion), target.span)
                    valid = false
                }

                group in groups -> {
                    warning("GC-W003", CompilerTexts.get("GC-W003", target.name), target.span)
                }

                else -> {
                    groups += group
                }
            }
        }
        if (valid && groups.size < 2) {
            error("GC-E051", CompilerTexts.get("GC-E051"), cut.span)
            valid = false
        }
        return if (valid) CutRule.Meet(groups) else null
    }

    // --- Geometry problems -------------------------------------------------------------------------------------

    private fun reportProblems(
        result: FacetingResult,
        planned: List<PlannedFacet>,
    ) {
        for (problem in result.problems) {
            // Concerns the stone as a whole; a stone without any facet line has no step to attach it to.
            if (problem.kind == ProblemKind.RAW_BLOCK_REMAINS) {
                warning(
                    "GC-W012",
                    CompilerTexts.get("GC-W012"),
                    stone.nameSpan,
                )
                continue
            }
            val facet = planned.firstOrNull { it.stepIndex == problem.stepIndex } ?: continue
            val name = facet.decl.name
            val targets = (facet.decl.cut as? MeetCut)?.targets?.joinToString(CompilerTexts.get("meet.join")) { it.name }
            when (problem.kind) {
                ProblemKind.RAW_BLOCK_REMAINS -> Unit

                ProblemKind.NO_EFFECT -> {
                    warning("GC-W010", CompilerTexts.get("GC-W010", name), facet.decl.nameSpan)
                }

                ProblemKind.REMOVED_LATER -> {
                    // A preform is meant to be cut away completely (specification §7.4): no GC-W011.
                    if (!facet.decl.preform) {
                        warning("GC-W011", CompilerTexts.get("GC-W011", name), facet.decl.nameSpan)
                    }
                }

                ProblemKind.MEET_TARGETS_DO_NOT_TOUCH -> {
                    error("GC-E060", CompilerTexts.get("GC-E060", targets), facet.decl.cut.span)
                }

                ProblemKind.MEET_NOT_REACHED -> {
                    error(
                        "GC-E061",
                        CompilerTexts.get("GC-E061", targets, name),
                        facet.decl.cut.span,
                    )
                }

                ProblemKind.CENTER_VERTICAL -> {
                    error("GC-E044", CompilerTexts.get("GC-E044.short"), facet.decl.cut.span)
                }

                ProblemKind.LEVEL_OUTSIDE_STONE -> {
                    error("GC-E064", CompilerTexts.get("GC-E064"), facet.decl.cut.span)
                }

                ProblemKind.TABLE_RATIO_UNREACHABLE -> {
                    error("GC-E062", CompilerTexts.get("GC-E062"), facet.decl.cut.span)
                }

                ProblemKind.STONE_EMPTY -> {
                    error("GC-E063", CompilerTexts.get("GC-E063", name), facet.decl.nameSpan)
                }
            }
        }
    }

    // --- Model -------------------------------------------------------------------------------------------------

    private fun buildModel(
        result: FacetingResult,
        tagInfo: Map<Int, TagInfo>,
        choice: MaterialChoice?,
        color: BodyColor?,
        gear: Int,
        symmetry: Symmetry,
        girdleThickness: Double,
        design: DesignInfo,
    ): GemModel {
        val material = choice?.material
        val stoneShape = result.stone
        val weldTolerance = result.tolerance * 100.0
        val stepByName = tagInfo.values.associate { it.facet.decl.name to it.facet.stepIndex }
        val facets =
            stoneShape.faces
                .mapNotNull { face ->
                    val vertices = cleanPolygon(face.vertices, weldTolerance)
                    if (vertices.size < 3) return@mapNotNull null
                    val info = tagInfo[face.tag]
                    if (face.tag == RAW_BLOCK_TAG || info == null) {
                        GemFacet("Rohblock", FacetKind.RAW, null, null, face.plane.normal, vertices, face.area)
                    } else {
                        GemFacet(
                            info.facet.decl.name,
                            info.facet.kind,
                            info.facet.decl.angle,
                            info.index,
                            face.plane.normal,
                            vertices,
                            face.area,
                            info.facet.decl.frosted,
                        )
                    }
                }.sortedWith(
                    compareBy<GemFacet> { stepByName[it.name] ?: Int.MAX_VALUE }.thenBy { it.index ?: 0 },
                )

        val zMax = stoneShape.maxAlong(Vec3.UNIT_Z)
        val zMin = stoneShape.minAlong(Vec3.UNIT_Z)
        val width = stoneShape.extentAlong(Vec3.UNIT_Y)
        val table = facets.firstOrNull { it.kind == FacetKind.TABLE }
        val volume = stoneShape.volume()
        val measurements =
            Measurements(
                length = stoneShape.extentAlong(Vec3.UNIT_X),
                width = width,
                totalHeight = zMax - zMin,
                crownHeight = max(0.0, zMax - girdleThickness),
                pavilionDepth = max(0.0, -zMin),
                girdleThickness = girdleThickness,
                tableRatio = table?.let { (it.vertices.maxOf { v -> v.y } - it.vertices.minOf { v -> v.y }) / width },
                volume = volume,
                caratWeight = material?.caratWeight(volume),
            )
        return GemModel(stone.name, material, gear, symmetry, facets, measurements, choice?.variety, color, design)
    }
}

/** Removes consecutive points closer than [tolerance] (left over from meet points). */
private fun cleanPolygon(
    points: List<Vec3>,
    tolerance: Double,
): List<Vec3> {
    val result = ArrayList<Vec3>(points.size)
    for (point in points) if (result.isEmpty() || result.last().distanceTo(point) > tolerance) result += point
    while (result.size > 1 && result.first().distanceTo(result.last()) <= tolerance) result.removeAt(result.size - 1)
    return result
}

/** Closest candidate by edit distance, if reasonably close – for "Meinten Sie …?" hints. */
internal fun closest(
    word: String,
    candidates: Collection<String>,
): String? =
    candidates
        .map { it to editDistance(word.lowercase(), it.lowercase()) }
        .filter { (candidate, distance) -> distance <= max(1, minOf(word.length, candidate.length) / 3) }
        .minByOrNull { it.second }
        ?.first

private fun editDistance(
    a: String,
    b: String,
): Int {
    var previous = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val current = IntArray(b.length + 1)
        current[0] = i
        for (j in 1..b.length) {
            val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
            current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
        }
        previous = current
    }
    return previous[b.length]
}
