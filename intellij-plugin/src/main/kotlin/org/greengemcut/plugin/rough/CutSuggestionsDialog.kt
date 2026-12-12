package org.greengemcut.plugin.rough

import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.JBSplitter
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import org.greengemcut.optimizer.CutSuggestion
import org.greengemcut.optimizer.OptimizerResult
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.texts.Texts
import org.greengemcut.viewer.GemView
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.event.ActionEvent
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.AbstractAction
import javax.swing.Action
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.ListSelectionModel
import javax.swing.table.AbstractTableModel

/**
 * The cuts found for a rough stone: a list ordered by light return with the recommended cut first, a 3D preview
 * and how to place the stone on the dop. Saves the chosen cut as a Greencode script next to the rough stone.
 */
internal class CutSuggestionsDialog(
    private val project: Project,
    private val result: OptimizerResult,
    private val directory: Path,
) : DialogWrapper(project) {
    private val suggestions = result.suggestions
    private val table = JBTable(SuggestionTable(suggestions))
    private val view =
        GemView().apply {
            preferredSize = Dimension(JBUI.scale(360), JBUI.scale(320))
        }
    private val details =
        JBLabel().apply {
            verticalAlignment = JBLabel.TOP
            border = JBUI.Borders.empty(8)
            setCopyable(true)
        }

    init {
        title =
            message(
                "suggestions.title",
                result.rough.name,
                RoughFiles.format(result.roughCarats, 2),
                result.material.displayName(Texts.language),
            )
        setOKButtonText(message("suggestions.save"))
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        table.selectionModel.addListSelectionListener { if (!it.valueIsAdjusting) show(selected) }
        table.columnModel.getColumn(0).maxWidth = JBUI.scale(24)
        init()
        if (suggestions.isNotEmpty()) table.setRowSelectionInterval(0, 0)
    }

    private val selected: CutSuggestion? get() = table.selectedRow.takeIf { it >= 0 }?.let { suggestions[table.convertRowIndexToModel(it)] }

    private fun show(suggestion: CutSuggestion?) {
        view.model = suggestion?.gem
        if (suggestion == null) {
            details.text = ""
            return
        }
        val values = suggestion.values.entries.joinToString(" · ") { (id, value) -> "$id ${RoughFiles.format(value, 1)}" }
        val lines =
            buildList {
                add("<b>${suggestion.family.label(Texts.language)}</b>")
                add(values)
                add(
                    message(
                        "suggestions.light",
                        RoughFiles.format(suggestion.light.lightReturn * 100, 1),
                        RoughFiles.format(suggestion.light.leakage * 100, 1),
                    ),
                )
                addAll(suggestion.placement)
            }
        details.text = "<html>${lines.joinToString("<br>")}</html>"
    }

    override fun createCenterPanel(): JComponent {
        val list =
            JPanel(BorderLayout()).apply {
                add(JBScrollPane(table), BorderLayout.CENTER)
                val notes = result.notes + message("suggestions.legend")
                add(
                    JBLabel("<html>${notes.joinToString("<br>")}</html>").apply {
                        componentStyle = UIUtil.ComponentStyle.SMALL
                        fontColor = UIUtil.FontColor.BRIGHTER
                        border = JBUI.Borders.empty(6, 2)
                    },
                    BorderLayout.SOUTH,
                )
            }
        val preview =
            JPanel(BorderLayout()).apply {
                add(view, BorderLayout.CENTER)
                add(details, BorderLayout.SOUTH)
            }
        return JBSplitter(false, 0.5f).apply {
            firstComponent = list
            secondComponent = preview
            preferredSize = Dimension(JBUI.scale(860), JBUI.scale(520))
        }
    }

    override fun createLeftSideActions(): Array<Action> =
        arrayOf(
            object : AbstractAction(message("suggestions.saveAll")) {
                override fun actionPerformed(e: ActionEvent) {
                    if (save(suggestions)) close(OK_EXIT_CODE)
                }
            },
        )

    override fun doOKAction() {
        val suggestion = selected ?: return
        if (save(listOf(suggestion))) super.doOKAction()
    }

    /** Writes the scripts next to the rough stone and opens the first one. */
    private fun save(chosen: List<CutSuggestion>): Boolean {
        val written = ArrayList<Path>()
        try {
            Files.createDirectories(directory)
            for (suggestion in chosen) {
                val file = RoughFiles.newScript(directory, result.rough.name, suggestion.family.label(Texts.language))
                Files.writeString(file, suggestion.script)
                written.add(file)
            }
        } catch (e: IOException) {
            Messages.showErrorDialog(project, message("suggestions.saveFailed", e.message ?: ""), message("suggestions.saveFailed.title"))
            return false
        }
        val files = written.mapNotNull { LocalFileSystem.getInstance().refreshAndFindFileByNioFile(it) }
        files.firstOrNull()?.let { FileEditorManager.getInstance(project).openFile(it, true) }
        return true
    }

    private class SuggestionTable(
        private val suggestions: List<CutSuggestion>,
    ) : AbstractTableModel() {
        private val columns =
            listOf(
                "",
                message("suggestions.column.cut"),
                message("suggestions.column.light"),
                message("suggestions.column.weight"),
                message("suggestions.column.yield"),
                message("suggestions.column.width"),
            )

        override fun getRowCount() = suggestions.size

        override fun getColumnCount() = columns.size

        override fun getColumnName(column: Int) = columns[column]

        override fun getValueAt(
            row: Int,
            column: Int,
        ): Any {
            val s = suggestions[row]
            return when (column) {
                0 -> if (s.recommended) "→" else ""
                1 -> s.family.label(Texts.language)
                2 -> "${RoughFiles.format(s.light.lightReturn * 100, 1)} %"
                3 -> "${RoughFiles.format(s.caratWeight, 2)} ct"
                4 -> "${RoughFiles.format(s.yield * 100, 1)} %"
                else -> "${RoughFiles.format(s.width, 2)} mm"
            }
        }
    }
}
