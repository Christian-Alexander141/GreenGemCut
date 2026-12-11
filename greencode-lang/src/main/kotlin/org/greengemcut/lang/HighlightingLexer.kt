package org.greengemcut.lang

/** Token kinds for syntax highlighting and editor support. Unlike [TokenKind], comments and white space are tokens too. */
enum class HighlightKind {
    KEYWORD,
    IDENTIFIER,
    NUMBER,
    STRING,
    LEFT_BRACE,
    RIGHT_BRACE,
    COMMA,
    PERCENT,
    DEGREE,
    TIMES,
    COMMENT,
    WHITESPACE,
    BAD_CHARACTER,
    ;

    /** True for tokens the parser sees; false for comments, white space and bad characters. */
    val isSignificant: Boolean get() = this != COMMENT && this != WHITESPACE && this != BAD_CHARACTER
}

/**
 * Splits Greencode text into tokens for an editor: every character belongs to exactly one token.
 *
 * It recognises the same tokens as [Lexer] (a test checks that) and can restart in the middle of a text,
 * as editors do after a change: [state] at the start of a token is all it needs to continue from there.
 * The state is 1 if the last significant token was a number (then an `x` is the dimension sign of `14 x 10`),
 * otherwise 0.
 */
class HighlightingLexer(
    private val text: CharSequence,
    private val endOffset: Int = text.length,
) {
    /** Kind of the current token; null after the end. */
    var kind: HighlightKind? = null
        private set
    var tokenStart: Int = 0
        private set
    var tokenEnd: Int = 0
        private set

    /** State at the start of the current token, see the class description. */
    var state: Int = STATE_DEFAULT
        private set

    private var nextState = STATE_DEFAULT

    /** Starts at [startOffset] in [initialState]; the first token is available afterwards. */
    fun start(
        startOffset: Int = 0,
        initialState: Int = STATE_DEFAULT,
    ): HighlightingLexer {
        tokenEnd = startOffset
        nextState = initialState
        advance()
        return this
    }

    /** Moves to the next token. */
    fun advance() {
        tokenStart = tokenEnd
        state = nextState
        if (tokenStart >= endOffset) {
            kind = null
            return
        }
        var pos = tokenStart
        val char = text[pos]
        kind =
            when {
                char.isWhitespace() -> {
                    while (pos < endOffset && text[pos].isWhitespace()) pos++
                    HighlightKind.WHITESPACE
                }

                char == '/' && pos + 1 < endOffset && text[pos + 1] == '/' -> {
                    while (pos < endOffset && text[pos] != '\n') pos++
                    HighlightKind.COMMENT
                }

                char.isDigit() -> {
                    while (pos < endOffset && text[pos].isDigit()) pos++
                    if (pos + 1 < endOffset && text[pos] == '.' && text[pos + 1].isDigit()) {
                        pos++
                        while (pos < endOffset && text[pos].isDigit()) pos++
                    }
                    HighlightKind.NUMBER
                }

                char == 'x' && state == STATE_AFTER_NUMBER && isTimes(pos) -> {
                    pos++
                    HighlightKind.TIMES
                }

                char.isLetter() || char == '_' -> {
                    while (pos < endOffset && (text[pos].isLetterOrDigit() || text[pos] == '_' || text[pos] == '-')) pos++
                    if (text.subSequence(tokenStart, pos).toString() in
                        GREENCODE_KEYWORDS
                    ) {
                        HighlightKind.KEYWORD
                    } else {
                        HighlightKind.IDENTIFIER
                    }
                }

                char == '"' -> {
                    pos++
                    while (pos < endOffset && text[pos] != '"' && text[pos] != '\n') {
                        if (text[pos] == '\\' && pos + 1 < endOffset && text[pos + 1] == '"') pos++
                        pos++
                    }
                    if (pos < endOffset && text[pos] == '"') pos++
                    HighlightKind.STRING
                }

                else -> {
                    pos++
                    when (char) {
                        '{' -> HighlightKind.LEFT_BRACE
                        '}' -> HighlightKind.RIGHT_BRACE
                        ',' -> HighlightKind.COMMA
                        '%' -> HighlightKind.PERCENT
                        '°' -> HighlightKind.DEGREE
                        '×' -> HighlightKind.TIMES
                        else -> HighlightKind.BAD_CHARACTER
                    }
                }
            }
        tokenEnd = pos
        val current = kind!!
        if (current.isSignificant) nextState = if (current == HighlightKind.NUMBER) STATE_AFTER_NUMBER else STATE_DEFAULT
    }

    /** `14 x 10`, `14x10`: an `x` after a number, followed by a digit, white space or the end, is the dimension sign. */
    private fun isTimes(pos: Int): Boolean {
        val next = if (pos + 1 < endOffset) text[pos + 1] else null
        return next == null || next.isDigit() || next.isWhitespace()
    }

    /** One token with its text range. */
    data class HighlightToken(
        val kind: HighlightKind,
        val start: Int,
        val end: Int,
    )

    companion object {
        const val STATE_DEFAULT = 0
        const val STATE_AFTER_NUMBER = 1

        /** All tokens of [text], for code that does not need to restart in the middle. */
        fun tokenize(text: CharSequence): List<HighlightToken> {
            val lexer = HighlightingLexer(text).start()
            return buildList {
                while (true) {
                    val kind = lexer.kind ?: break
                    add(HighlightToken(kind, lexer.tokenStart, lexer.tokenEnd))
                    lexer.advance()
                }
            }
        }
    }
}
