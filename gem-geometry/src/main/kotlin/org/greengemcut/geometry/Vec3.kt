package org.greengemcut.geometry

import kotlin.math.sqrt

/**
 * Immutable 3D vector in model coordinates (millimetres).
 *
 * Convention: the z axis is the stone axis (crown up, pavilion down), the girdle lies around z = 0,
 * and index 0 of the index gear points along +x.
 */
data class Vec3(
    val x: Double,
    val y: Double,
    val z: Double,
) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)

    operator fun times(factor: Double) = Vec3(x * factor, y * factor, z * factor)

    operator fun unaryMinus() = Vec3(-x, -y, -z)

    infix fun dot(other: Vec3): Double = x * other.x + y * other.y + z * other.z

    infix fun cross(other: Vec3) = Vec3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

    val length: Double get() = sqrt(this dot this)

    fun normalized(): Vec3 {
        val length = length
        require(length > 0.0) { "Cannot normalize the zero vector" }
        return this * (1.0 / length)
    }

    fun distanceTo(other: Vec3): Double = (this - other).length

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)
        val UNIT_X = Vec3(1.0, 0.0, 0.0)
        val UNIT_Y = Vec3(0.0, 1.0, 0.0)
        val UNIT_Z = Vec3(0.0, 0.0, 1.0)
    }
}

/**
 * Plane `normal · p = offset` with a unit [normal] pointing out of the solid.
 * Points with [distance] ≤ 0 lie inside the half-space.
 */
data class Plane(
    val normal: Vec3,
    val offset: Double,
) {
    fun distance(point: Vec3): Double = (normal dot point) - offset
}
