package org.greengemcut.cli

import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.export.JsonExport

/**
 * Self-contained HTML page with the 3D emulator and the stone data embedded.
 * The viewer files come from `emulator-web/` and are copied into the CLI at build time.
 */
object HtmlExport {
    private const val SCRIPT_TAG = """<script type="module" src="viewer.js"></script>"""

    fun write(gem: GemModel): String {
        val page = resource("index.html")
        val viewer = resource("viewer.js")
        check(SCRIPT_TAG in page) { "emulator/index.html: '$SCRIPT_TAG' nicht gefunden" }
        val embedded =
            buildString {
                append("<script>window.GEM_DATA = ").append(JsonExport.write(gem).trim()).append(";</script>\n")
                append("<script type=\"module\">\n").append(viewer).append("\n</script>")
            }
        return page.replace(SCRIPT_TAG, embedded)
    }

    private fun resource(name: String): String =
        HtmlExport::class.java.getResourceAsStream("/org/greengemcut/cli/emulator/$name")?.use { it.readBytes().decodeToString() }
            ?: error("Emulator-Datei $name fehlt im Klassenpfad")
}
