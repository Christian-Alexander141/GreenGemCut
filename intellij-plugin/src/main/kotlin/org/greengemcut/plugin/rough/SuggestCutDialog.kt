package org.greengemcut.plugin.rough

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBRadioButton
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import org.greengemcut.materials.Material
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.DopSide
import org.greengemcut.optimizer.OptimizerSettings
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.rough.RoughFrame
import org.greengemcut.rough.RoughStone
import org.greengemcut.texts.Texts
import java.awt.FlowLayout
import javax.swing.ButtonGroup
import javax.swing.JComponent
import javax.swing.JPanel

/** Settings of the cut search for one rough stone: material, cut families and how to weigh light against weight. */
internal class SuggestCutDialog(
    project: Project,
    private val rough: RoughStone,
) : DialogWrapper(project) {
    private val materials = MaterialDatabase.builtIn.materials.sortedBy { it.displayName(Texts.language) }
    private val materialBox =
        ComboBox(materials.toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { it.displayName(Texts.language) }
            selectedItem = lastMaterial(materials)
        }
    private val familyBoxes = CutFamily.entries.associateWith { JBCheckBox(it.label(Texts.language), true) }
    private val toleranceField = JBTextField("5")
    private val marginField = JBTextField(RoughFiles.format(0.25, 2))
    private val crownOnDop = JBRadioButton(message("suggest.dialog.dop.crown"), true)
    private val pavilionOnDop = JBRadioButton(message("suggest.dialog.dop.pavilion"))

    init {
        title = message("suggest.dialog.title", rough.name)
        setOKButtonText(message("suggest.dialog.ok"))
        ButtonGroup().apply {
            add(crownOnDop)
            add(pavilionOnDop)
        }
        init()
    }

    val settings: OptimizerSettings
        get() {
            val material = materialBox.selectedItem as Material
            remembered = material.id
            return OptimizerSettings(
                material = material,
                families = familyBoxes.filterValues { it.isSelected }.keys,
                lightTolerance = (RoughFiles.number(toleranceField.text) ?: 5.0) / 100,
                safetyMargin = RoughFiles.number(marginField.text) ?: 0.25,
                dopSide = if (pavilionOnDop.isSelected) DopSide.PAVILION else DopSide.CROWN,
            )
        }

    override fun createCenterPanel(): JComponent {
        val families = JPanel(FlowLayout(FlowLayout.LEFT, 0, 0))
        familyBoxes.values.forEach {
            it.border = JBUI.Borders.emptyRight(12)
            families.add(it)
        }
        val dop =
            JPanel(FlowLayout(FlowLayout.LEFT, 0, 0)).apply {
                add(crownOnDop.apply { border = JBUI.Borders.emptyRight(12) })
                add(pavilionOnDop)
            }
        val frame =
            if (rough.frame == RoughFrame.ON_DOP) message("suggest.dialog.frame.dop") else message("suggest.dialog.frame.free")
        return FormBuilder
            .createFormBuilder()
            .addComponent(small(message("suggest.dialog.rough", RoughFiles.format(rough.volume, 1), frame)))
            .addLabeledComponent(message("suggest.dialog.material"), materialBox)
            .addLabeledComponent(message("suggest.dialog.families"), families)
            .addSeparator()
            .addLabeledComponent(message("suggest.dialog.tolerance"), toleranceField)
            .addTooltip(message("suggest.dialog.tolerance.hint"))
            .addLabeledComponent(message("suggest.dialog.margin"), marginField)
            .addTooltip(message("suggest.dialog.margin.hint"))
            .addLabeledComponent(message("suggest.dialog.dop"), dop)
            .panel
    }

    override fun doValidateAll(): List<ValidationInfo> {
        val problems = ArrayList<ValidationInfo>()
        if (familyBoxes.values.none { it.isSelected }) problems += ValidationInfo(message("suggest.dialog.families.none"))
        if ((RoughFiles.number(toleranceField.text) ?: -1.0) !in 0.0..50.0) {
            problems += ValidationInfo(message("suggest.dialog.tolerance.invalid"), toleranceField)
        }
        if ((RoughFiles.number(marginField.text) ?: -1.0) !in
            0.0..3.0
        ) {
            problems += ValidationInfo(message("suggest.dialog.margin.invalid"), marginField)
        }
        return problems
    }

    private fun small(text: String) =
        JBLabel(text).apply {
            componentStyle = UIUtil.ComponentStyle.SMALL
            fontColor = UIUtil.FontColor.BRIGHTER
            border = JBUI.Borders.emptyBottom(8)
        }

    companion object {
        /** The material chosen last, so that a series of stones of one kind needs no clicks. */
        private var remembered: String? = null

        private fun lastMaterial(materials: List<Material>): Material =
            materials.firstOrNull { it.id == remembered } ?: materials.firstOrNull { it.id == "quartz" } ?: materials.first()
    }
}
