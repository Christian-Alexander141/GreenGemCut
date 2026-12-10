package org.greengemcut.rough

import org.greengemcut.geometry.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** A closed triangle mesh in mm, e.g. from a 3D scanner. */
class TriangleMesh(
    /** Three corners per triangle. */
    val triangles: List<Array<Vec3>>,
) {
    init {
        require(triangles.isNotEmpty()) { "Die Datei enthält keine Dreiecke." }
    }
}

/** Reads STL files (binary or text) and turns meshes into rough stones. */
object MeshImport {
    /** Parses an STL file; detects the binary and the text variant. */
    fun readStl(bytes: ByteArray): TriangleMesh {
        if (bytes.size >= 84) {
            val count =
                ByteBuffer
                    .wrap(bytes, 80, 4)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .int
                    .toLong() and 0xffffffffL
            if (count > 0 && 84 + count * 50 == bytes.size.toLong()) return readBinaryStl(bytes, count.toInt())
        }
        return readTextStl(String(bytes, Charsets.US_ASCII))
    }

    private fun readBinaryStl(
        bytes: ByteArray,
        count: Int,
    ): TriangleMesh {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val triangles = ArrayList<Array<Vec3>>(count)
        for (t in 0 until count) {
            buffer.position(84 + t * 50 + 12)
            triangles += Array(3) { Vec3(buffer.float.toDouble(), buffer.float.toDouble(), buffer.float.toDouble()) }
        }
        return TriangleMesh(triangles)
    }

    private fun readTextStl(text: String): TriangleMesh {
        require(text.trimStart().startsWith("solid")) { "Keine STL-Datei: weder Binärformat noch Text mit 'solid'." }
        val corners = ArrayList<Vec3>()
        for (line in text.lineSequence()) {
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size == 4 && parts[0] == "vertex") {
                corners += Vec3(parts[1].toDouble(), parts[2].toDouble(), parts[3].toDouble())
            }
        }
        require(corners.size % 3 == 0) { "STL-Datei unvollständig: Eckpunkte sind nicht durch 3 teilbar." }
        return TriangleMesh((corners.indices step 3).map { arrayOf(corners[it], corners[it + 1], corners[it + 2]) })
    }

    /**
     * Fills the inside of a closed [mesh] with cells. [cellSize] defaults to 1/300 of the longest extent.
     * The inside is found per column of cells by counting crossings with the surface.
     */
    fun voxelize(
        mesh: TriangleMesh,
        cellSize: Double? = null,
    ): VoxelGrid {
        val all = mesh.triangles.flatMap { it.asList() }
        val min = Vec3(all.minOf { it.x }, all.minOf { it.y }, all.minOf { it.z })
        val max = Vec3(all.maxOf { it.x }, all.maxOf { it.y }, all.maxOf { it.z })
        val extent = max(max.x - min.x, max(max.y - min.y, max.z - min.z))
        require(extent > 0.0) { "Das Modell hat keine Ausdehnung." }
        val h = cellSize ?: (extent / 300.0)
        val origin = min - Vec3(h, h, h)
        val grid =
            VoxelGrid(
                origin,
                h,
                ceil((max.x - min.x) / h).toInt() + 3,
                ceil((max.y - min.y) / h).toInt() + 3,
                ceil((max.z - min.z) / h).toInt() + 3,
            )

        // Triangles per column, so each column only tests the triangles above it.
        val columns = HashMap<Int, MutableList<Array<Vec3>>>()
        for (triangle in mesh.triangles) {
            val i0 = floor((minOf(triangle[0].x, triangle[1].x, triangle[2].x) - origin.x) / h).toInt()
            val i1 = floor((maxOf(triangle[0].x, triangle[1].x, triangle[2].x) - origin.x) / h).toInt()
            val j0 = floor((minOf(triangle[0].y, triangle[1].y, triangle[2].y) - origin.y) / h).toInt()
            val j1 = floor((maxOf(triangle[0].y, triangle[1].y, triangle[2].y) - origin.y) / h).toInt()
            for (j in j0..j1) for (i in i0..i1) columns.getOrPut(j * grid.nx + i) { ArrayList() } += triangle
        }

        val crossings = ArrayList<Double>()
        for ((key, triangles) in columns) {
            val i = key % grid.nx
            val j = key / grid.nx
            // A tiny offset keeps the ray off shared edges and corners.
            val x = origin.x + (i + 0.5) * h + h * 1.234e-6
            val y = origin.y + (j + 0.5) * h + h * 2.345e-6
            crossings.clear()
            for (triangle in triangles) crossingZ(triangle, x, y)?.let { crossings += it }
            if (crossings.size < 2) continue
            crossings.sort()
            var c = 0
            while (c + 1 < crossings.size) {
                val k0 = ceil((crossings[c] - origin.z) / h - 0.5).toInt()
                val k1 = floor((crossings[c + 1] - origin.z) / h - 0.5).toInt()
                for (k in max(k0, 0)..min(k1, grid.nz - 1)) grid[i, j, k] = true
                c += 2
            }
        }
        return grid
    }

    /** Height at which the vertical line through (x, y) crosses [triangle], or null if it misses. */
    private fun crossingZ(
        triangle: Array<Vec3>,
        x: Double,
        y: Double,
    ): Double? {
        val (a, b, c) = triangle
        val d = (b.y - c.y) * (a.x - c.x) + (c.x - b.x) * (a.y - c.y)
        if (d == 0.0) return null
        val l1 = ((b.y - c.y) * (x - c.x) + (c.x - b.x) * (y - c.y)) / d
        val l2 = ((c.y - a.y) * (x - c.x) + (a.x - c.x) * (y - c.y)) / d
        val l3 = 1.0 - l1 - l2
        if (l1 < 0.0 || l2 < 0.0 || l3 < 0.0) return null
        return l1 * a.z + l2 * b.z + l3 * c.z
    }

    /** Imports a closed mesh as a rough stone in the [RoughFrame.FREE] frame. */
    fun roughStone(
        name: String,
        mesh: TriangleMesh,
        cellSize: Double? = null,
    ): RoughStone {
        val grid = voxelize(mesh, cellSize).cropped()
        return RoughStone(
            name,
            grid,
            RoughFrame.FREE,
            info = mapOf("Quelle" to "3D-Modell (${mesh.triangles.size} Dreiecke)"),
        )
    }
}
