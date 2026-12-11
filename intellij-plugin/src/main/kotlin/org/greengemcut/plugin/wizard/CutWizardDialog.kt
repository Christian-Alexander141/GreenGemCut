package org.greengemcut.plugin.wizard

import com.intellij.ide.wizard.AbstractWizard
import com.intellij.ide.wizard.CommitStepException
import com.intellij.ide.wizard.StepAdapter
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.openapi.util.text.HtmlChunk
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBRadioButton
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.ColorIcon
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.Material
import org.greengemcut.materials.MaterialChoice
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.materials.Tone
import org.greengemcut.materials.Variety
import org.greengemcut.optimizer.Clarity
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.CutPlan
import org.greengemcut.optimizer.OptimizerProgress
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.plugin.rough.RoughFiles
import org.greengemcut.viewer.GemView
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.FlowLayout
import java.io.IOException
import java.util.concurrent.CancellationException
import javax.swing.AbstractButton
import javax.swing.BoxLayout
import javax.swing.ButtonGroup
import javax.swing.JComponent
import javax.swing.JPanel

/**
 * The cut wizard in three pages: the rough stone, the desired cut, and the result of the check. "Next" on the
 * second page runs the check; "Create" on the last page writes the Greencode skeleton. Cancel keeps the answers
 * for the next start.
 */
internal class CutWizardDialog(
    private val project: Project,
    initial: WizardAnswers,
) : AbstractWizard<StepAdapter>(message("wizard.title"), project) {
    private val roughStep = RoughStep(project, initial)
    private val cutStep = CutStep(initial)
    private val resultStep = ResultStep()
    private var plan: CutPlan? = null

    init {
        addStep(roughStep)
        addStep(cutStep)
        addStep(resultStep)
        init()
    }

    /** The answers on all pages as they are now. */
    val answers: WizardAnswers get() = cutStep.applyTo(roughStep.answers())

    override fun getHelpID(): String? = null

    override fun doNextAction() {
        if (currentStepObject === cutStep) {
            try {
                cutStep._commit(false)
            } catch (error: CommitStepException) {
                Messages.showErrorDialog(contentComponent, error.message, message("wizard.title"))
                return
            }
            val computed = check() ?: return
            plan = computed
            resultStep.show(computed)
        }
        super.doNextAction()
    }

    override fun updateButtons(
        lastStep: Boolean,
        canGoNext: Boolean,
        firstStep: Boolean,
    ) {
        super.updateButtons(lastStep, canGoNext, firstStep)
        // Die Plattform setzt englische Texte und deren Tastenkürzel (N, F, P);
        // ein Kürzel, das im deutschen Text fehlt, erscheint sonst als „Weiter(N)“.
        label(nextButton, message(if (lastStep) "wizard.create" else "wizard.next"))
        label(previousButton, message("wizard.back"))
        label(cancelButton, message("wizard.cancel"))
    }

    private fun label(
        button: AbstractButton,
        text: String,
    ) {
        button.text = text
        button.mnemonic = text.first().uppercaseChar().code
    }

    override fun doOKAction() {
        val current = plan ?: return
        try {
            CutWizard.save(project, current, resultStep.keepDesired, answers)
        } catch (error: IOException) {
            Messages.showErrorDialog(contentComponent, message("wizard.save.failed", error.message ?: ""), message("wizard.title"))
            return
        }
        super.doOKAction()
    }

    override fun doCancelAction() {
        CutWizardState.getInstance(project).cancelled(answers)
        super.doCancelAction()
    }

    /** Runs the cut search with a cancellable progress dialog; null if cancelled or the rough cannot be used. */
    private fun check(): CutPlan? {
        val current = answers
        return try {
            ProgressManager.getInstance().runProcessWithProgressSynchronously(
                ThrowableComputable<CutPlan, RuntimeException> {
                    val indicator = ProgressManager.getInstance().progressIndicator
                    indicator?.isIndeterminate = false
                    try {
                        CutWizard.plan(
                            project,
                            current,
                            progress =
                                OptimizerProgress { fraction, text ->
                                    indicator?.fraction = fraction
                                    indicator?.text2 = text
                                },
                            cancelled = { indicator?.isCanceled == true },
                        )
                    } catch (_: CancellationException) {
                        throw ProcessCanceledException()
                    }
                },
                message("wizard.check.progress", current.stoneName),
                true,
                project,
            )
        } catch (_: ProcessCanceledException) {
            null
        } catch (error: IllegalArgumentException) {
            Messages.showErrorDialog(contentComponent, error.message, message("wizard.check.failed"))
            null
        }
    }
}

