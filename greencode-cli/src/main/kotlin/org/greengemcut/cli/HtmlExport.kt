package org.greengemcut.cli

import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.export.HTML_PAGE_CSP
import org.greengemcut.compiler.export.JsonExport
import org.greengemcut.texts.Texts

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
    private const val LANG_TAG = """<html lang="de">"""

    /** Only the inline script and styles of the page itself; no requests to any server. Shared with the printable cutting guide (ADR 0012). */
    const val CONTENT_SECURITY_POLICY = HTML_PAGE_CSP

    fun write(gem: GemModel): String {
        var page = resource("index.html")
        val viewer = resource("viewer.js")
        check(SCRIPT_TAG in page) { "emulator/index.html: '$SCRIPT_TAG' nicht gefunden" }
        check(CHARSET_TAG in page) { "emulator/index.html: '$CHARSET_TAG' nicht gefunden" }
        check(LANG_TAG in page) { "emulator/index.html: '$LANG_TAG' nicht gefunden" }
        // The page language follows the UI language (ADR 0018); viewer.js picks its texts by document lang.
        page = page.replace(LANG_TAG, """<html lang="${Texts.language.tag}">""")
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
