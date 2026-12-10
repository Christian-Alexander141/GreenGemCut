package org.greengemcut.scan

import boofcv.alg.drawing.FiducialRenderEngine
import boofcv.alg.fiducial.square.FiducialSquareHammingGenerator
import boofcv.factory.fiducial.ConfigHammingMarker
import boofcv.factory.fiducial.HammingDictionary
import boofcv.struct.image.GrayU8
import georegression.struct.point.Point2D_F64
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import kotlin.math.roundToInt

/**
 * One printed marker: its [id] in the marker dictionary and its black square in the sheet frame (mm): left edge
 * [left], top edge [top], edge length [size].
 */
class SheetMarker internal constructor(
    val id: Int,
    val left: Double,
    val top: Double,
    val size: Double,
) {
    /**
     * Corner [index] as (x, y) in mm: 0 top left, 1 top right, 2 bottom right, 3 bottom left, as printed. This is
     * the order in which the detector reports the corners, whatever the marker's rotation in the photo.
     */
    fun corner(index: Int): DoubleArray =
        when (index) {
            0 -> doubleArrayOf(left, top)
            1 -> doubleArrayOf(left + size, top)
            2 -> doubleArrayOf(left + size, top - size)
            3 -> doubleArrayOf(left, top - size)
            else -> throw IndexOutOfBoundsException("Corner $index")
        }
}

/** Something drawn on the sheet, in page coordinates: mm from the left and from the bottom edge of the page. */
internal sealed interface SheetShape {
    val gray: Double

    data class Box(
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double,
        override val gray: Double = 0.0,
    ) : SheetShape

    data class Line(
        val x1: Double,
        val y1: Double,
        val x2: Double,
        val y2: Double,
        val width: Double,
        override val gray: Double = 0.0,
    ) : SheetShape

    class Polygon(
        val points: List<Pair<Double, Double>>,
        override val gray: Double = 0.0,
    ) : SheetShape

    data class Text(
        val x: Double,
        val y: Double,
        val size: Double,
        val text: String,
        val bold: Boolean = false,
        override val gray: Double = 0.0,
    ) : SheetShape
}

/**
 * The printed scan sheet: an A4 page with square markers around a free middle where the dop stands.
 *
 * The sheet frame used everywhere in the scan: origin at the centre cross, x to the right, y towards the top edge of
 * the page, z upwards out of the paper; in mm. The arrow "0°" points in +y: the mark on the dop is turned towards it.
 */
object ScanSheet {
    const val PAGE_WIDTH = 210.0
    const val PAGE_HEIGHT = 297.0

    /** Position of the centre cross on the page, mm from the left edge. */
    const val CENTER_X = 105.0

    /** Position of the centre cross on the page, mm from the bottom edge. */
    const val CENTER_Y = 172.0

    const val MARKER_SIZE = 20.0
    const val MARKER_PITCH = 26.0

    /** Half the edge of the free square around the centre cross: nothing is printed there except the cross. */
    const val FREE_HALF_WIDTH = 68.0

    /** Length of the line used to check the print scale. */
    const val CHECK_LINE_LENGTH = 150.0

    const val VERSION = 1

    private const val COLUMNS = 7
    private const val ROWS = 9
    private const val GRID_LEFT = 17.0
    private const val GRID_BOTTOM = 58.0
    private const val ARROW_COLUMN = 3
    private const val ARROW_ROW = 7

    /** All markers, numbered from the top left in reading order. */
    val markers: List<SheetMarker> =
        buildList {
            var id = 0
            for (row in ROWS - 1 downTo 0) {
                for (column in 0 until COLUMNS) {
                    val free = column in 1..COLUMNS - 2 && row in 2..ROWS - 3
                    val arrow = column == ARROW_COLUMN && row == ARROW_ROW
                    if (free || arrow) continue
                    val left = GRID_LEFT + column * MARKER_PITCH - CENTER_X
                    val top = GRID_BOTTOM + row * MARKER_PITCH + MARKER_SIZE - CENTER_Y
                    add(SheetMarker(id++, left, top, MARKER_SIZE))
                }
            }
        }

