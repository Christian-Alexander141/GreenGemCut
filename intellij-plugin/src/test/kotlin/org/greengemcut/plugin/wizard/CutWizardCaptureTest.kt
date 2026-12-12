package org.greengemcut.plugin.wizard

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.geometry.Vec3
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.rough.VoxelGrid

class CutWizardCaptureTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
        CutWizardState.getInstance(project).loadState(CutWizardState.Data())
    }

    override fun tearDown() {
        try {
            CutWizardState.getInstance(project).loadState(CutWizardState.Data())
        } catch (error: Throwable) {
            addSuppressedException(error)
        } finally {
            super.tearDown()
        }
    }

    fun testModelMeasurementsComeFromTheRoughStone() {
        // A 12 x 12 x 9 mm block on the dop, as in RoughActionsTest.
        val grid = VoxelGrid(Vec3(-6.0, -6.0, 0.0), 0.2, 60, 60, 45)
        for (k in 0 until 45) {
            for (j in 0 until 60) grid.fillRow(0, 60, j, k)
        }
        val stone = RoughStone("Block", grid, RoughFrame.ON_DOP)

        val m = CutWizard.modelMeasurements(stone)
        assertNotNull(m)
        assertEquals(12.0, m!!.length, 0.001)
        assertEquals(12.0, m.width, 0.001)
        assertEquals(9.0, m.height, 0.001)

        val empty = RoughStone("Leer", VoxelGrid(Vec3(0.0, 0.0, 0.0), 0.2, 10, 10, 10), RoughFrame.ON_DOP)
        assertNull(CutWizard.modelMeasurements(empty))
    }

    fun testTheCaptureMethodIsRemembered() {
        val state = CutWizardState.getInstance(project)
        val entered = WizardAnswers(stoneName = "Probe", captureMethod = CaptureMethod.PHOTOS)

        state.cancelled(entered)

        assertEquals(CaptureMethod.PHOTOS, state.answers.captureMethod)
        assertEquals(entered, state.answers)
    }
}
