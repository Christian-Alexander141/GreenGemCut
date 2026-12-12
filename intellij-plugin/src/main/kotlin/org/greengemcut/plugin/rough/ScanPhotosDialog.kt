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
    private val settingsPanel = ScanSettingsPanel(ScanSheet.CHECK_LINE_LENGTH, null, ScanSettings.DEFAULT_WAX_LIMIT)

    init {
        title = message("scan.dialog.title")
        setOKButtonText(message("scan.dialog.ok"))
        init()
    }

    val folder: Path get() = Path.of(folderField.text.trim())

    val settings: ScanSettings
        get() =
            ScanSettings(
                name = nameField.text.trim().ifEmpty { folder.fileName?.toString() ?: message("scan.dialog.name.default") },
                checkLineLength = settingsPanel.checkLineLength ?: ScanSheet.CHECK_LINE_LENGTH,
                dopDiameter = settingsPanel.dopDiameter,
                waxLimit = settingsPanel.waxLimit ?: ScanSettings.DEFAULT_WAX_LIMIT,
            )

    override fun createCenterPanel(): JComponent =
        FormBuilder
            .createFormBuilder()
            .addLabeledComponent(message("scan.dialog.folder"), folderField)
            .addTooltip(message("scan.dialog.folder.hint"))
            .addLabeledComponent(message("scan.dialog.name"), nameField)
            .addSeparator()
            .addComponent(settingsPanel.component)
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
        problems += settingsPanel.problems()
        return problems
    }
}
