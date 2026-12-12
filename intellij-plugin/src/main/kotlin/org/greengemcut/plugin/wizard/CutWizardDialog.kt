package org.greengemcut.plugin.wizard

import com.intellij.ide.BrowserUtil
import com.intellij.ide.actions.RevealFileAction
import com.intellij.ide.wizard.AbstractWizard
import com.intellij.ide.wizard.CommitStepException
import com.intellij.ide.wizard.StepAdapter
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.openapi.util.text.HtmlChunk
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBRadioButton
import com.intellij.ui.components.JBScrollPane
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
import org.greengemcut.materials.label
import org.greengemcut.optimizer.Clarity
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.CutPlan
import org.greengemcut.optimizer.OptimizerProgress
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.plugin.rough.RoughFiles
import org.greengemcut.plugin.rough.RoughScanResult
import org.greengemcut.plugin.rough.RoughScanning
import org.greengemcut.plugin.rough.ScanSettingsPanel
import org.greengemcut.scan.PhotoCheck
import org.greengemcut.scan.PhotoCheckResult
import org.greengemcut.scan.PhotoMetadata
import org.greengemcut.scan.ScanSettings
import org.greengemcut.scan.ScanSheet
import org.greengemcut.texts.Texts
import org.greengemcut.viewer.GemView
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.FlowLayout
import java.io.IOException
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CancellationException
import javax.swing.AbstractButton
import javax.swing.BorderFactory
import javax.swing.BoxLayout
import javax.swing.ButtonGroup
import javax.swing.DefaultListModel
import javax.swing.ImageIcon
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readBytes
import org.greengemcut.scan.RoughFiles as ScanRoughFiles

/**
 * The cut wizard in three pages: the rough stone, the desired cut, and the result of the check. "Next" on the
 * second page runs the check; "Create" on the last page writes the Greencode skeleton. Cancel keeps the answers
 * for the next start.
 */
