package org.greengemcut.scan

import org.greengemcut.geometry.Vec3
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.rough.VoxelGrid
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import javax.imageio.ImageIO
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A photo to scan: a [name] for messages and a way to load the picture. */
class PhotoSource(
    val name: String,
    private val loader: () -> BufferedImage,
) {
    fun load(): BufferedImage = loader()

    companion object {
        /** File types that can be read. HEIC (iPhone) is not among them: set the camera to "most compatible". */
        val EXTENSIONS = setOf("jpg", "jpeg", "png")

        fun file(path: Path): PhotoSource =
            PhotoSource(path.name) {
                ImageIO.read(path.toFile()) ?: throw ScanException("${path.name} ist kein lesbares Bild (JPEG oder PNG).")
            }

        /** All JPEG and PNG photos in [folder], sorted by name. */
        fun folder(folder: Path): List<PhotoSource> {
            val files = folder.listDirectoryEntries().filter { it.isRegularFile() }.sortedBy { it.name }
            val photos = files.filter { it.extension.lowercase(Locale.ROOT) in EXTENSIONS }
            if (photos.isEmpty()) {
                val heic = files.count { it.extension.lowercase(Locale.ROOT) in setOf("heic", "heif") }
                throw ScanException(
                    if (heic > 0) {
                        "Im Ordner liegen nur HEIC-Fotos. Bitte als JPEG übertragen (iPhone: Einstellungen › Kamera › " +
                            "Formate › „Maximale Kompatibilität“)."
                    } else {
                        "Im Ordner ${folder.name} liegen keine Fotos (JPEG oder PNG)."
                    },
                )
            }
            return photos.map { file(it) }
        }
    }
}

/** Settings of a photo scan; lengths in mm. */
data class ScanSettings(
    val name: String = "Rohstein",
    /** Measured length of the 150 mm line on the printed sheet, if the printer scaled it. */
    val checkLineLength: Double = ScanSheet.CHECK_LINE_LENGTH,
    /** Diameter of the dop, if known: helps to find it and checks the scale. */
    val dopDiameter: Double? = null,
    /** Kittgrenze: how far above the end of the bare dop shank the usable stone begins. */
    val waxLimit: Double = DEFAULT_WAX_LIMIT,
    /** The space above the centre cross that is searched for the stone. */
    val searchRadius: Double = 55.0,
    val searchHeight: Double = 150.0,
    /** Edge of the cells of the final model; null: about 1/250 of the stone size. */
    val cellSize: Double? = null,
) {
    companion object {
        const val DEFAULT_WAX_LIMIT = 3.0
    }
}

fun interface ScanProgress {
    fun report(
        fraction: Double,
        text: String,
    )
}

/** What happened to one photo. */
class PhotoReport(
    val name: String,
    val used: Boolean,
    val markers: Int,
    /** Mean reprojection error of the marker corners in pixels, if the photo was used. */
    val reprojectionError: Double?,
    /** Why the photo was not used, or what to look at; in German, for the user. */
    val note: String?,
)

