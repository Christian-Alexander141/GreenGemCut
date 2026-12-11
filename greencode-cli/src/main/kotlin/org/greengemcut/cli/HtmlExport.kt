package org.greengemcut.cli

import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.export.JsonExport

/**
 * Self-contained HTML page with the 3D emulator and the stone data embedded.
 * The viewer files come from `emulator-web/` and are copied into the CLI at build time.
 *
 * The page loads nothing from the internet (ADR 0012): the viewer contains no third-party code, and a
 * Content Security Policy forbids the browser to fetch anything, so opening a shared export does not pass
 * the viewer's IP address to anyone.
 */
object HtmlExport {
    private const val SCRIPT_TAG = """<script src="viewer.js"></script>"""
    private const val CHARSET_TAG = """<meta charset="utf-8">"""

    /** Only the inline script and styles of the page itself; no requests to any server. */
    const val CONTENT_SECURITY_POLICY =
        "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; form-action 'none'; base-uri 'none'"

    fun write(gem: GemModel): String {
        val page = resource("index.html")
        val viewer = resource("viewer.js")
        check(SCRIPT_TAG in page) { "emulator/index.html: '$SCRIPT_TAG' nicht gefunden" }
        check(CHARSET_TAG in page) { "emulator/index.html: '$CHARSET_TAG' nicht gefunden" }
        val embedded =
            buildString {
                append("<script>window.GEM_DATA = ").append(scriptSafe(JsonExport.write(gem).trim())).append(";</script>\n")
                append("<script>\n").append(viewer).append("\n</script>")
            }
        val policy = """$CHARSET_TAG
  <meta http-equiv="Content-Security-Policy" content="$CONTENT_SECURITY_POLICY">"""
        return page.replace(CHARSET_TAG, policy).replace(SCRIPT_TAG, embedded)
    }

    /**
     * JSON inside a `<script>` element: `<` is written as `<`, so that a stone name like `</script>`
     * cannot end the script element early. JSON and JavaScript read the escape as the same character.
     */
    internal fun scriptSafe(json: String): String = json.replace("<", "\\u003c")

    private fun resource(name: String): String =
        HtmlExport::class.java.getResourceAsStream("/org/greengemcut/cli/emulator/$name")?.use { it.readBytes().decodeToString() }
            ?: error("Emulator-Datei $name fehlt im Klassenpfad")
}