/** Small grey text; long texts wrap instead of widening the page. */
private fun hint(text: String = "") =
    JBLabel(wrapped(text)).apply {
        componentStyle = UIUtil.ComponentStyle.SMALL
        fontColor = UIUtil.FontColor.BRIGHTER
    }

private fun wrapped(text: String) =
    if (text.length <= WRAP_AFTER) text else "<html><body style='width: ${JBUI.scale(WRAP_WIDTH)}px'>${HtmlChunk.text(text)}</body></html>"

private const val WRAP_AFTER = 70
private const val WRAP_WIDTH = 360

/** Width of the text column on the result page, next to the 3D preview. */
private const val RESULT_WIDTH = 300

private fun page(
    title: String,
    form: JComponent,
): JComponent =
    JPanel(BorderLayout()).apply {
        border = JBUI.Borders.empty(8, 12)
        add(
            JBLabel(title)
                .apply {
                    font =
                        JBUI.Fonts
                            .label()
                            .biggerOn(2f)
                            .asBold()
                }.withBorder(JBUI.Borders.emptyBottom(12)),
            BorderLayout.NORTH,
        )
        add(form, BorderLayout.CENTER)
    }

private fun JBLabel.withBorder(border: javax.swing.border.Border) = apply { this.border = border }

/** Page 1: name, material with variety and colour, size, weight and clarity of the rough; or a model from photos or STL. */
private class RoughStep(
    private val project: Project,
    initial: WizardAnswers,
) : StepAdapter() {
    private val nameField = JBTextField(initial.stoneName.ifBlank { project.name })
    private val materials = MaterialDatabase.builtIn.materials.sortedBy { it.nameDe }
    private val materialBox =
        ComboBox(materials.toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { it.nameDe }
            selectedItem = materials.firstOrNull { it.id == initial.materialId } ?: materials.first()
        }

    /** An entry of the variety choice; [variety] null stands for "no particular variety". */
    private data class VarietyItem(
        val variety: Variety?,
    )

    /** An entry of the colour choice; [hue] null stands for "not determined". */
    private data class HueItem(
        val hue: Hue?,
    )

    private val varietyBox =
        ComboBox<VarietyItem>().apply {
            renderer = SimpleListCellRenderer.create("") { it.variety?.nameDe ?: message("wizard.rough.variety.none") }
        }
    private val hueBox =
        ComboBox((listOf(HueItem(null)) + Hue.entries.map { HueItem(it) }).toTypedArray()).apply {
            selectedItem = HueItem(Hue.find(initial.colorHue))
        }
    private val toneBox =
        ComboBox(Tone.entries.toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { it.labelDe }
            selectedItem = Tone.find(initial.colorTone) ?: Tone.MEDIUM
        }
    private val swatch = JBLabel()
    private val roughBox =
        ComboBox((listOf(ESTIMATE) + CutWizard.roughFiles(project)).toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { if (it == ESTIMATE) message("wizard.rough.estimate") else it }
            selectedItem = initial.roughFile?.takeIf { path -> (0 until itemCount).any { getItemAt(it) == path } } ?: ESTIMATE
        }
    private val lengthField = JBTextField(initial.length, 5)
    private val widthField = JBTextField(initial.width, 5)
    private val heightField = JBTextField(initial.height, 5)
    private val caratsField = JBTextField(initial.carats, 6)
    private val clarityBox =
        ComboBox(Clarity.entries.toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { it.labelDe }
            selectedItem = initial.clarity
        }
    private val clarityHint = hint()
    private val modelHint = hint()
    private val component: JComponent

    init {
        val size =
            JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
                add(lengthField)
                add(JBLabel("×"))
                add(widthField)
                add(JBLabel("×"))
                add(heightField)
                add(JBLabel("mm"))
            }
        val color =
            JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
                add(hueBox)
                add(toneBox)
                add(swatch)
            }
        val form =
            FormBuilder
                .createFormBuilder()
                .addLabeledComponent(message("wizard.rough.name"), nameField)
                .addLabeledComponent(message("wizard.rough.material"), materialBox)
                .addLabeledComponent(message("wizard.rough.variety"), varietyBox)
                .addLabeledComponent(message("wizard.rough.color"), color)
                .addComponentToRightColumn(hint(message("wizard.rough.color.hint")))
                .addLabeledComponent(message("wizard.rough.model"), roughBox)
                .addComponentToRightColumn(modelHint)
                .addLabeledComponent(message("wizard.rough.size"), size)
                .addComponentToRightColumn(hint(message("wizard.rough.size.hint")))
                .addLabeledComponent(message("wizard.rough.carats"), caratsField)
                .addComponentToRightColumn(hint(message("wizard.rough.carats.hint")))
                .addLabeledComponent(message("wizard.rough.clarity"), clarityBox)
                .addComponentToRightColumn(clarityHint)
                .addComponentFillVertically(JPanel(), 0)
                .panel
        component = page(message("wizard.rough.title"), form)
        clarityBox.addActionListener { updateClarityHint() }
        roughBox.addActionListener { updateModel() }
        materialBox.addActionListener {
            updateVarieties(keep = null)
            updateModel()
        }
        varietyBox.addActionListener { updateColor() }
        hueBox.addActionListener { updateColor() }
        toneBox.addActionListener { updateColor() }
        updateVarieties(keep = initial.varietyId)
        updateClarityHint()
        updateModel()
    }

    /** Fills the variety choice with the varieties of the chosen material. */
    private fun updateVarieties(keep: String?) {
        val varieties = material.varieties
        varietyBox.removeAllItems()
        varietyBox.addItem(VarietyItem(null))
        varieties.forEach { varietyBox.addItem(VarietyItem(it)) }
        varietyBox.selectedItem = VarietyItem(keep?.let { material.variety(it) })
        varietyBox.isEnabled = varieties.isNotEmpty()
        updateColor()
    }

    private val variety: Variety? get() = (varietyBox.selectedItem as VarietyItem?)?.variety

    private val hue: Hue? get() = (hueBox.selectedItem as HueItem?)?.hue

    /** The colour shown: the one entered, else the typical colour of the variety or the material. */
    private fun updateColor() {
        val typical = MaterialChoice(material, variety).typicalColor
        hueBox.renderer =
            SimpleListCellRenderer.create("") { item: HueItem ->
                item.hue?.labelDe ?: typical?.let { message("wizard.rough.color.open.typical", it.labelDe) }
                    ?: message("wizard.rough.color.open")
            }
        val chosen = hue
        toneBox.isEnabled = chosen?.hasTone == true
        val shown = chosen?.let { BodyColor.Named(it, toneBox.selectedItem as Tone) } ?: typical
        swatch.icon = shown?.let { ColorIcon(JBUI.scale(SWATCH_SIZE), Color(it.rgb)) }
        swatch.text = shown?.labelDe ?: ""
        swatch.foreground = if (chosen == null) UIUtil.getContextHelpForeground() else UIUtil.getLabelForeground()
        hueBox.repaint()
    }

    private val material: Material get() = materialBox.selectedItem as Material

    private val roughFile: String? get() = (roughBox.selectedItem as String).takeIf { it != ESTIMATE }

    private fun updateClarityHint() {
        clarityHint.text = (clarityBox.selectedItem as Clarity).hintDe
    }

    /** With a model file the measurements come from the model and cannot be edited. */
    private fun updateModel() {
        val path = roughFile
        val editable = path == null
        listOf(lengthField, widthField, heightField, caratsField).forEach { it.isEnabled = editable }
        if (path == null) {
            modelHint.text = message("wizard.rough.model.estimate")
            return
        }
        val stone =
            try {
                CutWizard.rough(project, answers().copy(roughFile = path)).stone
            } catch (error: IllegalArgumentException) {
                modelHint.text = error.message ?: ""
                return
            }
        stone.grid.occupiedBox()?.let { (low, high) ->
            lengthField.text = RoughFiles.format(high.x - low.x, 1)
            widthField.text = RoughFiles.format(high.y - low.y, 1)
            heightField.text = RoughFiles.format(high.z - low.z, 1)
        }
        caratsField.text = RoughFiles.format(stone.caratWeight(material), 2)
        modelHint.text = message("wizard.rough.model.file")
    }

    fun answers(): WizardAnswers =
        WizardAnswers(
            stoneName = nameField.text.trim(),
            materialId = material.id,
            varietyId = variety?.id.orEmpty(),
            colorHue = hue?.id.orEmpty(),
            colorTone = (toneBox.selectedItem as Tone).id,
            roughFile = roughFile,
            length = lengthField.text,
            width = widthField.text,
            height = heightField.text,
            carats = caratsField.text,
            clarity = clarityBox.selectedItem as Clarity,
        )

    override fun _commit(finishChosen: Boolean) {
        val problem = CutWizard.roughProblems(answers()).firstOrNull() ?: return
        throw CommitStepException(problem.message)
    }

    override fun getComponent(): JComponent = component

    override fun getPreferredFocusedComponent(): JComponent = nameField

    companion object {
        /** Item of the model choice that stands for "estimate from the measurements". */
        const val ESTIMATE = ""
        const val SWATCH_SIZE = 14
    }
}

