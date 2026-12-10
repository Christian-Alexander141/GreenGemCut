package org.greengemcut.lang

/** A range of characters in a source file: [start] inclusive, [end] exclusive. */
data class Span(
    val start: Int,
    val end: Int,
) {
    init {
        require(start in 0..end) { "Invalid span $start..$end" }
    }

    /** Smallest span covering this span and [other]. */
    fun cover(other: Span): Span = Span(minOf(start, other.start), maxOf(end, other.end))
}

/** 1-based line and column, as shown to users. */
data class Position(
    val line: Int,
    val column: Int,
)

/** Greencode source text with line information for diagnostics. */
class SourceFile(
    val name: String,
    val text: String,
) {
    private val lineStarts: IntArray =
        buildList {
            add(0)
            text.forEachIndexed { index, char -> if (char == '\n') add(index + 1) }
        }.toIntArray()

    fun position(offset: Int): Position {
        val clamped = offset.coerceIn(0, text.length)
        var line = lineStarts.binarySearch(clamped)
        if (line < 0) line = -line - 2
        return Position(line = line + 1, column = clamped - lineStarts[line] + 1)
    }
}
