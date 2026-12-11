package org.greengemcut.viewer

import java.awt.image.BufferedImage
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The scheduler drives preview, sharp and smooth pictures; newer requests win, running passes are cancelled. */
class RealisticPictureSchedulerTest {
    private val executor = Executors.newSingleThreadExecutor()

    @AfterTest
    fun tearDown() {
        executor.shutdownNow()
    }

    private data class Delivery(
        val key: Int,
        val pass: RenderPass,
    )

    private fun image() = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)

    /** Waits until [condition] holds, at most 5 s. */
    private fun await(
        description: String,
        condition: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(5)
        assertTrue(condition(), "timeout: $description")
    }

    @Test
    fun `while dragging previews arrive continuously and the last picture is the smooth one`() {
        val deliveries = ConcurrentLinkedQueue<Delivery>()
        val scheduler =
            RealisticPictureScheduler<Int>(
                executor = executor,
                render = { key, pass, _ ->
                    if (!pass.final && pass.samples == 1) Thread.sleep(20) // preview takes 20 ms
                    image()
                },
                deliver = { key, _, pass -> deliveries += Delivery(key, pass) },
            )

        for (key in 1..40) {
            scheduler.request(key)
            Thread.sleep(5)
        }
        await("final picture for key 40") { deliveries.any { it.key == 40 && it.pass.final } }
        val previewsDuringDrag = deliveries.filter { it.pass.samples == 1 && !it.pass.final && it.key < 40 }
        // The 40 requests take 200 ms; the 20 ms previews must arrive while they are still coming in.
        assertTrue(previewsDuringDrag.size >= 3, "only ${previewsDuringDrag.size} previews during the drag")
        assertEquals(40, deliveries.last().key)
        assertTrue(deliveries.last().pass.final, "last picture is the smooth one")
    }

    @Test
    fun `the delivered keys never go back`() {
        val deliveries = ConcurrentLinkedQueue<Delivery>()
        val scheduler =
            RealisticPictureScheduler<Int>(
                executor = executor,
                render = { _, pass, _ ->
                    if (!pass.final && pass.samples == 1) Thread.sleep(15)
                    image()
                },
                deliver = { key, _, pass -> deliveries += Delivery(key, pass) },
            )
        for (key in 1..30) {
            scheduler.request(key)
            Thread.sleep(4)
        }
        await("final picture for key 30") { deliveries.any { it.key == 30 && it.pass.final } }
        val keys = deliveries.map { it.key }
        assertEquals(keys.sorted(), keys, "keys must not decrease: $keys")
    }

    @Test
    fun `a new request cancels the running smooth picture and starts a preview for the new key`() {
        val deliveries = ConcurrentLinkedQueue<Delivery>()
        val scheduler =
            RealisticPictureScheduler<Int>(
                executor = executor,
                render = render@{ key, pass, cancelled ->
                    if (pass.final) {
                        // Would run for 2 s, but checks cancellation every 2 ms.
                        val deadline = System.currentTimeMillis() + 2_000
                        while (System.currentTimeMillis() < deadline) {
                            if (cancelled()) return@render null
                            Thread.sleep(2)
                        }
                    } else if (pass.samples == 1) {
                        Thread.sleep(10)
                    }
                    image()
                },
                deliver = { key, _, pass -> deliveries += Delivery(key, pass) },
            )

        val start = System.currentTimeMillis()
        scheduler.request(1)
        await("preview for key 1") { deliveries.any { it.key == 1 && !it.pass.final } }
        await("smooth picture for key 1 started") {
            Thread.sleep(20)
            true
        }
        scheduler.request(2)
        await("preview for key 2 after cancelling") { deliveries.any { it.key == 2 && !it.pass.final } }
        val elapsed = System.currentTimeMillis() - start
        assertTrue(elapsed < 500, "cancellation took $elapsed ms")
        assertTrue(deliveries.none { it.key == 1 && it.pass.final }, "the cancelled smooth picture is not delivered")
    }

    @Test
    fun `the preview scale adapts to the speed of the computer`() {
        val clock = AtomicLong(0)
        val deliveries = ConcurrentLinkedQueue<Delivery>()
        val scheduler =
            RealisticPictureScheduler<Int>(
                executor = executor,
                render = { _, pass, _ ->
                    if (!pass.final && pass.samples == 1) {
                        // Simulated preview duration: 120 ms * scale^2 (work grows with the area).
                        clock.addAndGet((120_000_000.0 * pass.scale * pass.scale).toLong())
                    } else {
                        clock.addAndGet(1_000_000)
                    }
                    image()
                },
                deliver = { key, _, pass -> deliveries += Delivery(key, pass) },
                nanoTime = clock::get,
            )

        for (key in 1..10) {
            scheduler.request(key)
            await("preview $key") { deliveries.count { it.key == key && !it.pass.final && it.pass.samples == 1 } >= 1 }
        }
        // 120 ms * 0.5^2 = 30 ms = the target, so the scale settles at 0.5.
        assertEquals(0.5, scheduler.previewScale, 0.1)
    }

    @Test
    fun `an exception in one picture does not stop the worker`() {
        val deliveries = ConcurrentLinkedQueue<Delivery>()
        val scheduler =
            RealisticPictureScheduler<Int>(
                executor = executor,
                render = { key, _, _ ->
                    if (key == 1) throw IllegalStateException("boom")
                    image()
                },
                deliver = { key, _, pass -> deliveries += Delivery(key, pass) },
            )
        scheduler.request(1)
        Thread.sleep(200) // let the failing picture finish before asking for the next one
        scheduler.request(2)
        await("key 2 served after the failure") { deliveries.any { it.key == 2 && it.pass.final } }
        assertTrue(deliveries.any { it.key == 2 && !it.pass.final }, "preview of key 2 delivered")
        assertTrue(deliveries.none { it.key == 1 }, "the failed picture is not delivered")
    }

    @Test
    fun `requests after the loop ended are still served`() {
        val deliveries = ConcurrentLinkedQueue<Delivery>()
        val scheduler =
            RealisticPictureScheduler<Int>(
                executor = executor,
                render = { _, _, _ -> image() },
                deliver = { key, _, pass -> deliveries += Delivery(key, pass) },
            )
        scheduler.request(1)
        await("key 1 finished") { deliveries.any { it.key == 1 && it.pass.final } }
        // The worker has ended; a late request must start a new loop.
        scheduler.request(2)
        await("key 2 finished") { deliveries.any { it.key == 2 && it.pass.final } }
        assertEquals(2, deliveries.last().key)
    }
}
