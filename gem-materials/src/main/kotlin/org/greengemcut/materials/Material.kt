package org.greengemcut.materials

import kotlin.math.asin

enum class Cleavage { NONE, POOR, IMPERFECT, GOOD, PERFECT }

enum class OpticCharacter { ISOTROPIC, UNIAXIAL, BIAXIAL }

/** Typical range of a property across specimens of a material. */
data class ValueRange(
    val min: Double,
    val max: Double,
) {
    init {
        require(min <= max) { "min > max: $min > $max" }
    }
}

/**
 * A gem material. Values are typical ranges from gemmological reference tables.
 * [refractiveIndex] is the range of refractive indices; [birefringence] is the difference within one stone.
 */
data class Material(
    val id: String,
    val nameDe: String,
    val nameEn: String,
    val aliases: List<String>,
    val refractiveIndex: ValueRange,
    val birefringence: Double,
    val dispersion: Double,
    val hardnessMohs: Double,
    /** Density in g/cm³. */
    val density: Double,
    val cleavage: Cleavage,
    val opticCharacter: OpticCharacter,
) {
    /**
     * Critical angle of total internal reflection in degrees, from the lowest refractive index.
     * Using the lowest value is conservative: light leaks out below this angle for every specimen.
     */
    val criticalAngleDegrees: Double get() = Math.toDegrees(asin(1.0 / refractiveIndex.min))

    /** Weight in carat of a stone with [volumeCubicMillimetres]. 1 ct = 0.2 g. */
    fun caratWeight(volumeCubicMillimetres: Double): Double = volumeCubicMillimetres / 1000.0 * density / 0.2
}
