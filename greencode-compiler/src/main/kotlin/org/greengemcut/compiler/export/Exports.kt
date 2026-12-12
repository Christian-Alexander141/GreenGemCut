package org.greengemcut.compiler.export

import org.greengemcut.compiler.CompilerTexts
import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.BodyColor
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.util.Locale

/** Formats a coordinate compactly: at most 6 decimals (1 nm), no trailing zeros. */
internal fun number(value: Double): String {
    val text = String.format(Locale.ROOT, "%.6f", value).trimEnd('0').trimEnd('.')
    return if (text == "-0") "0" else text
}

/** Wavefront OBJ: one group per facet, coordinates in mm. Readable by Blender, MeshLab and most CAD tools. */
object ObjExport {
    fun write(gem: GemModel): String {
        val vertexIndex = LinkedHashMap<String, Int>()
        val faces = StringBuilder()
        for (facet in gem.facets) {
            val label = facet.index?.let { "${facet.name}_$it" } ?: facet.name
            faces.append("g ").append(label).append('\n')
            faces.append('f')
            for (vertex in facet.vertices) {
                val key = "${number(vertex.x)} ${number(vertex.y)} ${number(vertex.z)}"
                val index = vertexIndex.getOrPut(key) { vertexIndex.size + 1 }
                faces.append(' ').append(index)
            }
            faces.append('\n')
        }
        return buildString {
            append("# GreenGemCut – ").append(gem.name).append('\n')
            append("# Einheit: mm, Facetten: ").append(gem.facetCount).append('\n')
            append("o ").append(gem.name.replace(Regex("\\s+"), "_")).append('\n')
            for (key in vertexIndex.keys) append("v ").append(key).append('\n')
            append(faces)
        }
    }
}

/** ASCII STL (triangulated), coordinates in mm. For 3D printing and slicers. */
object StlExport {
    fun write(gem: GemModel): String {
        val name = gem.name.replace(Regex("\\s+"), "_")
        return buildString {
            append("solid ").append(name).append('\n')
            for (facet in gem.facets) {
                val n = facet.normal
                for (i in 1 until facet.vertices.size - 1) {
                    append(
                        "  facet normal ",
                    ).append(number(n.x)).append(' ').append(number(n.y)).append(' ').append(number(n.z)).append('\n')
                    append("    outer loop\n")
                    for (vertex in listOf(facet.vertices[0], facet.vertices[i], facet.vertices[i + 1])) {
                        append(
                            "      vertex ",
                        ).append(number(vertex.x)).append(' ').append(number(vertex.y)).append(' ').append(number(vertex.z)).append('\n')
                    }
                    append("    endloop\n")
                    append("  endfacet\n")
                }
            }
            append("endsolid ").append(name).append('\n')
        }
    }
}

/**
 * JSON for the 3D emulator. Format `greengemcut-gem`, version 1:
 * name, design metadata (`designer`, `date` as written, `notes` list; each omitted when absent),
 * material, gear, symmetry, measurements and a list of facets with polygon corners.
 * `name` fields of material, variety and color hold the German name; `nameEn` (added later, version stays 1)
 * holds the English one – old readers ignore the extra fields.
 */
object JsonExport {
    const val FORMAT = "greengemcut-gem"
    const val VERSION = 1

