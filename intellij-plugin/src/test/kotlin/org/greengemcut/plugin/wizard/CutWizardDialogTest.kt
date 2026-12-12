package org.greengemcut.plugin.wizard

import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.plugin.PluginTestLocale

/** Builds the whole wizard once: every page is created when the dialog is, the photo page included. */
class CutWizardDialogTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    fun testTheWizardOpensForANewStone() {
        val dialog = CutWizardDialog(project, WizardAnswers(stoneName = "Neuer Stein", captureMethod = CaptureMethod.PHOTOS))
        try {
            assertEquals("Neuer Stein", dialog.answers.stoneName)
            assertEquals(CaptureMethod.PHOTOS, dialog.answers.captureMethod)
        } finally {
            Disposer.dispose(dialog.disposable)
        }
    }
}
