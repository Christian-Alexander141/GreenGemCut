package org.greengemcut.plugin.picture

import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.CheckinProjectPanel
import com.intellij.openapi.vcs.changes.ChangeListManager
import com.intellij.openapi.vcs.changes.CommitContext
import com.intellij.openapi.vcs.changes.ui.BooleanCommitOption
import com.intellij.openapi.vcs.checkin.CheckinHandler
import com.intellij.openapi.vcs.checkin.CheckinHandlerFactory
import com.intellij.openapi.vcs.checkin.CommitCheck
import com.intellij.openapi.vcs.checkin.CommitInfo
import com.intellij.openapi.vcs.checkin.CommitProblem
import com.intellij.openapi.vcs.checkin.TextCommitProblem
import com.intellij.openapi.vcs.checkin.committedVirtualFiles
import com.intellij.openapi.vcs.ui.RefreshableOnComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.greengemcut.plugin.GreenGemCutBundle

/** Creates the [GemPictureCheckinHandler]; registered as `checkinHandlerFactory` in plugin.xml. */
class GemPictureCheckinHandlerFactory : CheckinHandlerFactory() {
    override fun createHandler(
        panel: CheckinProjectPanel,
        context: CommitContext,
    ): CheckinHandler = GemPictureCheckinHandler(panel.project)
}

/**
 * Commit-time picture update: offers the checkbox „Bilder der Schliffe aktualisieren“ in the commit dialog and,
 * as a [CommitCheck] in [CommitCheck.ExecutionOrder.MODIFICATION] order, re-renders the picture of every committed
 * Greencode file. If the picture is new or changed (now or when the file was saved) but not part of the commit,
 * a [CommitProblem] asks to select it too (the user can still commit).
 */
class GemPictureCheckinHandler(
    private val project: Project,
) : CheckinHandler(),
    CommitCheck {
    override fun getBeforeCheckinConfigurationPanel(): RefreshableOnComponent =
        BooleanCommitOption(
            project,
            GreenGemCutBundle.message("picture.option"),
            false,
            { isEnabled(project) },
            { setEnabled(project, it) },
        )

    override fun getExecutionOrder(): CommitCheck.ExecutionOrder = CommitCheck.ExecutionOrder.MODIFICATION

    override fun isEnabled(): Boolean = isEnabled(project)

    override suspend fun runCheck(commitInfo: CommitInfo): CommitProblem? {
        if (!isEnabled()) return null
        val files = runReadAction { commitInfo.committedVirtualFiles }
        val committedPaths = files.map { it.path }.toSet()
        val changes = ChangeListManager.getInstance(project)
        for (file in files) {
            if (file.extension != "grcode") continue
            val written =
                withContext(Dispatchers.Default) {
                    GemPictureUpdater.getInstance(project).update(file)
                }
            val picture = runReadAction { file.parent?.findChild(file.nameWithoutExtension + ".png") } ?: continue
            // Also a picture written earlier, on saving, that is still new or changed: the usual case.
            val open = written || changes.getChange(picture) != null || changes.isUnversioned(picture)
            if (open && picture.path !in committedPaths) {
                return TextCommitProblem(
                    GreenGemCutBundle.message("picture.commit.problem", file.name, picture.name),
                )
            }
        }
        return null
    }

    companion object {
        private const val ENABLED_KEY = "org.greengemcut.picture.update"

        fun isEnabled(project: Project): Boolean = PropertiesComponent.getInstance(project).getBoolean(ENABLED_KEY, true)

        fun setEnabled(
            project: Project,
            value: Boolean,
        ) = PropertiesComponent.getInstance(project).setValue(ENABLED_KEY, value, true)
    }
}
