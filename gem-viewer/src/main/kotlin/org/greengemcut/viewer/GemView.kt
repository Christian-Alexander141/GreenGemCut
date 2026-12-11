package org.greengemcut.viewer

import org.greengemcut.compiler.GemModel
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import java.awt.image.BufferedImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.swing.JComponent
import javax.swing.SwingUtilities
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Swing component that shows a stone and lets the user turn it.
 *
 * Mouse: drag turns the stone, the wheel zooms, a click selects a facet (and a click beside the stone clears the
 * selection), a double click goes back to the perspective view.
 *
 * With [realistic] the stone is ray traced on a background thread (see [RealisticRendering] and
 * [RealisticPictureScheduler]): first a quick preview that adapts its resolution to the computer, then a sharp
 * picture, then a smooth one. Until a picture is ready the last one stays visible.
 */
class GemView : JComponent() {
    var model: GemModel? = null
        set(value) {
            field = value
            repaint()
        }

    var camera: Camera = Camera()
        set(value) {
            field = value
            repaint()
            cameraListeners.forEach { it(value) }
        }

    var style: GemStyle = GemStyle()
        set(value) {
            field = value
            repaint()
        }

    var selection: GemSelection = GemSelection.NONE
        set(value) {
            field = value
            repaint()
        }

    /** Shows the stone faintly, e.g. while the script has errors and the stone is not up to date. */
    var outdated: Boolean = false
        set(value) {
            field = value
            repaint()
        }

    /** Shows the stone as it will look when cut instead of the facet drawing. Open stones are always drawn. */
    var realistic: Boolean = false
        set(value) {
            field = value
            repaint()
        }

    /** Text shown instead of a stone when [model] is null. */
    var placeholder: String = ""
        set(value) {
            field = value
            repaint()
        }

    private val facetListeners = mutableListOf<(Int?) -> Unit>()
    private val cameraListeners = mutableListOf<(Camera) -> Unit>()
    private var projection: GemProjection? = null

    /** What the realistic picture shows; a new key means a new picture is needed. Width/height are device pixels. */
    private data class RenderKey(
        val model: GemModel,
        val camera: Camera,
        val width: Int,
        val height: Int,
        val style: GemStyle,
    )

    /** A request to the scheduler: the running number [sequence] orders deliveries, [key] is what to render. */
    private data class Ticket(
        val sequence: Int,
        val key: RenderKey,
    )

    private var picture: BufferedImage? = null
    private var pictureKey: RenderKey? = null
    private var pictureFinal = false
    private var lastKey: RenderKey? = null
    private var lastRequested: RenderKey? = null
    private var sequence = 0
    private var shownSequence = -1

    /** Plans preview, sharp and smooth pictures; one worker thread, never two pictures at once. */
    private val scheduler =
        RealisticPictureScheduler<Ticket>(
            executor = RENDER_THREAD,
            render = { ticket, pass, cancelled ->
                val key = ticket.key
                RealisticRendering.render(
                    key.model,
                    key.camera,
                    (key.width * pass.scale).toInt().coerceAtLeast(1),
                    (key.height * pass.scale).toInt().coerceAtLeast(1),
                    key.style,
                    samples = pass.samples,
                    cancelled = cancelled,
                )
            },
            deliver = { ticket, image, pass ->
                SwingUtilities.invokeLater {
                    if (ticket.sequence < shownSequence) return@invokeLater
                    shownSequence = ticket.sequence
                    picture = image
                    pictureKey = ticket.key
                    pictureFinal = pass.final
                    repaint()
                }
            },
        )

    /** Called when the user clicks a facet (its index in [GemModel.facets]) or beside the stone (null). */
    fun addFacetClickListener(listener: (Int?) -> Unit) {
        facetListeners += listener
    }

    fun addCameraListener(listener: (Camera) -> Unit) {
        cameraListeners += listener
    }

    init {
        isOpaque = true
        preferredSize = Dimension(320, 320)
        val mouse = Mouse()
        addMouseListener(mouse)
        addMouseMotionListener(mouse)
        addMouseWheelListener(mouse)
    }

