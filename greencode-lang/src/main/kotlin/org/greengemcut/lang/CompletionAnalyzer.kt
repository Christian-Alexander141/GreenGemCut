package org.greengemcut.lang

/** What may follow at the caret, as far as completion is concerned. */
enum class CompletionSlot {
    /** Keywords from [CompletionAnalysis.keywords]. */
    KEYWORDS,

    /** A material id after `material`. */
    MATERIAL,

    /** A hue after `color`. */
    COLOR,

    /** A tone after `color <hue>`. */
    TONE,

    /** A facet name after `meet` or after a comma in its list: names from [CompletionAnalysis.facetNames]. */
    FACET_NAME,

    /** Nothing to suggest, e.g. where a number or a new facet name is expected. */
    NONE,
}

/**
 * Result of [CompletionAnalyzer.analyze]. [prefixStart] is where the word under the caret starts;
 * the text between it and the caret is what the user has typed of the word so far.
 */
data class CompletionAnalysis(
    val slot: CompletionSlot,
    val prefixStart: Int,
    val keywords: List<String> = emptyList(),
    val facetNames: List<String> = emptyList(),
)

/**
 * Decides what completion can offer at a caret position. Works on unfinished text: it looks at the block the
 * caret is in and at the words before the caret on the same line (Greencode has one statement per line).
 */
object CompletionAnalyzer {
    private val STONE_PROPERTIES = listOf("material", "color", "gear", "symmetry", "outline", "girdle", "designer", "date")

    /** May be given several times (specification §5.2), so always offered. */
    private val REPEATABLE_PROPERTIES = listOf("notes")
    private val TIERS = listOf("pavilion", "crown")
    private val CUTS = listOf("center", "girdle", "level", "depth", "meet")

    private enum class Block { STONE, TIER, OTHER }

    private class Word(
        val kind: HighlightKind,
        val text: String,
        val start: Int,
    )

    fun analyze(
        text: String,
        offset: Int,
    ): CompletionAnalysis {
        val caret = offset.coerceIn(0, text.length)
        var prefixStart = caret
        while (prefixStart > 0 && isWordChar(text[prefixStart - 1])) prefixStart--
        // A word that starts with a digit is a number, not a keyword being typed.
        if (prefixStart < caret && text[prefixStart].isDigit()) return CompletionAnalysis(CompletionSlot.NONE, caret)

        val words =
            HighlightingLexer
                .tokenize(text.substring(0, prefixStart))
                .filter { it.kind.isSignificant }
                .map { Word(it.kind, text.substring(it.start, it.end), it.start) }

        // Block structure up to the caret
        val blocks = ArrayDeque<Block>()
        var sawHeader = false
        var sawStone = false
        words.forEachIndexed { i, word ->
            when {
                word.kind == HighlightKind.KEYWORD && word.text == "greencode" -> sawHeader = true
                word.kind == HighlightKind.KEYWORD && word.text == "stone" -> sawStone = true
                word.kind == HighlightKind.LEFT_BRACE -> {
                    val before = words.getOrNull(i - 1)
                    blocks.addLast(
                        when {
                            before?.text in TIERS -> Block.TIER
                            before?.kind == HighlightKind.STRING || before?.text == "stone" -> Block.STONE
                            else -> Block.OTHER
                        },
                    )
                }
                word.kind == HighlightKind.RIGHT_BRACE -> blocks.removeLastOrNull()
            }
        }

        val lineStart = text.lastIndexOf('\n', prefixStart - 1) + 1
        val statement =
            words
                .filter { it.start >= lineStart }
                .let { onLine ->
                    val lastBrace = onLine.indexOfLast { it.kind == HighlightKind.LEFT_BRACE || it.kind == HighlightKind.RIGHT_BRACE }
                    onLine.drop(lastBrace + 1)
                }
        val texts = statement.map { it.text }

        fun keywords(candidates: List<String>) = CompletionAnalysis(CompletionSlot.KEYWORDS, prefixStart, candidates)

        val none = CompletionAnalysis(CompletionSlot.NONE, prefixStart)

        return when (blocks.lastOrNull()) {
            null ->
                when {
                    texts.isNotEmpty() -> none
                    !sawHeader -> keywords(listOf("greencode"))
                    !sawStone -> keywords(listOf("stone"))
                    else -> none
                }

            Block.STONE -> stoneItem(text, texts, prefixStart, ::keywords, none)

            Block.TIER -> facetLine(text, statement, lineStart, prefixStart, ::keywords, none)

            Block.OTHER -> none
        }
    }

