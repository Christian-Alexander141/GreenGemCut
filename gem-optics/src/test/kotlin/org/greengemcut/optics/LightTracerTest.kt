package org.greengemcut.optics

import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.geometry.Plane
import org.greengemcut.lang.SourceFile
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class LightTracerTest {
    private val quartz = 1.544

    @Test
    fun `a pavilion below the critical angle leaks light and looks darker`() {
        val good = LightTracer.evaluate(simpleRound(pavilion = 43.0), quartz)
        val shallow = LightTracer.evaluate(simpleRound(pavilion = 34.0), quartz)

        assertTrue(shallow.leakage > good.leakage + 0.1, "leakage shallow=${shallow.leakage} good=${good.leakage}")
        assertTrue(good.lightReturn > shallow.lightReturn, "light good=${good.lightReturn} shallow=${shallow.lightReturn}")
    }

    @Test
    fun `a too deep pavilion is darker than a good one`() {
        val good = LightTracer.evaluate(simpleRound(pavilion = 43.0), quartz)
        val deep = LightTracer.evaluate(simpleRound(pavilion = 56.0), quartz)

        assertTrue(good.lightReturn > deep.lightReturn, "light good=${good.lightReturn} deep=${deep.lightReturn}")
    }

    @Test
    fun `shares are plausible for the reference brilliant`() {
        val result = LightTracer.evaluate(stone(load("02-rundbrillant.grcode")), quartz)

        assertTrue(result.lightReturn in 0.2..0.9, "light ${result.lightReturn}")
        assertTrue(result.leakage in 0.0..0.5, "leakage ${result.leakage}")
        assertTrue(result.headShadow in 0.0..0.5, "head ${result.headShadow}")
        // Glare plus everything that leaves the stone cannot exceed the light that came in.
        assertTrue(result.lightReturn + result.leakage + result.headShadow <= 1.0 + 1e-9)
    }

    @Test
    fun `an eightfold stone looks the same when tilted to different sides`() {
        val stone = stone(load("02-rundbrillant.grcode"))

        val east = LightTracer.evaluate(stone, quartz, LightSettings(raysAcross = 80, tilts = listOf(Tilt(10.0, 0.0))))
        val north = LightTracer.evaluate(stone, quartz, LightSettings(raysAcross = 80, tilts = listOf(Tilt(10.0, 90.0))))

        assertEquals(east.lightReturn, north.lightReturn, 0.02)
    }

    @Test
    fun `the light image is empty outside the stone and bounded inside`() {
        val image = LightTracer.image(stone(load("02-rundbrillant.grcode")), quartz, size = 60)

        assertTrue(image.brightness[0].isNaN(), "corner of the view is outside a round stone")
        val inside = image.brightness.filter { !it.isNaN() }
        assertTrue(inside.size > 60 * 60 / 2)
        assertTrue(inside.all { it in 0f..1f })
        val center = image.brightness[30 * 60 + 30]
        assertTrue(!center.isNaN())
    }

    @Test
    fun `fewer rays give nearly the same result`() {
        val stone = stone(load("02-rundbrillant.grcode"))

        val fine = LightTracer.evaluate(stone, quartz, LightSettings(raysAcross = 96))
        val fast = LightTracer.evaluate(stone, quartz, LightSettings.FAST)

        assertTrue(abs(fine.lightReturn - fast.lightReturn) < 0.02, "fine=${fine.lightReturn} fast=${fast.lightReturn}")
    }

    private fun simpleRound(pavilion: Double): OpticalStone =
        stone(compile(load("01-einfacher-rundschliff.grcode", raw = true).replace("angle 43.0", "angle $pavilion")))

    private fun load(
        name: String,
        raw: Boolean,
    ): String = File(directory, name).readText()

    private fun load(name: String): GemModel = compile(load(name, raw = true))

    private fun compile(text: String): GemModel {
        val result = GreencodeCompiler.compile(SourceFile("test.grcode", text))
        return result.gem ?: fail(result.diagnostics.joinToString { it.message })
    }

    private val directory = File(System.getProperty("greengemcut.referenceCuts") ?: fail("greengemcut.referenceCuts not set"))

    private fun stone(gem: GemModel): OpticalStone =
        OpticalStone(
            gem.facets.map { Plane(it.normal, it.normal dot it.vertices.first()) },
            gem.facets.flatMap { it.vertices },
        )
}
