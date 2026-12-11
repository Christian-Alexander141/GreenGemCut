package org.greengemcut.plugin.lang

import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement

/** Ctrl+B / Ctrl+click on a facet name in a `meet` list jumps to the line that declares the facet. */
class GreencodeGotoDeclarationHandler : GotoDeclarationHandler {
    override fun getGotoDeclarationTargets(
        sourceElement: PsiElement?,
        offset: Int,
        editor: Editor?,
    ): Array<PsiElement>? {
        val file = sourceElement?.containingFile as? GreencodePsiFile ?: return null
        val reference = GreencodeSyntaxTree.references(file).firstOrNull { offset >= it.span.start && offset <= it.span.end } ?: return null
        val declaration = GreencodeSyntaxTree.declarationOf(file, reference) ?: return null
        return file.findElementAt(declaration.nameSpan.start)?.let { arrayOf(it) }
    }
}
