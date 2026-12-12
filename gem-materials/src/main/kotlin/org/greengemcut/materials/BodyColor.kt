package org.greengemcut.materials

import org.greengemcut.texts.UiLanguage
import java.util.Locale

/** Hues a cutter names a stone by. [rgb] is the medium tone in sRGB; [id] is the word used in Greencode. */
enum class Hue(
    val id: String,
    val labelDe: String,
    val rgb: Int,
) {
    COLORLESS("colorless", "farblos", 0xF2F5F8),
    YELLOW("yellow", "gelb", 0xE8C53A),
    GOLDEN("golden", "goldgelb", 0xDB9F2E),
    ORANGE("orange", "orange", 0xE2741F),
    BROWN("brown", "braun", 0x8E5A30),
    RED("red", "rot", 0xC21E30),
    PINK("pink", "rosa", 0xE98AB0),
    PURPLE("purple", "purpur", 0x9E2D7C),
    VIOLET("violet", "violett", 0x7C42B8),
    BLUE("blue", "blau", 0x2955C8),
    TEAL("teal", "blaugrün", 0x179A9C),
    GREEN("green", "grün", 0x21924A),
    OLIVE("olive", "olivgrün", 0x8A9A2A),
    GRAY("gray", "grau", 0x8A8F96),
    BLACK("black", "schwarz", 0x1E1F22),
    ;

    /** Colourless and black have no lighter or darker tone. */
    val hasTone: Boolean get() = this != COLORLESS && this != BLACK

    /** Display name in [language] (ADR 0018): German [labelDe], otherwise the English word. */
    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else MaterialsTexts.get(language, "hue.$id")

    companion object {
        fun find(id: String): Hue? = entries.firstOrNull { it.id == id.lowercase(Locale.ROOT) }
    }
}

/** Display name of the tone in [language] (ADR 0018). */
fun Tone.label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else MaterialsTexts.get(language, "tone.$id")

/** How light or dark a hue is. */
enum class Tone(
    val id: String,
    val labelDe: String,
    /** Prefix for German colour words, e.g. „hell“ + „blau“. */
    val prefixDe: String,
) {
    LIGHT("light", "hell", "hell"),
    MEDIUM("medium", "mittel", ""),
    DARK("dark", "dunkel", "dunkel"),
    ;

    companion object {
        fun find(id: String): Tone? = entries.firstOrNull { it.id == id.lowercase(Locale.ROOT) }
    }
}

/**
 * Body colour of a stone, as far as the cutter can tell: a named hue with a tone ([Named]) or an exact sRGB
 * value ([Exact]). Used for the realistic view; it does not change the cut.
 */
sealed interface BodyColor {
    /** sRGB as 0xRRGGBB. */
    val rgb: Int

    /** German colour word, e.g. „dunkelviolett“. */
    val labelDe: String

    /** Colour word in [language], e.g. "dark violet" / „dunkelviolett“. */
    fun label(language: UiLanguage): String

    /** The colour as written in Greencode after `color`, e.g. `violet dark` or `"#7C42B8"`. */
    val script: String

    data class Named(
        val hue: Hue,
        val tone: Tone = Tone.MEDIUM,
    ) : BodyColor {
        override val rgb: Int
            get() =
                when {
                    !hue.hasTone || tone == Tone.MEDIUM -> hue.rgb
                    tone == Tone.LIGHT -> mix(hue.rgb, 0xFFFFFF, LIGHT_SHARE)
                    else -> mix(hue.rgb, 0x000000, DARK_SHARE)
                }

        override val labelDe: String get() = if (hue.hasTone) tone.prefixDe + hue.labelDe else hue.labelDe

        override fun label(language: UiLanguage): String =
            if (language == UiLanguage.GERMAN) {
                labelDe
            } else if (hue.hasTone && tone != Tone.MEDIUM) {
                "${tone.label(language)} ${hue.label(language)}"
            } else {
                hue.label(language)
            }

        override val script: String get() = if (hue.hasTone && tone != Tone.MEDIUM) "${hue.id} ${tone.id}" else hue.id
    }

    data class Exact(
        override val rgb: Int,
    ) : BodyColor {
        override val labelDe: String get() = hex(rgb)

        override fun label(language: UiLanguage): String = hex(rgb)

        override val script: String get() = "\"${hex(rgb)}\""
    }

    companion object {
        private const val LIGHT_SHARE = 0.5
        private const val DARK_SHARE = 0.45
        private val HEX = Regex("#[0-9a-fA-F]{6}")

        /** `#RRGGBB` → colour, or null if the text is not such a code. */
        fun parseHex(text: String): Exact? = if (HEX.matches(text)) Exact(text.substring(1).toInt(16)) else null

        /**
         * Reads a colour as written in material files and Greencode: `violet`, `violet dark` or `#7C42B8`.
         * Throws [IllegalArgumentException] with a German message.
         */
        fun parse(text: String): BodyColor {
            val words =
                text
                    .trim()
                    .removeSurrounding("\"")
                    .split(Regex("\\s+"))
                    .filter { it.isNotEmpty() }
            require(words.isNotEmpty()) { MaterialsTexts.get("color.missing") }
            if (words[0].startsWith("#")) {
                require(words.size == 1) { MaterialsTexts.get("color.afterCode", text) }
                return parseHex(words[0])
                    ?: throw IllegalArgumentException(MaterialsTexts.get("color.invalidCode", words[0]))
            }
            require(words.size <= 2) { MaterialsTexts.get("color.tooManyWords", text) }
            val hue =
                Hue.find(words[0])
                    ?: throw IllegalArgumentException(
                        MaterialsTexts.get("color.unknownHue", words[0], Hue.entries.joinToString { it.id }),
                    )
            val tone =
                words.getOrNull(1)?.let {
                    Tone.find(it)
                        ?: throw IllegalArgumentException(
                            MaterialsTexts.get("color.unknownTone", it, Tone.entries.joinToString { t -> t.id }),
                        )
                } ?: Tone.MEDIUM
            return Named(hue, tone)
        }

        fun hex(rgb: Int): String = String.format(Locale.ROOT, "#%06X", rgb and 0xFFFFFF)

        private fun mix(
            from: Int,
            to: Int,
            share: Double,
        ): Int {
            fun channel(shift: Int): Int {
                val a = (from shr shift) and 0xFF
                val b = (to shr shift) and 0xFF
                return (a + (b - a) * share).toInt().coerceIn(0, 255)
            }
            return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
    }
}
