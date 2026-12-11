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
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.JComponent
import javax.swing.SwingUtilities
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Swing component that shows a stone and lets the user turn it.
 *
 * Mouse: drag turns the stone, the wheel zooms, a click selects a facet (and a click beside the stone clears the
 * selection), a double click goes back to the perspective view.
 *
 * With [realistic] the stone is ray traced on a background thread (see [RealisticRendering]): first a quick
 * coarse picture, then a smooth one. Until a picture is ready the last one stays visible.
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

    /** What the realistic picture shows; a new key means a new picture is needed. */
    private data class RenderKey(
        val model: GemModel,
        val camera: Camera,
        val width: Int,
        val height: Int,
        val style: GemStyle,
    )

    private var picture: BufferedImage? = null
    private var pictureKey: RenderKey? = null
    private var pictureFinal = false
    private var requestedKey: RenderKey? = null
    private val generation = AtomicInteger()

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
            paintRealistic(g, RenderKey(model, camera, width, height, style.copy(seeThrough = true, edges = true)), projection, opacity)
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
            if (requestedKey != key) requestPicture(key)
        }
        // The last picture stays until the new one is ready; a picture of another size would be misplaced.
        if (current != null && pictureKey?.width == width && pictureKey?.height == height) {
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

    /** Renders a coarse and then a smooth picture for [key] on the render thread; newer requests win. */
    private fun requestPicture(key: RenderKey) {
        requestedKey = key
        val requested = generation.incrementAndGet()
        val stale = { generation.get() != requested }
        RENDER_THREAD.execute {
            if (stale()) return@execute
            val coarse =
                RealisticRendering.render(
                    key.model,
                    key.camera,
                    (key.width / PREVIEW_DIVISOR).coerceAtLeast(1),
                    (key.height / PREVIEW_DIVISOR).coerceAtLeast(1),
                    key.style,
                    samples = 1,
                    cancelled = stale,
                )
            deliver(requested, key, coarse, final = false)
            if (stale()) return@execute
            val smooth = RealisticRendering.render(key.model, key.camera, key.width, key.height, key.style, samples = 2, cancelled = stale)
            deliver(requested, key, smooth, final = true)
        }
    }

    private fun deliver(
        requested: Int,
        key: RenderKey,
        image: BufferedImage?,
        final: Boolean,
    ) {
        if (image == null) return
        SwingUtilities.invokeLater {
            if (generation.get() != requested) return@invokeLater
            picture = image
            pictureKey = key
            pictureFinal = final
            if (final) requestedKey = null
            repaint()
        }
    }

    /** True once the realistic picture for the current state is complete; for tests. */
    val realisticPictureReady: Boolean
        get() {
            val model = model ?: return false
            return pictureFinal && pictureKey == RenderKey(model, camera, width, height, style.copy(seeThrough = true, edges = true))
        }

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
        /** The coarse picture has a third of the resolution and one ray per pixel: about 1/36 of the work. */
        const val PREVIEW_DIVISOR = 3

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
