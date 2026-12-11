package org.greengemcut.plugin.lang

import com.intellij.ide.actions.CreateFileFromTemplateAction
import com.intellij.ide.actions.CreateFileFromTemplateDialog
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDirectory
import org.greengemcut.plugin.GreenGemCutBundle
import org.greengemcut.plugin.GreenGemCutIcons

/** File › New › Greencode-Schliff: a new `.grcode` file from a template with a simple round cut. */
class NewGreencodeFileAction :
    CreateFileFromTemplateAction(),
    DumbAware {
    override fun buildDialog(
        project: Project,
        directory: PsiDirectory,
        builder: CreateFileFromTemplateDialog.Builder,
    ) {
        builder
            .setTitle(GreenGemCutBundle.message("action.newFile.dialog"))
            .addKind(GreenGemCutBundle.message("action.newFile.kind.round"), GreenGemCutIcons.GREENCODE_FILE, TEMPLATE_ROUND)
            .addKind(GreenGemCutBundle.message("action.newFile.kind.empty"), GreenGemCutIcons.GREENCODE_FILE, TEMPLATE_EMPTY)
    }

    override fun getActionName(
        directory: PsiDirectory?,
        newName: String,
        templateName: String?,
    ): String = GreenGemCutBundle.message("action.newFile.command", newName)

    companion object {
        const val TEMPLATE_ROUND = "Greencode-Rundschliff"
        const val TEMPLATE_EMPTY = "Greencode-Leer"
    }
}
