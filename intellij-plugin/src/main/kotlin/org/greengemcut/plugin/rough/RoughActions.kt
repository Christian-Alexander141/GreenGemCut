package org.greengemcut.plugin.rough

import com.intellij.ide.actions.RevealFileAction
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import org.greengemcut.optimizer.CutOptimizer
import org.greengemcut.optimizer.OptimizerProgress
import org.greengemcut.optimizer.OptimizerResult
import org.greengemcut.optimizer.OptimizerSettings
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.rough.RoughFile
import org.greengemcut.rough.RoughStone
import org.greengemcut.scan.PhotoScan
import org.greengemcut.scan.PhotoSource
import org.greengemcut.scan.ScanException
import org.greengemcut.scan.ScanProgress
import org.greengemcut.scan.ScanResult
import org.greengemcut.scan.ScanSettings
import org.greengemcut.scan.ScanSheet
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

private const val NOTIFICATIONS = "GreenGemCut"

/** The core modules stop with [java.util.concurrent.CancellationException]; IntelliJ expects its own exception. */
private inline fun <T> cancellable(block: () -> T): T =
    try {
        block()
    } catch (_: java.util.concurrent.CancellationException) {
        throw ProcessCanceledException()
    }

private fun notify(
    project: Project,
    title: String,
    content: String,
    type: NotificationType,
    vararg actions: NotificationAction,
) {
    val notification = NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATIONS).createNotification(title, content, type)
    actions.forEach { notification.addAction(it) }
    notification.notify(project)
}

/** Saves the scan sheet as PDF and opens it for printing. */
class PrintScanSheetAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        val descriptor = FileSaverDescriptor(message("sheet.save.title"), message("sheet.save.description"), "pdf")
        val target =
            FileChooserFactory
                .getInstance()
                .createSaveFileDialog(
                    descriptor,
                    project,
                ).save(project?.guessProjectDir(), "scanbogen.pdf")
        val file = target?.file?.toPath() ?: return
        try {
            Files.write(file, ScanSheet.pdf())
        } catch (error: IOException) {
            Messages.showErrorDialog(project, message("sheet.save.failed", error.message ?: ""), message("sheet.save.title"))
            return
        }
        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(file)
        RevealFileAction.openFile(file)
        if (project !=
            null
        ) {
            notify(project, message("sheet.saved.title"), message("sheet.saved.content", file.name), NotificationType.INFORMATION)
        }
    }
}

/** Computes a rough stone from photos on the scan sheet and saves it next to the photos. */
class ScanPhotosAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        e.presentation.isEnabledAndVisible =
            e.project != null &&
            (e.place != ActionPlaces.PROJECT_VIEW_POPUP || file?.isDirectory == true)
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val selected = e.getData(CommonDataKeys.VIRTUAL_FILE)?.takeIf { it.isDirectory }?.toNioPath()
        val dialog = ScanPhotosDialog(project, selected)
        if (!dialog.showAndGet()) return
        ScanTask(project, dialog.folder, dialog.settings).queue()
    }
}

/** Finds the best cuts for a rough stone (from photos or an STL file) and offers to save them as Greencode. */
class SuggestCutAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        e.presentation.isEnabledAndVisible =
            e.project != null &&
            (e.place != ActionPlaces.PROJECT_VIEW_POPUP || RoughFiles.isRough(file))
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file =
            e.getData(CommonDataKeys.VIRTUAL_FILE)?.takeIf { RoughFiles.isRough(it) }
                ?: chooseRough(project)
                ?: return
        suggest(project, file.toNioPath())
    }

    private fun chooseRough(project: Project): VirtualFile? {
        val descriptor =
            FileChooserDescriptorFactory
                .singleFile()
                .withTitle(message("suggest.choose.title"))
                .withFileFilter { RoughFiles.isRoughName(it.name) }
        return FileChooser.chooseFile(descriptor, project, project.guessProjectDir())
    }

    companion object {
        /** Asks for the settings and starts the search for the rough stone in [path]. */
        fun suggest(
            project: Project,
            path: Path,
        ) {
            val rough =
                try {
                    RoughFiles.read(path)
                } catch (error: IllegalArgumentException) {
                    Messages.showErrorDialog(project, error.message, message("suggest.read.failed"))
                    return
                } catch (error: IOException) {
                    Messages.showErrorDialog(project, error.message, message("suggest.read.failed"))
                    return
                }
            val dialog = SuggestCutDialog(project, rough)
            if (!dialog.showAndGet()) return
            OptimizeTask(project, rough, dialog.settings, path.parent).queue()
        }
    }
}

