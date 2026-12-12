package org.greengemcut.plugin.rough

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.geometry.Vec3
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.CutOptimizer
import org.greengemcut.optimizer.OptimizerSettings
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.rough.RoughFile
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.rough.VoxelGrid
import org.greengemcut.scan.ScanSheet
import java.nio.file.Files

class RoughActionsTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private fun visibleInProjectView(
        id: String,
        fileName: String,
        directory: Boolean = false,
    ): Boolean {
        val file =
            if (directory) {
                myFixture.tempDirFixture.findOrCreateDir(
                    fileName,
                )
            } else {
                myFixture.addFileToProject(fileName, "").virtualFile
            }
        val context =
            SimpleDataContext
                .builder()
                .add(CommonDataKeys.PROJECT, project)
                .add(CommonDataKeys.VIRTUAL_FILE, file)
                .build()
        val action = ActionManager.getInstance().getAction(id)
        val event =
            AnActionEvent.createEvent(
                context,
                action.templatePresentation.clone(),
                ActionPlaces.PROJECT_VIEW_POPUP,
                ActionUiKind.POPUP,
                null,
            )
        action.update(event)
        return event.presentation.isEnabledAndVisible
    }

    fun testActionsAreRegistered() {
        val manager = ActionManager.getInstance()
        for (id in listOf("GreenGemCut.PrintScanSheet", "GreenGemCut.ScanPhotos", "GreenGemCut.SuggestCut")) {
            val action = manager.getAction(id)
            assertNotNull(id, action)
            assertFalse(id, action.templatePresentation.text.isNullOrBlank())
        }
    }

    fun testProjectViewOffersTheFittingAction() {
        assertTrue(visibleInProjectView("GreenGemCut.SuggestCut", "stein.rough.json"))
        assertTrue(visibleInProjectView("GreenGemCut.SuggestCut", "scan.stl"))
        assertFalse(visibleInProjectView("GreenGemCut.SuggestCut", "notizen.txt"))
        assertTrue(visibleInProjectView("GreenGemCut.ScanPhotos", "fotos", directory = true))
        assertFalse(visibleInProjectView("GreenGemCut.ScanPhotos", "bild.jpg"))
    }

    fun testScriptNamesDoNotOverwrite() {
        val directory = Files.createTempDirectory("schliffe")
        val first = RoughFiles.newScript(directory, "Turmalin 01", "Einfacher Rundschliff")
        assertEquals("turmalin-01-einfacher-rundschliff.grcode", first.fileName.toString())
        Files.writeString(first, "")
        assertEquals(
            "turmalin-01-einfacher-rundschliff-2.grcode",
            RoughFiles.newScript(directory, "Turmalin 01", "Einfacher Rundschliff").fileName.toString(),
        )
        assertEquals(149.5, RoughFiles.number(" 149,5 "))
        assertNull(RoughFiles.number("viel"))
    }

    /** The libraries of the scan and the search load inside the IDE. */
    fun testScanAndSearchLibrariesWork() {
        assertTrue(String(ScanSheet.pdf(), Charsets.ISO_8859_1).startsWith("%PDF"))
        // A 12 x 12 x 9 mm block on the dop
        val grid = VoxelGrid(Vec3(-6.0, -6.0, 0.0), 0.2, 60, 60, 45)
        for (k in 0 until 45) {
            for (j in 0 until 60) grid.fillRow(0, 60, j, k)
        }
        val rough = RoughStone("Block", grid, RoughFrame.ON_DOP)
        val file = Files.createTempFile("block", ".${RoughFile.EXTENSION}")
        Files.writeString(file, RoughFile.write(rough))
        assertTrue(RoughFiles.isRoughName(file.fileName.toString()))
        val read = RoughFiles.read(file)
        val quartz = MaterialDatabase.builtIn.find("quartz")!!
        val result = CutOptimizer.optimize(read, OptimizerSettings(quartz, families = setOf(CutFamily.SIMPLE_ROUND)))
        assertTrue(result.suggestions.isNotEmpty())
        assertTrue(result.suggestions.first().caratWeight > 1.0)
    }
}
