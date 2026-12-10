package org.greengemcut.geometry

import kotlin.math.abs
import kotlin.math.atan2

/**
 * A planar face of a polyhedron. [vertices] are ordered counter-clockwise when viewed from outside,
 * i.e. around [plane]'s normal. [tag] identifies the facet that produced the face.
 */
class Face(
    val plane: Plane,
    val vertices: List<Vec3>,
    val tag: Int,
) {
    val area: Double
        get() {
            var sum = Vec3.ZERO
            for (i in vertices.indices) sum += vertices[i] cross vertices[(i + 1) % vertices.size]
            return abs(sum dot plane.normal) / 2.0
        }

    val centroid: Vec3
        get() = vertices.fold(Vec3.ZERO) { acc, v -> acc + v } * (1.0 / vertices.size)
}

/**
 * A convex polyhedron stored as a list of faces. Facetting a stone means clipping a raw block
 * with one plane per facet ([clip]); everything outside the plane is removed.
 */
class ConvexPolyhedron(
    val faces: List<Face>,
) {
    val isEmpty: Boolean get() = faces.isEmpty()

    val tags: Set<Int> get() = faces.mapTo(HashSet()) { it.tag }

    /**
     * Removes everything on the outer side of [plane]. The new cut face gets [tag].
     * Returns this instance unchanged if the plane does not touch the interior (within [tolerance]).
     */
    fun clip(
        plane: Plane,
        tag: Int,
        tolerance: Double,
    ): ConvexPolyhedron {
        var anyOutside = false
        var anyInside = false
        for (face in faces) {
            for (vertex in face.vertices) {
                val distance = plane.distance(vertex)
                if (distance > tolerance) anyOutside = true
                if (distance < -tolerance) anyInside = true
            }
        }
        if (!anyOutside) return this
        if (!anyInside) return EMPTY

        val newFaces = ArrayList<Face>(faces.size + 1)
        val capPoints = ArrayList<Vec3>()
        for (face in faces) {
            val polygon = clipPolygon(face.vertices, plane, tolerance)
            if (polygon.size >= 3 && polygonArea(polygon, face.plane.normal) > tolerance * tolerance) {
                newFaces += Face(face.plane, polygon, face.tag)
            }
            for (point in polygon) if (abs(plane.distance(point)) <= tolerance) capPoints += point
        }
        val cap = orderAroundNormal(dedupe(capPoints, tolerance), plane.normal)
        if (cap.size >= 3) newFaces += Face(plane, cap, tag)
        return ConvexPolyhedron(newFaces)
    }

    /** Largest value of `direction · p` over the polyhedron (support function). */
    fun maxAlong(direction: Vec3): Double = faces.maxOf { face -> face.vertices.maxOf { direction dot it } }

    fun minAlong(direction: Vec3): Double = faces.minOf { face -> face.vertices.minOf { direction dot it } }

    /** Extent along [direction]: `maxAlong - minAlong`. */
    fun extentAlong(direction: Vec3): Double = maxAlong(direction) - minAlong(direction)

    fun volume(): Double {
        var sum = 0.0
        for (face in faces) {
            val first = face.vertices[0]
            for (i in 1 until face.vertices.size - 1) {
                sum += first dot (face.vertices[i] cross face.vertices[i + 1])
            }
        }
        return sum / 6.0
    }

    /**
     * Support function of the horizontal cross-section at height [z]: the largest `(dx, dy) · p`
     * over all points of the polyhedron with that height, or null if the plane misses the polyhedron.
     */
    fun sectionSupport(
        z: Double,
        dx: Double,
        dy: Double,
        tolerance: Double,
    ): Double? {
        var best: Double? = null

        fun consider(point: Vec3) {
            val value = dx * point.x + dy * point.y
            if (best == null || value > best!!) best = value
        }
        for (face in faces) {
            val vertices = face.vertices
            for (i in vertices.indices) {
                val a = vertices[i]
                val b = vertices[(i + 1) % vertices.size]
                val da = a.z - z
                val db = b.z - z
                if (abs(da) <= tolerance) consider(a)
                if ((da < -tolerance && db > tolerance) || (da > tolerance && db < -tolerance)) {
                    consider(a + (b - a) * (da / (da - db)))
                }
            }
        }
        return best
    }

    /** Distinct vertices, merging points closer than [tolerance]. */
    fun vertices(tolerance: Double): List<Vec3> = dedupe(faces.flatMap { it.vertices }, tolerance)

    companion object {
        val EMPTY = ConvexPolyhedron(emptyList())

        /** Axis-aligned box from [min] to [max]; all faces get [tag]. */
        fun box(
            min: Vec3,
            max: Vec3,
            tag: Int,
        ): ConvexPolyhedron {
            fun corner(
                x: Boolean,
                y: Boolean,
                z: Boolean,
            ) = Vec3(if (x) max.x else min.x, if (y) max.y else min.y, if (z) max.z else min.z)

            fun face(
                normal: Vec3,
                offset: Double,
                vararg corners: Vec3,
            ) = Face(Plane(normal, offset), corners.toList(), tag)
            return ConvexPolyhedron(
                listOf(
                    face(
                        Vec3.UNIT_X,
                        max.x,
                        corner(true, false, false),
                        corner(true, true, false),
                        corner(true, true, true),
                        corner(true, false, true),
                    ),
                    face(
                        -Vec3.UNIT_X,
                        -min.x,
                        corner(false, false, false),
                        corner(false, false, true),
                        corner(false, true, true),
                        corner(false, true, false),
                    ),
                    face(
                        Vec3.UNIT_Y,
                        max.y,
                        corner(false, true, false),
                        corner(false, true, true),
                        corner(true, true, true),
                        corner(true, true, false),
                    ),
                    face(
                        -Vec3.UNIT_Y,
                        -min.y,
                        corner(false, false, false),
                        corner(true, false, false),
                        corner(true, false, true),
                        corner(false, false, true),
                    ),
                    face(
                        Vec3.UNIT_Z,
                        max.z,
                        corner(false, false, true),
                        corner(true, false, true),
                        corner(true, true, true),
                        corner(false, true, true),
                    ),
                    face(
                        -Vec3.UNIT_Z,
                        -min.z,
                        corner(false, false, false),
                        corner(false, true, false),
                        corner(true, true, false),
                        corner(true, false, false),
                    ),
                ),
            )
        }
    }
}