    private fun stoneItem(
        text: String,
        texts: List<String>,
        prefixStart: Int,
        keywords: (List<String>) -> CompletionAnalysis,
        none: CompletionAnalysis,
    ): CompletionAnalysis {
        val last = texts.lastOrNull()
        return when {
            texts.isEmpty() -> {
                // Each stone property may be given only once.
                val stone = GreencodeParser.parse(text).file.stone
                val used =
                    stone
                        ?.properties
                        ?.filter { it.span.end <= prefixStart }
                        ?.map { text.substring(it.span.start, it.span.end).substringBefore(' ').trim() }
                        .orEmpty()
                        .toSet()
                keywords(STONE_PROPERTIES.filter { it !in used } + REPEATABLE_PROPERTIES + TIERS)
            }

            texts == listOf("material") -> CompletionAnalysis(CompletionSlot.MATERIAL, prefixStart)

            texts == listOf("color") -> CompletionAnalysis(CompletionSlot.COLOR, prefixStart)

            texts.size == 2 && texts[0] == "color" && !texts[1].startsWith("\"") -> CompletionAnalysis(CompletionSlot.TONE, prefixStart)

            texts == listOf("outline") -> keywords(OutlineShape.entries.map { it.keyword })

            texts.size == 2 && texts[0] == "symmetry" && isNumber(last) -> keywords(listOf("mirror"))

            texts.firstOrNull() == "outline" && isNumber(last) && texts.size >= 3 -> {
                val shape = OutlineShape.entries.firstOrNull { it.keyword == texts[1] }
                val numbers = texts.drop(2).count(::isNumber)
                if (shape != null && numbers >= shape.dimensionCount) keywords(listOf("mm")) else none
            }

            texts.size == 2 && texts[0] == "girdle" && isNumber(last) -> keywords(listOf("mm"))

            else -> none
        }
    }

    private fun facetLine(
        text: String,
        statement: List<Word>,
        lineStart: Int,
        prefixStart: Int,
        keywords: (List<String>) -> CompletionAnalysis,
        none: CompletionAnalysis,
    ): CompletionAnalysis {
        val texts = statement.map { it.text }
        if (texts.isEmpty() || statement[0].kind != HighlightKind.IDENTIFIER) return none
        val meet = texts.indexOf("meet")
        return when {
            texts.size == 1 -> keywords(listOf("angle", "table"))

            texts.size == 2 && texts[1] == "table" -> keywords(listOf("ratio"))

            meet > 0 && (meet == texts.lastIndex || texts.last() == ",") -> {
                val own = texts[0]
                val alreadyNamed = texts.drop(meet + 1).toSet()
                val declared =
                    GreencodeParser
                        .parse(text)
                        .file.stone
                        ?.tiers
                        ?.flatMap { it.facets }
                        ?.filter { it.span.start < lineStart }
                        ?.map { it.name }
                        .orEmpty()
                CompletionAnalysis(
                    CompletionSlot.FACET_NAME,
                    prefixStart,
                    facetNames = declared.filter { it != own && it !in alreadyNamed }.distinct(),
                )
            }

            texts[1] == "angle" && texts.size in 3..4 && isNumber(texts[2]) && texts.getOrNull(3).let { it == null || it == "°" } ->
                keywords(listOf("index"))

            texts[1] == "angle" &&
                "index" in texts &&
                texts.indexOf("index") < texts.lastIndex &&
                isNumber(texts.last()) &&
                CUTS.none { it in texts } -> keywords(CUTS)

            (texts.getOrNull(texts.lastIndex - 1) == "level" || texts.getOrNull(texts.lastIndex - 1) == "depth") &&
                isNumber(texts.last()) -> keywords(listOf("mm"))

            cutComplete(texts) -> {
                // frosted and preform may both follow, in any order; offer only the ones not yet on the line.
                // The table cannot be a preform (GC-E057).
                val flags = if (texts.getOrNull(1) == "table") listOf("frosted") else listOf("frosted", "preform")
                val remaining = flags.filter { it !in texts }
                if (remaining.isEmpty()) none else keywords(remaining)
            }

            else -> none
        }
    }

    /** True when the facet line ends with a complete cut spec (`center`, `girdle`, `level <n> mm`, `depth <n> mm`, `meet A[, B]`, `table ratio <n> %`), optionally followed by `frosted`/`preform`. */
    private fun cutComplete(rawTexts: List<String>): Boolean {
        val texts = rawTexts.dropLastWhile { it == "frosted" || it == "preform" }
        val last = texts.lastOrNull() ?: return false
        if (last == "center" || last == "girdle") return true
        if (last == "%" && isNumber(texts.getOrNull(texts.lastIndex - 1))) return true
        if (last == "mm" &&
            texts.getOrNull(texts.lastIndex - 2) in listOf("level", "depth") &&
            isNumber(texts.getOrNull(texts.lastIndex - 1))
        ) {
            return true
        }
        val meet = texts.indexOf("meet")
        return meet > 0 && last != "," && texts.drop(meet + 1).any { it != "," }
    }

    private fun isWordChar(char: Char) = char.isLetterOrDigit() || char == '_' || char == '-'

    private fun isNumber(text: String?) = text != null && text.isNotEmpty() && text[0].isDigit()
}
