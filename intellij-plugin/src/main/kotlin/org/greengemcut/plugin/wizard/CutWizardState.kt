package org.greengemcut.plugin.wizard

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.util.EventDispatcher
import org.greengemcut.optimizer.Clarity
import org.greengemcut.optimizer.CutFamily
import java.util.EventListener

/**
 * What the cut wizard remembers per project: the last answers (so that a cancelled wizard starts again where it
 * stopped), whether it has already run, and the script it created last. Stored in `.idea/greengemcut.xml`.
 */
@Service(Service.Level.PROJECT)
@State(name = "GreenGemCutCutWizard", storages = [Storage("greengemcut.xml")])
class CutWizardState : SimplePersistentStateComponent<CutWizardState.Data>(Data()) {
    class Data : BaseState() {
        var stoneName by string()
        var captureMethod by string()
        var material by string()
        var variety by string()
        var colorHue by string()
        var colorTone by string()
        var roughFile by string()
        var length by string()
        var width by string()
        var height by string()
        var carats by string()
        var clarity by string()
        var desiredCut by string()
        var safetyMargin by string()

        /** The wizard was finished or cancelled at least once: it no longer starts by itself. */
        var handled by property(false)

        /** Project-relative path of the last script the wizard created. */
        var lastScript by string()

        /** One line about the last result, for the tool window. */
        var lastSummary by string()
    }

    fun interface Listener : EventListener {
        fun changed()
    }

    private val listeners = EventDispatcher.create(Listener::class.java)

    /** Set while the wizard is open or about to open, so that it never runs twice at once. */
    @Volatile
    var running = false

    /**
     * Set by [GreencodeProjectGenerator] when a new project is created: the wizard starts once the project is
     * open (from [CutWizardStartup]). Not persisted – only relevant between project creation and startup.
     */
    @Volatile
    var pendingStart = false

    /** The automatic start ([CutWizardStartup.startIfRequested]) happened in this session; at most once per project. */
    @Volatile
    var autoStarted = false

    var answers: WizardAnswers
        get() =
            WizardAnswers(
                stoneName = state.stoneName.orEmpty(),
                captureMethod =
                    state.captureMethod?.let { name ->
                        CaptureMethod.entries.firstOrNull { it.name == name }
                    } ?: CaptureMethod.MEASUREMENTS,
                materialId = state.material ?: WizardAnswers.DEFAULT_MATERIAL,
                varietyId = state.variety.orEmpty(),
                colorHue = state.colorHue.orEmpty(),
                colorTone = state.colorTone ?: WizardAnswers.DEFAULT_TONE,
                roughFile = state.roughFile,
                length = state.length.orEmpty(),
                width = state.width.orEmpty(),
                height = state.height.orEmpty(),
                carats = state.carats.orEmpty(),
                clarity = state.clarity?.let { name -> Clarity.entries.firstOrNull { it.name == name } } ?: WizardAnswers.DEFAULT_CLARITY,
                desiredCut =
                    when (val cut = state.desiredCut) {
                        null -> WizardAnswers.DEFAULT_CUT
                        NO_WISH -> null
                        else -> CutFamily.entries.firstOrNull { it.name == cut } ?: WizardAnswers.DEFAULT_CUT
                    },
                safetyMargin = state.safetyMargin ?: WizardAnswers.DEFAULT_MARGIN,
            )
        set(value) {
            state.stoneName = value.stoneName
            state.captureMethod = value.captureMethod.name
            state.material = value.materialId
            state.variety = value.varietyId
            state.colorHue = value.colorHue
            state.colorTone = value.colorTone
            state.roughFile = value.roughFile
            state.length = value.length
            state.width = value.width
            state.height = value.height
            state.carats = value.carats
            state.clarity = value.clarity.name
            state.desiredCut = value.desiredCut?.name ?: NO_WISH
            state.safetyMargin = value.safetyMargin
            fireChanged()
        }

    /** The wizard was closed without creating a script; the answers are kept for the next start. */
    fun cancelled(answers: WizardAnswers) {
        state.handled = true
        this.answers = answers
    }

    /** The wizard created [script] (project-relative path). */
    fun finished(
        answers: WizardAnswers,
        script: String,
        summary: String,
    ) {
        state.handled = true
        state.lastScript = script
        state.lastSummary = summary
        this.answers = answers
    }

    fun addListener(
        parent: Disposable,
        listener: Listener,
    ) = listeners.addListener(listener, parent)

    private fun fireChanged() = listeners.multicaster.changed()

    companion object {
        private const val NO_WISH = "NONE"

        fun getInstance(project: Project): CutWizardState = project.service()
    }
}
