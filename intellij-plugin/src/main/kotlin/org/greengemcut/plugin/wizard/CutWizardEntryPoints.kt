package org.greengemcut.plugin.wizard

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.module.Module
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.startup.ProjectActivity
import com.intellij.openapi.util.text.HtmlChunk
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.platform.DirectoryProjectGeneratorBase
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBLabel
import com.intellij.ui.content.ContentFactory
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.plugin.GreenGemCutIcons
import javax.swing.Icon
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel

/** File › Schliff-Assistent: starts the wizard again, with the answers of the last run. */
class StartCutWizardAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = e.project != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        CutWizard.start(e.project ?: return)
    }
}

/** Opens the wizard in a new, still empty project. */
class CutWizardStartup : ProjectActivity {
    override suspend fun execute(project: Project) {
        val application = ApplicationManager.getApplication()
        if (application.isUnitTestMode || application.isHeadlessEnvironment) return
        if (CutWizard.shouldStartAutomatically(project)) CutWizard.startWhenOpened(project)
    }
}

/** "Greencode-Projekt" in the New Project dialog: an empty folder in which the wizard starts right away. */
class GreencodeProjectGenerator : DirectoryProjectGeneratorBase<Any>() {
    override fun getName(): String = message("wizard.project.name")

    override fun getDescription(): String = message("wizard.project.description")

    override fun getLogo(): Icon = GreenGemCutIcons.GREENCODE_FILE

    override fun generateProject(
        project: Project,
        baseDir: VirtualFile,
        settings: Any,
        module: Module,
    ) {
        CutWizard.startWhenOpened(project)
    }
}

/** Tool window on the left: starts the wizard and shows what it created last. */
class CutWizardToolWindowFactory :
    ToolWindowFactory,
    DumbAware {
    override fun createToolWindowContent(
        project: Project,
        toolWindow: ToolWindow,
    ) {
        val panel = CutWizardPanel(project, toolWindow.disposable)
        toolWindow.contentManager.addContent(ContentFactory.getInstance().createContent(panel.component, null, false))
    }
}

internal class CutWizardPanel(
    private val project: Project,
    parent: Disposable,
) {
    private val status = JBLabel().apply { setCopyable(true) }
    private val openLast = ActionLink(message("wizard.toolwindow.open")) { openLastScript() }

    val component: JComponent =
        FormBuilder
            .createFormBuilder()
            .addComponent(JBLabel(message("wizard.toolwindow.heading")).apply { font = JBUI.Fonts.label().asBold() })
            .addComponent(
                JBLabel(html(message("wizard.toolwindow.description"))).apply {
                    componentStyle = UIUtil.ComponentStyle.SMALL
                    fontColor = UIUtil.FontColor.BRIGHTER
                },
            ).addVerticalGap(8)
            .addComponent(JButton(message("wizard.toolwindow.start")).apply { addActionListener { CutWizard.start(project) } })
            .addVerticalGap(12)
            .addComponent(status)
            .addComponent(openLast)
            .addComponentFillVertically(JPanel(), 0)
            .panel
            .apply { border = JBUI.Borders.empty(10) }

    init {
        refresh()
        CutWizardState.getInstance(project).addListener(parent) { refresh() }
    }

    /** Text about the last result, for tests. */
    internal val statusText: String get() = status.text

    internal fun refresh() {
        val state = CutWizardState.getInstance(project).state
        val summary = state.lastSummary
        status.text =
            html(
                if (summary ==
                    null
                ) {
                    message("wizard.toolwindow.none")
                } else {
                    message("wizard.toolwindow.last", HtmlChunk.text(summary).toString())
                },
            )
        openLast.isVisible = state.lastScript != null
        openLast.text = message("wizard.toolwindow.open", state.lastScript.orEmpty())
    }

    private fun openLastScript() {
        val path = CutWizardState.getInstance(project).state.lastScript ?: return
        project.guessProjectDir()?.findFileByRelativePath(path)?.let { FileEditorManager.getInstance(project).openFile(it, true) }
    }

    private fun html(text: String) = "<html><body style='width: ${JBUI.scale(220)}px'>$text</body></html>"
}
