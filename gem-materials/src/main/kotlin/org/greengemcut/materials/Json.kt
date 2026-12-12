package org.greengemcut.materials

/**
 * Minimal JSON reader (RFC 8259) for the data files of GreenGemCut (materials, rough stones). Returns maps, lists,
 * strings, doubles, booleans and null.
 * Kept dependency-free so the core modules can be embedded in the IDE plugin without library conflicts.
 */
object Json {
    fun parse(text: String): Any? {
        val reader = Reader(text)
        val value = reader.value()
        reader.skipWhitespace()
        if (!reader.atEnd()) reader.fail(MaterialsTexts.get("json.afterValue"))
        return value
    }

    private class Reader(
        private val text: String,
    ) {
        private var pos = 0

        fun atEnd() = pos >= text.length

        fun fail(message: String): Nothing {
            val line = text.substring(0, pos.coerceAtMost(text.length)).count { it == '\n' } + 1
            throw IllegalArgumentException("$message ${MaterialsTexts.get("json.line", line)}")
        }

        fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        fun value(): Any? {
            skipWhitespace()
            if (atEnd()) fail(MaterialsTexts.get("json.eof"))
            return when (val char = text[pos]) {
                '{' -> obj()
                '[' -> array()
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (char == '-' || char.isDigit()) number() else fail(MaterialsTexts.get("json.unexpectedChar", char))
            }
        }

        private fun obj(): Map<String, Any?> {
            pos++
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (text.getOrNull(pos) == '}') {
                pos++
                return result
            }
            while (true) {
                skipWhitespace()
                if (text.getOrNull(pos) != '"') fail(MaterialsTexts.get("json.keyExpected"))
                val key = string()
                skipWhitespace()
                if (text.getOrNull(pos) != ':') fail(MaterialsTexts.get("json.colonExpected"))
                pos++
                result[key] = value()
                skipWhitespace()
                when (text.getOrNull(pos)) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return result
                    }
                    else -> fail(MaterialsTexts.get("json.commaOrBrace"))
                }
            }
        }

        private fun array(): List<Any?> {
            pos++
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (text.getOrNull(pos) == ']') {
                pos++
                return result
            }
            while (true) {
                result += value()
                skipWhitespace()
                when (text.getOrNull(pos)) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return result
                    }
                    else -> fail(MaterialsTexts.get("json.commaOrBracket"))
                }
            }
        }

        private fun string(): String {
            pos++
            val result = StringBuilder()
            while (true) {
                if (atEnd()) fail(MaterialsTexts.get("json.stringOpen"))
                when (val char = text[pos++]) {
                    '"' -> return result.toString()
                    '\\' -> {
                        if (atEnd()) fail(MaterialsTexts.get("json.stringOpen"))
                        when (val escaped = text[pos++]) {
                            '"', '\\', '/' -> result.append(escaped)
                            'b' -> result.append('\b')
                            'f' -> result.append('\u000C')
                            'n' -> result.append('\n')
                            'r' -> result.append('\r')
                            't' -> result.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) fail(MaterialsTexts.get("json.unicodeEscape"))
                                result.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> fail(MaterialsTexts.get("json.escape", "\\$escaped"))
                        }
                    }
                    else -> result.append(char)
                }
            }
        }

        private fun number(): Double {
            val start = pos
            if (text[pos] == '-') pos++
            while (pos < text.length && (text[pos].isDigit() || text[pos] in ".eE+-")) pos++
            return text.substring(start, pos).toDoubleOrNull() ?: fail(MaterialsTexts.get("json.number", text.substring(start, pos)))
        }

        private fun literal(
            word: String,
            value: Any?,
        ): Any? {
            if (!text.startsWith(word, pos)) fail(MaterialsTexts.get("json.word"))
            pos += word.length
            return value
        }
    }
}
