package org.greengemcut.plugin.lang

import com.intellij.lexer.LexerBase
import com.intellij.psi.tree.IElementType
import org.greengemcut.lang.HighlightingLexer

/** The editor lexer of the core module ([HighlightingLexer]) behind the platform's lexer interface. */
class GreencodeLexerAdapter : LexerBase() {
    private var buffer: CharSequence = ""
    private var bufferEnd = 0
    private var lexer = HighlightingLexer("")

    override fun start(
        buffer: CharSequence,
        startOffset: Int,
        endOffset: Int,
        initialState: Int,
    ) {
        this.buffer = buffer
        bufferEnd = endOffset
        lexer = HighlightingLexer(buffer, endOffset).start(startOffset, initialState)
    }

    override fun getState(): Int = lexer.state

    override fun getTokenType(): IElementType? = lexer.kind?.let(GreencodeTokenTypes::of)

    override fun getTokenStart(): Int = lexer.tokenStart

    override fun getTokenEnd(): Int = lexer.tokenEnd

    override fun advance() = lexer.advance()

    override fun getBufferSequence(): CharSequence = buffer

    override fun getBufferEnd(): Int = bufferEnd
}
