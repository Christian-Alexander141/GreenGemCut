package org.greengemcut.viewer

import org.greengemcut.compiler.GemModel
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.texts.UiLanguage
import java.awt.Color

/** Colours to show a stone in instead of the colour from its script. */
enum class GemColor(
    val labelDe: String,
    val rgb: Int,
) {
    EMERALD("Smaragdgrün", 0x2E9E5B),
    SAPPHIRE("Saphirblau", 0x2F5FD0),
    RUBY("Rubinrot", 0xC8283C),
    CITRINE("Citringelb", 0xE0A526),
    AMETHYST("Amethystviolett", 0x8A4FC4),
    AQUAMARINE("Aquamarinblau", 0x5CC2D6),
    COLORLESS("Farblos", 0xC9D6E2),
    ;

    val color: Color get() = Color(rgb)

    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else ViewerTexts.get("color.$name")
}

/** How the stone is drawn. */
data class GemStyle(
    /** Colour chosen in the view; null shows the colour of the script, its variety or its material. */
    val color: GemColor? = null,
    /** Shows the facets on the far side through the near ones, like in a transparent stone. */
    val seeThrough: Boolean = true,
    /** Draws the facet edges. */
    val edges: Boolean = true,
) {
    /**
     * Body colour to show for [model]: the chosen one, else the stone's own. Colourless stones are drawn light
     * grey-blue so that they stand out on white; a stone without any colour information in emerald green.
     */
    fun bodyColor(model: GemModel?): Color {
        color?.let { return it.color }
        val own = model?.bodyColor ?: return GemColor.EMERALD.color
        if (own is BodyColor.Named && own.hue == Hue.COLORLESS) return GemColor.COLORLESS.color
        return Color(own.rgb)
    }

    companion object {
        /** Colour of the selected facet; the other facets of its group get a lighter tint. */
        val HIGHLIGHT = Color(0xFFC857)

        /** Colour of uncut surfaces of the raw block: always a problem, so it stands out. */
        val RAW_BLOCK = Color(0xD04A3A)
    }
}

/** Which facets are emphasised: one selected facet and/or a whole facet group (all facets with one name). */
data class GemSelection(
    val facet: Int? = null,
    val group: String? = null,
) {
    companion object {
        val NONE = GemSelection()
    }
}
