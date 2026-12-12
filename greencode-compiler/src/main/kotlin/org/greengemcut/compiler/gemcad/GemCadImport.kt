package org.greengemcut.compiler.gemcad

import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.compiler.Symmetry
import org.greengemcut.geometry.ConvexPolyhedron
import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import org.greengemcut.geometry.faceting.FacetOrientation
import org.greengemcut.geometry.faceting.RAW_BLOCK_TAG
import org.greengemcut.lang.GREENCODE_KEYWORDS
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.materials.MaterialDatabase
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/** Options of [GemCadImport.convert]. */
data class ImportOptions(
    /** Target width of the stone along y in mm; the GemCad body is scaled to it. */
    val targetWidthMm: Double = 10.0,
)

/** One line of the import report: [severity] ERROR stops the import, anything else is informational. */
data class ImportNote(
    val severity: Severity,
    val message: String,
)

/** Result of [GemCadImport.convert]: [greencode] is null if an error stopped the import; [report] lists all notes. */
data class ImportResult(
    val greencode: String?,
    val report: List<ImportNote>,
)

/**
 * Converts a GemCad `.asc` file (text format per the GemCad user's guide 2002, p. 21 – the guide itself is not
 * copied) into Greencode. The facet planes become `depth` distances, so meetpoints result from them; the outline
 * is only a frame. The result is compiled again as a self-check (step 10 of the task).
 */
object GemCadImport {
    private val NAME_PATTERN = Regex("^[A-Za-z_][A-Za-z0-9_-]*$")

    /**
     * Upper limit for facets (one per plane and index). Real designs have a few hundred; a crafted file with
     * hundreds of thousands would otherwise exhaust the memory while the body is built.
     */
    internal const val MAX_FACETS = 2000