    override fun paintComponent(graphics: Graphics) {
        val g = graphics as Graphics2D
        g.color = background
        g.fillRect(0, 0, width, height)
        val model = model
        if (model == null) {
            projection = null
            paintPlaceholder(g)
            return
        }
        val projection = GemProjection.of(model, camera, width, height)
        this.projection = projection
        val opacity = if (outdated) 0.35f else 1f
        if (realistic && RealisticRendering.canRender(model)) {
            // Render in device pixels so the picture is sharp on HiDPI screens.
            val deviceScale = g.transform.scaleX.coerceIn(1.0, 2.0)
            val key =
                RenderKey(
                    model,
                    camera,
                    (width * deviceScale).roundToInt(),
                    (height * deviceScale).roundToInt(),
                    style.copy(seeThrough = true, edges = true),
                )
            lastKey = key
            paintRealistic(g, key, projection, opacity)
        } else {
            GemPainter.paint(g, model, projection, style, selection, opacity)
        }
    }

    private fun paintRealistic(
        g: Graphics2D,
        key: RenderKey,
        projection: GemProjection,
        opacity: Float,
    ) {
        val current = picture
        if (current == null || pictureKey != key || !pictureFinal) {
            if (lastRequested != key) {
                lastRequested = key
                scheduler.request(Ticket(++sequence, key))
            }
        }
        // The last picture stays until the new one is ready; a picture of another size would be misplaced.
        val last = lastKey
        if (current != null &&
            pictureKey != null &&
            last != null &&
            pictureKey!!.width == last.width &&
            pictureKey!!.height == last.height
        ) {
            val g2 = g.create() as Graphics2D
            try {
                g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity)
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                g2.drawImage(current, 0, 0, width, height, null)
            } finally {
                g2.dispose()
            }
        } else {
            GemPainter.paint(g, key.model, projection, style, selection, opacity * 0.5f)
        }
        paintSelectionOutline(g, projection)
    }

    /** Outlines of the selected facet and its group on top of the realistic picture. */
    private fun paintSelectionOutline(
        g: Graphics2D,
        projection: GemProjection,
    ) {
        val model = model ?: return
        if (selection == GemSelection.NONE) return
        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            for (facet in projection.facets) {
                if (!facet.facesViewer) continue
                val selected = facet.index == selection.facet
                val inGroup = selection.group != null && model.facets[facet.index].name == selection.group
                if (!selected && !inGroup) continue
                g2.color = GemStyle.HIGHLIGHT
                g2.stroke = BasicStroke(if (selected) 2.2f else 1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                g2.draw(facet.outline)
            }
        } finally {
            g2.dispose()
        }
    }

    /** True once the realistic picture for the current state is complete; for tests. */
    val realisticPictureReady: Boolean
        get() = pictureFinal && pictureKey != null && pictureKey == lastKey

    private fun paintPlaceholder(g: Graphics2D) {
        if (placeholder.isEmpty()) return
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = foreground
        g.font = font
        val metrics = g.fontMetrics
        val lines = placeholder.lines()
        var y = (height - lines.size * metrics.height) / 2 + metrics.ascent
        for (line in lines) {
            g.drawString(line, (width - metrics.stringWidth(line)) / 2, y)
            y += metrics.height
        }
    }

    private inner class Mouse : MouseAdapter() {
        private var pressX = 0
        private var pressY = 0
        private var lastX = 0
        private var lastY = 0
        private var dragged = false

        override fun mousePressed(e: MouseEvent) {
            pressX = e.x
            pressY = e.y
            lastX = e.x
            lastY = e.y
            dragged = false
        }

        override fun mouseDragged(e: MouseEvent) {
            if (hypot((e.x - pressX).toDouble(), (e.y - pressY).toDouble()) > CLICK_TOLERANCE) dragged = true
            if (!dragged) return
            camera = camera.rotatedBy((e.x - lastX) * DEGREES_PER_PIXEL, (e.y - lastY) * DEGREES_PER_PIXEL)
            lastX = e.x
            lastY = e.y
        }

        override fun mouseReleased(e: MouseEvent) {
            if (dragged || e.button != MouseEvent.BUTTON1) return
            if (e.clickCount == 2) {
                camera = Camera.of(StandardView.PERSPECTIVE)
                return
            }
            val hit = projection?.facetAt(e.x.toDouble(), e.y.toDouble())
            facetListeners.forEach { it(hit) }
        }

        override fun mouseWheelMoved(e: MouseWheelEvent) {
            camera = camera.zoomedBy(ZOOM_STEP.pow(-e.preciseWheelRotation))
        }
    }

    private companion object {
        /** One thread for all views; the renderer itself spreads each picture over all processor cores. */
        val RENDER_THREAD: ExecutorService =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "GreenGemCut realistic view").apply { isDaemon = true }
            }

        const val CLICK_TOLERANCE = 4.0
        const val DEGREES_PER_PIXEL = 0.5
        const val ZOOM_STEP = 1.12
    }
}
