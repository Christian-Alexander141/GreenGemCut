package org.greengemcut.plugin.lang

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.extapi.psi.PsiFileBase
import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.Lexer
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet
import org.greengemcut.plugin.GreencodeFileType

/** A Greencode file in the IDE. */
class GreencodePsiFile(
    viewProvider: FileViewProvider,
) : PsiFileBase(viewProvider, GreencodeIdeLanguage) {
    override fun getFileType(): FileType = GreencodeFileType

    override fun toString(): String = "Greencode file"
}

/**
 * PSI for Greencode: a flat list of tokens under the file.
 *
 * The structure of a script comes from the parser of the core module ([org.greengemcut.lang.GreencodeParser]),
 * which the editor features call on the text; a second grammar for the IDE would only have to be kept in step.
 * The tokens are enough for comments, braces, completion and quick documentation.
 */
class GreencodeParserDefinition : ParserDefinition {
    override fun createLexer(project: Project?): Lexer = GreencodeLexerAdapter()

    override fun createParser(project: Project?): PsiParser =
        PsiParser { root, builder ->
            val file = builder.mark()
            while (!builder.eof()) builder.advanceLexer()
            file.done(root)
            builder.treeBuilt
        }

    override fun getFileNodeType(): IFileElementType = FILE

    override fun getCommentTokens(): TokenSet = GreencodeTokenTypes.COMMENTS

    override fun getStringLiteralElements(): TokenSet = GreencodeTokenTypes.STRINGS

    override fun createElement(node: ASTNode): PsiElement = ASTWrapperPsiElement(node)

    override fun createFile(viewProvider: FileViewProvider): PsiFile = GreencodePsiFile(viewProvider)

    companion object {
        val FILE = IFileElementType(GreencodeIdeLanguage)
    }
}
