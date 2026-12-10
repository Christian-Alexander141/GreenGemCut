package org.greengemcut.plugin.emulator

import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.wm.ToolWindowManager
import org.greengemcut.plugin.GreencodeFileType

/**
 * Shows the gem emulator the first time a Greencode file is opened in a project, without taking the focus.
 * If the user closes it afterwards, it stays closed.
 */
class OpenEmulatorOnGreencodeFile(
    private val project: Project,
) : FileEditorManagerListener {
    override fun fileOpened(
        source: FileEditorManager,
        file: VirtualFile,
    ) {
        if (!GreencodeFileType.isGreencode(file) || project.getUserData(SHOWN) == true) return
        project.putUserData(SHOWN, true)
        val manager = ToolWindowManager.getInstance(project)
        manager.invokeLater { manager.getToolWindow(GemToolWindowFactory.ID)?.show() }
    }

    private companion object {
        val SHOWN = Key.create<Boolean>("GreenGemCut.emulatorShown")
    }
}
