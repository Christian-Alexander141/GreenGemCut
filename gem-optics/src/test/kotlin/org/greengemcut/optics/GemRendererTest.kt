package org.greengemcut.optics

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import org.greengemcut.lang.SourceFile
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GemRendererTest {
    private val stone: OpticalStone by lazy {
        val script =
            """
            greencode 0.1
            stone "Probe" {
                material  quartz
                gear      96
                symmetry  8 mirror
                outline   round 10 mm
                pavilion {
                    G1  angle 90.0  index 96  girdle
                    P1  angle 43.0  index 96  center
                }
                crown {
                    C1  angle 37.0  index 96  girdle
                    T   table ratio 55 %
                }
            }
            """.trimIndent()
        val gem = assertNotNull(GreencodeCompiler.compile(SourceFile("probe.grcode", script)).gem)
        OpticalStone(gem.facets.map { Plane(it.normal, it.normal dot it.vertices.first()) }, gem.facets.flatMap { it.vertices })
    }

    /** Looking from above onto the table, 10 pixels per mm, the stone centred in a 120 × 120 image. */
    private val fromAbove = RenderView(stone.center, Vec3.UNIT_X, Vec3.UNIT_Y, Vec3.UNIT_Z, 10.0, 60.0, 60.0)

    private fun render(
        optics: RenderOptics,
        samples: Int = 1,
    ) = assertNotNull(GemRenderer.render(stone, optics, fromAbove, 120, 120, RenderSettings(samples = samples, adaptive = false)))

    private fun alpha(argb: Int) = argb ushr 24

    private fun red(argb: Int) = (argb shr 16) and 0xFF

    private fun green(argb: Int) = (argb shr 8) and 0xFF

    private fun blue(argb: Int) = argb and 0xFF

    @Test
    fun `the stone covers its outline and nothing else`() {
        val image = render(RenderOptics.of(1.548, 0.0, null, 10.0))
        assertEquals(0, alpha(image.argb[0]), "corner is empty")
        assertEquals(255, alpha(image.argb[60 * 120 + 60]), "centre is stone")
        // A 10 mm stone is about 100 pixels wide: π/4 · 100² ≈ 7850 pixels.
        val covered = image.argb.count { alpha(it) > 0 }
        assertTrue(covered in 7000..8600, "covered $covered")
    }

    @Test
    fun `a colourless stone without dispersion is grey and a coloured one shows its colour`() {
        val colourless = render(RenderOptics.of(1.548, 0.0, null, 10.0))
        for (argb in colourless.argb.filter { alpha(it) == 255 }) {
            assertEquals(red(argb), green(argb), "grey pixel")
            assertEquals(green(argb), blue(argb), "grey pixel")
        }
        val blue = render(RenderOptics.of(1.548, 0.0, 0x2955C8, 16.0))
        val pixels = blue.argb.filter { alpha(it) == 255 }
        assertTrue(pixels.sumOf { blue(it) } > 1.5 * pixels.sumOf { red(it) }, "mostly blue")
    }

    @Test
    fun `dispersion splits the light into colours`() {
        val optics = RenderOptics.of(2.417, 0.044, null, 10.0)
        // Cauchy: the spread between blue and red channel is a good part of the B–G dispersion.
        val spread = optics.refractiveIndex[2] - optics.refractiveIndex[0]
        assertTrue(spread in 0.015..0.044, "spread $spread")
        // Green (550 nm) lies a little above the sodium D line (589 nm).
        assertEquals(2.417, optics.refractiveIndex[1], 0.01)
        val image = render(optics)
        val coloured = image.argb.count { alpha(it) == 255 && (abs(red(it) - blue(it)) > 12) }
        assertTrue(coloured > 20, "fire pixels: $coloured")
    }

    @Test
    fun `more absorption makes the stone darker`() {
        fun brightness(optics: RenderOptics) = render(optics).argb.filter { alpha(it) == 255 }.sumOf { red(it) + green(it) + blue(it) }
        val pale = brightness(RenderOptics.of(1.548, 0.0, 0x8A9A2A, 40.0))
        val deep = brightness(RenderOptics.of(1.548, 0.0, 0x8A9A2A, 5.0))
        assertTrue(deep < pale, "deep=$deep pale=$pale")
    }

    @Test
    fun `the final settings match the full precision reference`() {
        // 240 × 240 like the reference measurement: in a smaller picture the edges take up a larger share.
        val view240 = RenderView(stone.center, Vec3.UNIT_X, Vec3.UNIT_Y, Vec3.UNIT_Z, 24.0, 120.0, 120.0)

        data class Measured(
            val label: String,
            val mean: Double,
            val strongShare: Double,
        )
        val measured = mutableListOf<Measured>()
        for ((label, optics) in listOf(
            "quartz" to RenderOptics.of(1.548, 0.013, null, 10.0),
            "diamond" to RenderOptics.of(2.417, 0.044, null, 10.0),
        )) {
            val final = GemRenderer.render(stone, optics, view240, 240, 240, RenderSettings.FINAL)!!
            val reference = GemRenderer.render(stone, optics, view240, 240, 240, RenderSettings.REFERENCE)!!
            var sum = 0.0
            var strongDiffs = 0
            for (i in final.argb.indices) {
                var pixelStrong = false
                for (shift in intArrayOf(16, 8, 0)) {
                    val diff = abs(((final.argb[i] shr shift) and 0xFF) - ((reference.argb[i] shr shift) and 0xFF))
                    sum += diff
                    if (diff > 24) pixelStrong = true
                }
                if (pixelStrong) strongDiffs++
            }
            measured += Measured(label, sum / (3.0 * final.argb.size), strongDiffs.toDouble() / final.argb.size)
        }
        measured.forEach { println("FINAL vs REFERENCE: ${it.label} mean=${it.mean} strong=${it.strongShare * 100}%") }
        for (m in measured) {
            assertTrue(m.mean <= 3.0, "${m.label}: mean channel difference ${m.mean}")
            assertTrue(m.strongShare <= 0.01, "${m.label}: ${m.strongShare * 100}% of pixels differ strongly")
        }
    }

    @Test
    fun `rendering stops when cancelled`() {
        assertNull(
            GemRenderer.render(
                stone,
                RenderOptics.of(1.548, 0.013, null, 10.0),
                fromAbove,
                120,
                120,
                RenderSettings(samples = 2, adaptive = false),
            ) {
                true
            },
        )
    }

    // --- Frosted (unpolished) facets ---------------------------------------------------------------------------------

    private val probeGem by lazy {
        val script =
            """
            greencode 0.1
            stone "Probe" {
                material  quartz
                gear      96
                symmetry  8 mirror
                outline   round 10 mm
                pavilion {
                    G1  angle 90.0  index 96  girdle
                    P1  angle 43.0  index 96  center
                }
                crown {
                    C1  angle 37.0  index 96  girdle
                    T   table ratio 55 %
                }
            }
            """.trimIndent()
        assertNotNull(GreencodeCompiler.compile(SourceFile("probe.grcode", script)).gem)
    }

    private val probePlanes get() = probeGem.facets.map { Plane(it.normal, it.normal dot it.vertices.first()) }
    private val probeVertices get() = probeGem.facets.flatMap { it.vertices }

    private fun renderProbe(
        frosted: List<Boolean>,
        optics: RenderOptics,
        size: Int = 60,
    ): RenderedImage {
        val s = OpticalStone(probePlanes, probeVertices, frosted)
        val view = RenderView(s.center, Vec3.UNIT_X, Vec3.UNIT_Y, Vec3.UNIT_Z, 10.0, size / 2.0, size / 2.0)
        return assertNotNull(GemRenderer.render(s, optics, view, size, size, RenderSettings.PREVIEW))
    }

    private fun brightnessStdDev(image: RenderedImage): Double {
        val values = image.argb.filter { alpha(it) == 255 }.map { (red(it) + green(it) + blue(it)) / 3.0 }
        val mean = values.average()
        return kotlin.math.sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
    }

    @Test
    fun `an explicit all-false frosted list renders bit-identical to no list`() {
        val optics = RenderOptics.of(1.548, 0.013, null, 10.0)
        val plain = renderProbe(emptyList(), optics)
        val explicit = renderProbe(List(probePlanes.size) { false }, optics)
        assertEquals(plain.argb.toList(), explicit.argb.toList())
    }

    @Test
    fun `all facets frosted scatter the light evenly`() {
        val optics = RenderOptics.of(1.548, 0.013, null, 10.0)
        val polished = renderProbe(emptyList(), optics)
        val frosted = renderProbe(List(probePlanes.size) { true }, optics)
        assertTrue(
            brightnessStdDev(frosted) < 0.5 * brightnessStdDev(polished),
            "stddev frosted=${brightnessStdDev(frosted)} polished=${brightnessStdDev(polished)}",
        )
    }

    @Test
    fun `a frosted diamond shows no fire`() {
        val frosted = renderProbe(List(probePlanes.size) { true }, RenderOptics.of(2.417, 0.044, null, 10.0))
        for (argb in frosted.argb.filter { alpha(it) == 255 }) {
            assertTrue(abs(red(argb) - green(argb)) <= 8, "red-green ${abs(red(argb) - green(argb))}")
            assertTrue(abs(green(argb) - blue(argb)) <= 8, "green-blue ${abs(green(argb) - blue(argb))}")
        }
    }

    @Test
    fun `a frosted violet stone keeps its colour without fire`() {
        // Colour path like RealisticRendering: 1.6 × stone width.
        val frosted = renderProbe(List(probePlanes.size) { true }, RenderOptics.of(1.548, 0.013, 0x7C42B8, 16.0))
        val pixels = frosted.argb.filter { alpha(it) == 255 }
        val meanRed = pixels.map(::red).average()
        val meanGreen = pixels.map(::green).average()
        val meanBlue = pixels.map(::blue).average()
        assertTrue(meanRed > meanGreen + 10, "red=$meanRed green=$meanGreen")
        assertTrue(meanBlue > meanGreen + 25, "blue=$meanBlue green=$meanGreen")
    }
}
