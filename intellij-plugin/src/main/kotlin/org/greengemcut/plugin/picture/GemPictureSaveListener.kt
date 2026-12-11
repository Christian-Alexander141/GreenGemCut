package org.greengemcut.plugin.picture

import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileDocumentManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile

/** Forwards saved Greencode files to [GemPictureUpdater]; registered as a project listener in plugin.xml. */
class GemPictureSaveListener(
    private val project: Project,
) : FileDocumentManagerListener {
    override fun afterDocumentSaved(document: Document) {
        val file = FileDocumentManager.getInstance().getFile(document) ?: return
        GemPictureUpdater.getInstance(project).onSaved(file)
    }

    override fun fileWithNoDocumentChanged(file: VirtualFile) {
        GemPictureUpdater.getInstance(project).onSaved(file)
    }
}
