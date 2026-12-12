package org.greengemcut.optics

import org.greengemcut.geometry.Plane
import org.greengemcut.geometry.Vec3
import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The language files of gem-optics (ADR 0018): pair complete, English samples, no umlauts in the base file. */
class TextsTest {
    @AfterTest
    fun reset() = Texts.reset()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.optics.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/optics/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `stone messages follow the language`() {
        val threePlanes = listOf(Plane(Vec3(0.0, 0.0, 1.0), 1.0), Plane(Vec3(1.0, 0.0, 0.0), 1.0), Plane(Vec3(0.0, 1.0, 0.0), 1.0))
        val corners = listOf(Vec3.ZERO, Vec3(1.0, 0.0, 0.0))
        Texts.use(UiLanguage.ENGLISH)
        val en = assertFailsWith<IllegalArgumentException> { OpticalStone(threePlanes, corners) }
        assertEquals("A stone needs at least 4 facets", en.message)
        Texts.use(UiLanguage.GERMAN)
        val de = assertFailsWith<IllegalArgumentException> { OpticalStone(threePlanes, corners) }
        assertEquals("Ein Stein braucht mindestens 4 Facetten", de.message)
        Texts.use(UiLanguage.ENGLISH)
        val ri =
            assertFailsWith<IllegalArgumentException> {
                LightTracer.evaluate(
                    OpticalStone(
                        threePlanes + Plane(Vec3(-1.0, 0.0, 0.0), 1.0),
                        corners,
                    ),
                    1.0,
                )
            }
        assertEquals("Refractive index must be above 1", ri.message)
    }
}
