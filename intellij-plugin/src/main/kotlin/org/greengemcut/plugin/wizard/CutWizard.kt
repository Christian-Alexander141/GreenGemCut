package org.greengemcut.plugin.wizard

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.startup.StartupManager
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileVisitor
import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.Material
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.materials.Tone
import org.greengemcut.materials.Variety
import org.greengemcut.optimizer.Clarity
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.CutPlan
import org.greengemcut.optimizer.CutPlanner
import org.greengemcut.optimizer.CutRequest
import org.greengemcut.optimizer.EstimatedRough
import org.greengemcut.optimizer.OptimizerProgress
import org.greengemcut.optimizer.PlanOutcome
import org.greengemcut.optimizer.RoughEstimate
import org.greengemcut.optimizer.RoughMeasurements
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.plugin.rough.RoughFiles
import org.greengemcut.rough.RoughStone
import org.greengemcut.texts.Texts
import java.io.IOException

/** How the rough stone is captured in the wizard: with photos on the scan sheet, or only by its measurements. */
enum class CaptureMethod { PHOTOS, MEASUREMENTS }

/** What the cutter entered in the wizard; numbers as typed, with decimal comma or point. */
data class WizardAnswers(
    val stoneName: String = "",
    /** How the rough was captured (photos or measurements); remembered for the next start. */
    val captureMethod: CaptureMethod = CaptureMethod.MEASUREMENTS,
    val materialId: String = DEFAULT_MATERIAL,
    /** Id of a variety of the material, e.g. `amethyst`; empty for none. */
    val varietyId: String = "",
    /** Hue as far as the cutter can tell (`violet`); empty if not determined. */
    val colorHue: String = "",
    val colorTone: String = DEFAULT_TONE,
    /** Project-relative path of a rough model (from photos or STL); null to estimate it from the measurements. */
    val roughFile: String? = null,
    val length: String = "",
    val width: String = "",
    val height: String = "",
    /** Weight in carat; may be empty. */
    val carats: String = "",
    val clarity: Clarity = DEFAULT_CLARITY,
    /** The desired cut; null to take the one that fits best. */
    val desiredCut: CutFamily? = DEFAULT_CUT,
    val safetyMargin: String = DEFAULT_MARGIN,
) {
    val material: Material? get() = MaterialDatabase.builtIn.find(materialId)

    /** The chosen variety, if it belongs to the chosen material. */
    val variety: Variety? get() = varietyId.takeIf { it.isNotEmpty() }?.let { material?.variety(it) }

    /** The colour entered, or null if it was left open. */
    val bodyColor: BodyColor? get() = Hue.find(colorHue)?.let { BodyColor.Named(it, Tone.find(colorTone) ?: Tone.MEDIUM) }

    companion object {
        const val DEFAULT_MATERIAL = "quartz"
        val DEFAULT_TONE = Tone.MEDIUM.id
        val DEFAULT_CLARITY = Clarity.VS
        val DEFAULT_CUT = CutFamily.BRILLIANT
        const val DEFAULT_MARGIN = "0,25"
    }
}

/** Fields of the wizard that a problem can refer to. */
enum class WizardField { NAME, MATERIAL, ROUGH_FILE, LENGTH, WIDTH, HEIGHT, CARATS, MARGIN }

data class WizardProblem(
    val field: WizardField,
    val message: String,
)

/** The rough stone the check works on, with how to describe positions in it. */
class RoughInput(
    val stone: RoughStone,
    /** See [org.greengemcut.optimizer.OptimizerSettings.axisNames]. */
    val axisNames: List<String>?,
    val notes: List<String>,
)

/**
 * The cut wizard: asks for the rough stone (size, material, clarity) and the desired cut, checks the rough with the
 * cut search and creates the Greencode skeleton. See [CutPlanner] for when the cutter is asked and when the
 * desired cut is replaced.
 */
object CutWizard {
    /** Largest measurement accepted, in mm. */
    private const val MAX_SIZE = 200.0

    /** At most this many rough files are offered, so that a large project folder does not slow the wizard down. */
    private const val MAX_ROUGH_FILES = 200

    // --- Answers ----------------------------------------------------------------------------------------------------

