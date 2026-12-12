package org.greengemcut.plugin.emulator

import com.intellij.openapi.actionSystem.ToggleAction
import com.intellij.openapi.actionSystem.impl.ActionToolbarImpl
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ui.UIUtil
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.materials.Hue
import org.greengemcut.plugin.GreencodeFileType
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.plugin.emulator.TestScripts.ROUND
import org.greengemcut.plugin.emulator.TestScripts.lineStart
import java.awt.Color

class GemEmulatorPanelTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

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

    fun testRealisticSwitchSitsBesideTheViewsAndTheColourFollowsTheScript() {
        myFixture.configureByText("amethyst.grcode", ROUND.replace("material  quartz", "material  amethyst"))
        val panel = GemEmulatorPanel(project, testRootDisposable)
        compiled(panel)
        val toolbar = UIUtil.findComponentsOfType(panel, ActionToolbarImpl::class.java).single()
        val actions = toolbar.actionGroup.getChildren(null).toList()
        val texts = actions.map { it.templatePresentation.text }

        assertEquals(listOf("Krone", "Pavillon", "Seite", "Perspektive", "Realistisch"), texts.take(5))
        val realistic = actions[4] as ToggleAction
        realistic.setSelected(TestActionEvent.createTestEvent(), true)
        assertTrue(panel.view.realistic)

        // Without a colour of its own the stone shows the typical colour of its variety.
        assertNull(panel.view.style.color)
        assertEquals(Color(Hue.VIOLET.rgb), panel.view.style.bodyColor(panel.view.model))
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
