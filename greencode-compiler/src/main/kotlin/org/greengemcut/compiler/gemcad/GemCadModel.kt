package org.greengemcut.compiler.gemcad

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import kotlin.math.abs

/** One index position of an `a` line, with the optional `n <name>` that follows it. */
data class AscIndex(
    val value: Int,
    val name: String?,
)

/**
 * One `a` line of a GemCad file: a facet plane `n · p = s` with [angle] (negative = pavilion, positive = crown,
 * ±90 = girdle, 0 = culet/table) and [distance] from the centre, cut at every [indexes] position. [note] is the
 * `G …` instruction.
 */
data class AscPlane(
    val angle: Double,
    val distance: Double,
    val indexes: List<AscIndex>,
    val note: String?,
)

/** A parsed GemCad `.asc` file (format per the GemCad user's guide, 2002, p. 21; the guide itself is not copied). */
data class AscFile(
    val version: String,
    val gear: Int,
    val referenceAngle: Double,
    val symmetryFold: Int?,
    val symmetryMirror: Boolean,
    val refractiveIndex: Double?,
    val headers: List<String>,
    val footnotes: List<String>,
    val planes: List<AscPlane>,
)

/**
 * Result of [AscParser.parse]: either a [file], or [errors] (localized messages) with no file.
 * [notes] are localized messages about lines that were left out, e.g. a plane with a fractional index.
 */
data class AscParseOutcome(
    val file: AscFile?,
    val errors: List<String>,
    val notes: List<String> = emptyList(),
)

/**
 * Reads GemCad `.asc` text. Line-based, whitespace-separated; a line that does not start with one of the
 * record keywords belongs to the previous `a` line (long `a` lines may wrap).
 */
object AscParser {
    private val RECORD_KEYWORDS = setOf("GemCad", "g", "y", "I", "H", "F", "a")

    /** Decodes bytes as UTF-8 (skipping a BOM); falls back to Windows-1252 if the bytes are not valid UTF-8. */
    fun decode(bytes: ByteArray): String {
        val stripped =
            if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
                bytes.copyOfRange(3, bytes.size)
            } else {
                bytes
            }
        val decoder =
            Charsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(stripped)).toString()
        } catch (_: CharacterCodingException) {
            String(stripped, Charset.forName("windows-1252"))
        }
    }

    fun parse(text: String): AscParseOutcome {
        // CRLF, LF and CR all end a line.
        val physicalLines = text.split(Regex("\r\n|\r|\n"))
        // Group into records: a line starting with a record keyword starts a new record, anything else
        // continues the current `a` record.
        val records = ArrayList<List<String>>()
        for (line in physicalLines) {
            if (line.isBlank()) continue
            val firstToken = line.trimStart().substringBefore(' ').substringBefore('\t')
            if (firstToken in RECORD_KEYWORDS || records.isEmpty()) {
                records += listOf(line)
            } else {
                records[records.lastIndex] = records.last() + line
            }
        }

        val errors = ArrayList<String>()
        val notes = ArrayList<String>()
        var version: String? = null
        var gear: Int? = null
        var referenceAngle = 0.0
        var symmetryFold: Int? = null
        var symmetryMirror = false
        var refractiveIndex: Double? = null
        val headers = ArrayList<String>()
        val footnotes = ArrayList<String>()
        val planes = ArrayList<AscPlane>()

        for (record in records) {
            val tokens = record.flatMap { it.trim().split(Regex("\\s+")) }.filter { it.isNotEmpty() }
            if (tokens.isEmpty()) continue
            when (tokens[0]) {
                "GemCad" -> version = tokens.getOrNull(1)
                "g" -> {
                    val teeth = tokens.getOrNull(1)?.toIntOrNull()
                    // The sign is GemCad's counting direction; Greencode allows 2 to 1000 teeth (GC-E033).
                    // Also rejects 0 (division by zero later) and Int.MIN_VALUE, whose abs() stays negative.
                    if (teeth == null || abs(teeth) !in 2..1000) {
                        errors += GemCadTexts.get("error.badGear", tokens.getOrNull(1) ?: "")
                    } else {
                        gear = teeth
                        tokens.getOrNull(2)?.toDoubleOrNull()?.let { referenceAngle = it }
                    }
                }

                "y" -> {
                    symmetryFold = tokens.getOrNull(1)?.toIntOrNull()
                    if (symmetryFold == null) errors += GemCadTexts.get("error.badNumber", tokens.getOrNull(1) ?: "")
                    symmetryMirror = tokens.getOrNull(2) == "y"
                }

                "I" -> {
                    refractiveIndex = tokens.getOrNull(1)?.toDoubleOrNull()
                    if (refractiveIndex == null) errors += GemCadTexts.get("error.badNumber", tokens.getOrNull(1) ?: "")
                }

                "H" -> headers += tokens.drop(1).joinToString(" ")
                "F" -> footnotes += tokens.drop(1).joinToString(" ")
                "a" -> parsePlane(tokens, errors, notes)?.let { planes += it }
                else -> errors += GemCadTexts.get("error.unknownRecord", tokens[0])
            }
        }

        if (version == null) return AscParseOutcome(null, errors + GemCadTexts.get("error.missingGemCadLine"))
        if (gear == null) return AscParseOutcome(null, errors + GemCadTexts.get("error.missingGear"))
        if (planes.isEmpty()) return AscParseOutcome(null, errors + GemCadTexts.get("error.noPlanes"))
        if (errors.isNotEmpty()) return AscParseOutcome(null, errors)
        return AscParseOutcome(
            AscFile(
                version = version!!,
                gear = gear!!,
                referenceAngle = referenceAngle,
                symmetryFold = symmetryFold,
                symmetryMirror = symmetryMirror,
                refractiveIndex = refractiveIndex,
                headers = headers,
                footnotes = footnotes,
                planes = planes,
            ),
            emptyList(),
            notes,
        )
    }

    /**
     * Parses one `a` record: `a <angle> <distance> <index> [n <name>] … [G <note>]`.
     * A fractional index leaves the whole plane out with a note in [notes] (Greencode indexes are whole teeth).
     */
    private fun parsePlane(
        tokens: List<String>,
        errors: MutableList<String>,
        notes: MutableList<String>,
    ): AscPlane? {
        val angle = tokens.getOrNull(1)?.toDoubleOrNull()
        val distance = tokens.getOrNull(2)?.toDoubleOrNull()
        if (angle == null || distance == null) {
            errors += GemCadTexts.get("error.badNumber", tokens.getOrNull(if (angle == null) 1 else 2) ?: "")
            return null
        }
        val indexes = ArrayList<AscIndex>()
        var note: String? = null
        var i = 3
        while (i < tokens.size) {
            val token = tokens[i]
            if (token == "G") {
                note = tokens.drop(i + 1).joinToString(" ")
                break
            }
            val index = token.toIntOrNull()
            if (index == null) {
                if (token.toDoubleOrNull() != null) {
                    notes += GemCadTexts.get("note.fractionalIndex", token, tokens[1])
                } else {
                    errors += GemCadTexts.get("error.badNumber", token)
                }
                return null
            }
            var name: String? = null
            if (tokens.getOrNull(i + 1) == "n") {
                name = tokens.getOrNull(i + 2)
                i += 2
            }
            indexes += AscIndex(index, name)
            i++
        }
        if (indexes.isEmpty()) {
            errors += GemCadTexts.get("error.badNumber", "")
            return null
        }
        return AscPlane(angle, distance, indexes, note)
    }
}