/** Runs the photo scan in the background, with progress and cancel. */
private class ScanTask(
    project: Project,
    private val folder: Path,
    private val settings: ScanSettings,
) : Task.Backgroundable(project, message("scan.task.title", settings.name), true) {
    private var result: ScanResult? = null
    private var roughFile: Path? = null
    private var controlFolder: Path? = null

    override fun run(indicator: ProgressIndicator) {
        indicator.isIndeterminate = false
        val photos = PhotoSource.folder(folder)
        val scan =
            cancellable {
                PhotoScan.scan(
                    photos,
                    settings,
                    ScanProgress { fraction, text ->
                        indicator.fraction = 0.9 * fraction
                        indicator.text2 = text
                    },
                ) { indicator.isCanceled }
            }
        val file = folder.resolve("${RoughFiles.fileName(settings.name)}.${RoughFile.EXTENSION}")
        Files.writeString(file, RoughFile.write(scan.stone))
        // Check images: the outlines and the model drawn on the photos
        val control = folder.resolve("kontrolle")
        indicator.text2 = message("scan.task.control")
        photos.forEachIndexed { n, photo ->
            indicator.checkCanceled()
            indicator.fraction = 0.9 + 0.1 * n / photos.size
            scan.controlImage(photo.name, photo.load())?.let { image ->
                PhotoScan.writePng(image, control.resolve(photo.name.substringBeforeLast('.') + "-kontrolle.png"))
            }
        }
        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(folder)?.refresh(false, true)
        result = scan
        roughFile = file
        controlFolder = control
    }

    override fun onSuccess() {
        val scan = result ?: return
        val file = roughFile ?: return
        val stone = scan.stone
        val size =
            stone.grid.occupiedBox()?.let { (low, high) ->
                message(
                    "scan.done.size",
                    RoughFiles.format(high.x - low.x, 2),
                    RoughFiles.format(high.y - low.y, 2),
                    RoughFiles.format(high.z, 2),
                )
            } ?: ""
        val used = scan.photos.count { it.used }
        val lines =
            listOf(
                message("scan.done.photos", used, scan.photos.size, RoughFiles.format(scan.reprojectionError, 2)),
                size,
                scan.dopDiameter?.let { message("scan.done.dop", RoughFiles.format(it, 2)) } ?: "",
            ).filter { it.isNotEmpty() } + scan.notes
        notify(
            project,
            message("scan.done.title", stone.name),
            lines.joinToString("<br>"),
            if (scan.notes.isEmpty()) NotificationType.INFORMATION else NotificationType.WARNING,
            NotificationAction.createSimpleExpiring(message("scan.done.suggest")) { SuggestCutAction.suggest(project, file) },
            NotificationAction.createSimple(message("scan.done.control")) { controlFolder?.let { RevealFileAction.openDirectory(it) } },
        )
    }

    override fun onThrowable(error: Throwable) {
        when (error) {
            is ScanException -> notify(project, message("scan.failed.title"), error.message ?: "", NotificationType.ERROR)
            is IOException ->
                notify(
                    project,
                    message("scan.failed.title"),
                    message("scan.failed.io", error.message ?: ""),
                    NotificationType.ERROR,
                )
            else -> super.onThrowable(error)
        }
    }
}

/** Runs the cut search in the background and shows the suggestions. */
private class OptimizeTask(
    project: Project,
    private val rough: RoughStone,
    private val settings: OptimizerSettings,
    private val directory: Path,
) : Task.Backgroundable(project, message("suggest.task.title", rough.name), true) {
    private var result: OptimizerResult? = null

    override fun run(indicator: ProgressIndicator) {
        indicator.isIndeterminate = false
        result =
            cancellable {
                CutOptimizer.optimize(
                    rough,
                    settings,
                    OptimizerProgress { fraction, text ->
                        indicator.fraction = fraction
                        indicator.text2 = text
                    },
                ) { indicator.isCanceled }
            }
    }

    override fun onSuccess() {
        val found = result ?: return
        if (found.suggestions.isEmpty()) {
            notify(
                project,
                message("suggest.none.title"),
                (found.notes + message("suggest.none.content")).joinToString("<br>"),
                NotificationType.WARNING,
            )
            return
        }
        CutSuggestionsDialog(project, found, directory).show()
    }
}
