package org.greengemcut.scan

import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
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

    /** [check] for a photo file; a file that is no readable JPEG or PNG is not usable. */
    fun check(file: Path): PhotoCheckResult {
        val image =
            try {
                ImageIO.read(file.toFile())
            } catch (_: Exception) {
                // Broken files make some ImageIO readers throw runtime exceptions, not only IOException.
                null
            }
        return if (image == null) PhotoCheckResult(false, 0, "Bild kann nicht gelesen werden.") else check(image)
    }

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