    /** Problems on the rough-stone page; empty if the answers can be used. */
    fun roughProblems(answers: WizardAnswers): List<WizardProblem> {
        val problems = ArrayList<WizardProblem>()
        if (answers.stoneName.isBlank()) problems += WizardProblem(WizardField.NAME, message("wizard.problem.name"))
        val material = answers.material
        if (material == null) problems += WizardProblem(WizardField.MATERIAL, message("wizard.problem.material"))
        if (answers.roughFile != null) return problems

        val sizes =
            listOf(
                Triple(WizardField.LENGTH, answers.length, EstimatedRough.AXIS_NAMES[0]),
                Triple(WizardField.WIDTH, answers.width, EstimatedRough.AXIS_NAMES[1]),
                Triple(WizardField.HEIGHT, answers.height, EstimatedRough.AXIS_NAMES[2]),
            )
        for ((field, text, label) in sizes) {
            val value = RoughFiles.number(text)
            if (value == null || value <= 0.0 || value > MAX_SIZE) problems += WizardProblem(field, message("wizard.problem.size", label))
        }
        if (answers.carats.isNotBlank()) {
            val carats = RoughFiles.number(answers.carats)
            if (carats == null || carats <= 0.0) {
                problems += WizardProblem(WizardField.CARATS, message("wizard.problem.carats"))
            } else if (problems.isEmpty() && material != null) {
                val measurements = measurements(answers)!!
                val maximum = RoughEstimate.maxCarats(measurements, material)
                val minimum = RoughEstimate.minCarats(measurements, material)
                if (carats > maximum) {
                    problems +=
                        WizardProblem(
                            WizardField.CARATS,
                            message("wizard.problem.heavy", material.displayName(Texts.language), RoughFiles.format(maximum, 2)),
                        )
                } else if (carats < minimum - RoughEstimate.WEIGHT_TOLERANCE) {
                    problems +=
                        WizardProblem(
                            WizardField.CARATS,
                            message("wizard.problem.light", material.displayName(Texts.language), RoughFiles.format(minimum, 2)),
                        )
                }
            }
        }
        return problems
    }

    /** Problems on the cut page. */
    fun cutProblems(answers: WizardAnswers): List<WizardProblem> {
        val margin = RoughFiles.number(answers.safetyMargin)
        return if (margin == null ||
            margin !in 0.0..3.0
        ) {
            listOf(WizardProblem(WizardField.MARGIN, message("wizard.problem.margin")))
        } else {
            emptyList()
        }
    }

    /** The measurements, or null if they are incomplete. */
    fun measurements(answers: WizardAnswers): RoughMeasurements? {
        val length = RoughFiles.number(answers.length) ?: return null
        val width = RoughFiles.number(answers.width) ?: return null
        val height = RoughFiles.number(answers.height) ?: return null
        return RoughMeasurements(length, width, height, RoughFiles.number(answers.carats))
    }

    /** The measurements of a rough model (from photos or STL): length × width × height of its bounding box, or null if the model is empty. */
    fun modelMeasurements(stone: RoughStone): RoughMeasurements? {
        val box = stone.grid.occupiedBox() ?: return null
        val (low, high) = box
        return RoughMeasurements(high.x - low.x, high.y - low.y, high.z - low.z, null)
    }

    fun request(
        answers: WizardAnswers,
        families: Set<CutFamily> = CutFamily.entries.toSet(),
    ): CutRequest =
        CutRequest(
            name = answers.stoneName.trim(),
            material = requireNotNull(answers.material) { message("wizard.problem.material") },
            clarity = answers.clarity,
            desired = answers.desiredCut,
            safetyMargin = RoughFiles.number(answers.safetyMargin) ?: 0.25,
            families = families,
            variety = answers.variety,
            color = answers.bodyColor,
        )

    /**
     * The rough stone for the check: the chosen model file, or an estimate from the measurements. Throws
     * [IllegalArgumentException] with a German message if it cannot be read or estimated.
     */
    fun rough(
        project: Project,
        answers: WizardAnswers,
    ): RoughInput {
        val material = requireNotNull(answers.material) { message("wizard.problem.material") }
        val path = answers.roughFile
        if (path != null) {
            val file =
                project.guessProjectDir()?.findFileByRelativePath(path)
                    ?: throw IllegalArgumentException(message("wizard.problem.rough.missing", path))
            val stone =
                try {
                    RoughFiles.read(file.name, file.contentsToByteArray())
                } catch (error: IOException) {
                    throw IllegalArgumentException(message("wizard.problem.rough.read", path, error.message ?: ""), error)
                }
            return RoughInput(stone, null, emptyList())
        }
        val measurements = requireNotNull(measurements(answers)) { message("wizard.problem.size", EstimatedRough.AXIS_NAMES[0]) }
        val estimate = RoughEstimate.stone(answers.stoneName.trim(), measurements, material)
        return RoughInput(estimate.stone, EstimatedRough.axisNames(Texts.language), estimate.notes)
    }