internal class CutWizardDialog(
    private val project: Project,
    initial: WizardAnswers,
) : AbstractWizard<StepAdapter>(message("wizard.title"), project) {
    private val phoneConnection = PhoneConnection()
    private val captureStep = CaptureStep(initial)
    private val sheetStep = SheetStep(project)
    private val photosStep = PhotosStep(project, initial, phoneConnection)
    private val roughStep = RoughStep(project, initial)
    private val scanStep = ScanStep(project, photosStep) { path, name -> roughStep.setModel(path, name) }
    private val cutStep = CutStep(initial)
    private val resultStep = ResultStep()
    private var plan: CutPlan? = null

    init {
        addStep(captureStep)
        addStep(sheetStep)
        addStep(photosStep)
        addStep(scanStep)
        addStep(roughStep)
        addStep(cutStep)
        addStep(resultStep)
        init()
    }

    /** The answers on all pages as they are now. */
    val answers: WizardAnswers get() = cutStep.applyTo(roughStep.answers()).copy(captureMethod = captureStep.method)

    /** Without photos the capture pages are skipped. */
    override fun getNextStep(index: Int): Int {
        if (mySteps[index] === captureStep && captureStep.method == CaptureMethod.MEASUREMENTS) return mySteps.indexOf(roughStep)
        return super.getNextStep(index)
    }

    override fun getPreviousStep(index: Int): Int {
        if (mySteps[index] === roughStep && captureStep.method == CaptureMethod.MEASUREMENTS) return mySteps.indexOf(captureStep)
        return super.getPreviousStep(index)
    }

    /**
     * The phone receiver only runs while the photo page is shown. Not in [getNextStep]: the platform also calls it
     * for [isLastStep], before the page is committed, so a failed "Next" would end the receiving.
     */
    override fun updateStep() {
        if (currentStepObject !== photosStep) photosStep.stopReceiver()
        super.updateStep()
    }

    override fun dispose() {
        phoneConnection.dispose()
        super.dispose()
    }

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
        // The platform sets English texts with their mnemonics (N, F, P); a mnemonic missing from the
        // German text would show as "Weiter(N)".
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
    private val materials = MaterialDatabase.builtIn.materials.sortedBy { it.displayName(Texts.language) }
    private val materialBox =
        ComboBox(materials.toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { it.displayName(Texts.language) }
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
            renderer = SimpleListCellRenderer.create("") { it.variety?.displayName(Texts.language) ?: message("wizard.rough.variety.none") }
        }
    private val hueBox =
        ComboBox((listOf(HueItem(null)) + Hue.entries.map { HueItem(it) }).toTypedArray()).apply {
            selectedItem = HueItem(Hue.find(initial.colorHue))
        }
    private val toneBox =
        ComboBox(Tone.entries.toTypedArray()).apply {
            renderer = SimpleListCellRenderer.create("") { it.label(Texts.language) }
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
            renderer = SimpleListCellRenderer.create("") { it.label(Texts.language) }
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
                item.hue?.label(Texts.language) ?: typical?.let { message("wizard.rough.color.open.typical", it.label(Texts.language)) }
                    ?: message("wizard.rough.color.open")
            }
        val chosen = hue
        toneBox.isEnabled = chosen?.hasTone == true
        val shown = chosen?.let { BodyColor.Named(it, toneBox.selectedItem as Tone) } ?: typical
        swatch.icon = shown?.let { ColorIcon(JBUI.scale(SWATCH_SIZE), Color(it.rgb)) }
        swatch.text = shown?.label(Texts.language) ?: ""
        swatch.foreground = if (chosen == null) UIUtil.getContextHelpForeground() else UIUtil.getLabelForeground()
        hueBox.repaint()
    }

    private val material: Material get() = materialBox.selectedItem as Material

    private val roughFile: String? get() = (roughBox.selectedItem as String).takeIf { it != ESTIMATE }

    /** Selects the model [path] (project-relative, from the photo scan), fills the measurements from it and takes over the stone's [name]. */
    fun setModel(
        path: String,
        name: String,
    ) {
        nameField.text = name
        roughBox.removeAllItems()
        roughBox.addItem(ESTIMATE)
        CutWizard.roughFiles(project).forEach { roughBox.addItem(it) }
        roughBox.selectedItem = path
    }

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
        CutWizard.modelMeasurements(stone)?.let { m ->
            lengthField.text = RoughFiles.format(m.length, 1)
            widthField.text = RoughFiles.format(m.width, 1)
            heightField.text = RoughFiles.format(m.height, 1)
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
    private val familyButtons = CutFamily.entries.associateWith { JBRadioButton(it.label(Texts.language)) }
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
            keep.text = message("wizard.result.keep", plan.request.desired?.label(Texts.language) ?: "")
            takeRecommended.text = message("wizard.result.switch", plan.recommended?.family?.objectForm(Texts.language) ?: "")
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
                        chosen.family.label(Texts.language),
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

/** Page 0: how the rough stone is captured – with photos on the scan sheet, or only by its measurements. */
private class CaptureStep(
    initial: WizardAnswers,
) : StepAdapter() {
    private val photos = JBRadioButton(message("wizard.capture.method.photos"))
    private val measures = JBRadioButton(message("wizard.capture.method.measures"))
    private val component: JComponent

    val method: CaptureMethod get() = if (photos.isSelected) CaptureMethod.PHOTOS else CaptureMethod.MEASUREMENTS

    init {
        val group = ButtonGroup()
        group.add(photos)
        group.add(measures)
        if (initial.captureMethod == CaptureMethod.PHOTOS) photos.isSelected = true else measures.isSelected = true
        val form =
            FormBuilder
                .createFormBuilder()
                .addComponent(photos)
                .addComponentToRightColumn(hint(message("wizard.capture.method.photos.hint")))
                .addComponent(measures)
                .addComponentToRightColumn(hint(message("wizard.capture.method.measures.hint")))
                .addComponentFillVertically(JPanel(), 0)
                .panel
        component = page(message("wizard.capture.title"), form)
    }

    override fun getComponent(): JComponent = component

    override fun getPreferredFocusedComponent(): JComponent = photos
}

/** Page 1 (photos): the scan sheet – print it and put the dop on the cross. */
private class SheetStep(
    private val project: Project,
) : StepAdapter() {
    private val errorLabel = hint()
    private val component: JComponent

    init {
        val button = JButton(message("wizard.capture.sheet.save"))
        button.addActionListener { saveSheet() }
        val form =
            FormBuilder
                .createFormBuilder()
                .addComponent(JBLabel(wrapped(message("wizard.capture.sheet.text"))))
                .addComponent(button)
                .addComponent(errorLabel)
                .addComponentFillVertically(JPanel(), 0)
                .panel
        component = page(message("wizard.capture.sheet.title"), form)
    }

    /** Writes `rohsteine/scanbogen.pdf` into the project and opens it; write errors show on the page. */
    private fun saveSheet() {
        val base = project.guessProjectDir()
        if (base == null) {
            errorLabel.text = message("wizard.capture.scan.noFolder")
            return
        }
        val target = base.toNioPath().resolve("rohsteine").resolve("scanbogen.pdf")
        try {
            Files.createDirectories(target.parent)
            Files.write(target, ScanSheet.pdf())
            val virtual = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(target) ?: return
            BrowserUtil.browse(virtual)
            errorLabel.text = ""
        } catch (error: IOException) {
            errorLabel.text = wrapped(message("wizard.capture.sheet.failed", error.message ?: ""))
        }
    }

    override fun getComponent(): JComponent = component

    override fun getPreferredFocusedComponent(): JComponent = component
}

/** Page 2 (photos): the photos of the stone on the scan sheet, each checked right away with [PhotoCheck]. */
private class PhotosStep(
    private val project: Project,
    initial: WizardAnswers,
    private val phoneConnection: PhoneConnection,
) : StepAdapter() {
    private val nameField = JBTextField(initial.stoneName.ifBlank { project.name })
    private val folderLabel = JBLabel()
    private val listModel = DefaultListModel<String>()
    private val counterLabel = JBLabel()
    private val needHint = hint()
    private val errorLabel = hint()

    /** The checked photos of [folder], in the order of [listModel]; only used on the EDT. */
    private val checks = LinkedHashMap<Path, PhotoCheckResult>()

    /** Counts the check runs; a background run stops as soon as a newer one has started. */
    @Volatile
    private var run = 0
    private var shown = false
    private val component: JComponent

    // The "From the phone" area (ADR 0016)
    private val connectButton = JButton(message("wizard.capture.phone.connect"))
    private val disconnectButton = JButton(message("wizard.capture.phone.disconnect"))
    private val qrLabel = JBLabel()
    private val addressLabel = JBLabel()
    private val addressBox = ComboBox<URI>()
    private val noNetworkLabel = hint()

    val stoneName: String get() = nameField.text.trim().ifEmpty { "stein" }

    /** `rohsteine/<name>/` in the project folder, where the photos go; null without a project folder on disk. */
    val folder: Path?
        get() =
            project
                .guessProjectDir()
                ?.let { it.fileSystem.getNioPath(it) }
                ?.resolve("rohsteine")
                ?.resolve(RoughFiles.fileName(stoneName))

    init {
        val chooseButton = JButton(message("wizard.capture.photos.choose"))
        chooseButton.addActionListener { choosePhotos() }
        nameField.document.addDocumentListener(
            object : DocumentAdapter() {
                override fun textChanged(event: DocumentEvent) = folderChanged()
            },
        )
        connectButton.addActionListener { connectPhone() }
        disconnectButton.addActionListener { stopReceiver() }
        disconnectButton.isVisible = false
        qrLabel.isVisible = false
        addressLabel.isVisible = false
        addressBox.isVisible = false
        noNetworkLabel.isVisible = false
        addressBox.addActionListener { showAddress(addressBox.selectedItem as URI?) }
        val phonePanel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                border = BorderFactory.createTitledBorder(message("wizard.capture.photos.phone"))
                add(
                    JPanel(FlowLayout(FlowLayout.LEFT, 8, 0)).apply {
                        add(connectButton)
                        add(disconnectButton)
                        add(addressBox)
                    },
                )
                add(
                    JPanel(BorderLayout(JBUI.scale(8), 0)).apply {
                        add(qrLabel, BorderLayout.WEST)
                        add(JBLabel(wrapped(message("wizard.capture.phone.hint"))), BorderLayout.CENTER)
                    },
                )
                add(addressLabel)
                add(noNetworkLabel)
            }
        val form =
            FormBuilder
                .createFormBuilder()
                .addLabeledComponent(message("wizard.capture.photos.name"), nameField)
                .addLabeledComponent(message("wizard.capture.photos.folder"), folderLabel)
                .addComponent(chooseButton)
                .addComponent(errorLabel)
                .addComponent(counterLabel)
                .addComponent(needHint)
                .addComponent(JBScrollPane(JBList(listModel)))
                .addComponent(phonePanel)
                .addComponentFillVertically(JPanel(), 0)
                .panel
        component = page(message("wizard.capture.photos.title"), form)
        updateFolderLabel()
        updateCounter()
    }

    private fun updateFolderLabel() {
        folderLabel.text = folder?.toString() ?: "–"
    }

    /** A new stone name means a new folder: show it and, once the page was shown, check the photos in it. */
    private fun folderChanged() {
        updateFolderLabel()
        if (shown) checkAll()
    }

    /** Starts the phone receiver and shows the QR code and the address. */
    private fun connectPhone() {
        val target = folder ?: return
        // The receiver calls back on its own threads, which carry no modality: without the wizard's modality the
        // photos would only show after the wizard is closed.
        val modality = ModalityState.stateForComponent(component)
        val receiver =
            try {
                phoneConnection.start(target) { photo ->
                    ApplicationManager.getApplication().invokeLater({ addPhoto(photo.file, photo.check) }, modality)
                }
            } catch (error: IOException) {
                errorLabel.text = wrapped(message("wizard.capture.phone.failed", error.message ?: ""))
                return
            }
        errorLabel.text = ""
        // The receiver writes into the folder of this name until it stops.
        nameField.isEnabled = false
        connectButton.isVisible = false
        disconnectButton.isVisible = true
        val addresses = receiver.addresses
        if (addresses.isEmpty()) {
            noNetworkLabel.text = message("wizard.capture.phone.noNetwork")
            noNetworkLabel.isVisible = true
            return
        }
        addressBox.removeAllItems()
        addresses.forEach { addressBox.addItem(it) }
        addressBox.isVisible = addresses.size > 1
        showAddress(addresses.first())
    }

    private fun showAddress(address: URI?) {
        val receiver = phoneConnection.current ?: return
        if (address == null) return
        qrLabel.icon = ImageIcon(receiver.qrCode(address, 220))
        qrLabel.isVisible = true
        addressLabel.text =
            "<html><body style='font-size: ${JBUI.scale(16)}px'><b>${HtmlChunk.text(address.toString())}</b></body></html>"
        addressLabel.isVisible = true
    }

    /** Stops the phone receiver (page left, wizard closed or the disconnect button). */
    fun stopReceiver() {
        phoneConnection.stop()
        nameField.isEnabled = true
        connectButton.isVisible = true
        disconnectButton.isVisible = false
        qrLabel.isVisible = false
        addressLabel.isVisible = false
        addressBox.isVisible = false
        noNetworkLabel.isVisible = false
    }

    /** Copies the chosen photos into the folder without their metadata and checks every photo in the folder. */
    private fun choosePhotos() {
        val target = folder ?: return
        val descriptor =
            FileChooserDescriptor(true, false, false, false, false, true)
                .withTitle(message("wizard.capture.photos.choose.title"))
                .withFileFilter { file -> file.extension?.lowercase() in PHOTO_EXTENSIONS }
        val chosen = FileChooser.chooseFiles(descriptor, project, null)
        if (chosen.isEmpty()) return
        val unreadable = mutableListOf<Path>()
        try {
            Files.createDirectories(target)
            // Photos and control images stay local by default; the original files are not touched.
            ScanRoughFiles.ensureIgnoreFile(target)
            for (file in chosen) {
                val dest = target.resolve(file.name)
                if (Files.exists(dest)) continue
                // Strip EXIF/XMP before saving, so the recording location does not end up in git (Aufgabe 24).
                val clean =
                    try {
                        PhotoMetadata.strip(file.toNioPath().readBytes())
                    } catch (_: IllegalArgumentException) {
                        // Broken structure: reject the photo, never save it unchanged.
                        unreadable.add(dest)
                        continue
                    }
                try {
                    Files.write(dest, clean)
                } catch (error: IOException) {
                    // A write error (e.g. disk full) must not leave half a photo in the folder.
                    Files.deleteIfExists(dest)
                    throw error
                }
            }
            errorLabel.text = ""
        } catch (error: IOException) {
            errorLabel.text = wrapped(message("wizard.capture.photos.copyFailed", error.message ?: ""))
        }
        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(target)?.refresh(false, true)
        checkAll()
        for (dest in unreadable) {
            val check = PhotoCheckResult(false, 0, message("wizard.capture.photoUnreadable"))
            checks[dest] = check
            listModel.addElement("✗ ${dest.fileName} – ${check.message}")
        }
        updateCounter()
    }

    /** Checks every photo in the folder in the background, the ones already there included. */
    private fun checkAll() {
        val current = ++run
        checks.clear()
        listModel.clear()
        updateCounter()
        val target = folder ?: return
        val files =
            try {
                Files
                    .list(target)
                    .use { stream -> stream.filter { it.extension.lowercase() in PHOTO_EXTENSIONS }.sorted().toList() }
            } catch (_: IOException) {
                // No folder yet: a new stone without photos.
                emptyList()
            }
        if (files.isEmpty()) return
        val modality = ModalityState.stateForComponent(component)
        ApplicationManager.getApplication().executeOnPooledThread {
            for (file in files) {
                if (run != current) return@executeOnPooledThread
                val check = PhotoCheck.check(file)
                ApplicationManager.getApplication().invokeLater({ if (run == current) addPhoto(file, check) }, modality)
            }
        }
    }

    /** Adds one checked photo to the list and the counter; on the EDT. A photo of another folder (an older name) is dropped. */
    private fun addPhoto(
        file: Path,
        check: PhotoCheckResult,
    ) {
        if (file.parent != folder) return
        val mark = if (check.usable) "✓" else "✗"
        val line = "$mark ${file.fileName} – ${check.message}"
        if (checks.put(file, check) == null) listModel.addElement(line) else listModel.set(checks.keys.indexOf(file), line)
        updateCounter()
    }

    private fun updateCounter() {
        val usable = checks.values.count { it.usable }
        counterLabel.text = message("wizard.capture.photos.counter", checks.size, usable)
        needHint.text = if (usable >= MIN_USABLE_PHOTOS) "" else message("wizard.capture.photos.need", MIN_USABLE_PHOTOS - usable)
    }

    override fun _commit(finishChosen: Boolean) {
        val usable = checks.values.count { it.usable }
        if (usable < MIN_USABLE_PHOTOS) throw CommitStepException(message("wizard.capture.photos.need", MIN_USABLE_PHOTOS - usable))
    }

    /** The photos are checked when the page is first shown, not when the wizard is built (that also happens without photos). */
    override fun _init() {
        if (shown) return
        shown = true
        checkAll()
    }

    override fun getComponent(): JComponent = component

    override fun getPreferredFocusedComponent(): JComponent = nameField

    companion object {
        /** "Next" is only possible from this many usable photos. */
        const val MIN_USABLE_PHOTOS = 20

        private val PHOTO_EXTENSIONS = listOf("jpg", "jpeg", "png")
    }
}