/** Result of a photo scan. */
class ScanResult internal constructor(
    /** The rough stone in the dop frame; z = 0 is the Kittgrenze. */
    val stone: RoughStone,
    val photos: List<PhotoReport>,
    /** Diameter of the dop shank as measured in the photos. */
    val dopDiameter: Double?,
    /** Angle between dop and sheet normal in degrees. */
    val dopTilt: Double,
    /** Mean size of a pixel at the stone, in mm. */
    val pixelSize: Double,
    /** Mean reprojection error of the marker corners over all used photos, in pixels. */
    val reprojectionError: Double,
    /** Remarks for the user, in German. */
    val notes: List<String>,
    val settings: ScanSettings,
    internal val views: List<CarvingView>,
    internal val axis: DopAxis,
    internal val generalNotes: List<String>,
    /** Maps stone coordinates (dop frame, z = 0 at the Kittgrenze) to sheet coordinates. */
    internal val stoneToSheet: RigidMotion,
) {
    /** The same scan with another Kittgrenze (mm above the end of the bare dop shank). */
    fun withWaxLimit(
        waxLimit: Double,
        cancelled: () -> Boolean = { false },
    ): ScanResult = PhotoScan.finish(views, axis, photos, settings.copy(waxLimit = waxLimit), generalNotes, cancelled)

    /**
     * [photo] (the one at [index] among the used photos' views) with the found outline in orange, the outline of the
     * stone model in green and the dop axis with the Kittgrenze in blue. For checking the scan.
     */
    fun controlImage(
        name: String,
        photo: BufferedImage,
    ): BufferedImage? {
        val view = views.firstOrNull { it.photo.name == name } ?: return null
        val image = BufferedImage(photo.width, photo.height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.drawImage(photo, 0, 0, null)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val dot = max(1, photo.width / 1200)
        // Outline of the model: convex hull of its projected corners
        val corners = stone.hull.vertices(1e-6).mapNotNull { view.photo.project(stoneToSheet.apply(it)) }
        // Found outline, only around the stone (markers and stand are dark too, but do not matter)
        if (corners.isNotEmpty()) {
            val left = corners.minOf { it[0] }
            val right = corners.maxOf { it[0] }
            val top = corners.minOf { it[1] }
            val bottom = corners.maxOf { it[1] }
            val margin = 0.4 * max(right - left, bottom - top)
            g.color = Color(255, 140, 0)
            for (p in view.silhouette.outline()) {
                if (p[0] < left - margin || p[0] > right + margin || p[1] < top - margin || p[1] > bottom + margin) continue
                g.fillRect(p[0] - dot / 2, p[1] - dot / 2, dot, dot)
            }
        }
        val line = max(1.5f, photo.width / 700f)
        g.stroke = BasicStroke(line)
        if (corners.size >= 3) {
            g.color = Color(40, 220, 60)
            g.draw(polygon(hull(corners)))
        }
        // Dop axis and Kittgrenze
        g.color = Color(40, 120, 255)
        val bottom = view.photo.project(stoneToSheet.apply(Vec3(0.0, 0.0, -settings.waxLimit - axis.shankLength)))
        val tip = view.photo.project(stoneToSheet.apply(Vec3(0.0, 0.0, stone.hull.maxAlong(Vec3(0.0, 0.0, 1.0)) + 2)))
        if (bottom != null && tip != null) g.drawLine(bottom[0].toInt(), bottom[1].toInt(), tip[0].toInt(), tip[1].toInt())
        val ring =
            (0..64).mapNotNull {
                val angle = 2 * PI * it / 64
                val r = axis.radius + 2.0
                view.photo.project(stoneToSheet.apply(Vec3(r * cos(angle), r * sin(angle), 0.0)))
            }
        if (ring.size > 2) g.draw(polygon(ring, closed = false))
        g.font = Font(Font.SANS_SERIF, Font.BOLD, max(14, photo.width / 70))
        g.color = Color.BLACK
        g.drawString(
            "$name  ·  Fehler ${PhotoScan.format(view.photo.reprojectionError, 2)} px",
            photo.width / 60 + 2,
            photo.height / 30 + 2,
        )
        g.color = Color.WHITE
        g.drawString("$name  ·  Fehler ${PhotoScan.format(view.photo.reprojectionError, 2)} px", photo.width / 60, photo.height / 30)
        g.dispose()
        return image
    }

    private fun polygon(
        points: List<DoubleArray>,
        closed: Boolean = true,
    ): Path2D.Double {
        val path = Path2D.Double()
        points.forEachIndexed { n, p -> if (n == 0) path.moveTo(p[0], p[1]) else path.lineTo(p[0], p[1]) }
        if (closed) path.closePath()
        return path
    }

    private fun hull(points: List<DoubleArray>): List<DoubleArray> {
        val sorted = points.sortedWith(compareBy<DoubleArray> { it[0] }.thenBy { it[1] })

        fun cross(
            o: DoubleArray,
            a: DoubleArray,
            b: DoubleArray,
        ) = (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
        val lower = ArrayList<DoubleArray>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0) lower.removeAt(lower.size - 1)
            lower += p
        }
        val upper = ArrayList<DoubleArray>()
        for (p in sorted.asReversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0) upper.removeAt(upper.size - 1)
            upper += p
        }
        return lower.dropLast(1) + upper.dropLast(1)
    }
}