    fun write(gem: GemModel): String {
        val m = gem.measurements
        return buildString {
            append("{\n")
            append("  \"format\": ").append(quote(FORMAT)).append(",\n")
            append("  \"version\": ").append(VERSION).append(",\n")
            append("  \"name\": ").append(quote(gem.name)).append(",\n")
            val design = gem.design
            if (design.designer != null) append("  \"designer\": ").append(quote(design.designer)).append(",\n")
            if (design.date != null) append("  \"date\": ").append(quote(design.date)).append(",\n")
            if (design.notes.isNotEmpty()) {
                append("  \"notes\": [").append(design.notes.joinToString(", ") { quote(it) }).append("],\n")
            }
            append("  \"material\": ")
            val material = gem.material
            if (material == null) {
                append("null")
            } else {
                append("{ \"id\": ").append(quote(material.id))
                append(", \"name\": ").append(quote(material.nameDe))
                append(", \"nameEn\": ").append(quote(material.nameEn))
                append(", \"refractiveIndex\": ").append(number(material.refractiveIndex.min))
                append(", \"criticalAngle\": ").append(number(material.criticalAngleDegrees))
                append(" }")
            }
            append(",\n")
            val variety = gem.variety
            append("  \"variety\": ")
            if (variety == null) {
                append("null")
            } else {
                append("{ \"id\": ")
                    .append(quote(variety.id))
                    .append(", \"name\": ")
                    .append(quote(variety.nameDe))
                    .append(", \"nameEn\": ")
                    .append(quote(variety.nameEn))
                    .append(" }")
            }
            append(",\n")
            val color = gem.bodyColor
            append("  \"color\": ")
            if (color == null) {
                append("null")
            } else {
                append("{ \"rgb\": ").append(quote(BodyColor.hex(color.rgb))).append(", \"name\": ").append(quote(color.labelDe))
                append(", \"nameEn\": ").append(quote(color.label(UiLanguage.ENGLISH)))
                append(", \"fromScript\": ").append(gem.color != null).append(" }")
            }
            append(",\n")
            append("  \"gear\": ").append(gem.gear).append(",\n")
            append("  \"symmetry\": ").append(quote(gem.symmetry.toString())).append(",\n")
            append("  \"measurements\": {")
            append(" \"length\": ").append(number(m.length))
            append(", \"width\": ").append(number(m.width))
            append(", \"totalHeight\": ").append(number(m.totalHeight))
            append(", \"crownHeight\": ").append(number(m.crownHeight))
            append(", \"pavilionDepth\": ").append(number(m.pavilionDepth))
            append(", \"girdleThickness\": ").append(number(m.girdleThickness))
            append(", \"tableRatio\": ").append(m.tableRatio?.let { number(it) } ?: "null")
            append(", \"volume\": ").append(number(m.volume))
            append(", \"caratWeight\": ").append(m.caratWeight?.let { number(it) } ?: "null")
            append(", \"facetCount\": ").append(gem.facetCount)
            append(" },\n")
            append("  \"facets\": [\n")
            gem.facets.forEachIndexed { i, facet ->
                append("    { \"name\": ").append(quote(facet.name))
                append(", \"kind\": ").append(quote(facet.kind.name.lowercase()))
                append(", \"angle\": ").append(facet.angle?.let { number(it) } ?: "null")
                append(", \"index\": ").append(facet.index?.toString() ?: "null")
                append(", \"area\": ").append(number(facet.area))
                if (facet.frosted) append(", \"frosted\": true")
                append(", \"normal\": ").append(vector(facet.normal))
                append(", \"vertices\": [").append(facet.vertices.joinToString(", ") { vector(it) }).append("] }")
                append(if (i < gem.facets.lastIndex) ",\n" else "\n")
            }
            append("  ]\n")
            append("}\n")
        }
    }

    private fun vector(v: Vec3) = "[${number(v.x)}, ${number(v.y)}, ${number(v.z)}]"

    private fun quote(text: String): String =
        buildString {
            append('"')
            for (char in text) {
                when {
                    char == '"' -> append("\\\"")
                    char == '\\' -> append("\\\\")
                    char == '\n' -> append("\\n")
                    char == '<' -> append("\\u003c") // safe to embed in HTML <script>
                    char < ' ' -> append(String.format(Locale.ROOT, "\\u%04x", char.code))
                    else -> append(char)
                }
            }
            append('"')
        }
}

/** Short text summary of a compiled stone, as printed by the CLI. */
object Summary {
    fun write(gem: GemModel): String {
        val m = gem.measurements

        fun mm(value: Double) = Texts.number(value, 2)

        fun pct(value: Double) = Texts.number(value, 1)

        /** "  <label>" padded so the values line up in both languages. */
        fun label(key: String) = "  " + CompilerTexts.get(key).padEnd(17)
        val counts =
            listOf(FacetKind.PAVILION, FacetKind.GIRDLE, FacetKind.CROWN, FacetKind.TABLE)
                .filter { gem.facetCount(it) > 0 }
                .joinToString(", ") { "${it.label} ${gem.facetCount(it)}" }
        return buildString {
            append(gem.name)
            gem.material?.let { append(" – ").append(it.displayName(Texts.language)) }
            append('\n')
            append(label("summary.facets"))
                .append(gem.facetCount)
                .append(" (")
                .append(counts)
                .append(")\n")
            append(label("summary.dimensions"))
                .append(mm(m.length))
                .append(" × ")
                .append(mm(m.width))
                .append(" × ")
                .append(mm(m.totalHeight))
                .append(" mm\n")
            append(label("summary.crown"))
                .append(mm(m.crownHeight))
                .append(" mm (")
                .append(pct(m.crownHeightPercent))
                .append(" %)\n")
            append(label("summary.pavilion"))
                .append(mm(m.pavilionDepth))
                .append(" mm (")
                .append(pct(m.pavilionDepthPercent))
                .append(" %)\n")
            append(label("summary.girdle")).append(mm(m.girdleThickness)).append(" mm\n")
            m.tableRatio?.let { append(label("summary.table")).append(pct(it * 100.0)).append(" %\n") }
            append(label("summary.volume")).append(mm(m.volume)).append(" mm³")
            m.caratWeight?.let { append(", ").append(CompilerTexts.get("summary.approx")).append(mm(it)).append(" ct") }
            append('\n')
        }
    }
}
