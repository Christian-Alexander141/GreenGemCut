package org.greengemcut.plugin

import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.vfs.VirtualFile
import org.greengemcut.lang.GreencodeLanguage
import javax.swing.Icon

/**
 * File type of Greencode scripts (`.grcode`).
 *
 * For now a plain text type with its own icon; syntax highlighting and checks in the editor follow with the
 * language support (milestone M4).
 */
object GreencodeFileType : FileType {
    override fun getName(): String = GreencodeLanguage.NAME

    override fun getDescription(): String = GreenGemCutBundle.message("filetype.greencode.description")

    override fun getDefaultExtension(): String = GreencodeLanguage.FILE_EXTENSION

    override fun getIcon(): Icon = GreenGemCutIcons.GREENCODE_FILE

    override fun isBinary(): Boolean = false

    fun isGreencode(file: VirtualFile?): Boolean = file != null && file.extension.equals(defaultExtension, ignoreCase = true)
}