    private val markerById = markers.associateBy { it.id }

    fun marker(id: Int): SheetMarker? = markerById[id]

    internal fun markerConfig(): ConfigHammingMarker = ConfigHammingMarker.loadDictionary(HammingDictionary.ARUCO_MIP_36h12)

    /** The sheet as a one-page PDF in its real size, to be printed at 100 %. */
    fun pdf(): ByteArray = Pdf.write(shapes(withText = true), PAGE_WIDTH, PAGE_HEIGHT)

    /** The sheet as a grey image with [pixelsPerMm] pixels per mm, e.g. for a preview or for test photos. */
    fun raster(
        pixelsPerMm: Double,
        withText: Boolean = true,
    ): BufferedImage {
        val width = (PAGE_WIDTH * pixelsPerMm).roundToInt()
        val height = (PAGE_HEIGHT * pixelsPerMm).roundToInt()
        val image = BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = Color.WHITE
        g.fillRect(0, 0, width, height)

        fun x(mm: Double) = mm * pixelsPerMm

        fun y(mm: Double) = (PAGE_HEIGHT - mm) * pixelsPerMm
        for (shape in shapes(withText)) {
            val level = (shape.gray * 255).roundToInt().coerceIn(0, 255)
            g.color = Color(level, level, level)
            when (shape) {
                is SheetShape.Box ->
                    g.fill(
                        Rectangle2D.Double(
                            x(shape.x),
                            y(shape.y + shape.height),
                            shape.width * pixelsPerMm,
                            shape.height * pixelsPerMm,
                        ),
                    )
                is SheetShape.Line -> {
                    g.stroke = BasicStroke((shape.width * pixelsPerMm).toFloat(), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER)
                    g.draw(Line2D.Double(x(shape.x1), y(shape.y1), x(shape.x2), y(shape.y2)))
                }
                is SheetShape.Polygon -> {
                    val path = Path2D.Double()
                    shape.points.forEachIndexed { n, (px, py) -> if (n == 0) path.moveTo(x(px), y(py)) else path.lineTo(x(px), y(py)) }
                    path.closePath()
                    g.fill(path)
                }
                is SheetShape.Text -> {
                    g.font =
                        Font(Font.SANS_SERIF, if (shape.bold) Font.BOLD else Font.PLAIN, 1).deriveFont((shape.size * pixelsPerMm).toFloat())
                    g.drawString(shape.text, x(shape.x).toFloat(), y(shape.y).toFloat())
                }
            }
        }
        g.dispose()
        return image
    }