/** Sutherland–Hodgman clipping of a convex polygon against the inner half-space of [plane]. */
private fun clipPolygon(
    polygon: List<Vec3>,
    plane: Plane,
    tolerance: Double,
): List<Vec3> {
    val result = ArrayList<Vec3>(polygon.size + 1)
    for (i in polygon.indices) {
        val a = polygon[i]
        val b = polygon[(i + 1) % polygon.size]
        val da = plane.distance(a)
        val db = plane.distance(b)
        if (da <= tolerance) result += a
        if ((da < -tolerance && db > tolerance) || (da > tolerance && db < -tolerance)) {
            result += a + (b - a) * (da / (da - db))
        }
    }
    // Remove consecutive duplicates, including the wrap-around pair
    val cleaned = ArrayList<Vec3>(result.size)
    for (point in result) if (cleaned.isEmpty() || cleaned.last().distanceTo(point) > tolerance) cleaned += point
    while (cleaned.size > 1 && cleaned.first().distanceTo(cleaned.last()) <= tolerance) cleaned.removeAt(cleaned.size - 1)
    return cleaned
}

private fun polygonArea(
    polygon: List<Vec3>,
    normal: Vec3,
): Double {
    var sum = Vec3.ZERO
    for (i in polygon.indices) sum += polygon[i] cross polygon[(i + 1) % polygon.size]
    return abs(sum dot normal) / 2.0
}

internal fun dedupe(
    points: List<Vec3>,
    tolerance: Double,
): List<Vec3> {
    val result = ArrayList<Vec3>()
    for (point in points) if (result.none { it.distanceTo(point) <= tolerance }) result += point
    return result
}

/** Orders coplanar points counter-clockwise around [normal]. */
private fun orderAroundNormal(
    points: List<Vec3>,
    normal: Vec3,
): List<Vec3> {
    if (points.size < 3) return points
    val center = points.fold(Vec3.ZERO) { acc, p -> acc + p } * (1.0 / points.size)
    val helper = if (abs(normal.x) < 0.9) Vec3.UNIT_X else Vec3.UNIT_Y
    val u = (helper cross normal).normalized()
    val v = normal cross u
    return points.sortedBy { p ->
        val d = p - center
        atan2(d dot v, d dot u)
    }
}
