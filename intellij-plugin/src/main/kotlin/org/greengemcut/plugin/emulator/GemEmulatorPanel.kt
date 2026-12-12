package org.greengemcut.plugin.emulator

import com.intellij.icons.AllIcons
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.Separator
import com.intellij.openapi.actionSystem.ToggleAction
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.ColorUtil
import com.intellij.ui.JBColor
import com.intellij.ui.OnePixelSplitter
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.util.Alarm
import com.intellij.util.ui.ColorIcon
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import org.greengemcut.compiler.CompilationResult
import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.plugin.GreencodeFileType
import org.greengemcut.texts.Texts
import org.greengemcut.viewer.Camera
import org.greengemcut.viewer.GemColor
import org.greengemcut.viewer.GemSelection
import org.greengemcut.viewer.GemStyle
import org.greengemcut.viewer.GemView
import org.greengemcut.viewer.StandardView
import org.jetbrains.annotations.TestOnly
import org.jetbrains.annotations.VisibleForTesting
import java.awt.BorderLayout
import java.util.concurrent.TimeUnit
import javax.swing.JPanel
import javax.swing.SwingConstants

/**
 * Content of the tool window "Edelstein": follows the Greencode file selected in the editor, compiles it in the
 * background after every change and shows the stone, its measurements and the selected facet.
 *
 * A click on a facet moves the caret to the line that declares its group; moving the caret onto a facet line
 * highlights that group in the view. While the script has errors, the last good stone stays visible, faded.
 */
