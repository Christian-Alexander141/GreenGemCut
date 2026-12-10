package org.greengemcut.geometry

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val EPS = 1e-9

/** Euler characteristic V − E + F of a closed polyhedron; 2 for every convex one. */
internal fun eulerCharacteristic(
    polyhedron: ConvexPolyhedron,
    tolerance: Double,
): Int {
    val vertices = polyhedron.vertices(tolerance)

    fun id(point: Vec3) = vertices.indexOfFirst { it.distanceTo(point) <= tolerance }
    val edges = HashSet<Pair<Int, Int>>()
    for (face in polyhedron.faces) {
        for (i in face.vertices.indices) {
            val a = id(face.vertices[i])
            val b = id(face.vertices[(i + 1) % face.vertices.size])
            if (a != b) edges += minOf(a, b) to maxOf(a, b)
        }
    }
    return vertices.size - edges.size + polyhedron.faces.size
}

class ConvexPolyhedronTest {
    private val cube = ConvexPolyhedron.box(Vec3(-1.0, -1.0, -1.0), Vec3(1.0, 1.0, 1.0), tag = 0)

    @Test
    fun `box has six faces and the right volume`() {
        assertEquals(6, cube.faces.size)
        assertEquals(8.0, cube.volume(), EPS)
        assertEquals(8, cube.vertices(EPS).size)
        assertEquals(2, eulerCharacteristic(cube, EPS))
    }

    @Test
    fun `clipping through the middle halves the volume and adds a tagged face`() {
        val half = cube.clip(Plane(Vec3.UNIT_X, 0.0), tag = 7, tolerance = EPS)
        assertEquals(4.0, half.volume(), EPS)
        assertEquals(1.0, half.maxAlong(Vec3(0.0, 0.0, 1.0)), EPS)
        assertEquals(0.0, half.maxAlong(Vec3.UNIT_X), EPS)
        val cap = half.faces.single { it.tag == 7 }
        assertEquals(4.0, cap.area, EPS)
        assertEquals(2, eulerCharacteristic(half, EPS))
    }

    @Test
    fun `cutting off a corner gives a triangle and keeps the body closed`() {
        val normal = Vec3(1.0, 1.0, 1.0).normalized()
        val cut = cube.clip(Plane(normal, 2.0 / sqrt(3.0)), tag = 1, tolerance = EPS)
        // The plane x + y + z = 2 cuts off a tetrahedron with legs of length 1.
        assertEquals(8.0 - 1.0 / 6.0, cut.volume(), EPS)
        assertEquals(
            3,
            cut.faces
                .single { it.tag == 1 }
                .vertices.size,
        )
        assertEquals(7, cut.faces.size)
        assertEquals(2, eulerCharacteristic(cut, EPS))
    }

    @Test
    fun `plane outside the body changes nothing`() {
        assertSame(cube, cube.clip(Plane(Vec3.UNIT_X, 5.0), tag = 1, tolerance = EPS))
    }

    @Test
    fun `plane beyond the body removes everything`() {
        assertTrue(cube.clip(Plane(Vec3.UNIT_X, -5.0), tag = 1, tolerance = EPS).isEmpty)
    }

    @Test
    fun `face vertices lie in their plane and run counter-clockwise seen from outside`() {
        var body = cube
        listOf(Vec3(1.0, 2.0, 0.5), Vec3(-1.0, 0.3, -2.0), Vec3(0.2, -1.0, 1.0)).forEachIndexed { i, direction ->
            body = body.clip(Plane(direction.normalized(), 0.6), tag = i + 1, tolerance = EPS)
        }
        for (face in body.faces) {
            for (vertex in face.vertices) assertTrue(abs(face.plane.distance(vertex)) < 1e-9)
            val v = face.vertices
            val turn = (v[1] - v[0]) cross (v[2] - v[1])
            assertTrue(turn dot face.plane.normal > 0.0, "face ${face.tag} is not counter-clockwise")
        }
        assertEquals(2, eulerCharacteristic(body, EPS))
    }

    @Test
    fun `section support measures the cross-section at a height`() {
        val pyramid =
            ConvexPolyhedron
                .box(Vec3(-1.0, -1.0, 0.0), Vec3(1.0, 1.0, 1.0), tag = 0)
                .clip(Plane(Vec3(1.0, 0.0, 1.0).normalized(), 1.0 / sqrt(2.0)), tag = 1, tolerance = EPS)
        // The sloped face x + z = 1 bounds the section: at z = 0.25 it reaches x = 0.75.
        assertEquals(0.75, assertNotNull(pyramid.sectionSupport(0.25, 1.0, 0.0, EPS)), EPS)
        assertEquals(1.0, assertNotNull(pyramid.sectionSupport(0.25, 0.0, 1.0, EPS)), EPS)
        assertNull(pyramid.sectionSupport(2.0, 1.0, 0.0, EPS))
    }
}
