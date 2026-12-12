package org.greengemcut.plugin.picture

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.viewer.GemPicture

class GemPictureUpdaterTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private val script =
        """
        greencode 0.1

        stone "Teststein" {
            material  quartz
            gear      96
            symmetry  8 mirror
            outline   round 10 mm
            girdle    0.2 mm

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

    fun testUpdateWritesPictureAndSecondRunWritesNothing() {
        val file = myFixture.addFileToProject("stein.grcode", script).virtualFile
        val updater = GemPictureUpdater.getInstance(project)

        assertTrue("first update writes the picture", updater.update(file))

        val picture = file.parent.findChild("stein.png")
        assertNotNull("picture exists next to the script", picture)
        assertEquals(GemPicture.sha256(script), GemPicture.sourceHash(picture!!.contentsToByteArray()))
        val stamp = picture.timeStamp

        assertFalse("second update without change writes nothing", updater.update(file))
        assertEquals("picture untouched", stamp, picture.timeStamp)
    }

    fun testUpdateWithBrokenScriptWritesNothing() {
        val file = myFixture.addFileToProject("kaputt.grcode", "kein g\u00fcltiges greencode").virtualFile
        assertFalse(GemPictureUpdater.getInstance(project).update(file))
        assertNull(file.parent.findChild("kaputt.png"))
    }

    fun testUpdateAfterScriptChangeRewritesPicture() {
        val file = myFixture.addFileToProject("stein.grcode", script).virtualFile
        val updater = GemPictureUpdater.getInstance(project)
        assertTrue(updater.update(file))
        val picture = file.parent.findChild("stein.png")!!

        val changed = script + "\n// Änderung\n"
        WriteAction.run<Throwable> { VfsUtil.saveText(file, changed) }
        assertTrue("changed script rewrites the picture", updater.update(file))
        assertEquals(GemPicture.sha256(changed), GemPicture.sourceHash(picture.contentsToByteArray()))
    }
}
