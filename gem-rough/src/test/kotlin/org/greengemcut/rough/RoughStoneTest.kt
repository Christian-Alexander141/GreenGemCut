package org.greengemcut.rough

import org.greengemcut.geometry.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoughStoneTest {
    @Test
    fun `a voxel sphere has the volume of a sphere`() {
        val sphere = sphere(radius = 5.0, cell = 0.1)

        assertClose(4.0 / 3.0 * PI * 125.0, sphere.volume, relative = 0.01)
    }

    @Test
    fun `the convex hull encloses every cell and is tight`() {
        val stone = RoughStone("Kugel", sphere(radius = 5.0, cell = 0.1), RoughFrame.FREE)

        val grid = stone.grid
        for (k in 0 until grid.nz step 7) {
            for (j in 0 until grid.ny step 7) {
                for (i in 0 until grid.nx step 7) {
                    if (!grid[i, j, k]) continue
                    val p = grid.cellCenter(i, j, k)
                    assertTrue(stone.hullPlanes.all { it.distance(p) <= 1e-9 })
                }
            }
        }
        assertClose(stone.volume, stone.hull.volume(), relative = 0.02)
    }

    @Test
    fun `margins keep points away from the surface`() {
        val grid = sphere(radius = 5.0, cell = 0.05)

        assertTrue(grid.containsWithMargin(Vec3(4.5, 0.0, 0.0), 0.3))
        assertFalse(grid.containsWithMargin(Vec3(4.8, 0.0, 0.0), 0.3))
        assertFalse(grid.containsWithMargin(Vec3(0.0, 0.0, 5.2), 0.0))
    }

    @Test
    fun `a box from a text STL file has the right volume`() {
        val mesh = MeshImport.readStl(textStl(box(10.0, 6.0, 4.0)).toByteArray())
        val stone = MeshImport.roughStone("Quader", mesh)

        assertClose(240.0, stone.volume, relative = 0.02)
        assertEquals(RoughFrame.FREE, stone.frame)
    }

    @Test
    fun `an octahedron from a binary STL file has the right volume`() {
        val mesh = MeshImport.readStl(binaryStl(octahedron(4.0)))
        val stone = MeshImport.roughStone("Oktaeder", mesh)

        // |x| + |y| + |z| <= a has the volume 4/3 a³.
        assertClose(4.0 / 3.0 * 64.0, stone.volume, relative = 0.02)
        assertClose(stone.volume, stone.hull.volume(), relative = 0.03)
    }

    @Test
    fun `rough stones survive saving and loading`() {
        val original =
            RoughStone(
                "Turmalin \"grün\" 01",
                sphere(radius = 3.0, cell = 0.1),
                RoughFrame.ON_DOP,
                dopDiameter = 6.0,
                info = mapOf("Fotos" to "32", "Genauigkeit" to "0,3 Pixel"),
            )

        val copy = RoughFile.read(RoughFile.write(original))

        assertEquals(original.name, copy.name)
        assertEquals(RoughFrame.ON_DOP, copy.frame)
        assertEquals(6.0, copy.dopDiameter)
        assertEquals(original.info, copy.info)
        assertEquals(original.grid.origin, copy.grid.origin)
        assertContentEquals(original.grid.runs(), copy.grid.runs())
    }

    @Test
    fun `cropping keeps all cells`() {
        val grid = VoxelGrid(Vec3(-10.0, -10.0, -10.0), 0.5, 40, 40, 40)
        grid[20, 21, 22] = true
        grid[25, 21, 30] = true

        val cropped = grid.cropped(padding = 1)

        assertEquals(2, cropped.occupiedCells)
        assertEquals(8, cropped.nx)
        assertTrue(cropped.contains(grid.cellCenter(25, 21, 30)))
    }

    private fun sphere(
        radius: Double,
        cell: Double,
    ): VoxelGrid {
        val n = (2 * radius / cell).toInt() + 4
        val grid = VoxelGrid(Vec3(-n * cell / 2, -n * cell / 2, -n * cell / 2), cell, n, n, n)
        for (k in 0 until n) {
            for (j in 0 until n) {
                for (i in 0 until n) {
                    if (grid.cellCenter(i, j, k).length <= radius) grid[i, j, k] = true
                }
            }
        }
        return grid
    }

    private fun box(
        x: Double,
        y: Double,
        z: Double,
    ): List<Array<Vec3>> {
        fun p(
            a: Int,
            b: Int,
            c: Int,
        ) = Vec3(a * x, b * y, c * z)
        val quads =
            listOf(
                listOf(p(0, 0, 0), p(0, 1, 0), p(1, 1, 0), p(1, 0, 0)),
                listOf(p(0, 0, 1), p(1, 0, 1), p(1, 1, 1), p(0, 1, 1)),
                listOf(p(0, 0, 0), p(1, 0, 0), p(1, 0, 1), p(0, 0, 1)),
                listOf(p(0, 1, 0), p(0, 1, 1), p(1, 1, 1), p(1, 1, 0)),
                listOf(p(0, 0, 0), p(0, 0, 1), p(0, 1, 1), p(0, 1, 0)),
                listOf(p(1, 0, 0), p(1, 1, 0), p(1, 1, 1), p(1, 0, 1)),
            )
        return quads.flatMap { q -> listOf(arrayOf(q[0], q[1], q[2]), arrayOf(q[0], q[2], q[3])) }
    }

    private fun octahedron(a: Double): List<Array<Vec3>> {
        val tips = listOf(Vec3(a, 0.0, 0.0), Vec3(0.0, a, 0.0), Vec3(-a, 0.0, 0.0), Vec3(0.0, -a, 0.0))
        val top = Vec3(0.0, 0.0, a)
        val bottom = Vec3(0.0, 0.0, -a)
        return tips.indices.flatMap { i ->
            val p = tips[i]
            val q = tips[(i + 1) % 4]
            listOf(arrayOf(p, q, top), arrayOf(q, p, bottom))
        }
    }

    private fun textStl(triangles: List<Array<Vec3>>): String =
        buildString {
            append("solid test\n")
            for (t in triangles) {
                append("  facet normal 0 0 0\n    outer loop\n")
                for (v in t) append("      vertex ${v.x} ${v.y} ${v.z}\n")
                append("    endloop\n  endfacet\n")
            }
            append("endsolid test\n")
        }

    private fun binaryStl(triangles: List<Array<Vec3>>): ByteArray {
        val buffer = ByteBuffer.allocate(84 + 50 * triangles.size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(80)
        buffer.putInt(triangles.size)
        for (t in triangles) {
            repeat(3) { buffer.putFloat(0f) }
            for (v in t) {
                buffer.putFloat(v.x.toFloat())
                buffer.putFloat(v.y.toFloat())
                buffer.putFloat(v.z.toFloat())
            }
            buffer.putShort(0)
        }
        return buffer.array()
    }

    private fun assertClose(
        expected: Double,
        actual: Double,
        relative: Double,
    ) {
        assertTrue(abs(actual - expected) <= relative * abs(expected), "expected $expected ± ${relative * 100} %, was $actual")
    }
}
