package org.greengemcut.plugin.rough

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.UIUtil
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.scan.ScanSettings
import org.greengemcut.scan.ScanSheet
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.JComponent

/** Asks for the folder with the photos and the few things the scan needs to know. */
internal class ScanPhotosDialog(
    project: Project,
    folder: Path?,
) : DialogWrapper(project) {
    private val folderField =
        TextFieldWithBrowseButton().apply {
            addBrowseFolderListener(project, FileChooserDescriptorFactory.singleDir().withTitle(message("scan.dialog.folder.title")))
            text = folder?.toString() ?: ""
        }
    private val nameField = JBTextField(folder?.fileName?.toString() ?: "")
    private val lineField = JBTextField(RoughFiles.format(ScanSheet.CHECK_LINE_LENGTH, 1))
    private val dopField = JBTextField()
    private val waxField = JBTextField(RoughFiles.format(ScanSettings.DEFAULT_WAX_LIMIT, 1))

    init {
        title = message("scan.dialog.title")
        setOKButtonText(message("scan.dialog.ok"))
        init()
    }

    val folder: Path get() = Path.of(folderField.text.trim())

    val settings: ScanSettings
        get() =
            ScanSettings(
                name = nameField.text.trim().ifEmpty { folder.fileName?.toString() ?: "Rohstein" },
                checkLineLength = RoughFiles.number(lineField.text) ?: ScanSheet.CHECK_LINE_LENGTH,
                dopDiameter = RoughFiles.number(dopField.text),
                waxLimit = RoughFiles.number(waxField.text) ?: ScanSettings.DEFAULT_WAX_LIMIT,
            )

    override fun createCenterPanel(): JComponent =
        FormBuilder
            .createFormBuilder()
            .addLabeledComponent(message("scan.dialog.folder"), folderField)
            .addTooltip(message("scan.dialog.folder.hint"))
            .addLabeledComponent(message("scan.dialog.name"), nameField)
            .addSeparator()
            .addLabeledComponent(message("scan.dialog.line"), lineField)
            .addTooltip(message("scan.dialog.line.hint"))
            .addLabeledComponent(message("scan.dialog.dop"), dopField)
            .addTooltip(message("scan.dialog.dop.hint"))
            .addLabeledComponent(message("scan.dialog.wax"), waxField)
            .addTooltip(message("scan.dialog.wax.hint"))
            .addComponent(
                JBLabel(message("scan.dialog.instructions")).apply {
                    componentStyle = UIUtil.ComponentStyle.SMALL
                    fontColor = UIUtil.FontColor.BRIGHTER
                },
            ).panel

    override fun getPreferredFocusedComponent(): JComponent = if (folderField.text.isBlank()) folderField.textField else nameField

    override fun doValidateAll(): List<ValidationInfo> {
        val problems = ArrayList<ValidationInfo>()
        val text = folderField.text.trim()
        if (text.isEmpty() ||
            !Files.isDirectory(Path.of(text))
        ) {
            problems += ValidationInfo(message("scan.dialog.folder.missing"), folderField)
        }
        val line = RoughFiles.number(lineField.text)
        if (line == null || line !in 75.0..225.0) problems += ValidationInfo(message("scan.dialog.line.invalid"), lineField)
        if (dopField.text.isNotBlank() && (RoughFiles.number(dopField.text) ?: -1.0) !in 0.5..30.0) {
            problems += ValidationInfo(message("scan.dialog.dop.invalid"), dopField)
        }
        if ((RoughFiles.number(waxField.text) ?: -1.0) !in
            0.0..20.0
        ) {
            problems += ValidationInfo(message("scan.dialog.wax.invalid"), waxField)
        }
        return problems
    }
}