/** Page 2: the desired cut (or none) and the safety margin. */
private class CutStep(
    initial: WizardAnswers,
) : StepAdapter() {
    private val noWish = JBRadioButton(message("wizard.cut.none"))
    private val familyButtons = CutFamily.entries.associateWith { JBRadioButton(it.labelDe) }
    private val marginField = JBTextField(initial.safetyMargin, 5)
    private val component: JComponent

    init {
        val group = ButtonGroup()
        val choices = JPanel().apply { layout = BoxLayout(this, BoxLayout.Y_AXIS) }
        (familyButtons.values + noWish).forEach {
            group.add(it)
            choices.add(it)
        }
        (initial.desiredCut?.let { familyButtons.getValue(it) } ?: noWish).isSelected = true
        val form =
            FormBuilder
                .createFormBuilder()
                .addLabeledComponent(message("wizard.cut.desired"), choices, true)
                .addComponentToRightColumn(hint(message("wizard.cut.desired.hint")))
                .addLabeledComponent(message("wizard.cut.margin"), marginField)
                .addComponentToRightColumn(hint(message("wizard.cut.margin.hint")))
                .addVerticalGap(12)
                .addComponent(hint(message("wizard.cut.check.hint")))
                .addComponentFillVertically(JPanel(), 0)
                .panel
        component = page(message("wizard.cut.title"), form)
    }

    private val desired: CutFamily? get() = familyButtons.entries.firstOrNull { it.value.isSelected }?.key

    fun applyTo(answers: WizardAnswers) = answers.copy(desiredCut = desired, safetyMargin = marginField.text)

    override fun _commit(finishChosen: Boolean) {
        val problem = CutWizard.cutProblems(applyTo(WizardAnswers())).firstOrNull() ?: return
        throw CommitStepException(problem.message)
    }

    override fun getComponent(): JComponent = component

    override fun getPreferredFocusedComponent(): JComponent = familyButtons.values.firstOrNull { it.isSelected } ?: noWish
}

