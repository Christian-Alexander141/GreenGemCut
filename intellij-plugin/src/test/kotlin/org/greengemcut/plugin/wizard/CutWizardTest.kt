package org.greengemcut.plugin.wizard

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.startup.ProjectActivity
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.wm.ToolWindowEP
import com.intellij.platform.DirectoryProjectGenerator
import com.intellij.testFramework.VfsTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.Severity
import org.greengemcut.lang.SourceFile
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.materials.MaterialDatabase
import org.greengemcut.materials.Tone
import org.greengemcut.optimizer.Clarity
import org.greengemcut.optimizer.CutFamily
import org.greengemcut.optimizer.PlanOutcome
import org.greengemcut.optimizer.RoughEstimate
import org.greengemcut.optimizer.RoughMeasurements
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.rough.RoughFile

class CutWizardTest : BasePlatformTestCase() {
    private val answers =
        WizardAnswers(
            stoneName = "Probe",
            materialId = "quartz",
            length = "10",
            width = "8,5",
            height = "6",
            clarity = Clarity.VS,
            desiredCut = CutFamily.BRILLIANT,
        )

    /** Two cuts are enough to test the flow and keep the search short. */
    private val families = setOf(CutFamily.BRILLIANT, CutFamily.OVAL)

    /** Files created in the project folder; the light test project is shared between tests. */
    private val created = ArrayList<VirtualFile>()

    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
        resetState()
    }

    /** Resets the saved answers and the session flags; the light test project and its services outlive one test. */
    private fun resetState() {
        val state = CutWizardState.getInstance(project)
        state.loadState(CutWizardState.Data())
        state.pendingStart = false
        state.autoStarted = false
    }

    override fun tearDown() {
        try {
            WriteAction.runAndWait<Throwable> { created.filter { it.isValid }.forEach { it.delete(this) } }
            resetState()
        } catch (error: Throwable) {
            addSuppressedException(error)
        } finally {
            super.tearDown()
        }
    }

    // --- Answers -----------------------------------------------------------------------------------------------------

    fun testIncompleteAnswersAreReportedPerField() {
        val problems = CutWizard.roughProblems(WizardAnswers())

        assertEquals(
            listOf(WizardField.NAME, WizardField.LENGTH, WizardField.WIDTH, WizardField.HEIGHT),
            problems.map { it.field },
        )
        assertTrue(problems[1].message.contains("Länge"))
        assertEmpty(CutWizard.roughProblems(answers))
    }

    fun testAWeightTheMeasurementsCannotHoldIsReported() {
        val problem = CutWizard.roughProblems(answers.copy(carats = "50")).single()

        assertEquals(WizardField.CARATS, problem.field)
        assertTrue(problem.message, problem.message.contains("höchstens"))
        assertEmpty(CutWizard.roughProblems(answers.copy(carats = "1,5")))
    }

    fun testAWeightTooLightForTheEstimateIsReported() {
        val problem = CutWizard.roughProblems(answers.copy(carats = "0,5")).single()

        assertEquals(WizardField.CARATS, problem.field)
        assertTrue(problem.message, problem.message.contains("mindestens 1,13 ct"))
        assertEmpty(CutWizard.roughProblems(answers.copy(carats = "1,13")))
    }

    fun testTheSafetyMarginMustBeSensible() {
        assertEquals(WizardField.MARGIN, CutWizard.cutProblems(answers.copy(safetyMargin = "5")).single().field)
        assertEmpty(CutWizard.cutProblems(answers.copy(safetyMargin = "0,3")))
    }

    fun testACancelledWizardKeepsItsAnswers() {
        val state = CutWizardState.getInstance(project)
        val entered = answers.copy(desiredCut = null, carats = "2,1", clarity = Clarity.P1)

        state.cancelled(entered)

        assertEquals(entered, state.answers)
        assertTrue(state.state.handled)
    }

    fun testVarietyAndColourAreRememberedAndPassedOn() {
        val state = CutWizardState.getInstance(project)
        val entered = answers.copy(varietyId = "amethyst", colorHue = "violet", colorTone = "dark")

        state.cancelled(entered)

        assertEquals(entered, state.answers)
        val request = CutWizard.request(entered)
        assertEquals("amethyst", request.variety?.id)
        assertEquals(BodyColor.Named(Hue.VIOLET, Tone.DARK), request.color)
        // A variety of another material and an open colour are ignored.
        val other = CutWizard.request(answers.copy(varietyId = "emerald", colorHue = ""))
        assertNull(other.variety)
        assertNull(other.color)
    }

    // --- Check and result --------------------------------------------------------------------------------------------

    fun testTheSkeletonIsCreatedInTheProjectAndOpened() {
        val plan = CutWizard.plan(project, answers, families)
        assertTrue(plan.outcome.toString(), plan.outcome != PlanOutcome.NOTHING_FITS)

        val file = CutWizard.save(project, plan, keepDesired = true, answers = answers)
        created += file

        assertEquals(project.guessProjectDir(), file.parent)
        assertTrue(file.name, file.name.startsWith("probe-") && file.name.endsWith(".grcode"))
        val text = String(file.contentsToByteArray())
        assertTrue(text.contains("// Angelegt mit dem Schliff-Assistenten."))
        assertTrue(text.contains("// Reinheit: VS"))
        val result = GreencodeCompiler.compile(SourceFile(file.name, text))
        assertNotNull(result.gem)
        assertEmpty(result.diagnostics.filter { it.severity == Severity.ERROR })
        assertTrue(FileEditorManager.getInstance(project).selectedFiles.contains(file))

        val state = CutWizardState.getInstance(project).state
        assertEquals(file.name, state.lastScript)
        assertTrue(state.lastSummary!!, state.lastSummary!!.startsWith("Probe: "))
        assertTrue(state.handled)

        // A second run does not overwrite the first file.
        val second = CutWizard.save(project, plan, keepDesired = true, answers = answers)
        created += second
        assertEquals(file.nameWithoutExtension + "-2.grcode", second.name)
    }

    fun testARoughModelInTheProjectIsOfferedAndUsed() {
        val quartz = MaterialDatabase.builtIn.find("quartz")!!
        val model = RoughEstimate.stone("Gescannt", RoughMeasurements(9.0, 7.0, 6.0), quartz).stone
        val folder = project.guessProjectDir()!!
        created += VfsTestUtil.createDir(folder, "rohsteine")
        VfsTestUtil.createFile(folder, "rohsteine/gescannt.rough.json", RoughFile.write(model))

        assertEquals(listOf("rohsteine/gescannt.rough.json"), CutWizard.roughFiles(project))

        val withModel = answers.copy(roughFile = "rohsteine/gescannt.rough.json", length = "", width = "", height = "")
        assertEmpty(CutWizard.roughProblems(withModel))
        val rough = CutWizard.rough(project, withModel)
        assertEquals(model.volume, rough.stone.volume, model.volume * 0.01)
        assertNull("positions are given in model coordinates", rough.axisNames)
    }

    fun testAMissingRoughModelIsReported() {
        try {
            CutWizard.rough(project, answers.copy(roughFile = "fehlt.rough.json"))
            fail("missing model accepted")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("fehlt.rough.json"))
        }
    }

    // --- Starting ----------------------------------------------------------------------------------------------------

    fun testTheWizardStartsByItselfOnlyInANewEmptyProject() {
        val empty = myFixture.tempDirFixture.findOrCreateDir("neu")
        myFixture.tempDirFixture.findOrCreateDir("neu/.idea")
        assertTrue(CutWizard.isEmptyProjectFolder(empty))

        myFixture.tempDirFixture.createFile("neu/stein.grcode", "greencode 0.1")
        assertFalse(CutWizard.isEmptyProjectFolder(empty))

        CutWizardState.getInstance(project).cancelled(answers)
        assertFalse(CutWizard.shouldStartAutomatically(project))
    }

    fun testTheWizardCanBeStartedFromTheFileMenuTheToolWindowAndANewProject() {
        val action = ActionManager.getInstance().getAction("GreenGemCut.CutWizard")
        assertInstanceOf(action, StartCutWizardAction::class.java)
        val fileMenu = ActionManager.getInstance().getAction("FileMenu") as DefaultActionGroup
        assertTrue(fileMenu.childActionsOrStubs.any { ActionManager.getInstance().getId(it) == "GreenGemCut.CutWizard" })

        val toolWindow = ToolWindowEP.EP_NAME.extensionList.single { it.id == "GreenGemCut.CutWizard" }
        assertEquals("left", toolWindow.anchor)

        val generators = ExtensionPointName<DirectoryProjectGenerator<*>>("com.intellij.directoryProjectGenerator").extensionList
        assertTrue(generators.any { it is GreencodeProjectGenerator })
        // Only this extension is created: the list of startup activities also holds older kinds of activity.
        assertNotNull(ExtensionPointName<ProjectActivity>("com.intellij.postStartupActivity").findExtension(CutWizardStartup::class.java))
    }

    fun testMarkedByTheGeneratorTheWizardStartsExactlyOnce() {
        val state = CutWizardState.getInstance(project)
        state.cancelled(answers) // handled: no automatic start in a non-empty project
        assertFalse(CutWizard.shouldStartAutomatically(project))

        var starts = 0
        val startup = CutWizardStartup()
        // The platform opens the project before it calls the generator, so the startup activity may come first:
        // nothing is marked yet, so nothing starts.
        startup.startIfRequested(project) { starts++ }
        assertEquals(0, starts)

        // The generator marks the start (in tests it does not open the dialog itself).
        GreencodeProjectGenerator().generateProject(project, project.guessProjectDir() ?: error("no project dir"), Any(), myFixture.module)
        assertTrue(state.pendingStart)
        assertFalse(state.running)

        startup.startIfRequested(project) { starts++ }
        assertEquals(1, starts)
        assertFalse(state.pendingStart)
        // Whoever comes second, the wizard opens only once per session.
        state.pendingStart = true
        startup.startIfRequested(project) { starts++ }
        assertEquals(1, starts)
    }

    fun testTheToolWindowShowsTheLastResult() {
        val panel = CutWizardPanel(project, testRootDisposable)
        assertTrue(panel.statusText, panel.statusText.contains("Noch kein Stein"))

        CutWizardState.getInstance(project).finished(answers, "probe-rundbrillant.grcode", "Probe: Rundbrillant, 7,80 mm, 1,20 ct")

        assertTrue(panel.statusText, panel.statusText.contains("Probe: Rundbrillant, 7,80 mm, 1,20 ct"))
    }
}
