package org.greengemcut.lang

enum class TokenKind {
    IDENTIFIER,
    NUMBER,
    STRING,
    LEFT_BRACE,
    RIGHT_BRACE,
    COMMA,
    PERCENT,
    DEGREE,

    /** `x` or `×` between two numbers, as in `14 x 10 mm`. */
    TIMES,
    END_OF_FILE,
}

/**
 * A lexical token. [newlineBefore] is true if a line break separates this token from the previous one;
 * the grammar itself ignores line breaks, but error recovery uses them to resynchronise at the next line.
 */
data class Token(
    val kind: TokenKind,
    val text: String,
    val span: Span,
    val newlineBefore: Boolean,
)

data class LexResult(
    val tokens: List<Token>,
    val diagnostics: List<Diagnostic>,
)

/** Splits Greencode source text into tokens. Line comments start with `//`. */
class Lexer(
    private val text: String,
) {
    private var pos = 0
    private var newlineBefore = true
    private val tokens = mutableListOf<Token>()
    private val diagnostics = mutableListOf<Diagnostic>()

    fun tokenize(): LexResult {
        while (true) {
            skipWhitespaceAndComments()
            if (pos >= text.length) break
            val start = pos
            val char = text[pos]
            when {
                char.isDigit() -> number(start)
                char == 'x' && isTimesAfterNumber() -> single(TokenKind.TIMES, start)
                char.isLetter() || char == '_' -> identifier(start)
                char == '"' -> string(start)
                char == '{' -> single(TokenKind.LEFT_BRACE, start)
                char == '}' -> single(TokenKind.RIGHT_BRACE, start)
                char == ',' -> single(TokenKind.COMMA, start)
                char == '%' -> single(TokenKind.PERCENT, start)
                char == '°' -> single(TokenKind.DEGREE, start)
                char == '×' -> single(TokenKind.TIMES, start)
                else -> {
                    pos++
                    diagnostics += Diagnostic.error("GC-E001", "Unerwartetes Zeichen '$char'.", Span(start, pos))
                }
            }
        }
        tokens += Token(TokenKind.END_OF_FILE, "", Span(text.length, text.length), newlineBefore = true)
        return LexResult(tokens, diagnostics)
    }

    private fun skipWhitespaceAndComments() {
        while (pos < text.length) {
            val char = text[pos]
            when {
                char == '\n' -> {
                    newlineBefore = true
                    pos++
                }

                char.isWhitespace() -> pos++

                char == '/' && text.startsWith("//", pos) -> while (pos < text.length && text[pos] != '\n') pos++

                else -> return
            }
        }
    }

    /** `14 x 10`, `14x10`: an `x` after a number, followed by a digit or space, is the dimension separator. */
    private fun isTimesAfterNumber(): Boolean {
        if (tokens.lastOrNull()?.kind != TokenKind.NUMBER) return false
        val next = text.getOrNull(pos + 1)
        return next == null || next.isDigit() || next.isWhitespace()
    }

    private fun number(start: Int) {
        while (pos < text.length && text[pos].isDigit()) pos++
        if (pos + 1 < text.length && text[pos] == '.' && text[pos + 1].isDigit()) {
            pos++
            while (pos < text.length && text[pos].isDigit()) pos++
        }
        add(TokenKind.NUMBER, start)
    }

    private fun identifier(start: Int) {
        while (pos < text.length && (text[pos].isLetterOrDigit() || text[pos] == '_' || text[pos] == '-')) pos++
        add(TokenKind.IDENTIFIER, start)
    }

    private fun string(start: Int) {
        pos++ // opening quote
        val value = StringBuilder()
        while (pos < text.length && text[pos] != '"' && text[pos] != '\n') {
            if (text[pos] == '\\' && pos + 1 < text.length && text[pos + 1] == '"') pos++
            value.append(text[pos])
            pos++
        }
        if (pos < text.length && text[pos] == '"') {
            pos++
        } else {
            diagnostics += Diagnostic.error("GC-E002", "Zeichenkette ist nicht abgeschlossen: '\"' fehlt.", Span(start, pos))
        }
        tokens += Token(TokenKind.STRING, value.toString(), Span(start, pos), newlineBefore)
        newlineBefore = false
    }

    private fun single(
        kind: TokenKind,
        start: Int,
    ) {
        pos++
        add(kind, start)
    }

    private fun add(
        kind: TokenKind,
        start: Int,
    ) {
        tokens += Token(kind, text.substring(start, pos), Span(start, pos), newlineBefore)
        newlineBefore = false
    }
}