/** Page 3: what the check found; asks whether to keep the desired cut when another one fits better. */
private class ResultStep : StepAdapter() {
    private val headline = JBLabel()
    private val reasons = JBLabel()
    private val keep = JBRadioButton()
    private val takeRecommended = JBRadioButton()
    private val question = JPanel().apply { layout = BoxLayout(this, BoxLayout.Y_AXIS) }
    private val figures = JBLabel()
    private val notes = hint()
    private val view =
        GemView().apply {
            preferredSize = Dimension(JBUI.scale(300), JBUI.scale(240))
            // The cutter sees right away how the stone will look; dragging still turns it.
            realistic = true
        }
    private val component: JComponent
    private var plan: CutPlan? = null

    init {
        ButtonGroup().apply {
            add(keep)
            add(takeRecommended)
        }
        question.add(JBLabel(message("wizard.result.question")).withBorder(JBUI.Borders.empty(8, 0, 4, 0)))
        question.add(keep)
        question.add(takeRecommended)
        keep.addActionListener { updateChoice() }
        takeRecommended.addActionListener { updateChoice() }
        val text =
            FormBuilder
                .createFormBuilder()
                .addComponent(headline)
                .addComponent(reasons)
                .addComponent(question)
                .addVerticalGap(8)
                .addComponent(figures)
                .addVerticalGap(8)
                .addComponent(notes)
                .addComponentFillVertically(JPanel(), 0)
                .panel
        val content =
            JPanel(BorderLayout(JBUI.scale(12), 0)).apply {
                add(text, BorderLayout.CENTER)
                add(view, BorderLayout.EAST)
            }
        component = page(message("wizard.result.title"), content)
    }