/**
 * From photos to the rough stone: finds the markers of the scan sheet, calibrates the camera, separates the stone
 * from the background, carves a model from the outlines and places it on the dop axis.
 */
object PhotoScan {
    /** Edge of the cells of the first, coarse model of everything above the sheet. */
    private const val COARSE_CELL = 0.5

    /** Edge of the cells for measuring the dop. */
    private const val DOP_CELL = 0.03

    /** Thicker than this (mm) is no dop but something else in the picture, e.g. a hand holding the dop sideways. */
    const val MAX_DOP_DIAMETER = 30.0

    /** At most this many cells along each edge of the fine models, so that odd photos cannot use up the memory. */
    private const val MAX_CELLS_PER_EDGE = 300

    fun scan(
        photos: List<PhotoSource>,
        settings: ScanSettings = ScanSettings(),
        progress: ScanProgress = ScanProgress { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): ScanResult {
        if (photos.isEmpty()) throw ScanException("Keine Fotos angegeben.")
        val printScale = settings.checkLineLength / ScanSheet.CHECK_LINE_LENGTH
        require(printScale in 0.5..1.5) { "Die gemessene Länge der Prüflinie ist unplausibel." }
        val threads = threads()

        // 1. Markers
        progress.report(0.0, "Markierungen suchen …")
        val detections =
            parallel(
                photos,
                threads,
                cancelled,
                { done -> progress.report(0.35 * done / photos.size, "Markierungen suchen: $done von ${photos.size} Fotos") },
            ) {
                try {
                    val image = it.load()
                    Detection(image.width, image.height, MarkerDetector().detect(image), null)
                } catch (e: ScanException) {
                    Detection(0, 0, emptyList(), e.message)
                } catch (e: java.io.IOException) {
                    Detection(0, 0, emptyList(), "nicht lesbar (${e.message})")
                }
            }

        // 2. Camera, per photo size
        progress.report(0.35, "Kamera bestimmen …")
        val calibrated = arrayOfNulls<CalibratedPhoto>(photos.size)
        val notes = arrayOfNulls<String>(photos.size)
        val groups = photos.indices.filter { detections[it].error == null }.groupBy { detections[it].width to detections[it].height }
        val mainGroup = groups.maxByOrNull { it.value.size }?.key
        for ((size, members) in groups) {
            if (members.size < Calibration.MIN_PHOTOS) {
                members.forEach { notes[it] = "Bildgröße ${size.first} × ${size.second} passt nicht zu den anderen Fotos" }
                continue
            }
            val calibration =
                try {
                    Calibration.calibrate(size.first, size.second, members.map { detections[it].markers }, printScale)
                } catch (e: ScanException) {
                    if (size == mainGroup) throw e
                    members.forEach { notes[it] = "Kamera für Bildgröße ${size.first} × ${size.second} nicht bestimmbar" }
                    continue
                }
            members.forEachIndexed { n, photo ->
                val pose = calibration.poses[n]
                if (pose == null) {
                    notes[photo] =
                        if (detections[photo].markers.size < Calibration.MIN_MARKERS) {
                            "zu wenige Markierungen erkannt (${detections[photo].markers.size})"
                        } else {
                            "passt nicht zu den anderen Fotos (Fehler ${format(calibration.errors[n], 1)} px)"
                        }
                } else {
                    calibrated[photo] =
                        CalibratedPhoto(photos[photo].name, calibration.camera, pose, calibration.errors[n], detections[photo].markers.size)
                }
            }
        }
        photos.indices.filter { detections[it].error != null }.forEach { notes[it] = detections[it].error }
        val usable = photos.indices.filter { calibrated[it] != null }
        if (usable.size < Calibration.MIN_PHOTOS) {
            throw ScanException(
                "Zu wenige brauchbare Fotos (${usable.size}). Auf jedem Foto müssen mindestens 6 Markierungen ganz zu sehen sein.",
            )
        }

        // 3. Outlines
        val searchPoints = searchVolume(settings.searchRadius * printScale, settings.searchHeight * printScale)
        val silhouettes =
            parallel(
                usable,
                threads,
                cancelled,
                { done -> progress.report(0.35 + 0.35 * done / usable.size, "Umrisse finden: $done von ${usable.size} Fotos") },
            ) { index ->
                val photo = calibrated[index]!!
                val projected = searchPoints.mapNotNull { photo.project(it) }
                val region = ImageRegion.convexHull(projected, photo.camera.width, photo.camera.height, 0.01 * photo.camera.width)
                if (region == null) null else Segmentation.silhouette(photos[index].load(), region)
            }
        val views = ArrayList<CarvingView>()
        usable.forEachIndexed { n, index ->
            val silhouette = silhouettes[n]
            if (silhouette == null || silhouette.area == 0) {
                notes[index] = "kein Stein im Bild gefunden"
                calibrated[index] = null
            } else {
                views += CarvingView(calibrated[index]!!, silhouette)
            }
        }
        if (views.size < Calibration.MIN_PHOTOS) throw ScanException("Auf zu wenigen Fotos wurde ein Stein gefunden (${views.size}).")

        // 4. Coarse model of everything above the sheet, then the dop
        progress.report(0.72, "Grobes Modell und Dop …")
        val radius = settings.searchRadius * printScale
        val n = ceil(2 * radius / COARSE_CELL).toInt()
        val coarse =
            VisualHull.carve(
                views,
                Vec3(-radius, -radius, 0.0),
                COARSE_CELL,
                n,
                n,
                ceil(settings.searchHeight * printScale / COARSE_CELL).toInt(),
                RigidMotion.IDENTITY,
                cancelled,
            )
        val axis = refineDop(views, plausibleDop(DopFinder.find(coarse, settings.dopDiameter)), cancelled)

        val reports =
            photos.indices.map {
                val photo = calibrated[it]
                PhotoReport(photos[it].name, photo != null, detections[it].markers.size, photo?.reprojectionError, notes[it])
            }
        val general = ArrayList<String>()
        if (printScale != 1.0) general += "Bogen mit ${format(printScale * 100, 1)} % gedruckt; Maße sind darauf korrigiert."
        if (axis.tiltDegrees > 3.0) general += "Der Dop steht ${format(axis.tiltDegrees, 1)}° schräg; das Modell ist darauf ausgerichtet."
        progress.report(0.8, "Feines Modell …")
        return finish(views, axis, reports, settings, general, cancelled, coarse).also { progress.report(1.0, "Fertig") }
    }

    /** Fine model above the Kittgrenze, dop measurement and the result. */
    internal fun finish(
        views: List<CarvingView>,
        axis: DopAxis,
        reports: List<PhotoReport>,
        settings: ScanSettings,
        general: List<String>,
        cancelled: () -> Boolean,
        coarse: VoxelGrid? = null,
    ): ScanResult {
        val dop = dopFrame(axis)
        val stoneToSheet = RigidMotion(dop.rotation, axis.shankTop + axis.direction * settings.waxLimit)
        val sheetToStone = stoneToSheet.inverse()

        // Box of the stone: from the coarse model if there is one, else from the outlines' common space
        val bounds = stoneBounds(coarse, sheetToStone, views, axis, settings)
        val extent = maxOf(bounds[1] - bounds[0], bounds[3] - bounds[2], bounds[5])
        if (extent <= 0.0) throw ScanException("Über der Kittgrenze ist kein Stein. Ist die Kittgrenze zu hoch angesetzt?")
        val cell = settings.cellSize ?: max((extent / 250).coerceIn(0.02, 0.15), extent / MAX_CELLS_PER_EDGE)
        val fine =
            VisualHull.carve(
                views,
                Vec3(bounds[0], bounds[2], 0.0),
                cell,
                ceil((bounds[1] - bounds[0]) / cell).toInt(),
                ceil((bounds[3] - bounds[2]) / cell).toInt(),
                ceil(bounds[5] / cell).toInt(),
                stoneToSheet,
                cancelled,
            )
        val body =
            DopFinder.largestPart(fine) ?: throw ScanException("Über der Kittgrenze ist kein Stein. Ist die Kittgrenze zu hoch angesetzt?")
        val model = VoxelGrid(fine.origin, fine.cellSize, fine.nx, fine.ny, fine.nz)
        var bit = body.nextSetBit(0)
        while (bit >= 0) {
            model[bit % fine.nx, bit / fine.nx % fine.ny, bit / (fine.nx * fine.ny)] = true
            bit = body.nextSetBit(bit + 1)
        }

        val dopDiameter = axis.diameter
        val notes = ArrayList(general)
        if (dopDiameter != null && settings.dopDiameter != null) {
            val deviation = dopDiameter - settings.dopDiameter
            if (kotlin.math.abs(deviation) > 0.1) {
                notes +=
                    "Der Dop misst auf den Fotos ${format(dopDiameter, 2)} mm statt ${format(settings.dopDiameter, 2)} mm. " +
                    "Bitte Prüflinie und Fotos kontrollieren."
            }
        }
        val used = reports.filter { it.used }
        val error = used.mapNotNull { it.reprojectionError }.average()
        val centre = stoneToSheet.apply(Vec3(0.0, 0.0, bounds[5] / 2))
        val pixelSize =
            views
                .map { view ->
                    view.photo.pose
                        .apply(centre)
                        .z / view.photo.camera.focal
                }.average()
        val info =
            linkedMapOf(
                "Quelle" to "Fotos: ${used.size} von ${reports.size} verwendet",
                "Kalibrierung" to "mittlerer Fehler ${format(error, 2)} Pixel",
                "Auflösung" to "${format(pixelSize, 3)} mm pro Pixel am Stein, Raster ${format(cell, 3)} mm",
                "Dop" to (dopDiameter?.let { "Ø ${format(it, 2)} mm, " } ?: "") + "Neigung ${format(axis.tiltDegrees, 1)}°",
                "Kittgrenze" to "${format(settings.waxLimit, 1)} mm über dem Ende des Dop-Schafts",
                "Erfasst" to LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
            )
        val stone = RoughStone(settings.name, model.cropped(1), RoughFrame.ON_DOP, dopDiameter ?: settings.dopDiameter, info)
        // Photos on which the stone is not completely visible
        val corners = stone.hull.vertices(1e-6).map { stoneToSheet.apply(it) }
        val cutOff =
            views
                .filter { view ->
                    corners.any { corner -> view.photo.project(corner)?.let { !view.photo.camera.inside(it[0], it[1]) } ?: true }
                }.map { it.photo.name }
                .toSet()
        val photoReports =
            reports.map {
                if (it.name in cutOff &&
                    it.note == null
                ) {
                    PhotoReport(it.name, it.used, it.markers, it.reprojectionError, "Stein nicht ganz im Bild")
                } else {
                    it
                }
            }
        if (cutOff.isNotEmpty()) notes += "Auf ${cutOff.size} Fotos ist der Stein nicht ganz im Bild; sie begrenzen ihn nur teilweise."
        return ScanResult(
            stone,
            photoReports,
            dopDiameter,
            axis.tiltDegrees,
            pixelSize,
            error,
            notes,
            settings,
            views,
            axis,
            general,
            stoneToSheet,
        )
    }

    /** Bounds (x0, x1, y0, y1, 0, z1) of the stone above the Kittgrenze in stone coordinates. */
    private fun stoneBounds(
        coarse: VoxelGrid?,
        sheetToStone: RigidMotion,
        views: List<CarvingView>,
        axis: DopAxis,
        settings: ScanSettings,
    ): DoubleArray {
        val grid =
            coarse ?: run {
                val radius = settings.searchRadius * (settings.checkLineLength / ScanSheet.CHECK_LINE_LENGTH)
                val n = ceil(2 * radius / COARSE_CELL).toInt()
                VisualHull.carve(
                    views,
                    Vec3(-radius, -radius, 0.0),
                    COARSE_CELL,
                    n,
                    n,
                    ceil(settings.searchHeight * (settings.checkLineLength / ScanSheet.CHECK_LINE_LENGTH) / COARSE_CELL).toInt(),
                    RigidMotion.IDENTITY,
                )
            }
        val h = grid.cellSize
        val margin = 2 * h
        val body = DopFinder.largestPart(grid) ?: return DoubleArray(6)
        var x0 = Double.POSITIVE_INFINITY
        var x1 = Double.NEGATIVE_INFINITY
        var y0 = Double.POSITIVE_INFINITY
        var y1 = Double.NEGATIVE_INFINITY
        var z1 = Double.NEGATIVE_INFINITY
        // Only what hangs together with the dop
        var bit = body.nextSetBit(0)
        while (bit >= 0) {
            val i = bit % grid.nx
            val j = bit / grid.nx % grid.ny
            val k = bit / (grid.nx * grid.ny)
            val p = sheetToStone.apply(grid.cellCenter(i, j, k))
            if (p.z >= -h) {
                x0 = min(x0, p.x)
                x1 = max(x1, p.x)
                y0 = min(y0, p.y)
                y1 = max(y1, p.y)
                z1 = max(z1, p.z)
            }
            bit = body.nextSetBit(bit + 1)
        }
        if (z1 < 0) return doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val r = axis.radius
        return doubleArrayOf(
            min(x0, -r) - margin,
            max(x1, r) + margin,
            min(y0, -r) - margin,
            max(y1, r) + margin,
            0.0,
            z1 + margin,
        )
    }

    /** [axis], unless it is far too thick for a dop, e.g. a hand holding the dop sideways into the picture. */
    internal fun plausibleDop(axis: DopAxis): DopAxis {
        if (2 * axis.radius <= MAX_DOP_DIAMETER) return axis
        throw ScanException(
            "Kein Dop auf dem Kreuz erkannt: Was aus dem Bogen ragt, ist ${format(2 * axis.radius, 0)} mm dick. " +
                "Den Dop senkrecht auf das Kreuz in der Mitte des gedruckten Bogens stellen, den Stein oben; " +
                "auf jedem Foto müssen Stein und Dop ganz zu sehen sein, ohne Hand.",
        )
    }

    /**
     * Measures the dop on a fine model around the end of its bare shank: the diameter, and the exact height where
     * the outline starts to widen (wax). The coarse model only knows that to half a millimetre.
     */
    private fun refineDop(
        views: List<CarvingView>,
        axis: DopAxis,
        cancelled: () -> Boolean,
    ): DopAxis {
        val below = min(4.0, axis.shankLength - 1.0) + 0.5
        if (below < 1.5) return axis
        val above = 1.5
        val half = axis.radius + 1.0
        val cell = max(DOP_CELL, 2 * half / MAX_CELLS_PER_EDGE)
        val n = ceil(2 * half / cell).toInt()
        val nz = ceil((below + above) / cell).toInt()
        val grid = VisualHull.carve(views, Vec3(-half, -half, -below), cell, n, n, nz, dopFrame(axis), cancelled)
        val radius =
            DoubleArray(nz) { k ->
                var count = 0
                for (j in 0 until n) {
                    for (i in 0 until n) if (grid[i, j, k]) count++
                }
                sqrt(count * cell * cell / PI)
            }
        // Shank radius from the lower part, which is surely bare dop
        val lower = (0 until nz).filter { -below + (it + 0.5) * cell < -0.5 }.map { radius[it] }.sorted()
        if (lower.isEmpty() || lower.last() == 0.0) return axis
        val shank = lower[lower.size * 2 / 5]
        val limit = shank + max(0.03, 0.02 * shank)
        val steps = 3
        val widening =
            (0 until nz - steps).firstOrNull { k ->
                -below + (k + 0.5) * cell > -below + 0.5 && (k until k + steps).all { radius[it] > limit }
            } ?: return DopAxis(axis.shankTop, axis.direction, shank, axis.shankLength, 2 * shank)
        // Extend the rise of the outline back down to the shank radius
        val rise = (widening until min(nz, widening + 6)).map { -below + (it + 0.5) * cell to radius[it] }
        val zMean = rise.map { it.first }.average()
        val rMean = rise.map { it.second }.average()
        val szz = rise.sumOf { (it.first - zMean) * (it.first - zMean) }
        val slope = rise.sumOf { (it.first - zMean) * (it.second - rMean) } / szz
        val start = -below + widening * cell
        val offset = if (slope > 1e-6) (zMean - (rMean - shank) / slope).coerceIn(start - 0.3, start) else start
        return DopAxis(axis.shankTop + axis.direction * offset, axis.direction, shank, axis.shankLength + offset, 2 * shank)
    }

    /** Dop frame: z along the dop axis into the stone, x towards the arrow "0°" (sheet +y), origin at the shank top. */
    private fun dopFrame(axis: DopAxis): RigidMotion {
        val zAxis = axis.direction
        val mark = Vec3(0.0, 1.0, 0.0)
        val xAxis = (mark - zAxis * (mark dot zAxis)).normalized()
        return RigidMotion.fromAxes(xAxis, zAxis cross xAxis, zAxis, axis.shankTop)
    }

    /** Points on the surface of the searched cylinder above the centre cross. */
    private fun searchVolume(
        radius: Double,
        height: Double,
    ): List<Vec3> =
        buildList {
            for (level in 0..4) {
                val z = height * level / 4
                for (step in 0 until 48) {
                    val angle = 2 * PI * step / 48
                    add(Vec3(radius * cos(angle), radius * sin(angle), z))
                }
            }
        }

    private class Detection(
        val width: Int,
        val height: Int,
        val markers: List<MarkerSighting>,
        val error: String?,
    )

    /** How many photos to work on at once: large photos need a lot of memory. */
    private fun threads(): Int {
        val memory = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        val byMemory = (memory / 400).toInt()
        return max(1, minOf(4, Runtime.getRuntime().availableProcessors(), byMemory))
    }

    private fun <T, R> parallel(
        items: List<T>,
        threads: Int,
        cancelled: () -> Boolean,
        done: (Int) -> Unit,
        body: (T) -> R,
    ): List<R> {
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val futures =
                items.map { item ->
                    pool.submit(
                        Callable {
                            if (cancelled()) throw CancellationException()
                            body(item)
                        },
                    )
                }
            return futures.mapIndexed { index, future ->
                try {
                    future.get().also { done(index + 1) }
                } catch (e: ExecutionException) {
                    throw e.cause ?: e
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    internal fun format(
        value: Double,
        decimals: Int,
    ): String = String.format(Locale.GERMANY, "%.${decimals}f", value)

    /** Writes [image] as PNG. */
    fun writePng(
        image: BufferedImage,
        path: Path,
    ) {
        Files.createDirectories(path.toAbsolutePath().parent)
        ImageIO.write(image, "png", path.toFile())
    }
}