/** Page 3 (photos): calculate the rough stone model from the photos. */
private class ScanStep(
    private val project: Project,
    private val photosStep: PhotosStep,
    private val onScanned: (path: String, name: String) -> Unit,
) : StepAdapter() {
    private val settingsPanel = ScanSettingsPanel(ScanSheet.CHECK_LINE_LENGTH, null, ScanSettings.DEFAULT_WAX_LIMIT)
    private val calculateButton = JButton(message("wizard.capture.scan.button"))
    private val errorLabel = hint()
    private val resultLabel = JBLabel()
    private val controlsLink =
        ActionLink(message("wizard.capture.scan.controls")) { outcome?.let { RevealFileAction.openDirectory(it.controlFolder) } }
    private val component: JComponent
    private var outcome: RoughScanResult? = null

    init {
        calculateButton.addActionListener { calculate() }
        controlsLink.isVisible = false
        val form =
            FormBuilder
                .createFormBuilder()
                .addComponent(settingsPanel.component)
                .addComponent(calculateButton)
                .addComponent(errorLabel)
                .addComponent(resultLabel)
                .addComponent(controlsLink)
                .addComponentFillVertically(JPanel(), 0)
                .panel
        component = page(message("wizard.capture.scan.title"), form)
    }

    /** Runs the scan with a modal progress dialog; on success the result shows on the page and the model goes to the rough page. */
    private fun calculate() {
        val folder = photosStep.folder
        if (folder == null) {
            errorLabel.text = message("wizard.capture.scan.noFolder")
            return
        }
        val problems = settingsPanel.problems()
        if (problems.isNotEmpty()) {
            errorLabel.text = wrapped(problems.first().message)
            return
        }
        errorLabel.text = ""
        val settings =
            ScanSettings(
                name = photosStep.stoneName,
                checkLineLength = settingsPanel.checkLineLength ?: ScanSheet.CHECK_LINE_LENGTH,
                dopDiameter = settingsPanel.dopDiameter,
                waxLimit = settingsPanel.waxLimit ?: ScanSettings.DEFAULT_WAX_LIMIT,
            )
        try {
            val scanned =
                ProgressManager.getInstance().runProcessWithProgressSynchronously(
                    ThrowableComputable<RoughScanResult, RuntimeException> {
                        val indicator = ProgressManager.getInstance().progressIndicator ?: EmptyProgressIndicator()
                        indicator.isIndeterminate = false
                        try {
                            RoughScanning.scan(folder, settings, indicator)
                        } catch (_: CancellationException) {
                            throw ProcessCanceledException()
                        }
                    },
                    message("wizard.capture.scan.progress", photosStep.stoneName),
                    true,
                    project,
                )
            outcome = scanned
            showResult(scanned)
            val base = project.guessProjectDir()
            val virtual = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(scanned.roughFile)
            val relative = if (base != null && virtual != null) VfsUtilCore.getRelativePath(virtual, base) else null
            onScanned(relative ?: scanned.roughFile.toString(), photosStep.stoneName)
        } catch (_: ProcessCanceledException) {
            // Cancelled: stay on the page; "Back" leads to the photos.
        } catch (error: Exception) {
            errorLabel.text = wrapped(message("wizard.capture.scan.failed", error.message ?: ""))
        }
    }

    private fun showResult(outcome: RoughScanResult) {
        val size =
            CutWizard.modelMeasurements(outcome.result.stone)?.let { m ->
                "${RoughFiles.format(m.length, 1)} × ${RoughFiles.format(m.width, 1)} × ${RoughFiles.format(m.height, 1)} mm"
            } ?: "–"
        val used = outcome.result.photos.count { it.used }
        val dop = outcome.result.dopDiameter?.let { RoughFiles.format(it, 1) } ?: "–"
        resultLabel.text = wrapped(message("wizard.capture.scan.result", size, used, outcome.result.photos.size, dop))
        controlsLink.isVisible = true
    }

    override fun _commit(finishChosen: Boolean) {
        // A model of another stone (the name on the photo page changed since) does not count.
        val scanned = outcome
        val current = scanned != null && scanned.roughFile.parent == photosStep.folder
        if (!current) throw CommitStepException(message("wizard.capture.scan.needed"))
    }

    override fun getComponent(): JComponent = component

    override fun getPreferredFocusedComponent(): JComponent = calculateButton
}
