package org.greengemcut.lang

data class ParseResult(
    val file: GreencodeFile,
    val diagnostics: List<Diagnostic>,
)

/** Parses Greencode source text. Never throws; problems are reported as diagnostics. */
object GreencodeParser {
    fun parse(text: String): ParseResult {
        val lexed = Lexer(text).tokenize()
        val parsed = Parser(lexed.tokens).parseFile()
        return ParseResult(parsed.file, lexed.diagnostics + parsed.diagnostics)
    }
}

/** Words with a fixed meaning; they cannot be used as facet names. */
val GREENCODE_KEYWORDS: Set<String> =
    setOf(
        "greencode",
        "stone",
        "material",
        "color",
        "gear",
        "symmetry",
        "mirror",
        "outline",
        "girdle",
        "pavilion",
        "crown",
        "angle",
        "index",
        "center",
        "depth",
        "level",
        "meet",
        "table",
        "ratio",
        "frosted",
        "mm",
    ) + OutlineShape.entries.map { it.keyword }

private class ParseFailure : RuntimeException(null, null, false, false)

private class Parser(
    private val tokens: List<Token>,
) {
    private var pos = 0
    private var statementStart = 0
    private val diagnostics = mutableListOf<Diagnostic>()

    private val peek: Token get() = tokens[pos]

    fun parseFile(): ParseResult {
        val header = parseHeader()
        val stone = parseStone()
        if (peek.kind != TokenKind.END_OF_FILE) {
            report("GC-E003", "Unerwarteter Text nach dem Ende des Steins.", peek.span)
        }
        return ParseResult(GreencodeFile(header, stone), diagnostics)
    }

    // --- File structure ---------------------------------------------------------------------------------------

    private fun parseHeader(): Header? {
        if (!isKeyword("greencode")) {
            report("GC-E004", "Die Datei muss mit 'greencode <version>' beginnen, z. B. 'greencode 0.1'.", peek.span)
            return null
        }
        val keyword = advance()
        if (peek.kind != TokenKind.NUMBER) {
            report("GC-E005", "Sprachversion erwartet, z. B. 'greencode 0.1'.", peek.span)
            return null
        }
        val version = advance()
        return Header(version.text, keyword.span.cover(version.span))
    }

    private fun parseStone(): StoneDecl? {
        if (!isKeyword("stone")) {
            report("GC-E006", "'stone \"Name\" { … }' erwartet.", peek.span)
            return null
        }
        val start = advance().span
        val name =
            if (peek.kind == TokenKind.STRING) {
                advance()
            } else {
                report("GC-E007", "Name des Steins in Anführungszeichen erwartet, z. B. stone \"Rundschliff\".", peek.span)
                Token(TokenKind.STRING, "", peek.span, false)
            }
        if (peek.kind != TokenKind.LEFT_BRACE) {
            report("GC-E008", "'{' erwartet.", peek.span)
            return StoneDecl(name.text, name.span, emptyList(), emptyList(), start.cover(name.span))
        }
        advance()

        val properties = mutableListOf<Property>()
        val tiers = mutableListOf<TierBlock>()
        while (peek.kind != TokenKind.RIGHT_BRACE && peek.kind != TokenKind.END_OF_FILE) {
            statement {
                when (val item = parseStoneItem()) {
                    is Property -> properties += item
                    is TierBlock -> tiers += item
                }
            }
        }
        val end = closeBrace("Stein")
        return StoneDecl(name.text, name.span, properties, tiers, start.cover(end))
    }

    private fun parseStoneItem(): Any {
        val token = peek
        if (token.kind != TokenKind.IDENTIFIER) fail("GC-E009", "Angabe erwartet, z. B. 'material', 'gear' oder 'pavilion'.", token.span)
        return when (token.text) {
            "material" -> parseMaterial()
            "color" -> parseColor()
            "gear" -> parseGear()
            "symmetry" -> parseSymmetry()
            "outline" -> parseOutline()
            "girdle" -> parseGirdle()
            "pavilion" -> parseTier(TierKind.PAVILION)
            "crown" -> parseTier(TierKind.CROWN)
            else -> {
                val looksLikeFacet = tokens.getOrNull(pos + 1)?.let { it.text == "angle" || it.text == "table" } == true
                if (looksLikeFacet) {
                    fail("GC-E010", "Facetten gehören in einen Block 'pavilion { … }' oder 'crown { … }'.", token.span)
                }
                fail(
                    "GC-E011",
                    "Unbekannte Angabe '${token.text}'. Erwartet: material, color, gear, symmetry, outline, girdle, pavilion oder crown.",
                    token.span,
                )
            }
        }
    }

    // --- Stone properties -------------------------------------------------------------------------------------

    private fun parseMaterial(): MaterialProperty {
        val start = advance().span
        val id = expect(TokenKind.IDENTIFIER, "GC-E012", "Material erwartet, z. B. 'material quartz'.")
        return MaterialProperty(id.text, start.cover(id.span))
    }

    private fun parseColor(): ColorProperty {
        val start = advance().span
        val value = peek
        if (value.kind == TokenKind.STRING && !value.newlineBefore) {
            advance()
            return ColorProperty(null, null, value.text, value.span, null, start.cover(value.span))
        }
        if (value.kind != TokenKind.IDENTIFIER || value.newlineBefore || value.text in GREENCODE_KEYWORDS) {
            fail("GC-E028", "Farbe erwartet, z. B. 'color violet', 'color blue dark' oder 'color \"#7C42B8\"'.", value.span)
        }
        val hue = advance()
        // At stone level only keywords start a statement, so another word on the line is the tone.
        val tone = peek.takeIf { it.kind == TokenKind.IDENTIFIER && !it.newlineBefore && it.text !in GREENCODE_KEYWORDS }
        if (tone != null) advance()
        return ColorProperty(hue.text, tone?.text, null, hue.span, tone?.span, start.cover(tone?.span ?: hue.span))
    }

    private fun parseGear(): GearProperty {
        val start = advance().span
        val teeth = expectInt("Zahl der Teilungen erwartet, z. B. 'gear 96'.")
        return GearProperty(teeth.first, start.cover(teeth.second))
    }

    private fun parseSymmetry(): SymmetryProperty {
        val start = advance().span
        val fold = expectInt("Zähligkeit erwartet, z. B. 'symmetry 8' oder 'symmetry 8 mirror'.")
        var end = fold.second
        val mirror = isKeyword("mirror")
        if (mirror) end = advance().span
        return SymmetryProperty(fold.first, mirror, start.cover(end))
    }

    private fun parseOutline(): OutlineProperty {
        val start = advance().span
        val shapeToken = peek
        val shape =
            OutlineShape.entries.firstOrNull { shapeToken.kind == TokenKind.IDENTIFIER && it.keyword == shapeToken.text }
                ?: fail("GC-E013", "Umrissform erwartet: round, oval, rectangle oder square.", shapeToken.span)
        advance()
        val dimensions = mutableListOf(expectNumber("Maß in mm erwartet, z. B. 'outline ${shape.keyword} 10 mm'.").first)
        if (shape.dimensionCount == 2) {
            if (peek.kind !=
                TokenKind.TIMES
            ) {
                fail("GC-E014", "Zweites Maß erwartet, z. B. 'outline ${shape.keyword} 14 x 10 mm'.", peek.span)
            }
            advance()
            dimensions += expectNumber("Zweites Maß in mm erwartet.").first
        }
        val end = expectMillimetres()
        return OutlineProperty(shape, dimensions, start.cover(end))
    }

    private fun parseGirdle(): GirdleProperty {
        val start = advance().span
        val value = expectNumber("Rondistendicke erwartet, z. B. 'girdle 0.2 mm' oder 'girdle 2 %'.").first
        if (peek.kind == TokenKind.PERCENT) {
            return GirdleProperty(value, LengthUnit.PERCENT, start.cover(advance().span))
        }
        return GirdleProperty(value, LengthUnit.MILLIMETRE, start.cover(expectMillimetres()))
    }

    // --- Tiers and facets -------------------------------------------------------------------------------------

    private fun parseTier(kind: TierKind): TierBlock {
        val start = advance().span
        if (peek.kind != TokenKind.LEFT_BRACE) fail("GC-E008", "'{' nach '${kind.keyword}' erwartet.", peek.span)
        advance()
        val facets = mutableListOf<FacetDecl>()
        while (peek.kind != TokenKind.RIGHT_BRACE && peek.kind != TokenKind.END_OF_FILE) {
            statement { facets += parseFacet() }
        }
        val end = closeBrace(kind.keyword)
        return TierBlock(kind, facets, start.cover(end))
    }

    private fun parseFacet(): FacetDecl {
        val nameToken = peek
        if (nameToken.kind != TokenKind.IDENTIFIER) fail("GC-E015", "Facettenname erwartet, z. B. 'P1'.", nameToken.span)
        if (nameToken.text in GREENCODE_KEYWORDS) {
            fail("GC-E016", "'${nameToken.text}' ist ein Schlüsselwort und kann kein Facettenname sein.", nameToken.span)
        }
        advance()

        if (isKeyword("table")) {
            advance()
            if (!isKeyword("ratio")) fail("GC-E017", "'ratio' erwartet, z. B. 'T table ratio 55 %'.", peek.span)
            val cutStart = advance().span
            val percent = expectNumber("Tafelgröße in Prozent erwartet, z. B. 'ratio 55 %'.").first
            if (peek.kind != TokenKind.PERCENT) fail("GC-E018", "'%' erwartet.", peek.span)
            val end = advance().span
            val frostedSpan = parseFrosted()
            return FacetDecl(
                nameToken.text,
                nameToken.span,
                null,
                null,
                emptyList(),
                TableCut(percent, cutStart.cover(end)),
                nameToken.span.cover(frostedSpan ?: end),
                frostedSpan != null,
                frostedSpan,
            )
        }

        if (!isKeyword("angle")) fail("GC-E019", "'angle' oder 'table' nach dem Facettennamen erwartet.", peek.span)
        advance()
        val (angle, angleSpan) = expectNumber("Winkel in Grad erwartet, z. B. 'angle 43.0'.")
        var fullAngleSpan = angleSpan
        if (peek.kind == TokenKind.DEGREE) fullAngleSpan = angleSpan.cover(advance().span)
        if (peek.kind == TokenKind.COMMA && tokens.getOrNull(pos + 1)?.kind == TokenKind.NUMBER) {
            fail("GC-E020", "Dezimalzahlen mit Punkt schreiben, z. B. 43.5 statt 43,5.", peek.span)
        }

        if (!isKeyword("index")) fail("GC-E021", "'index' erwartet, z. B. 'index 96, 12'.", peek.span)
        advance()
        val indexes = mutableListOf<IndexRef>()
        do {
            if (indexes.isNotEmpty()) advance() // comma
            val (value, span) = expectInt("Index auf der Teilscheibe erwartet.")
            indexes += IndexRef(value, span)
        } while (peek.kind == TokenKind.COMMA)

        val cut = parseCut()
        val frostedSpan = parseFrosted()
        return FacetDecl(
            nameToken.text,
            nameToken.span,
            angle,
            fullAngleSpan,
            indexes,
            cut,
            nameToken.span.cover(frostedSpan ?: cut.span),
            frostedSpan != null,
            frostedSpan,
        )
    }

    /** Optional `frosted` at the end of the same facet line; its span, or null. A `frosted` on the next line is not part of the line. */
    private fun parseFrosted(): Span? = if (isKeyword("frosted") && !peek.newlineBefore) advance().span else null

    private fun parseCut(): CutSpec {
        val token = peek
        if (token.kind == TokenKind.IDENTIFIER) {
            when (token.text) {
                "center" -> return CenterCut(advance().span)

                "girdle" -> return GirdleCut(advance().span)

                "depth" -> {
                    val start = advance().span
                    val value = expectNumber("Abstand in mm erwartet, z. B. 'depth 4.5 mm'.").first
                    return DepthCut(value, start.cover(expectMillimetres()))
                }

                "level" -> {
                    val start = advance().span
                    val value = expectNumber("Höhe in mm erwartet, z. B. 'level 1.2 mm'.").first
                    return LevelCut(value, start.cover(expectMillimetres()))
                }

                "meet" -> {
                    val start = advance().span
                    val targets = mutableListOf<NameRef>()
                    do {
                        if (targets.isNotEmpty()) advance() // comma
                        val name = expect(TokenKind.IDENTIFIER, "GC-E022", "Facettenname erwartet, z. B. 'meet P1, G1'.")
                        targets += NameRef(name.text, name.span)
                    } while (peek.kind == TokenKind.COMMA)
                    return MeetCut(targets, start.cover(targets.last().span))
                }
            }
        }
        fail("GC-E023", "Schnittvorgabe erwartet: center, girdle, level, depth oder meet.", token.span)
    }

    // --- Helpers ----------------------------------------------------------------------------------------------

    /** Runs one statement; on a syntax error skips to the next line so that later lines are still checked. */
    private inline fun statement(block: () -> Unit) {
        statementStart = pos
        try {
            block()
        } catch (_: ParseFailure) {
            synchronize()
        }
    }

    private fun synchronize() {
        var depth = 0
        if (pos == statementStart && peek.kind != TokenKind.END_OF_FILE && peek.kind != TokenKind.RIGHT_BRACE) {
            if (peek.kind == TokenKind.LEFT_BRACE) depth++
            advance()
        }
        while (peek.kind != TokenKind.END_OF_FILE) {
            if (depth == 0 && (peek.newlineBefore || peek.kind == TokenKind.RIGHT_BRACE)) return
            when (peek.kind) {
                TokenKind.LEFT_BRACE -> depth++
                TokenKind.RIGHT_BRACE -> depth--
                else -> {}
            }
            advance()
        }
    }

    private fun closeBrace(what: String): Span {
        if (peek.kind == TokenKind.RIGHT_BRACE) return advance().span
        report("GC-E024", "'}' fehlt am Ende von '$what'.", peek.span)
        return peek.span
    }

    private fun isKeyword(word: String) = peek.kind == TokenKind.IDENTIFIER && peek.text == word

    private fun advance(): Token {
        val token = peek
        if (token.kind != TokenKind.END_OF_FILE) pos++
        return token
    }

    private fun expect(
        kind: TokenKind,
        code: String,
        message: String,
    ): Token {
        if (peek.kind != kind) fail(code, message, peek.span)
        return advance()
    }

    private fun expectNumber(message: String): Pair<Double, Span> {
        val token = expect(TokenKind.NUMBER, "GC-E025", message)
        return token.text.toDouble() to token.span
    }

    private fun expectInt(message: String): Pair<Int, Span> {
        val token = expect(TokenKind.NUMBER, "GC-E025", message)
        val value = token.text.toIntOrNull() ?: fail("GC-E026", "Ganze Zahl erwartet, nicht '${token.text}'.", token.span)
        return value to token.span
    }

    private fun expectMillimetres(): Span {
        if (!isKeyword("mm")) fail("GC-E027", "Einheit 'mm' erwartet.", peek.span)
        return advance().span
    }

    private fun report(
        code: String,
        message: String,
        span: Span,
    ) {
        diagnostics += Diagnostic.error(code, message, span)
    }

    private fun fail(
        code: String,
        message: String,
        span: Span,
    ): Nothing {
        report(code, message, span)
        throw ParseFailure()
    }
}