internal class GemEmulatorPanel(
    private val project: Project,
    parentDisposable: Disposable,
) : SimpleToolWindowPanel(true, true),
    Disposable {
    @VisibleForTesting
    internal val view = GemView()
    private val status = JBLabel()
    private val info = JBLabel()
    private val alarm = Alarm(Alarm.ThreadToUse.POOLED_THREAD, this)

    private var file: VirtualFile? = null
    private var document: Document? = null
    private var declarations = FacetDeclarations.EMPTY
    private var gem: GemModel? = null

    /** Counts compile requests, so that a late result of an older text is dropped. Accessed on the EDT only. */
    private var generation = 0
    private var disposed = false

    init {
        Disposer.register(parentDisposable, this)

        view.background = JBColor.lazy { EditorColorsManager.getInstance().globalScheme.defaultBackground }
        view.foreground = UIUtil.getContextHelpForeground()
        view.addFacetClickListener(::facetClicked)

        status.border = JBUI.Borders.empty(4, 8)
        val hint = JBLabel(message("emulator.hint"), SwingConstants.CENTER)
        hint.foreground = UIUtil.getContextHelpForeground()
        hint.font = JBUI.Fonts.smallFont()
        hint.border = JBUI.Borders.empty(2, 8, 4, 8)

        val viewPanel = JPanel(BorderLayout())
        viewPanel.add(status, BorderLayout.NORTH)
        viewPanel.add(view, BorderLayout.CENTER)
        viewPanel.add(hint, BorderLayout.SOUTH)

        info.border = JBUI.Borders.empty(6, 8)
        info.setCopyable(true)

        val splitter = OnePixelSplitter(true, 0.64f)
        splitter.firstComponent = viewPanel
        // A copyable label ignores its vertical alignment; the panel keeps the text at the top.
        val infoPanel = JPanel(BorderLayout()).apply { add(info, BorderLayout.NORTH) }
        splitter.secondComponent = JBScrollPane(infoPanel).apply { border = JBUI.Borders.empty() }
        setContent(splitter)
        toolbar = createToolbar()

        reset()
        listenToEditors()
        val manager = FileEditorManager.getInstance(project)
        track(
            manager.selectedFiles.firstOrNull(GreencodeFileType::isGreencode)
                ?: manager.openFiles.firstOrNull(GreencodeFileType::isGreencode),
        )
    }

    override fun dispose() {
        disposed = true
    }

    /** The file whose stone is shown. */
    internal val trackedFile: VirtualFile? get() = file

    /** Waits until pending compilations have run; their results still need the EDT queue to be dispatched. */
    @TestOnly
    internal fun waitForCompilation() {
        alarm.waitForAllExecuted(COMPILE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    // --- following the editor -------------------------------------------------------------------------------

    private fun listenToEditors() {
        project.messageBus.connect(this).subscribe(
            FileEditorManagerListener.FILE_EDITOR_MANAGER,
            object : FileEditorManagerListener {
                override fun selectionChanged(event: FileEditorManagerEvent) {
                    track(event.newFile)
                }

                override fun fileClosed(
                    source: FileEditorManager,
                    closed: VirtualFile,
                ) {
                    if (closed == file) {
                        reset()
                        track(source.openFiles.firstOrNull(GreencodeFileType::isGreencode))
                    }
                }
            },
        )
        val multicaster = EditorFactory.getInstance().eventMulticaster
        multicaster.addDocumentListener(
            object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) {
                    if (event.document === document) compileLater(DELAY_AFTER_TYPING_MS)
                }
            },
            this,
        )
        multicaster.addCaretListener(
            object : CaretListener {
                override fun caretPositionChanged(event: CaretEvent) {
                    if (event.editor.document === document) caretMoved(event.editor.caretModel.offset)
                }
            },
            this,
        )
    }

    /** Switches to [newFile] if it is a Greencode file; other files leave the current stone in place. */
    private fun track(newFile: VirtualFile?) {
        if (newFile == null || !GreencodeFileType.isGreencode(newFile) || newFile == file) return
        reset()
        file = newFile
        document = ReadAction.compute<Document?, RuntimeException> { FileDocumentManager.getInstance().getDocument(newFile) }
        view.placeholder = ""
        status.text = newFile.name
        compileLater(0)
    }

    /** Back to the empty state: no file, no stone. */
    private fun reset() {
        generation++
        alarm.cancelAllRequests()
        file = null
        document = null
        gem = null
        declarations = FacetDeclarations.EMPTY
        view.model = null
        view.outdated = false
        view.selection = GemSelection.NONE
        view.camera = Camera()
        view.placeholder = message("emulator.placeholder.noFile")
        status.icon = null
        status.text = ""
        status.toolTipText = null
        info.text = ""
    }

    /** Compiles the current text on a background thread; the newest request wins. */
    private fun compileLater(delayMillis: Long) {
        val document = document ?: return
        val name = file?.name ?: return
        val text = ReadAction.compute<String, RuntimeException> { document.immutableCharSequence.toString() }
        val requested = ++generation
        alarm.cancelAllRequests()
        alarm.addRequest(
            {
                val result = GreencodeCompiler.compile(SourceFile(name, text))
                val declarations = FacetDeclarations.of(text)
                ApplicationManager.getApplication().invokeLater(
                    { if (!disposed && requested == generation) showResult(result, declarations) },
                    ModalityState.any(),
                )
            },
            delayMillis,
        )
    }

    private fun showResult(
        result: CompilationResult,
        newDeclarations: FacetDeclarations,
    ) {
        declarations = newDeclarations
        val newGem = result.gem
        if (newGem != null) {
            // Facet numbers change with the stone; keep only the highlighted group.
            if (gem != null && newGem != gem) view.selection = GemSelection(group = view.selection.group)
            gem = newGem
            view.model = newGem
            view.outdated = false
        } else {
            view.outdated = gem != null
            if (gem == null) {
                view.model = null
                view.placeholder = message("emulator.placeholder.errors")
            }
        }
        showStatus(result)
        showInfo()
    }

    // --- selection --------------------------------------------------------------------------------------------

    @VisibleForTesting
    internal fun facetClicked(index: Int?) {
        val gem = gem ?: return
        if (index == null) {
            view.selection = GemSelection.NONE
            showInfo()
            return
        }
        val name = gem.facets[index].name
        view.selection = GemSelection(facet = index, group = name)
        showInfo()
        val span = declarations.spanOf(name) ?: return
        val file = file ?: return
        // Moves the caret without taking the focus from the tool window; the caret listener keeps the selection.
        OpenFileDescriptor(project, file, span.start).navigate(false)
    }

    private fun caretMoved(offset: Int) {
        val name = declarations.nameAt(offset)
        val current = view.selection
        if (name == current.group) return
        val keptFacet = current.facet?.takeIf { gem?.facets?.getOrNull(it)?.name == name }
        view.selection = GemSelection(facet = keptFacet, group = name)
        showInfo()
    }

    // --- texts ------------------------------------------------------------------------------------------------

    private fun showStatus(result: CompilationResult) {
        val firstError = result.diagnostics.firstOrNull { it.severity == Severity.ERROR }
        val warnings = result.diagnostics.count { it.severity == Severity.WARNING }
        when {
            firstError != null -> {
                val line = firstError.span?.let { result.source.position(it.start).line }
                val text =
                    if (line != null) {
                        message("emulator.status.error", line.toString(), firstError.message)
                    } else {
                        message("emulator.status.errorNoLine", firstError.message)
                    }
                status.icon = AllIcons.General.Error
                status.text = if (gem != null) "$text ${message("emulator.status.outdated")}" else text
            }

            warnings > 0 -> {
                status.icon = AllIcons.General.Warning
                status.text = message("emulator.status.warnings", warnings)
            }

            else -> {
                status.icon = AllIcons.General.InspectionsOK
                status.text = message("emulator.status.ok")
            }
        }
        status.toolTipText = status.text
    }

    private fun showInfo() {
        val gem = gem
        if (gem == null) {
            info.text = ""
            return
        }
        info.text = GemInfo.html(gem, view.selection.facet, ColorUtil.toHtmlColor(UIUtil.getContextHelpForeground()))
    }

    // --- toolbar ----------------------------------------------------------------------------------------------

    private fun createToolbar(): JPanel {
        val group = DefaultActionGroup()
        StandardView.entries.forEach { group.add(ViewAction(it)) }
        group.add(RealisticAction())
        group.add(Separator.getInstance())
        val colors = ColorGroup()
        colors.add(ScriptColorAction())
        colors.add(Separator.getInstance())
        GemColor.entries.forEach { colors.add(ColorAction(it)) }
        group.add(colors)
        group.add(SeeThroughAction())
        group.add(EdgesAction())

        val toolbar = ActionManager.getInstance().createActionToolbar(TOOLBAR_PLACE, group, true)
        toolbar.targetComponent = this
        return JPanel(BorderLayout()).apply { add(toolbar.component, BorderLayout.CENTER) }
    }

    private abstract class PanelToggleAction(
        text: () -> String,
    ) : ToggleAction(text),
        DumbAware {
        override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT
    }

    private inner class ViewAction(
        private val standardView: StandardView,
    ) : PanelToggleAction({ standardView.label(Texts.language) }) {
        init {
            templatePresentation.description = message("emulator.action.view.description", standardView.label(Texts.language))
            templatePresentation.putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true)
        }

        override fun isSelected(e: AnActionEvent): Boolean = view.camera.standardView == standardView

        override fun setSelected(
            e: AnActionEvent,
            state: Boolean,
        ) {
            view.camera = Camera.of(standardView, view.camera.zoom)
        }
    }

    /** Shows the stone ray traced, as it will look when cut. */
    private inner class RealisticAction : PanelToggleAction({ message("emulator.action.realistic") }) {
        init {
            templatePresentation.description = message("emulator.action.realistic.description")
            templatePresentation.putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true)
        }

        override fun isSelected(e: AnActionEvent): Boolean = view.realistic

        override fun setSelected(
            e: AnActionEvent,
            state: Boolean,
        ) {
            view.realistic = state
        }
    }

    /** The colour menu; its icon shows the colour the stone is shown in. */
    private inner class ColorGroup :
        DefaultActionGroup({ message("emulator.action.color") }, true),
        DumbAware {
        init {
            // The toolbar needs an icon before the first update, or it shows a placeholder.
            templatePresentation.icon = ColorIcon(ICON_SIZE, view.style.bodyColor(view.model))
        }

        override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

        override fun update(e: AnActionEvent) {
            e.presentation.icon = ColorIcon(ICON_SIZE, view.style.bodyColor(view.model))
        }
    }

    /** The colour of the script (`color`), else that of the variety or material. */
    private inner class ScriptColorAction : PanelToggleAction({ message("emulator.action.color.script") }) {
        override fun update(e: AnActionEvent) {
            super.update(e)
            val own = gem?.bodyColor
            e.presentation.text =
                if (own ==
                    null
                ) {
                    message("emulator.action.color.script")
                } else {
                    message("emulator.action.color.scriptNamed", own.label(Texts.language))
                }
            e.presentation.icon = ColorIcon(ICON_SIZE, GemStyle().bodyColor(gem))
        }

        override fun isSelected(e: AnActionEvent): Boolean = view.style.color == null

        override fun setSelected(
            e: AnActionEvent,
            state: Boolean,
        ) {
            view.style = view.style.copy(color = null)
        }
    }

    private inner class ColorAction(
        private val color: GemColor,
    ) : PanelToggleAction({ color.label(Texts.language) }) {
        init {
            templatePresentation.icon = ColorIcon(ICON_SIZE, color.color)
        }

        override fun isSelected(e: AnActionEvent): Boolean = view.style.color == color

        override fun setSelected(
            e: AnActionEvent,
            state: Boolean,
        ) {
            view.style = view.style.copy(color = color)
        }
    }

    private inner class SeeThroughAction : PanelToggleAction({ message("emulator.action.seeThrough") }) {
        init {
            templatePresentation.description = message("emulator.action.seeThrough.description")
            templatePresentation.putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true)
        }

        override fun update(e: AnActionEvent) {
            super.update(e)
            // The realistic view always shows the stone as it is; see-through and edges only apply to the drawing.
            e.presentation.isEnabled = !view.realistic
        }

        override fun isSelected(e: AnActionEvent): Boolean = view.style.seeThrough

        override fun setSelected(
            e: AnActionEvent,
            state: Boolean,
        ) {
            view.style = view.style.copy(seeThrough = state)
        }
    }

    private inner class EdgesAction : PanelToggleAction({ message("emulator.action.edges") }) {
        init {
            templatePresentation.description = message("emulator.action.edges.description")
            templatePresentation.putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true)
        }

        override fun update(e: AnActionEvent) {
            super.update(e)
            e.presentation.isEnabled = !view.realistic
        }

        override fun isSelected(e: AnActionEvent): Boolean = view.style.edges

        override fun setSelected(
            e: AnActionEvent,
            state: Boolean,
        ) {
            view.style = view.style.copy(edges = state)
        }
    }

    private companion object {
        const val DELAY_AFTER_TYPING_MS = 250L
        const val COMPILE_TIMEOUT_SECONDS = 20L
        const val ICON_SIZE = 12
        const val TOOLBAR_PLACE = "GreenGemCut.Emulator"
    }
}
