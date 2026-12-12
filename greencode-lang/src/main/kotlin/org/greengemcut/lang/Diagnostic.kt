package org.greengemcut.lang

enum class Severity { ERROR, WARNING }

/**
 * A problem found in a Greencode script.
 *
 * [code] is stable and documented (e.g. `GC-E012`); [message] is shown to the user.
 * [span] is null for problems that concern the file as a whole.
 */
data class Diagnostic(
    val severity: Severity,
    val code: String,
    val message: String,
    val span: Span?,
) {
    companion object {
        fun error(
            code: String,
            message: String,
            span: Span?,
        ) = Diagnostic(Severity.ERROR, code, message, span)

        fun warning(
            code: String,
            message: String,
            span: Span?,
        ) = Diagnostic(Severity.WARNING, code, message, span)
    }
}

/** Formats a diagnostic as `file:line:column: Fehler GC-E001: message`. */
fun Diagnostic.format(source: SourceFile): String {
    val label = LangTexts.get(if (severity == Severity.ERROR) "diagnostic.label.error" else "diagnostic.label.warning")
    val location = span?.let { source.position(it.start) }?.let { "${source.name}:${it.line}:${it.column}" } ?: source.name
    return "$location: $label $code: $message"
}

fun List<Diagnostic>.hasErrors(): Boolean = any { it.severity == Severity.ERROR }
