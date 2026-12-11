package org.greengemcut.lang

import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class HighlightingLexerTest {
    private fun referenceCuts(): List<File> =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))
            .listFiles { file -> file.extension == "grcode" }!!
            .sorted()
            .also { assertTrue(it.size >= 5) }

    private fun kinds(text: String) = HighlightingLexer.tokenize(text).map { it.kind to text.substring(it.start, it.end) }

    /** The significant tokens must be the parser's tokens; keywords are identifiers for the parser. */
    private fun assertSameTokensAsParser(text: String) {
        val editor =
            HighlightingLexer
                .tokenize(text)
                .filter { it.kind.isSignificant }
                .map { Triple(if (it.kind == HighlightKind.KEYWORD) "IDENTIFIER" else it.kind.name, it.start, it.end) }
        val parser =
            Lexer(text)
                .tokenize()
                .tokens
                .filter { it.kind != TokenKind.END_OF_FILE }
                .map { Triple(it.kind.name, it.span.start, it.span.end) }
        assertEquals(parser, editor, text)
    }

    @Test
    fun `every character belongs to exactly one token`() {
        for (file in referenceCuts()) {
            val text = file.readText()
            val tokens = HighlightingLexer.tokenize(text)
            assertEquals(0, tokens.first().start)
            assertEquals(text.length, tokens.last().end)
            tokens.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start, file.name) }
        }
    }

    @Test
    fun `significant tokens are those of the parser for the reference cuts`() {
        referenceCuts().forEach { assertSameTokensAsParser(it.readText()) }
    }

    @Test
    fun `significant tokens are those of the parser for random text`() {
        val alphabet = "greencode stone x×14.5 10x8 \"a\\\"b\n// c\n{},%° mm P1-2 _q ?/ \t"
        val random = Random(42)
        repeat(500) {
            assertSameTokensAsParser(String(CharArray(random.nextInt(0, 60)) { alphabet[random.nextInt(alphabet.length)] }))
        }
    }

    @Test
    fun `keywords, names, numbers, units and comments`() {
        assertEquals(
            listOf(
                HighlightKind.IDENTIFIER to "P1",
                HighlightKind.WHITESPACE to " ",
                HighlightKind.KEYWORD to "angle",
                HighlightKind.WHITESPACE to " ",
                HighlightKind.NUMBER to "43.5",
                HighlightKind.DEGREE to "°",
                HighlightKind.WHITESPACE to " ",
                HighlightKind.COMMENT to "// Haupt",
                HighlightKind.WHITESPACE to "\n",
                HighlightKind.BAD_CHARACTER to "?",
            ),
            kinds("P1 angle 43.5° // Haupt\n?"),
        )
    }

    @Test
    fun `frosted is a keyword`() {
        assertEquals(listOf(HighlightKind.KEYWORD to "frosted"), kinds("frosted"))
    }

    @Test
    fun `x is the dimension sign only after a number`() {
        assertEquals(HighlightKind.TIMES, kinds("14 x 10").first { it.second == "x" }.first)
        assertEquals(HighlightKind.TIMES, kinds("14x10")[1].first)
        assertEquals(HighlightKind.TIMES, kinds("14 // Länge\n x 10").first { it.second == "x" }.first)
        assertEquals(HighlightKind.IDENTIFIER, kinds("material x").last().first)
        assertEquals(HighlightKind.IDENTIFIER, kinds("14 xa").last().first)
    }

    @Test
    fun `unterminated string ends at the line end`() {
        assertEquals(listOf(HighlightKind.STRING to "\"Brillant", HighlightKind.WHITESPACE to "\n"), kinds("\"Brillant\n"))
    }

    @Test
    fun `restarting at any token with its state gives the same tokens`() {
        val text = referenceCuts().first { it.name.startsWith("04") }.readText() + "\noutline oval 14 x 10 mm"
        val all = HighlightingLexer.tokenize(text)
        val lexer = HighlightingLexer(text).start()
        val states = mutableListOf<Int>()
        while (lexer.kind != null) {
            states += lexer.state
            lexer.advance()
        }
        all.forEachIndexed { i, token ->
            val restarted = HighlightingLexer(text).start(token.start, states[i])
            val rest = mutableListOf<HighlightingLexer.HighlightToken>()
            while (true) {
                val kind = restarted.kind ?: break
                rest += HighlightingLexer.HighlightToken(kind, restarted.tokenStart, restarted.tokenEnd)
                restarted.advance()
            }
            assertEquals(all.drop(i), rest, "restart at token $i")
        }
    }

    @Test
    fun `every keyword is documented`() {
        val missing = GREENCODE_KEYWORDS.filter { KeywordDocs.of(it) == null }
        assertTrue(missing.isEmpty(), "Keywords without documentation: $missing")
        KeywordDocs.all.forEach { assertTrue(it.keyword in GREENCODE_KEYWORDS, it.keyword) }
    }
}
