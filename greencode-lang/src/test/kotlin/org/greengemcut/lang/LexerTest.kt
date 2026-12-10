package org.greengemcut.lang

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LexerTest {
    private fun kinds(text: String) = Lexer(text).tokenize().tokens.map { it.kind }

    private fun texts(text: String) =
        Lexer(text)
            .tokenize()
            .tokens
            .dropLast(1)
            .map { it.text }

    @Test
    fun `facet line is split into tokens`() {
        assertEquals(
            listOf("P1", "angle", "43.5", "°", "index", "96", ",", "12", "meet", "G1", ",", "C-2"),
            texts("P1 angle 43.5° index 96, 12 meet G1, C-2"),
        )
    }

    @Test
    fun `times between numbers in all spellings`() {
        val expected = listOf(TokenKind.NUMBER, TokenKind.TIMES, TokenKind.NUMBER, TokenKind.END_OF_FILE)
        assertEquals(expected, kinds("14 x 10"))
        assertEquals(expected, kinds("14x10"))
        assertEquals(expected, kinds("14 × 10"))
    }

    @Test
    fun `x that is not a dimension separator is an identifier`() {
        assertEquals(listOf(TokenKind.IDENTIFIER, TokenKind.END_OF_FILE), kinds("x1"))
        assertEquals(listOf(TokenKind.NUMBER, TokenKind.IDENTIFIER, TokenKind.END_OF_FILE), kinds("10 xy"))
    }

    @Test
    fun `comments are skipped and line breaks are remembered`() {
        val tokens = Lexer("gear 96 // Teilscheibe\nsymmetry 8").tokenize().tokens
        assertEquals(listOf("gear", "96", "symmetry", "8", ""), tokens.map { it.text })
        assertEquals(listOf(true, false, true, false, true), tokens.map { it.newlineBefore })
    }

    @Test
    fun `strings support escaped quotes`() {
        val token = Lexer("\"Der \\\"Stern\\\"\"").tokenize().tokens.first()
        assertEquals(TokenKind.STRING, token.kind)
        assertEquals("Der \"Stern\"", token.text)
    }

    @Test
    fun `unterminated string is reported`() {
        val result = Lexer("stone \"Rund\n{").tokenize()
        assertEquals(listOf("GC-E002"), result.diagnostics.map { it.code })
        assertTrue(result.tokens.any { it.kind == TokenKind.LEFT_BRACE }, "lexing continues on the next line")
    }

    @Test
    fun `unexpected character is reported with its position`() {
        val result = Lexer("gear 96 #").tokenize()
        val diagnostic = result.diagnostics.single()
        assertEquals("GC-E001", diagnostic.code)
        assertEquals(Span(8, 9), diagnostic.span)
    }
}
