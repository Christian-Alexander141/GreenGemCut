package org.greengemcut.scan

import boofcv.abst.fiducial.SquareHamming_to_FiducialDetector
import boofcv.abst.geo.calibration.CalibrateMonoPlanar
import boofcv.abst.geo.calibration.ConfigCalibrateBrown
import boofcv.alg.geo.calibration.CalibrationObservation
import boofcv.factory.fiducial.ConfigFiducialHammingDetector
import boofcv.factory.fiducial.FactoryFiducial
import boofcv.struct.calib.CameraPinholeBrown
import boofcv.struct.image.GrayU8
import georegression.struct.point.Point2D_F64
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import kotlin.math.max

/** A sheet marker found in a photo: its [id] and its four corners in pixels (x0, y0, …, x3, y3), as printed. */
class MarkerSighting(
    val id: Int,
    val corners: DoubleArray,
)

/** Finds the markers of the scan sheet in photos. Not thread-safe: one detector per thread. */
internal class MarkerDetector {
    private val detector: SquareHamming_to_FiducialDetector<GrayU8> =
        FactoryFiducial.squareHamming(ScanSheet.markerConfig(), ConfigFiducialHammingDetector(), GrayU8::class.java)

    fun detect(image: BufferedImage): List<MarkerSighting> = detect(gray(image))

    fun detect(gray: GrayU8): List<MarkerSighting> {
        detector.detect(gray)
        val found = ArrayList<MarkerSighting>()
        for (i in 0 until detector.totalFound()) {
            val id = detector.getId(i).toInt()
            if (ScanSheet.marker(id) == null) continue
            val polygon = detector.getBounds(i, null)
            if (polygon.size() != 4) continue
            val corners = DoubleArray(8)
            for (c in 0..3) {
                corners[2 * c] = polygon.get(c).x
                corners[2 * c + 1] = polygon.get(c).y
            }
            found += MarkerSighting(id, corners)
        }
        // A marker seen twice is a misreading; drop both
        val counts = found.groupingBy { it.id }.eachCount()
        return found.filter { counts[it.id] == 1 }
    }

    companion object {
        /** Brightness of [image] as an 8-bit grey image. */
        fun gray(image: BufferedImage): GrayU8 {
            val width = image.width
            val height = image.height
            val gray = GrayU8(width, height)
            val buffer = image.raster.dataBuffer
            if (image.type == BufferedImage.TYPE_3BYTE_BGR && buffer is DataBufferByte && image.raster.parent == null) {
                val data = buffer.data
                for (i in 0 until width * height) {
                    val b = data[3 * i].toInt() and 0xff
                    val g = data[3 * i + 1].toInt() and 0xff
                    val r = data[3 * i + 2].toInt() and 0xff
                    gray.data[i] = ((77 * r + 150 * g + 29 * b) shr 8).toByte()
                }
            } else if (image.type == BufferedImage.TYPE_BYTE_GRAY && buffer is DataBufferByte && image.raster.parent == null) {
                System.arraycopy(buffer.data, 0, gray.data, 0, width * height)
            } else {
                val row = IntArray(width)
                for (y in 0 until height) {
                    image.getRGB(0, y, width, 1, row, 0, width)
                    for (x in 0 until width) {
                        val rgb = row[x]
                        val r = rgb shr 16 and 0xff
                        val g = rgb shr 8 and 0xff
                        val b = rgb and 0xff
                        gray.data[y * width + x] = ((77 * r + 150 * g + 29 * b) shr 8).toByte()
                    }
                }
            }
            return gray
        }
    }
}

/** Raised when the photos are not usable; the message is meant for the user. */
class ScanException(
    message: String,
) : Exception(message)

/** Result of calibrating one camera from the markers in its photos. */
internal class Calibration(
    val camera: CameraModel,
    /** Per photo of the input: its position, or null if the photo was rejected. */
    val poses: List<RigidMotion?>,
    /** Per photo of the input: mean reprojection error in pixels, NaN if rejected. */
    val errors: DoubleArray,
) {
    companion object {
        /** Markers a photo needs to be used. */
        const val MIN_MARKERS = 4

        /** Photos a camera needs to be calibrated. */
        const val MIN_PHOTOS = 5

        /**
         * Calibrates the camera of photos of [width] × [height] pixels from the [sightings] in each photo. The sheet
         * was printed at [printScale] of its nominal size. Photos with too few markers or a much larger error than
         * the others are rejected.
         */
        fun calibrate(
            width: Int,
            height: Int,
            sightings: List<List<MarkerSighting>>,
            printScale: Double,
        ): Calibration {
            val markerIndex = ScanSheet.markers.withIndex().associate { it.value.id to it.index }
            val layout =
                ScanSheet.markers.flatMap { marker ->
                    (0..3).map { c -> marker.corner(c).let { Point2D_F64(it[0] * printScale, it[1] * printScale) } }
                }
            var active = sightings.indices.filter { sightings[it].size >= MIN_MARKERS }
            for (attempt in 0 until 4) {
                if (active.size < MIN_PHOTOS) {
                    throw ScanException(
                        "Zu wenige brauchbare Fotos (${active.size}, nötig sind mindestens $MIN_PHOTOS mit je $MIN_MARKERS ganz " +
                            "sichtbaren Markierungen).",
                    )
                }
                val calibrator = CalibrateMonoPlanar()
                calibrator.initialize(width, height, listOf(layout))
                calibrator.configurePinhole(ConfigCalibrateBrown().numRadial(2).tangential(false).zeroSkew(true))
                for (photo in active) {
                    val observation = CalibrationObservation()
                    observation.target = 0
                    for (sighting in sightings[photo]) {
                        val base = 4 * markerIndex.getValue(sighting.id)
                        for (c in 0..3) observation.add(base + c, sighting.corners[2 * c], sighting.corners[2 * c + 1])
                    }
                    observation.sort()
                    calibrator.addImage(observation)
                }
                val intrinsic: CameraPinholeBrown =
                    try {
                        calibrator.process()
                    } catch (e: RuntimeException) {
                        throw ScanException(
                            "Die Kamera ließ sich aus den Fotos nicht bestimmen (${e.message ?: e.javaClass.simpleName}). " +
                                "Bitte aus verschiedenen Richtungen und Höhen fotografieren.",
                        )
                    }
                val errors = calibrator.errors.map { it.meanError }
                val median = errors.sorted()[errors.size / 2]
                val limit = max(2.0, 3 * median)
                val rejected = active.filterIndexed { n, _ -> errors[n] > limit }.toSet()
                if (rejected.isEmpty() || attempt == 3 || active.size - rejected.size < MIN_PHOTOS) {
                    val poses = MutableList<RigidMotion?>(sightings.size) { null }
                    val perPhoto = DoubleArray(sightings.size) { Double.NaN }
                    active.forEachIndexed { n, photo ->
                        poses[photo] = RigidMotion.from(calibrator.getTargetToView(n))
                        perPhoto[photo] = errors[n]
                    }
                    return Calibration(CameraModel.from(intrinsic, width, height), poses, perPhoto)
                }
                active = active.filter { it !in rejected }
            }
            throw ScanException("Die Kamera ließ sich nicht stabil bestimmen: zu viele Fotos passen nicht zueinander.")
        }
    }
}
