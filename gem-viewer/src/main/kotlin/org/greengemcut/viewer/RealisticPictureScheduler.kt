package org.greengemcut.viewer

import java.awt.image.BufferedImage
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.math.sqrt

/** One rendering pass: [scale] is the share of the full pixel size, [samples] the rays per pixel side. */
internal data class RenderPass(
    val scale: Double,
    val samples: Int,
    val final: Boolean,
)

/**
 * Plans the pictures of the realistic view on one worker thread: a quick preview, then a sharp picture, then the
 * smooth one. A newer request replaces older ones that have not started; running passes are cancelled where the
 * render function allows it. No Swing, so it can be tested directly.
 */
internal class RealisticPictureScheduler<K : Any>(
    private val executor: Executor,
    private val render: (key: K, pass: RenderPass, cancelled: () -> Boolean) -> BufferedImage?,
    private val deliver: (key: K, image: BufferedImage, pass: RenderPass) -> Unit,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    private val pending = AtomicReference<K?>(null)
    private val running = AtomicBoolean(false)

    @Volatile
    private var currentScale = INITIAL_PREVIEW_SCALE

    /** Current share of the full size used for previews (adapts to the speed of the computer). */
    val previewScale: Double get() = currentScale

    /** Asks for a picture of [key]; older requests that have not started are dropped. */
    fun request(key: K) {
        pending.set(key)
        startIfIdle()
    }

    private fun startIfIdle() {
        if (running.compareAndSet(false, true)) executor.execute(::workLoop)
    }

    private fun workLoop() {
        try {
            while (true) {
                val key = pending.getAndSet(null) ?: break
                // One broken picture must not stop the worker: log and continue with the next request.
                try {
                    renderPicture(key)
                } catch (e: Exception) {
                    LOG.log(Level.WARNING, "Realistic picture failed", e)
                }
            }
        } finally {
            // Also on an Error: reset the flag, and restart if a request arrived in the meantime.
            running.set(false)
            if (pending.get() != null) startIfIdle()
        }
    }

    private fun renderPicture(key: K) {
        // 1. Preview: never cancelled, so the picture keeps updating while dragging. Its duration sets the scale.
        val preview = RenderPass(currentScale, 1, final = false)
        val start = nanoTime()
        val previewImage = render(key, preview) { false }
        val elapsedMs = (nanoTime() - start) / 1_000_000.0
        if (previewImage != null) deliver(key, previewImage, preview)
        adaptPreviewScale(elapsedMs)

        // 2. A newer request is waiting: skip the intermediate pictures and start over with the newest key.
        if (pending.get() != null) return

        // 3. Sharp picture at full size, cancelled as soon as a newer request arrives; skipped if this preview
        //    already had full size.
        if (preview.scale < 1.0) {
            val sharp = RenderPass(1.0, 1, final = false)
            val sharpImage = render(key, sharp) { pending.get() != null }
            if (pending.get() == null && sharpImage != null) deliver(key, sharpImage, sharp)
            if (pending.get() != null) return
        }

        // 4. Smooth picture, same cancellation.
        val smooth = RenderPass(1.0, 2, final = true)
        val smoothImage = render(key, smooth) { pending.get() != null }
        if (pending.get() == null && smoothImage != null) deliver(key, smoothImage, smooth)
    }

    /** New preview share: the ideal scale for the measured time, averaged with the old one against oscillation. */
    private fun adaptPreviewScale(measuredMs: Double) {
        if (measuredMs <= 0.0) return
        val ideal = currentScale * sqrt(TARGET_MS / measuredMs)
        currentScale = ((currentScale + ideal) / 2.0).coerceIn(MIN_PREVIEW_SCALE, 1.0)
    }

    private companion object {
        private val LOG = Logger.getLogger(RealisticPictureScheduler::class.java.name)

        /** The preview should take about this long while dragging. */
        const val TARGET_MS = 30.0

        const val INITIAL_PREVIEW_SCALE = 1.0 / 3.0
        const val MIN_PREVIEW_SCALE = 0.25
    }
}
