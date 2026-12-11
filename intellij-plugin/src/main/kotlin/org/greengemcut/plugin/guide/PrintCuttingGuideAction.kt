package org.greengemcut.plugin.guide

import com.intellij.ide.BrowserUtil
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.viewer.PrintableGuide
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

private const val NOTIFICATIONS = "GreenGemCut"

private fun notify(
    project: Project,
    title: String,
    content: String,
    type: NotificationType,
) {
    NotificationGroupManager
        .getInstance()
        .getNotificationGroup(NOTIFICATIONS)
        .createNotification(title, content, type)
        .notify(project)
}

/** Notification contents are HTML: escape the diagnostic text, so a code like GC-E004 with "<version>" is not swallowed as a tag. */
internal fun failureText(diagnostic: String): String = message("guide.failed.content", StringUtil.escapeXmlEntities(diagnostic))

/**
 * Writes the printable cutting guide (self-contained HTML page with the four views, A4) next to the selected
 * `.grcode` file and opens it in the browser for printing (Ctrl+P). The page itself is produced by
 * [PrintableGuide], the same function the CLI uses for `--export anleitung`.
 */
class PrintCuttingGuideAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        e.presentation.isEnabledAndVisible =
            e.project != null &&
            file != null &&
            !file.isDirectory &&
            file.isInLocalFileSystem &&
            file.extension == GreencodeLanguage.FILE_EXTENSION
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val document = FileDocumentManager.getInstance().getDocument(file)
        if (document != null) FileDocumentManager.getInstance().saveDocument(document)
        val text = document?.text ?: String(file.contentsToByteArray())
        val target = file.parent.toNioPath().resolve(file.name.substringBeforeLast('.') + ".anleitung.html")
        GuideTask(project, SourceFile(file.name, text), target).queue()
    }

    /** Compiles the script, renders the page and writes it to [target] in the background. */
    private class GuideTask(
        project: Project,
        private val script: SourceFile,
        private val target: Path,
    ) : Task.Backgroundable(project, message("guide.task.title"), true) {
        private var written: VirtualFile? = null
        private var failure: String? = null

        override fun run(indicator: ProgressIndicator) {
            when (val outcome = PrintableGuide.render(GreencodeCompiler.compile(script))) {
                is PrintableGuide.Outcome.Page -> {
                    Files.writeString(target, outcome.html)
                    written = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(target)
                }

                is PrintableGuide.Outcome.Failed -> failure = outcome.message
            }
        }

        override fun onSuccess() {
            val file = written
            if (file == null) {
                notify(project, message("guide.failed.title"), failureText(failure ?: ""), NotificationType.ERROR)
                return
            }
            BrowserUtil.browse(file)
            notify(
                project,
                message("guide.saved.title", target.fileName.toString()),
                message("guide.saved.content"),
                NotificationType.INFORMATION,
            )
        }

        override fun onThrowable(error: Throwable) {
            if (error is IOException) {
                notify(project, message("guide.failed.title"), message("guide.failed.io", error.message ?: ""), NotificationType.ERROR)
            } else {
                super.onThrowable(error)
            }
        }
    }
}