    /** Runs the check (the cut search); takes a few seconds, so call it with a progress indicator. */
    fun plan(
        project: Project,
        answers: WizardAnswers,
        families: Set<CutFamily> = CutFamily.entries.toSet(),
        progress: OptimizerProgress = OptimizerProgress { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): CutPlan {
        val rough = rough(project, answers)
        return CutPlanner.plan(rough.stone, request(answers, families), rough.axisNames, rough.notes, progress, cancelled)
    }

    /** Rough stone files in the project (project-relative paths), for the model choice on the first page. */
    fun roughFiles(project: Project): List<String> {
        val base = project.guessProjectDir() ?: return emptyList()
        val found = ArrayList<String>()
        VfsUtilCore.visitChildrenRecursively(
            base,
            object : VirtualFileVisitor<Unit>() {
                override fun visitFile(file: VirtualFile): Boolean {
                    if (found.size >= MAX_ROUGH_FILES) return false
                    if (file != base && file.isDirectory && (file.name.startsWith(".") || file.name in SKIPPED_FOLDERS)) return false
                    if (RoughFiles.isRough(file)) VfsUtilCore.getRelativePath(file, base)?.let { found += it }
                    return true
                }
            },
        )
        return found.sorted()
    }

    private val SKIPPED_FOLDERS = setOf("build", "out", "node_modules", "kontrolle")

    // --- Result -----------------------------------------------------------------------------------------------------

    /**
     * Saves the script for [plan] in the project folder, opens it and remembers it. [keepDesired] is the cutter's
     * answer when [CutPlan.needsDecision].
     */
    fun save(
        project: Project,
        plan: CutPlan,
        keepDesired: Boolean,
        answers: WizardAnswers,
    ): VirtualFile {
        val directory = project.guessProjectDir() ?: throw IOException(message("wizard.save.noFolder"))
        val chosen = plan.chosen(keepDesired)
        val family = chosen?.family ?: plan.request.desired ?: CutFamily.BRILLIANT
        val text = plan.script(keepDesired)
        val file =
            WriteCommandAction
                .writeCommandAction(project)
                .withName(message("wizard.save.command"))
                .compute(
                    ThrowableComputable<VirtualFile, IOException> {
                        val base = "${RoughFiles.fileName(plan.request.name)}-${RoughFiles.fileName(family.label(Texts.language))}"
                        val created = directory.createChildData(this, uniqueName(directory, base))
                        VfsUtil.saveText(created, text)
                        created
                    },
                )
        val summary =
            if (chosen == null) {
                message("wizard.summary.unfitted", plan.request.name, family.label(Texts.language))
            } else {
                message(
                    "wizard.summary",
                    plan.request.name,
                    family.label(Texts.language),
                    RoughFiles.format(chosen.width, 2),
                    RoughFiles.format(chosen.caratWeight, 2),
                )
            }
        CutWizardState.getInstance(project).finished(answers, VfsUtilCore.getRelativePath(file, directory) ?: file.name, summary)
        FileEditorManager.getInstance(project).openFile(file, true)
        return file
    }

    /** `base.grcode`, or `base-2.grcode` and so on if that exists. */
    internal fun uniqueName(
        directory: VirtualFile,
        base: String,
    ): String {
        val extension = GreencodeLanguage.FILE_EXTENSION
        var name = "$base.$extension"
        var number = 2
        while (directory.findChild(name) != null) name = "$base-${number++}.$extension"
        return name
    }

    /** Text above the figures on the result page. */
    fun headline(plan: CutPlan): String {
        val wish = plan.request.desired?.label(Texts.language) ?: ""
        val recommended = plan.recommended?.family
        val subject = recommended?.subject(Texts.language) ?: ""
        val obj = recommended?.objectForm(Texts.language) ?: ""
        return when (plan.outcome) {
            PlanOutcome.NO_WISH -> message("wizard.result.noWish", subject)
            PlanOutcome.DESIRED_FITS -> message("wizard.result.fits", wish)
            PlanOutcome.BETTER_CUT_FOUND -> message("wizard.result.better", subject.replaceFirstChar { it.uppercase() }, wish)
            PlanOutcome.DESIRED_NOT_FEASIBLE -> message("wizard.result.replaced", wish, obj)
            PlanOutcome.NOTHING_FITS -> message("wizard.result.nothing")
        }
    }

    // --- Starting -----------------------------------------------------------------------------------------------------

    /** Opens the wizard with the answers of the last run (from the File menu or the tool window). */
    fun start(project: Project) {
        val state = CutWizardState.getInstance(project)
        if (state.running || project.isDisposed) return
        state.running = true
        try {
            CutWizardDialog(project, state.answers).show()
        } finally {
            state.running = false
        }
    }

    /** Opens the wizard once the project is open, e.g. right after it was created. */
    fun startWhenOpened(project: Project) {
        val state = CutWizardState.getInstance(project)
        if (state.running) return
        state.running = true
        StartupManager.getInstance(project).runAfterOpened {
            ApplicationManager.getApplication().invokeLater(
                {
                    state.running = false
                    start(project)
                },
                ModalityState.nonModal(),
                project.disposed,
            )
        }
    }

    /** A new project: the wizard has never run in it, and its folder holds nothing but hidden settings folders. */
    fun shouldStartAutomatically(project: Project): Boolean {
        if (CutWizardState.getInstance(project).state.handled) return false
        val directory = project.guessProjectDir() ?: return false
        return isEmptyProjectFolder(directory)
    }

    internal fun isEmptyProjectFolder(directory: VirtualFile): Boolean = directory.children.all { it.name.startsWith(".") }
}