    /** The cutter's answer; true unless they chose the recommendation. */
    val keepDesired: Boolean get() = !takeRecommended.isSelected

    fun show(plan: CutPlan) {
        this.plan = plan
        headline.text = html(CutWizard.headline(plan), bold = true)
        reasons.text = if (plan.reasons.isEmpty()) "" else html(plan.reasons.joinToString("<br>") { "• ${HtmlChunk.text(it)}" }, raw = true)
        question.isVisible = plan.needsDecision
        if (plan.needsDecision) {
            keep.text = message("wizard.result.keep", plan.request.desired?.labelDe ?: "")
            takeRecommended.text = message("wizard.result.switch", plan.recommended?.family?.objectDe ?: "")
            keep.isSelected = true
        }
        notes.text =
            if (plan.notes.isEmpty()) "" else html(plan.notes.joinToString("<br>") { "• ${HtmlChunk.text(it)}" }, raw = true)
        updateChoice()
    }

    private fun updateChoice() {
        val plan = plan ?: return
        val chosen = plan.chosen(keepDesired)
        figures.text =
            html(
                if (chosen == null) {
                    message("wizard.result.figures.none")
                } else {
                    message(
                        "wizard.result.figures",
                        chosen.family.labelDe,
                        RoughFiles.format(chosen.width, 2),
                        RoughFiles.format(chosen.caratWeight, 2),
                        RoughFiles.format(chosen.light.lightReturn * 100, 0),
                        RoughFiles.format(chosen.yield * 100, 0),
                    )
                },
            )
        view.model = GreencodeCompiler.compile(SourceFile("vorschau.grcode", plan.script(keepDesired))).gem
    }

    private fun html(
        text: String,
        bold: Boolean = false,
        raw: Boolean = false,
    ): String {
        val body = if (raw) text else HtmlChunk.text(text).toString()
        return "<html><body style='width: ${JBUI.scale(RESULT_WIDTH)}px'>${if (bold) "<b>$body</b>" else body}</body></html>"
    }

    override fun getComponent(): JComponent = component
}
