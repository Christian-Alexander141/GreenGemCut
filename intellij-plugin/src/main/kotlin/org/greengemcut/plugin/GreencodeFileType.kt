package org.greengemcut.plugin

import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.vfs.VirtualFile
import org.greengemcut.lang.GreencodeLanguage
import org.greengemcut.plugin.lang.GreencodeIdeLanguage
import javax.swing.Icon

/** File type of Greencode scripts (`.grcode`), with the editor support of [GreencodeIdeLanguage]. */
object GreencodeFileType : LanguageFileType(GreencodeIdeLanguage) {
    override fun getName(): String = GreencodeLanguage.NAME

    override fun getDescription(): String = GreenGemCutBundle.message("filetype.greencode.description")

    override fun getDefaultExtension(): String = GreencodeLanguage.FILE_EXTENSION

    override fun getIcon(): Icon = GreenGemCutIcons.GREENCODE_FILE

    fun isGreencode(file: VirtualFile?): Boolean = file != null && file.extension.equals(defaultExtension, ignoreCase = true)
}
