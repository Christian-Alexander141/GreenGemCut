package org.greengemcut.materials

import org.greengemcut.texts.UiLanguage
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
    /** Named kinds of the material that differ in colour, e.g. amethyst and smoky quartz for quartz. */
    val varieties: List<Variety> = emptyList(),
    /** Typical colour of the material without a variety; null if it comes in many colours. */
    val color: BodyColor? = null,
) {
    fun variety(id: String): Variety? = varieties.firstOrNull { it.id.equals(id, ignoreCase = true) }

    /** The display name in [language] (ADR 0018): German `nameDe`, otherwise `nameEn`. */
    fun displayName(language: UiLanguage): String = if (language == UiLanguage.GERMAN) nameDe else nameEn

    /**
     * Critical angle of total internal reflection in degrees, from the lowest refractive index.
     * Using the lowest value is conservative: light leaks out below this angle for every specimen.
     */
    val criticalAngleDegrees: Double get() = Math.toDegrees(asin(1.0 / refractiveIndex.min))

    /** Weight in carat of a stone with [volumeCubicMillimetres]. 1 ct = 0.2 g. */
    fun caratWeight(volumeCubicMillimetres: Double): Double = volumeCubicMillimetres / 1000.0 * density / 0.2
}

/** A named kind of a material, e.g. amethyst (quartz). It has the optics of its material; [color] is typical. */
data class Variety(
    val id: String,
    val nameDe: String,
    val nameEn: String,
    val color: BodyColor?,
) {
    /** The display name in [language] (ADR 0018): German `nameDe`, otherwise `nameEn`. */
    fun displayName(language: UiLanguage): String = if (language == UiLanguage.GERMAN) nameDe else nameEn
}

/** What a name after `material` stands for: a material, possibly one of its varieties. */
data class MaterialChoice(
    val material: Material,
    val variety: Variety? = null,
) {
    /** The name as written in Greencode: the variety's id if there is one. */
    val id: String get() = variety?.id ?: material.id

    /** German name, e.g. „Amethyst (Quarz)“ or „Quarz“. */
    val labelDe: String get() = if (variety != null) "${variety.nameDe} (${material.nameDe})" else material.nameDe

    /** Name in [language], e.g. "Amethyst (Quartz)" or "Quartz" (ADR 0018). */
    fun label(language: UiLanguage): String =
        if (variety != null) "${variety.displayName(language)} (${material.displayName(language)})" else material.displayName(language)

    /** Colour without an explicit one: that of the variety, else that of the material. */
    val typicalColor: BodyColor? get() = variety?.color ?: material.color
}
