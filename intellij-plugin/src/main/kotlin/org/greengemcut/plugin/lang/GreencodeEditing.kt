package org.greengemcut.plugin.lang

import com.intellij.lang.BracePair
import com.intellij.lang.Commenter
import com.intellij.lang.PairedBraceMatcher
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IElementType

/** Ctrl+/ comments lines with `//`; Greencode has no block comments. */
class GreencodeCommenter : Commenter {
    override fun getLineCommentPrefix(): String = "// "

    override fun getBlockCommentPrefix(): String? = null

    override fun getBlockCommentSuffix(): String? = null

    override fun getCommentedBlockCommentPrefix(): String? = null

    override fun getCommentedBlockCommentSuffix(): String? = null
}

/** Highlights the matching brace of `stone`, `pavilion` and `crown` blocks. */
class GreencodeBraceMatcher : PairedBraceMatcher {
    override fun getPairs(): Array<BracePair> = arrayOf(BracePair(GreencodeTokenTypes.LEFT_BRACE, GreencodeTokenTypes.RIGHT_BRACE, true))

    override fun isPairedBracesAllowedBeforeType(
        lbraceType: IElementType,
        contextType: IElementType?,
    ): Boolean = true

    override fun getCodeConstructStart(
        file: PsiFile?,
        openingBraceOffset: Int,
    ): Int = openingBraceOffset
}

/** Folds the `stone`, `pavilion` and `crown` blocks. */
class GreencodeFoldingBuilder : FoldingBuilderEx() {
    override fun buildFoldRegions(
        root: PsiElement,
        document: Document,
        quick: Boolean,
    ): Array<FoldingDescriptor> {
        val file = root.containingFile ?: return FoldingDescriptor.EMPTY_ARRAY
        val stone = GreencodeSyntaxTree.of(file).file.stone ?: return FoldingDescriptor.EMPTY_ARRAY
        val blocks = listOf(stone.span) + stone.tiers.map { it.span }
        val text = document.charsSequence
        return blocks
            .mapNotNull { span ->
                val open = (span.start until span.end).firstOrNull { text[it] == '{' } ?: return@mapNotNull null
                val close = span.end - 1
                if (close <= open + 1 || close >= text.length || text[close] != '}') return@mapNotNull null
                if (document.getLineNumber(open) == document.getLineNumber(close)) return@mapNotNull null
                val node = file.findElementAt(open)?.node ?: return@mapNotNull null
                FoldingDescriptor(node, TextRange(open, close + 1), null, "{…}")
            }.toTypedArray()
    }

    override fun getPlaceholderText(node: com.intellij.lang.ASTNode): String = "{…}"

    override fun isCollapsedByDefault(node: com.intellij.lang.ASTNode): Boolean = false
}
