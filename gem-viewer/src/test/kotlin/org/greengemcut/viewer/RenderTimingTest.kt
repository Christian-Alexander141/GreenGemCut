package org.greengemcut.viewer

import kotlin.test.Test
import kotlin.test.assertNotNull

/**
 * Measures how long the realistic pictures take; runs only with `-Pgreengemcut.benchmark=true`, otherwise it
 * returns immediately. Output goes to stdout (`--info` shows it).
 */
class RenderTimingTest {
    @Test
    fun `rendering times of the reference brilliant`() {
        if (System.getProperty("greengemcut.benchmark") != "true") return

        val size = 600
        val base = ReferenceCuts.load("02-rundbrillant.grcode")
        val variants =
            listOf(
                "quarz" to base,
                "diamant" to
                    base.copy(
                        material =
                            org.greengemcut.materials.MaterialDatabase.builtIn
                                .resolve("diamond")!!
                                .material,
                    ),
            )
        val passes =
            listOf(
                "Vorschau 1/3" to (1.0 / 3.0 to 1),
                "Vorschau 1/2" to (0.5 to 1),
                "Vorschau voll" to (1.0 to 1),
                "glatt" to (1.0 to 2),
            )

        println("Renderzeiten 02-rundbrillant, ${size}x$size, Median aus 5 nach 2 Aufwärmläufen:")
        println("| Material | Durchgang | Skala | Strahlen | ms |")
        println("|---|---|---:|---:|---:|")
        for ((label, model) in variants) {
            for ((passLabel, spec) in passes) {
                val (scale, samples) = spec
                val times = mutableListOf<Long>()
                repeat(2 + 5) {
                    val start = System.nanoTime()
                    val image =
                        assertNotNull(
                            RealisticRendering.render(
                                model,
                                Camera.of(StandardView.PERSPECTIVE),
                                (size * scale).toInt(),
                                (size * scale).toInt(),
                                samples = samples,
                            ),
                        )
                    val ms = (System.nanoTime() - start) / 1_000_000
                    if (it >= 2) times += ms
                    check(image.width == (size * scale).toInt())
                }
                println("| $label | $passLabel | $scale | $samples | ${times.sorted()[2]} |")
            }
        }
    }
}
