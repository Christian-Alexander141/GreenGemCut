package org.greengemcut.viewer

import org.greengemcut.texts.UiLanguage
import kotlin.math.abs

/** The standard views of a stone, as in faceting diagrams. */
enum class StandardView(
    val labelDe: String,
    val yawDegrees: Double,
    val pitchDegrees: Double,
) {
    /** From above, onto the table. */
    CROWN("Krone", 0.0, 90.0),

    /** From below, onto the culet. */
    PAVILION("Pavillon", 0.0, -90.0),

    /** From the side, looking across index 0. */
    SIDE("Seite", 0.0, 0.0),

    /** Slightly from above and turned, the usual presentation view. */
    PERSPECTIVE("Perspektive", -30.0, 28.0),
    ;

    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else ViewerTexts.get("view.$name")
}

/**
 * Orbit camera around the centre of the stone, with an orthographic projection.
 *
 * [yawDegrees] turns the stone around its axis (counter-clockwise seen from above), [pitchDegrees] tilts the
 * view: 90 looks from above onto the crown, 0 from the side, -90 from below onto the pavilion.
 * [zoom] 1.0 fits the whole stone into the view.
 */
data class Camera(
    val yawDegrees: Double = StandardView.PERSPECTIVE.yawDegrees,
    val pitchDegrees: Double = StandardView.PERSPECTIVE.pitchDegrees,
    val zoom: Double = 1.0,
) {
    fun rotatedBy(
        deltaYawDegrees: Double,
        deltaPitchDegrees: Double,
    ): Camera =
        copy(
            yawDegrees = normalizeDegrees(yawDegrees + deltaYawDegrees),
            pitchDegrees = (pitchDegrees + deltaPitchDegrees).coerceIn(-90.0, 90.0),
        )

    fun zoomedBy(factor: Double): Camera = copy(zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM))

    /** The standard view this camera shows, if it shows one exactly (zoom aside). */
    val standardView: StandardView?
        get() =
            StandardView.entries.firstOrNull {
                abs(normalizeDegrees(it.yawDegrees - yawDegrees)) < 1e-6 && abs(it.pitchDegrees - pitchDegrees) < 1e-6
            }

    companion object {
        const val MIN_ZOOM = 0.2
        const val MAX_ZOOM = 8.0

        fun of(
            view: StandardView,
            zoom: Double = 1.0,
        ) = Camera(view.yawDegrees, view.pitchDegrees, zoom)

        /** Maps an angle to (-180, 180]. */
        internal fun normalizeDegrees(degrees: Double): Double {
            var result = degrees % 360.0
            if (result <= -180.0) result += 360.0
            if (result > 180.0) result -= 360.0
            return result
        }
    }
}
