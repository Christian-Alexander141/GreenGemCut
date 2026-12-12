package org.greengemcut.plugin.gemcad

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.PluginTestLocale

class ImportGemCadActionTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    /** A small hand-written GemCad file: wrapped a-line, digit name, header line. */
    private val asc =
        """
        GemCad 5.0
        g 96
        y 8 y
        I 1.544
        H CLI-Stein
        a 90.0 5.0 96 n G1 6 12 18 24 30 36 42 48
          54 60 66 72 78 84 90
        a -43.0 3.41 96 n P1 12 24 36 48 60 72 84
        a -44.5 3.49 3 n 1 15 27 39 51 63 75 87 93 81 69 57 45 33 21 9
        a 37.0 3.17 96 n C1 12 24 36 48 60 72 84
          6 18 30 42 54 66 78 90
        a 0.0 1.7 96 n T
        """.trimIndent()

    private fun updateWith(
        place: String,
        fileName: String?,
    ): Boolean {
        val context =
            SimpleDataContext
                .builder()
                .add(CommonDataKeys.PROJECT, project)
                .apply { fileName?.let { add(CommonDataKeys.VIRTUAL_FILE, myFixture.addFileToProject(it, "").virtualFile) } }
                .build()
        val action = ActionManager.getInstance().getAction("GreenGemCut.ImportGemCad")
        val event =
            AnActionEvent.createEvent(
                context,
                action.templatePresentation.clone(),
                place,
                ActionUiKind.POPUP,
                null,
            )
        action.update(event)
        return event.presentation.isEnabledAndVisible
    }

    fun testActionIsRegistered() {
        val action = ActionManager.getInstance().getAction("GreenGemCut.ImportGemCad")

        assertNotNull("action is not registered in plugin.xml", action)
        assertFalse("action text missing", action.templatePresentation.text.isNullOrBlank())
        assertFalse("action description missing", action.templatePresentation.description.isNullOrBlank())
    }

    fun testVisibleOnlyForAscFilesInProjectView() {
        assertTrue(updateWith(ActionPlaces.PROJECT_VIEW_POPUP, "stein.asc"))
        assertFalse(updateWith(ActionPlaces.PROJECT_VIEW_POPUP, "stein.grcode"))
        assertFalse(updateWith(ActionPlaces.PROJECT_VIEW_POPUP, "notizen.txt"))
    }

    fun testVisibleInFileMenuWithoutSelection() {
        assertTrue(updateWith(ActionPlaces.MAIN_MENU, null))
    }

    fun testImportWritesCompilableGrcodeAndOpensIt() {
        val ascFile = myFixture.addFileToProject("stein.asc", asc).virtualFile

        val result = ImportGemCadAction.convert(ascFile.contentsToByteArray(), ascFile.name, ImportGemCadAction.DEFAULT_WIDTH)

        val error = result.report.firstOrNull { it.severity == Severity.ERROR }
        assertTrue("import errors: ${result.report}", error == null)
        val written = ImportGemCadAction.writeAndOpen(project, ascFile, result, overwrite = false)

        assertNotNull("no .grcode written", written)
        assertEquals("stein.grcode", written!!.name)
        assertSame(ascFile.parent, written.parent)
        val greencode = String(written.contentsToByteArray())
        val compiled = GreencodeCompiler.compile(SourceFile(written.name, greencode))
        assertFalse("imported script has errors: ${compiled.diagnostics}", compiled.hasErrors)
        assertTrue(
            "imported file is not open in the editor",
            FileEditorManager.getInstance(project).openFiles.any { it == written },
        )
    }

    fun testWriteAndOpenDoesNotOverwriteWithoutFlag() {
        val ascFile = myFixture.addFileToProject("stein.asc", asc).virtualFile
        val result = ImportGemCadAction.convert(ascFile.contentsToByteArray(), ascFile.name, ImportGemCadAction.DEFAULT_WIDTH)
        val first = ImportGemCadAction.writeAndOpen(project, ascFile, result, overwrite = false)
        assertNotNull(first)
        val textBefore = String(first!!.contentsToByteArray())

        val second = ImportGemCadAction.writeAndOpen(project, ascFile, result, overwrite = false)

        assertNull("existing .grcode must not be overwritten without the flag", second)
        assertEquals(textBefore, String(first.contentsToByteArray()))

        val forced = ImportGemCadAction.writeAndOpen(project, ascFile, result, overwrite = true)
        assertNotNull(forced)
    }

    fun testConvertReportsErrorsForABrokenFile() {
        val result = ImportGemCadAction.convert("GemCad 5.0\ng 96\n".toByteArray(), "kaputt.asc", ImportGemCadAction.DEFAULT_WIDTH)

        assertNull(result.greencode)
        assertTrue(result.report.toString(), result.report.any { it.severity == Severity.ERROR })
    }

    fun testWidthAcceptsDecimalPointAndComma() {
        assertEquals(8.5, ImportGemCadAction.parseWidth("8.5"))
        assertEquals(8.5, ImportGemCadAction.parseWidth(" 8,5 "))
        assertNull(ImportGemCadAction.parseWidth("0"))
        assertNull(ImportGemCadAction.parseWidth("-3"))
        assertNull(ImportGemCadAction.parseWidth("zehn"))
    }
}
