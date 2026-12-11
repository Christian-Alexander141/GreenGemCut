package org.greengemcut.plugin.rough

import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import org.greengemcut.plugin.GreenGemCutBundle.message
import javax.swing.JComponent

/**
 * The form with check line, dop diameter and wax limit that the photo scan needs; used by the scan dialog
 * (*Rohstein aus Fotos …*) and by the photo page of the cut wizard.
 */
internal class ScanSettingsPanel(
    line: Double,
    dop: Double?,
    wax: Double,
) {
    private val lineField = JBTextField(RoughFiles.format(line, 1))
    private val dopField = JBTextField(dop?.let { RoughFiles.format(it, 1) } ?: "")
    private val waxField = JBTextField(RoughFiles.format(wax, 1))

    val component: JComponent =
        FormBuilder
            .createFormBuilder()
            .addLabeledComponent(message("scan.dialog.line"), lineField)
            .addTooltip(message("scan.dialog.line.hint"))
            .addLabeledComponent(message("scan.dialog.dop"), dopField)
            .addTooltip(message("scan.dialog.dop.hint"))
            .addLabeledComponent(message("scan.dialog.wax"), waxField)
            .addTooltip(message("scan.dialog.wax.hint"))
            .panel

    val checkLineLength: Double? get() = RoughFiles.number(lineField.text)

    val dopDiameter: Double? get() = RoughFiles.number(dopField.text)

    val waxLimit: Double? get() = RoughFiles.number(waxField.text)

    /** The same checks as in the scan dialog; empty if everything is fine. */
    fun problems(): List<ValidationInfo> {
        val problems = ArrayList<ValidationInfo>()
        val line = checkLineLength
        if (line == null || line !in 75.0..225.0) problems += ValidationInfo(message("scan.dialog.line.invalid"), lineField)
        if (dopField.text.isNotBlank() && (dopDiameter ?: -1.0) !in 0.5..30.0) {
            problems += ValidationInfo(message("scan.dialog.dop.invalid"), dopField)
        }
        if ((waxLimit ?: -1.0) !in 0.0..20.0) {
            problems += ValidationInfo(message("scan.dialog.wax.invalid"), waxField)
        }
        return problems
    }
}
