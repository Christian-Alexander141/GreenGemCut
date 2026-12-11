package org.greengemcut.plugin.lang

import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.greengemcut.lang.HighlightKind

class GreencodeTokenType(
    debugName: String,
) : IElementType(debugName, GreencodeIdeLanguage)

/** Token types of the editor lexer, one per [HighlightKind]; white space and bad characters use the platform's types. */
object GreencodeTokenTypes {
    val KEYWORD = GreencodeTokenType("KEYWORD")
    val IDENTIFIER = GreencodeTokenType("IDENTIFIER")
    val NUMBER = GreencodeTokenType("NUMBER")
    val STRING = GreencodeTokenType("STRING")
    val LEFT_BRACE = GreencodeTokenType("LEFT_BRACE")
    val RIGHT_BRACE = GreencodeTokenType("RIGHT_BRACE")
    val COMMA = GreencodeTokenType("COMMA")
    val PERCENT = GreencodeTokenType("PERCENT")
    val DEGREE = GreencodeTokenType("DEGREE")
    val TIMES = GreencodeTokenType("TIMES")
    val COMMENT = GreencodeTokenType("COMMENT")

    val COMMENTS: TokenSet = TokenSet.create(COMMENT)
    val STRINGS: TokenSet = TokenSet.create(STRING)
    val UNITS: TokenSet = TokenSet.create(PERCENT, DEGREE, TIMES)

    fun of(kind: HighlightKind): IElementType =
        when (kind) {
            HighlightKind.KEYWORD -> KEYWORD
            HighlightKind.IDENTIFIER -> IDENTIFIER
            HighlightKind.NUMBER -> NUMBER
            HighlightKind.STRING -> STRING
            HighlightKind.LEFT_BRACE -> LEFT_BRACE
            HighlightKind.RIGHT_BRACE -> RIGHT_BRACE
            HighlightKind.COMMA -> COMMA
            HighlightKind.PERCENT -> PERCENT
            HighlightKind.DEGREE -> DEGREE
            HighlightKind.TIMES -> TIMES
            HighlightKind.COMMENT -> COMMENT
            HighlightKind.WHITESPACE -> TokenType.WHITE_SPACE
            HighlightKind.BAD_CHARACTER -> TokenType.BAD_CHARACTER
        }
}
