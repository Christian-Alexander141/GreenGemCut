package org.greengemcut.plugin.guide

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.plugin.emulator.TestScripts
import org.greengemcut.viewer.PrintableGuide

class PrintCuttingGuideActionTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private fun visibleInProjectView(
        id: String,
        fileName: String,
    ): Boolean {
        val file = myFixture.addFileToProject(fileName, "").virtualFile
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

    fun testActionIsRegistered() {
        val action = ActionManager.getInstance().getAction("GreenGemCut.PrintCuttingGuide")

        assertNotNull("action is not registered in plugin.xml", action)
        assertFalse("action text missing", action.templatePresentation.text.isNullOrBlank())
        assertFalse("action description missing", action.templatePresentation.description.isNullOrBlank())
    }

    fun testVisibleOnlyForGreencodeFiles() {
        assertTrue(visibleInProjectView("GreenGemCut.PrintCuttingGuide", "stein.grcode"))
        assertFalse(visibleInProjectView("GreenGemCut.PrintCuttingGuide", "notizen.txt"))
    }

    fun testRenderProducesThePrintablePage() {
        val outcome = PrintableGuide.render(GreencodeCompiler.compile(SourceFile("stein.grcode", TestScripts.ROUND)))

        assertTrue("expected a page, got $outcome", outcome is PrintableGuide.Outcome.Page)
        val html = (outcome as PrintableGuide.Outcome.Page).html
        assertTrue("facet table missing", html.contains("<table"))
        assertTrue("overview image missing", html.contains("data:image/png;base64,"))
        assertTrue("guide row missing", html.contains("43,00°") && html.contains("bis zur Mitte"))
        assertFalse("no JavaScript allowed", html.contains("<script"))
        assertFalse("no network URLs allowed", html.contains("http://") || html.contains("https://"))
    }

    fun testRenderReportsTheFirstErrorWithCode() {
        val broken = TestScripts.ROUND.replace("P1  angle 43.0  index 96  center", "P1  angle 43.0  index 96  meet G1, X")
        val outcome = PrintableGuide.render(GreencodeCompiler.compile(SourceFile("stein.grcode", broken)))

        assertTrue("expected a failure, got $outcome", outcome is PrintableGuide.Outcome.Failed)
        val message = (outcome as PrintableGuide.Outcome.Failed).message
        assertTrue("message contains the diagnostic code: $message", message.contains("GC-"))
    }

    fun testFailureTextEscapesHtmlInTheMessage() {
        // No "greencode 0.1" header: GC-E004 says the file must start with 'greencode <version>' …
        val broken = TestScripts.ROUND.replace("greencode 0.1\n", "")
        val outcome = PrintableGuide.render(GreencodeCompiler.compile(SourceFile("stein.grcode", broken)))
        assertTrue("expected a failure, got $outcome", outcome is PrintableGuide.Outcome.Failed)

        // Notification contents are HTML: "<version>" must be escaped, not swallowed as a tag.
        val text = failureText((outcome as PrintableGuide.Outcome.Failed).message)
        assertTrue("message contains GC-E004: $text", text.contains("GC-E004"))
        assertTrue("escaped as &lt;version&gt;: $text", text.contains("&lt;version&gt;"))
        assertFalse("no raw <version> tag: $text", text.contains("<version>"))
    }
}
