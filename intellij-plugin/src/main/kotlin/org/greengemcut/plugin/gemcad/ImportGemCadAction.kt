package org.greengemcut.plugin.gemcad

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.InputValidator
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import org.greengemcut.compiler.gemcad.AscParser
import org.greengemcut.compiler.gemcad.GemCadImport
import org.greengemcut.compiler.gemcad.ImportOptions
import org.greengemcut.compiler.gemcad.ImportResult
import org.greengemcut.lang.Severity
import org.greengemcut.plugin.GreenGemCutBundle.message
import java.io.IOException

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

/**
 * File › Import GemCad design (.asc) … (in the project view context menu only on `.asc` files):
 * converts a GemCad design to Greencode with [GemCadImport], writes `<name>.grcode` next to the
 * `.asc` file (asks before overwriting) and opens it in the editor. The report is shown as a
 * notification of the group "GreenGemCut", errors as an error notification.
 *
 * No file type is registered for `.asc`: the extension is also used by other programs (e.g. PGP).
 */
class ImportGemCadAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        e.presentation.isEnabledAndVisible =
            e.project != null &&
            (e.place != ActionPlaces.PROJECT_VIEW_POPUP || isAsc(file))
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val source = e.getData(CommonDataKeys.VIRTUAL_FILE)?.takeIf { isAsc(it) } ?: chooseAsc(project) ?: return
        val widthMm = askWidth(project) ?: return
        val targetName = source.name.substringBeforeLast('.') + "." + GREENCODE_EXTENSION
        val existing = source.parent.findChild(targetName)
        if (existing != null) {
            val answer =
                Messages.showYesNoDialog(
                    project,
                    message("import.overwrite.content", targetName),
                    message("import.overwrite.title"),
                    Messages.getQuestionIcon(),
                )
            if (answer != Messages.YES) return
        }
        ImportTask(project, source, widthMm, overwrite = existing != null).queue()
    }

    private fun chooseAsc(project: Project): VirtualFile? {
        val descriptor =
            FileChooserDescriptorFactory
                .singleFile()
                .withTitle(message("import.choose.title"))
                .withFileFilter { it.extension.equals(ASC_EXTENSION, ignoreCase = true) }
        return FileChooser.chooseFile(descriptor, project, project.guessProjectDir())
    }

    /** Asks for the target width; returns null when the dialog is cancelled. */
    private fun askWidth(project: Project): Double? {
        val input =
            Messages.showInputDialog(
                project,
                message("import.width.prompt"),
                message("import.width.title"),
                Messages.getQuestionIcon(),
                DEFAULT_WIDTH.toString(),
                object : InputValidator {
                    override fun checkInput(input: String): Boolean = parseWidth(input) != null

                    override fun canClose(input: String): Boolean = checkInput(input)
                },
            )
        return input?.let { parseWidth(it) }
    }

    /** Converts the `.asc` file in the background, then writes and opens the `.grcode` file. */
    private class ImportTask(
        project: Project,
        private val source: VirtualFile,
        private val widthMm: Double,
        private val overwrite: Boolean,
    ) : Task.Backgroundable(project, message("import.task.title"), true) {
        private var result: ImportResult? = null

        override fun run(indicator: ProgressIndicator) {
            val bytes = runReadAction { source.contentsToByteArray() }
            result = convert(bytes, source.name, widthMm)
        }

        override fun onSuccess() {
            val outcome = result ?: return
            val errors = outcome.report.filter { it.severity == Severity.ERROR }
            if (errors.isNotEmpty() || outcome.greencode == null) {
                notify(
                    project,
                    message("import.failed.title"),
                    errors.joinToString("<br>") { StringUtil.escapeXmlEntities(it.message) },
                    NotificationType.ERROR,
                )
                return
            }
            // Writing happens here on the EDT, after run(): onThrowable does not see its errors.
            val written =
                try {
                    writeAndOpen(project, source, outcome, overwrite)
                } catch (error: IOException) {
                    notify(
                        project,
                        message("import.failed.title"),
                        message("import.failed.io", error.message ?: ""),
                        NotificationType.ERROR,
                    )
                    return
                } ?: return
            val notes = outcome.report.filter { it.severity != Severity.ERROR }
            val content =
                buildString {
                    append(message("import.done.content"))
                    if (notes.isNotEmpty()) {
                        append("<br>")
                        append(message("import.done.notes", notes.joinToString("<br>") { StringUtil.escapeXmlEntities(it.message) }))
                    }
                }
            notify(project, message("import.done.title", StringUtil.escapeXmlEntities(written.name)), content, NotificationType.INFORMATION)
        }

        override fun onThrowable(error: Throwable) {
            if (error is IOException) {
                notify(project, message("import.failed.title"), message("import.failed.io", error.message ?: ""), NotificationType.ERROR)
            } else {
                super.onThrowable(error)
            }
        }
    }

    companion object {
        const val ASC_EXTENSION = "asc"
        const val GREENCODE_EXTENSION = "grcode"
        const val DEFAULT_WIDTH = 10.0

        /** Width in mm from the dialog, with a decimal point or comma (`8,5`); null unless greater than 0. */
        fun parseWidth(input: String): Double? =
            input
                .trim()
                .replace(',', '.')
                .toDoubleOrNull()
                ?.takeIf { it > 0.0 }

        /** `.asc` is not a registered file type, so the check is by extension only. */
        fun isAsc(file: VirtualFile?): Boolean =
            file != null &&
                !file.isDirectory &&
                file.isInLocalFileSystem &&
                file.extension.equals(ASC_EXTENSION, ignoreCase = true)

        /** Decodes the `.asc` bytes and converts them; pure apart from the given bytes. */
        fun convert(
            bytes: ByteArray,
            fileName: String,
            widthMm: Double,
        ): ImportResult = GemCadImport.convert(AscParser.decode(bytes), fileName, ImportOptions(targetWidthMm = widthMm))

        /**
         * Writes `<name>.grcode` next to [source] through the VFS in a write action and opens it in the editor.
         * Returns null when [result] carries no Greencode or the target exists and must not be overwritten.
         */
        fun writeAndOpen(
            project: Project,
            source: VirtualFile,
            result: ImportResult,
            overwrite: Boolean,
        ): VirtualFile? {
            val greencode = result.greencode ?: return null
            val name = source.name.substringBeforeLast('.') + "." + GREENCODE_EXTENSION
            val file =
                WriteCommandAction
                    .writeCommandAction(project)
                    .withName(message("import.write.command"))
                    .compute(
                        ThrowableComputable<VirtualFile?, RuntimeException> {
                            val parent = source.parent
                            val existing = parent.findChild(name)
                            if (existing != null && !overwrite) return@ThrowableComputable null
                            val target = existing ?: parent.createChildData(this, name)
                            VfsUtil.saveText(target, greencode)
                            target
                        },
                    )
            if (file == null) return null
            FileEditorManager.getInstance(project).openFile(file, true)
            return file
        }
    }
}
