package org.greengemcut.plugin.emulator

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.GreencodeFileType
import org.greengemcut.plugin.emulator.TestScripts.ROUND
import org.greengemcut.plugin.emulator.TestScripts.lineStart

class GemEmulatorPanelTest : BasePlatformTestCase() {
    fun testGreencodeFilesHaveTheirOwnType() {
        assertSame(GreencodeFileType, FileTypeManager.getInstance().getFileTypeByFileName("rund.grcode"))
    }

    fun testShowsTheStoneOfTheOpenFile() {
        val panel = openRoundCut()

        val gem = panel.view.model
        assertNotNull("no stone shown", gem)
        assertEquals("Einfacher Rundschliff", gem!!.name)
        assertEquals(25, gem.facetCount)
        assertFalse(panel.view.outdated)
    }

    fun testKeepsTheLastGoodStoneWhileTheScriptHasErrors() {
        val panel = openRoundCut()
        val good = panel.view.model

        edit { it.replace("angle 43.0", "angle 430.0") }
        compiled(panel)

        assertSame(good, panel.view.model)
        assertTrue("stone should be marked as outdated", panel.view.outdated)

        edit { it.replace("angle 430.0", "angle 41.0") }
        compiled(panel)

        assertNotSame(good, panel.view.model)
        assertFalse(panel.view.outdated)
    }

    fun testClickOnAFacetMovesTheCaretToItsLine() {
        val panel = openRoundCut()
        val gem = panel.view.model!!
        val pavilionFacet = gem.facets.indexOfFirst { it.name == "P1" }

        panel.facetClicked(pavilionFacet)

        assertEquals(pavilionFacet, panel.view.selection.facet)
        assertEquals("P1", panel.view.selection.group)
        assertEquals(lineStart(ROUND, "P1  angle"), lineStart(ROUND, ROUND.substring(myFixture.editor.caretModel.offset)))
    }

    fun testCaretOnAFacetLineHighlightsItsGroup() {
        val panel = openRoundCut()

        myFixture.editor.caretModel.moveToOffset(ROUND.indexOf("C1"))
        assertEquals("C1", panel.view.selection.group)

        myFixture.editor.caretModel.moveToOffset(ROUND.indexOf("material"))
        assertNull(panel.view.selection.group)
    }

    fun testFollowsTheSelectedGreencodeFile() {
        val panel = openRoundCut()
        val other = myFixture.addFileToProject("oval.grcode", ROUND.replace("Einfacher Rundschliff", "Zweiter Stein"))

        myFixture.openFileInEditor(other.virtualFile)
        compiled(panel)

        assertEquals(other.virtualFile, panel.trackedFile)
        assertEquals("Zweiter Stein", panel.view.model?.name)
    }

    fun testTestScriptCompilesWithoutProblems() {
        val result = GreencodeCompiler.compile(SourceFile("rund.grcode", ROUND))

        assertEquals(emptyList<Any>(), result.diagnostics)
    }

    private fun openRoundCut(): GemEmulatorPanel {
        myFixture.configureByText("rund.grcode", ROUND)
        val panel = GemEmulatorPanel(project, testRootDisposable)
        compiled(panel)
        return panel
    }

    private fun compiled(panel: GemEmulatorPanel) {
        panel.waitForCompilation()
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()
    }

    private fun edit(change: (String) -> String) {
        val document = myFixture.editor.document
        WriteCommandAction.runWriteCommandAction(project) { document.setText(change(document.text)) }
    }
}
