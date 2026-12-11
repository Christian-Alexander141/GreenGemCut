package org.greengemcut.plugin.picture

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.FileStatus
import com.intellij.openapi.vcs.FileStatusManager
import com.intellij.openapi.vcs.ProjectLevelVcsManager
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.Alarm
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.viewer.GemPicture
import java.util.concurrent.ConcurrentHashMap

/**
 * Writes the picture `<name>.png` next to a saved `<name>.grcode` file: after a short pause the script is compiled
 * in the background and, if it has no errors and its hash differs from the one in the existing picture, the
 * realistic view is rendered and written. A new picture is added to the VCS without asking (into the active
 * change list). Runs as a project service; the commit check uses [update] directly.
 */
@Service(Service.Level.PROJECT)
class GemPictureUpdater(
    private val project: Project,
) : Disposable {
    private val alarm = Alarm(Alarm.ThreadToUse.POOLED_THREAD, this)

    /** Saved files waiting for the quiet time; "Save All" brings several at once. */
    private val pending = ConcurrentHashMap.newKeySet<VirtualFile>()

    /** Called when a file was saved; only versioned Greencode files schedule a picture update, and only with the switch on. */
    fun onSaved(file: VirtualFile) {
        if (file.extension != "grcode" || !GemPictureCheckinHandler.isEnabled(project) || !isVersioned(file)) return
        pending += file
        alarm.cancelAllRequests()
        alarm.addRequest({ updatePending() }, SAVE_DELAY_MS)
    }

    private fun updatePending() {
        val files = pending.toList()
        pending.removeAll(files.toSet())
        for (file in files) {
            if (project.isDisposed) return
            update(file)
        }
    }

    /**
     * Renders the picture for [file] and writes it next to the file if the script hash changed.
     * Returns true if a picture was written. Works without a VCS (the picture is then simply not added to it).
     */
    fun update(file: VirtualFile): Boolean {
        if (file.extension != "grcode" || !file.isValid) return false
        val parent = file.parent ?: return false
        val text = runReadAction { String(file.contentsToByteArray(), Charsets.UTF_8) }
        val result = GreencodeCompiler.compile(SourceFile(file.name, text))
        val png = GemPicture.render(result) ?: return false
        val hash = GemPicture.sha256(result.source.text)
        val pngName = file.nameWithoutExtension + ".png"
        val existing = runReadAction { parent.findChild(pngName) }
        if (existing != null) {
            val current = runReadAction { runCatching { GemPicture.sourceHash(existing.contentsToByteArray()) }.getOrNull() }
            if (current == hash) return false
        }
        val target =
            runWriteAction {
                val file2 = existing ?: parent.createChildData(this, pngName)
                file2.setBinaryContent(png)
                file2
            }
        VfsUtil.markDirtyAndRefresh(false, true, false, target)
        if (existing == null) {
            val vcs = ProjectLevelVcsManager.getInstance(project).getVcsFor(file)
            vcs?.checkinEnvironment?.scheduleUnversionedFilesForAddition(listOf(target))
        }
        return true
    }

    /** The file is under a VCS and neither unversioned ([FileStatus.UNKNOWN]) nor ignored. */
    private fun isVersioned(file: VirtualFile): Boolean {
        if (ProjectLevelVcsManager.getInstance(project).getVcsFor(file) == null) return false
        val status = FileStatusManager.getInstance(project).getStatus(file)
        return status != FileStatus.UNKNOWN && status != FileStatus.IGNORED
    }

    override fun dispose() {
        alarm.cancelAllRequests()
    }

    companion object {
        /** Quiet time after saving before the picture is rendered, in milliseconds. */
        const val SAVE_DELAY_MS = 2000

        fun getInstance(project: Project): GemPictureUpdater = project.getService(GemPictureUpdater::class.java)
    }
}