    internal fun shapes(withText: Boolean): List<SheetShape> {
        val shapes = ArrayList<SheetShape>()
        val config = markerConfig()
        for (marker in markers) {
            val recorder = MarkerRecorder(CENTER_X + marker.left, CENTER_Y + marker.top, shapes)
            val generator = FiducialSquareHammingGenerator(config)
            generator.renderer = recorder
            generator.markerWidth = marker.size
            generator.generate(marker.id)
        }
        // Centre cross: small and light, the dop stand covers it
        shapes += SheetShape.Line(CENTER_X - 3, CENTER_Y, CENTER_X + 3, CENTER_Y, 0.25, 0.45)
        shapes += SheetShape.Line(CENTER_X, CENTER_Y - 3, CENTER_X, CENTER_Y + 3, 0.25, 0.45)
        // Arrow "0°" in place of a marker above the free square, pointing in +y
        val arrowBottom = GRID_BOTTOM + ARROW_ROW * MARKER_PITCH
        shapes += SheetShape.Box(CENTER_X - 1.5, arrowBottom + 1, 3.0, 11.0)
        shapes +=
            SheetShape.Polygon(
                listOf(CENTER_X - 6 to arrowBottom + 11, CENTER_X + 6 to arrowBottom + 11, CENTER_X to arrowBottom + MARKER_SIZE),
            )
        // Scale check line
        val lineLeft = (PAGE_WIDTH - CHECK_LINE_LENGTH) / 2
        val lineY = 18.0
        shapes += SheetShape.Line(lineLeft, lineY, lineLeft + CHECK_LINE_LENGTH, lineY, 0.3)
        shapes += SheetShape.Line(lineLeft, lineY - 3, lineLeft, lineY + 3, 0.3)
        shapes += SheetShape.Line(lineLeft + CHECK_LINE_LENGTH, lineY - 3, lineLeft + CHECK_LINE_LENGTH, lineY + 3, 0.3)
        if (withText) {
            shapes += SheetShape.Text(CENTER_X + 4, arrowBottom + 2, 3.5, "0°", bold = true)
            val left = GRID_LEFT
            shapes += SheetShape.Text(left, 49.0, 3.9, "GreenGemCut – Scanbogen für Rohsteine", bold = true)
            val lines =
                listOf(
                    "1. In Originalgröße drucken (100 %, nicht „an Seite anpassen“) und flach hinlegen.",
                    "2. Dop senkrecht auf das Kreuz stellen (Dop-Ständer, Knete). Markierung am Dop zum Pfeil „0°“ drehen.",
                    "3. Hinter den Stein einen hellen, gleichmäßigen Hintergrund stellen. Die Fläche um das Kreuz frei lassen.",
                    "4. 20–40 Fotos rundherum: flach (10–20°) und steil (50–70°) über dem Stein, dazu 2–3 von oben.",
                    "   Auf jedem Foto mindestens 6 Markierungen ganz sichtbar. Nicht zoomen, Stein scharf stellen.",
                )
            lines.forEachIndexed { n, line -> shapes += SheetShape.Text(left, 43.5 - n * 4.0, 2.6, line) }
            shapes +=
                SheetShape.Text(
                    lineLeft,
                    lineY - 6.5,
                    2.6,
                    "Diese Linie muss 150 mm lang sein. Gemessen: ________ mm (beim Einlesen angeben, falls anders)",
                )
            shapes +=
                SheetShape.Text(
                    left,
                    6.5,
                    2.0,
                    "Markierungen ArUco MIP 36h12, Nr. 0–${markers.size - 1} · Scanbogen Version $VERSION",
                    gray = 0.35,
                )
        }
        return shapes
    }

    /**
     * Receives the black squares of one marker from BoofCV's marker generator. The generator draws with y pointing
     * down from the marker's top left corner; the page has y pointing up.
     */
    private class MarkerRecorder(
        private val left: Double,
        private val top: Double,
        private val shapes: MutableList<SheetShape>,
    ) : FiducialRenderEngine() {
        private var gray = 0.0

        override fun init() = Unit

        override fun setGray(value: Double) {
            gray = value
        }

        override fun circle(
            cx: Double,
            cy: Double,
            radius: Double,
        ) = throw UnsupportedOperationException("Markers use squares only")

        override fun square(
            x0: Double,
            y0: Double,
            width: Double,
            thickness: Double,
        ) {
            rectangle(x0, y0, x0 + width, y0 + thickness)
            rectangle(x0, y0 + width - thickness, x0 + width, y0 + width)
            rectangle(x0, y0 + thickness, x0 + thickness, y0 + width - thickness)
            rectangle(x0 + width - thickness, y0 + thickness, x0 + width, y0 + width - thickness)
        }

        override fun rectangle(
            x0: Double,
            y0: Double,
            x1: Double,
            y1: Double,
        ) {
            if (gray > 0.5) return
            shapes += SheetShape.Box(left + x0, top - y1, x1 - x0, y1 - y0, gray)
        }

        override fun draw(
            image: GrayU8,
            x0: Double,
            y0: Double,
            x1: Double,
            y1: Double,
        ) = throw UnsupportedOperationException("Markers use squares only")

        override fun inputToDocument(
            x: Double,
            y: Double,
            document: Point2D_F64,
        ) {
            document.setTo(x, y)
        }
    }
}