    fun convert(
        text: String,
        fileName: String,
        options: ImportOptions = ImportOptions(),
    ): ImportResult {
        val notes = ArrayList<ImportNote>()

        fun note(message: String) {
            notes += ImportNote(Severity.WARNING, message)
        }

        fun error(message: String): ImportResult {
            notes += ImportNote(Severity.ERROR, message)
            return ImportResult(null, notes)
        }

        val parsed = AscParser.parse(text)
        if (parsed.file == null) return ImportResult(null, parsed.errors.map { ImportNote(Severity.ERROR, it) })
        val asc = parsed.file
        for (message in parsed.notes) note(message)

        if (asc.referenceAngle != 0.0) note(GemCadTexts.get("note.referenceAngle", formatNumber(asc.referenceAngle)))
        val gear = abs(asc.gear)
        if (asc.gear < 0) note(GemCadTexts.get("note.negativeGear", asc.gear.toString()))

        // --- Classify the planes ----------------------------------------------------------------------------------
        val culet = asc.planes.filter { it.angle == 0.0 && it.distance < 0.0 }
        if (culet.isNotEmpty()) note(GemCadTexts.get("note.culetDropped"))
        val tables = asc.planes.filter { it.angle == 0.0 && it.distance >= 0.0 }
        if (tables.size > 1) return error(GemCadTexts.get("error.multipleTables"))
        val planes = asc.planes.filter { it !in culet }
        val facetCount = planes.sumOf { it.indexes.size }
        if (facetCount > MAX_FACETS) return error(GemCadTexts.get("error.tooManyFacets", facetCount, MAX_FACETS))

        // --- Build the body in GemCad units -------------------------------------------------------------------------
        // Each facet instance gets its own tag so faces can be traced back to the plane.
        data class Instance(
            val plane: AscPlane,
            val index: Int,
            val normal: Vec3,
        )
        val instances = ArrayList<Instance>()
        for (plane in planes) {
            for (idx in plane.indexes) {
                val azimuth = 2.0 * Math.PI * (idx.value % gear) / gear
                val tier =
                    if (plane.angle <
                        0.0
                    ) {
                        org.greengemcut.geometry.faceting.Tier.PAVILION
                    } else {
                        org.greengemcut.geometry.faceting.Tier.CROWN
                    }
                val normal = FacetOrientation.normal(tier, abs(plane.angle), azimuth)
                instances += Instance(plane, idx.value, normal)
            }
        }
        val scale = max(1.0, planes.maxOf { abs(it.distance) })
        val half = 3.0 * scale
        val tolerance = 1e-9 * scale
        var body = ConvexPolyhedron.box(Vec3(-half, -half, -half), Vec3(half, half, half), RAW_BLOCK_TAG)
        instances.forEachIndexed { tag, instance ->
            body = body.clip(Plane(instance.normal, instance.plane.distance), tag, tolerance)
        }
        if (body.isEmpty || body.faces.any { it.tag == RAW_BLOCK_TAG && it.area > tolerance * tolerance }) {
            return error(GemCadTexts.get("error.notClosed"))
        }

        // --- Girdle level and scale -----------------------------------------------------------------------------------
        val girdleTags =
            instances
                .withIndex()
                .filter { (_, inst) -> abs(inst.plane.angle) == 90.0 }
                .map { it.index }
                .toSet()
        if (girdleTags.isEmpty()) return error(GemCadTexts.get("error.noGirdle"))
        val pavilionTags =
            instances
                .withIndex()
                .filter { (_, inst) ->
                    inst.plane.angle < 0.0 && abs(inst.plane.angle) != 90.0
                }.map { it.index }
                .toSet()
        val crownTags =
            instances
                .withIndex()
                .filter { (_, inst) ->
                    inst.plane.angle > 0.0 && abs(inst.plane.angle) != 90.0
                }.map { it.index }
                .toSet()
        val tableTags =
            instances
                .withIndex()
                .filter { (_, inst) -> inst.plane.angle == 0.0 }
                .map { it.index }
                .toSet()

        fun sharedVertices(
            tagsA: Set<Int>,
            tagsB: Set<Int>,
        ): List<Vec3> {
            val a = body.faces.filter { it.tag in tagsA }.flatMap { it.vertices }
            val b = body.faces.filter { it.tag in tagsB }.flatMap { it.vertices }
            return a.filter { vertex -> b.any { it.distanceTo(vertex) <= tolerance } }
        }

        val girdlePavilion = sharedVertices(girdleTags, pavilionTags)
        val girdleCrown = sharedVertices(girdleTags, crownTags)
        // z₀: highest point of the edges between girdle and pavilion facets; z₁: lowest between girdle and crown.
        val z0 = if (girdlePavilion.isNotEmpty()) girdlePavilion.maxOf { it.z } else body.minAlong(Vec3.UNIT_Z)
        val z1 = if (girdleCrown.isNotEmpty()) girdleCrown.minOf { it.z } else body.maxAlong(Vec3.UNIT_Z)
        val girdleThickness = max(0.0, z1 - z0)
        val widthY = body.extentAlong(Vec3.UNIT_Y)
        val k = options.targetWidthMm / widthY

        // --- Symmetry -------------------------------------------------------------------------------------------------
        val symmetry: Symmetry? =
            asc.symmetryFold?.let { fold ->
                if (fold >= 1 && gear % fold == 0) {
                    val candidate = Symmetry(fold, asc.symmetryMirror)
                    val applicable =
                        planes.all { plane ->
                            if (plane.angle == 0.0) return@all true // the table is symmetric by itself
                            val values = plane.indexes.map { it.value }.toSet()
                            values.all { candidate.orbit(it, gear).all { o -> o in values } }
                        }
                    if (applicable) candidate else null
                } else {
                    null
                }
            }
        if (asc.symmetryFold != null && symmetry == null) {
            note(GemCadTexts.get("note.symmetryNotApplicable", asc.symmetryFold.toString()))
        }

        // --- Names ----------------------------------------------------------------------------------------------------
        val usedNames = HashSet<String>()
        val counters = HashMap<String, Int>()

        fun freshName(base: String): String {
            var name = base
            var suffix = 2
            while (name in usedNames) {
                name = base + "_" + suffix++
            }
            usedNames += name
            return name
        }

        fun planeName(plane: AscPlane): Pair<String, List<String>> {
            val tierLetter =
                when {
                    abs(plane.angle) == 90.0 -> "G"
                    plane.angle < 0.0 -> "P"
                    else -> "C"
                }
            val declared = plane.indexes.firstNotNullOfOrNull { it.name }
            val extra = plane.indexes.mapNotNull { it.name }.filter { it != declared }
            val raw = declared?.let { if (it.matches(NAME_PATTERN) && it !in GREENCODE_KEYWORDS) it else tierLetter + it }
            val name =
                if (raw != null) {
                    freshName(raw)
                } else {
                    val letter = tierLetter
                    val n = counters.getOrDefault(letter, 0) + 1
                    counters[letter] = n
                    freshName(letter + n)
                }
            return name to extra
        }

        // --- Emit Greencode -------------------------------------------------------------------------------------------
        val stoneName = asc.headers.firstOrNull()?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.')
        val out = StringBuilder()
        out.append("greencode 0.1\n\n")
        out.append(GemCadTexts.get("comment.header", fileName, LocalDate.now().toString())).append('\n')
        out.append(GemCadTexts.get("comment.header.note")).append('\n')
        out.append('\n')
        out.append("stone \"").append(escape(stoneName)).append("\" {\n")

        // Material from the refractive index.
        asc.refractiveIndex?.let { ri ->
            val matches = MaterialDatabase.builtIn.materials.filter { abs(it.refractiveIndex.min - ri) <= 0.005 }
            if (matches.size == 1) {
                out
                    .append(
                        "    material ",
                    ).append(matches[0].id)
                    .append("    // ")
                    .append(GemCadTexts.get("comment.material.fromIndex"))
                    .append('\n')
            } else {
                out
                    .append("    // ")
                    .append(
                        GemCadTexts.get(
                            "comment.material.unknown",
                            formatNumber(ri),
                            matches
                                .joinToString(", ") {
                                    it.id
                                }.ifEmpty { "–" },
                        ),
                    ).append('\n')
            }
        }
        out.append("    gear ").append(gear).append('\n')
        if (symmetry != null) {
            out
                .append("    symmetry ")
                .append(symmetry.fold)
                .append(if (symmetry.mirror) " mirror" else "")
                .append('\n')
        }
        val maxExtent = max(body.extentAlong(Vec3.UNIT_X), widthY)
        val diameter = ceil(k * maxExtent * 100.0) / 100.0
        out
            .append(
                "    outline round ",
            ).append(formatNumber(diameter, 2))
            .append(" mm    // ")
            .append(GemCadTexts.get("comment.outline"))
            .append('\n')
        out.append("    girdle ").append(formatNumber(k * girdleThickness, 4)).append(" mm\n")
        for (text in asc.headers.drop(1) + asc.footnotes) {
            out.append("    notes \"").append(escape(text)).append("\"\n")
        }
        out.append('\n')

        // Facet lines, in file order; a new block starts when the tier changes, girdle lines stay in the current block.
        val tablePlane = tables.singleOrNull()
        var currentTier: String? = null

        fun openBlock(tier: String) {
            if (currentTier != tier) {
                if (currentTier != null) out.append("    }\n\n")
                out.append("    $tier {\n")
                currentTier = tier
            }
        }

        for (plane in planes) {
            if (plane === tablePlane) continue
            val isGirdle = abs(plane.angle) == 90.0
            val tier =
                if (isGirdle) {
                    (currentTier ?: "pavilion")
                } else if (plane.angle < 0.0) {
                    "pavilion"
                } else {
                    "crown"
                }
            openBlock(tier)
            val (name, extraNames) = planeName(plane)
            // Indexes: with symmetry only one index per orbit (the first listed).
            val indexes =
                if (symmetry != null) {
                    val emitted = sortedSetOf<Int>()
                    plane.indexes.map { it.value }.filter { idx ->
                        if (emitted.contains(idx)) return@filter false
                        emitted += symmetry.orbit(idx, gear)
                        true
                    }
                } else {
                    plane.indexes.map { it.value }
                }
            val first = instances.first { it.plane === plane }
            val s = k * (plane.distance - first.normal.z * z0)
            out
                .append("        ")
                .append(name.padEnd(4))
                .append(" angle ")
                .append(formatNumber(abs(plane.angle)))
                .append(' ')
                .append("index ")
                .append(indexes.joinToString(", "))
                .append("  depth ")
                .append(formatNumber(s, 4))
                .append(" mm")
            if (plane.note != null) out.append("    // ").append(GemCadTexts.get("comment.gemcadNote", plane.note))
            if (extraNames.isNotEmpty()) out.append("    // ").append(GemCadTexts.get("comment.alsoNames", extraNames.joinToString(", ")))
            out.append('\n')
        }
        // The table is the last line of the crown block: 'table ratio' refers to the finished width.
        if (tablePlane != null) {
            openBlock("crown")
            val tableTag = instances.first { it.plane === tablePlane }.let { instances.indexOf(it) }
            val tableFace = body.faces.first { it.tag == tableTag }
            val tableWidth = tableFace.vertices.maxOf { it.y } - tableFace.vertices.minOf { it.y }
            val ratio = tableWidth / widthY * 100.0
            out.append("        T   table ratio ").append(formatNumber(ratio, 2)).append(" %")
            val others = planes.filter { it !== tablePlane }
            if (others.isNotEmpty() && planes.indexOf(tablePlane) < planes.indexOf(others.last())) {
                out.append("    // ").append(GemCadTexts.get("comment.tableMoved"))
            }
            out.append('\n')
        }
        if (currentTier != null) out.append("    }\n")
        out.append("}\n")
        var greencode = out.toString()

        // --- Preforms: lines the compiler reports as completely removed later become `preform` ----------------------
        run {
            val result = GreencodeCompiler.compile(SourceFile(fileName + ".grcode", greencode))
            val w011 = result.diagnostics.filter { it.code == "GC-W011" && it.span != null }
            if (w011.isNotEmpty()) {
                val lines = greencode.split('\n').toMutableList()
                for (diagnostic in w011) {
                    val lineIndex = greencode.substring(0, diagnostic.span!!.start).count { it == '\n' }
                    // `preform` belongs to the facet line, before a trailing comment (`// GemCad: …`).
                    val line = lines[lineIndex]
                    val commentStart = line.indexOf("    //").takeIf { it >= 0 } ?: line.length
                    val code = line.substring(0, commentStart)
                    if (!code.endsWith(" preform")) lines[lineIndex] = code + "  preform" + line.substring(commentStart)
                }
                greencode = lines.joinToString("\n")
            }
        }

        // --- Self-check ------------------------------------------------------------------------------------------------
        val check = GreencodeCompiler.compile(SourceFile(fileName + ".grcode", greencode))
        if (check.hasErrors) {
            return error(GemCadTexts.get("error.selfCheck", check.diagnostics.joinToString("") { "\n  " + it.message }))
        }
        val gem = check.gem
        if (gem != null) {
            val bodyVolume = body.volume() * k * k * k
            val deviation = abs(gem.measurements.volume - bodyVolume) / bodyVolume * 100.0
            if (deviation > 0.1) note(GemCadTexts.get("note.volumeDeviation", formatNumber(deviation, 3)))
            val bodyPavilion = body.faces.count { it.tag in pavilionTags && it.area > tolerance * tolerance }
            val bodyGirdle = body.faces.count { it.tag in girdleTags && it.area > tolerance * tolerance }
            val bodyCrown = body.faces.count { it.tag in crownTags && it.area > tolerance * tolerance }
            val bodyTable = body.faces.count { it.tag in tableTags && it.area > tolerance * tolerance }
            if (bodyPavilion != gem.facetCount(FacetKind.PAVILION) ||
                bodyGirdle != gem.facetCount(FacetKind.GIRDLE) ||
                bodyCrown != gem.facetCount(FacetKind.CROWN) ||
                bodyTable != gem.facetCount(FacetKind.TABLE)
            ) {
                note(
                    GemCadTexts.get(
                        "note.facetCountDeviation",
                        bodyPavilion.toString(),
                        gem.facetCount(FacetKind.PAVILION).toString(),
                        bodyGirdle.toString(),
                        gem.facetCount(FacetKind.GIRDLE).toString(),
                        bodyCrown.toString(),
                        gem.facetCount(FacetKind.CROWN).toString(),
                    ),
                )
            }
        }

        return ImportResult(greencode, notes)
    }

    private fun escape(text: String): String = text.replace("\\", "\\\\").replace("\"", "\\\"")

    /** Number with a decimal point, up to [decimals] decimals, trailing zeros removed. */
    private fun formatNumber(
        value: Double,
        decimals: Int = 6,
    ): String {
        val text = String.format(Locale.ROOT, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
        return if (text == "-0") "0" else text
    }
}
