package org.greengemcut.rough

import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.Json
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.Locale

/**
 * File format of rough stones (`.rough.json`): name, frame, dop and the cell grid, whose cells are stored as
 * run lengths (alternately empty and occupied, starting with empty) in variable-length bytes, Base64-encoded.
 */
object RoughFile {
    const val FORMAT = "greengemcut-rough"
    const val VERSION = 1
    const val EXTENSION = "rough.json"

    fun write(stone: RoughStone): String {
        val grid = stone.grid
        return buildString {
            append("{\n")
            append("  \"format\": \"").append(FORMAT).append("\",\n")
            append("  \"version\": ").append(VERSION).append(",\n")
            append("  \"name\": ").append(quote(stone.name)).append(",\n")
            append("  \"frame\": \"").append(if (stone.frame == RoughFrame.ON_DOP) "dop" else "free").append("\",\n")
            stone.dopDiameter?.let { append("  \"dopDiameter\": ").append(number(it)).append(",\n") }
            append("  \"info\": {")
            append(stone.info.entries.joinToString(",") { "\n    ${quote(it.key)}: ${quote(it.value)}" })
            append(if (stone.info.isEmpty()) "},\n" else "\n  },\n")
            append("  \"grid\": {\n")
            append("    \"origin\": [")
                .append(number(grid.origin.x))
                .append(", ")
                .append(number(grid.origin.y))
                .append(", ")
                .append(number(grid.origin.z))
                .append("],\n")
            append("    \"cellSize\": ").append(number(grid.cellSize)).append(",\n")
            append("    \"size\": [")
                .append(grid.nx)
                .append(", ")
                .append(grid.ny)
                .append(", ")
                .append(grid.nz)
                .append("],\n")
            append("    \"runs\": \"").append(Base64.getEncoder().encodeToString(varints(grid.runs()))).append("\"\n")
            append("  }\n")
            append("}\n")
        }
    }

    fun read(text: String): RoughStone {
        val root = Json.parse(text) as? Map<*, *> ?: throw IllegalArgumentException("Rohstein-Datei: JSON-Objekt erwartet.")
        require(root["format"] == FORMAT) { "Keine Rohstein-Datei von GreenGemCut." }
        val version = (root["version"] as? Double)?.toInt()
        require(version == VERSION) { "Rohstein-Datei Version $version wird nicht unterstützt." }
        val grid = root["grid"] as? Map<*, *> ?: throw IllegalArgumentException("Rohstein-Datei: 'grid' fehlt.")
        val origin = (grid["origin"] as List<*>).map { it as Double }
        val size = (grid["size"] as List<*>).map { (it as Double).toInt() }
        val voxels = VoxelGrid(Vec3(origin[0], origin[1], origin[2]), grid["cellSize"] as Double, size[0], size[1], size[2])
        voxels.fillFromRuns(fromVarints(Base64.getDecoder().decode(grid["runs"] as String)))
        val info = (root["info"] as? Map<*, *>).orEmpty().entries.associate { it.key as String to it.value as String }
        return RoughStone(
            name = root["name"] as? String ?: "Rohstein",
            grid = voxels,
            frame = if (root["frame"] == "dop") RoughFrame.ON_DOP else RoughFrame.FREE,
            dopDiameter = root["dopDiameter"] as? Double,
            info = info,
        )
    }

    private fun varints(values: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (value in values) {
            var v = value
            while (v >= 0x80) {
                out.write((v and 0x7f) or 0x80)
                v = v ushr 7
            }
            out.write(v)
        }
        return out.toByteArray()
    }

    private fun fromVarints(bytes: ByteArray): IntArray {
        val result = ArrayList<Int>()
        var value = 0
        var shift = 0
        for (b in bytes) {
            value = value or ((b.toInt() and 0x7f) shl shift)
            if (b.toInt() and 0x80 == 0) {
                result += value
                value = 0
                shift = 0
            } else {
                shift += 7
            }
        }
        return result.toIntArray()
    }

    private fun number(value: Double) = String.format(Locale.ROOT, "%.6f", value).trimEnd('0').trimEnd('.')

    private fun quote(text: String) =
        buildString {
            append('"')
            for (c in text) {
                when {
                    c == '"' -> append("\\\"")
                    c == '\\' -> append("\\\\")
                    c == '\n' -> append("\\n")
                    c < ' ' -> append(String.format(Locale.ROOT, "\\u%04x", c.code))
                    else -> append(c)
                }
            }
            append('"')
        }
}
