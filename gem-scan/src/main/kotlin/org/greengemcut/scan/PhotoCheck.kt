package org.greengemcut.scan

import java.awt.image.BufferedImage
import kotlin.math.max

/** Result of the quick check of one photo. [message] is German and meant for the user. */
data class PhotoCheckResult(
    val usable: Boolean,
    val markers: Int,
    val message: String,
)

object PhotoCheck {
    /** Photos with a longer side below this many pixels are too small for the marker detection. */
    const val MIN_LONG_SIDE_PX = 1000

    /**
     * Quick check right after a photo was taken: is the scan sheet recognized well enough for [PhotoScan]?
     * Counts the markers exactly like the calibration does ([MarkerDetector]) and reuses [Calibration.MIN_MARKERS].
     */
    fun check(image: BufferedImage): PhotoCheckResult {
        if (max(image.width, image.height) < MIN_LONG_SIDE_PX) {
            return PhotoCheckResult(
                usable = false,
                markers = 0,
                message = "Foto zu klein (${image.width} × ${image.height} px). Bitte in voller Auflösung aufnehmen, nicht zoomen.",
            )
        }
        val markers = MarkerDetector().detect(image).size
        return if (markers >= Calibration.MIN_MARKERS) {
            PhotoCheckResult(usable = true, markers = markers, message = "Bogen erkannt ($markers Markierungen).")
        } else {
            PhotoCheckResult(
                usable = false,
                markers = markers,
                message =
                    "Nur $markers Markierungen erkannt, nötig sind mindestens ${Calibration.MIN_MARKERS}. " +
                        "Den ganzen Bogen ins Bild nehmen, nicht zoomen, auf Schärfe achten.",
            )
        }
    }
}
