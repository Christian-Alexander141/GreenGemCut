package org.greengemcut.compiler.export

import org.greengemcut.compiler.CompilerTexts
import org.greengemcut.texts.Texts
import java.util.Base64

/**
 * The cutting guide as a self-contained, printable HTML page (A4, print with Ctrl+P in the browser):
 * heading, design line (designer/date, specification section 5.2), material/gear/symmetry, notes paragraphs,
 * the four standard views as an embedded PNG, the facet table with the same
 * columns and texts as [CuttingGuideMarkdown] (shared in [CuttingGuideText]), the frosted and preform notes,
 * the measurements and a footer.
 *
 * The page loads nothing from the internet (ADR 0012, [HTML_PAGE_CSP]) and contains no JavaScript.
 */
object CuttingGuideHtml {
    /**
     * A self-contained, printable page; [overviewPng] (PNG bytes of the four views) is embedded as a data URI if given.
     */
    fun write(
        guide: CuttingGuide,
        overviewPng: ByteArray? = null,
    ): String {
        val gem = guide.gem
        val esc: (String) -> String = CuttingGuideText::htmlEscape
        return buildString {
            append("<!DOCTYPE html>\n<html lang=\"").append(Texts.language.tag).append("\">\n<head>\n")
            append("<meta charset=\"utf-8\">\n")
            append("<meta http-equiv=\"Content-Security-Policy\" content=\"").append(HTML_PAGE_CSP).append("\">\n")
            append("<title>").append(esc(CompilerTexts.get("guide.title", gem.name))).append("</title>\n")
            append(
                """
                <style>
                @page { size: A4; margin: 15mm }
                html { print-color-adjust: exact; -webkit-print-color-adjust: exact }
                body { font-family: sans-serif; font-size: 11pt; color: #000 }
                h1 { font-size: 16pt; margin: 0 0 2mm }
                h2 { font-size: 13pt; margin: 5mm 0 1mm }
                p.meta { margin: 0 0 3mm }
                img { display: block; max-width: 12cm; margin: 0 0 4mm }
                table { border-collapse: collapse; width: 100% }
                th, td { border: 1px solid #000; padding: 1.5pt 4pt; text-align: left }
                thead { display: table-header-group }
                tr { break-inside: avoid }
                .num { text-align: right }
                tbody tr:nth-child(even) { background-color: #ececec }
                pre { font-size: 10pt }
                footer { margin-top: 6mm; font-size: 9pt; color: #333 }
                </style>
                """.trimIndent(),
            )
            append("\n</head>\n<body>\n")
            append("<h1>").append(esc(CompilerTexts.get("guide.title", gem.name))).append("</h1>\n")
            CuttingGuideText.designLine(gem)?.let { append("<p class=\"meta\">").append(esc(it)).append("</p>\n") }
            append("<p class=\"meta\">").append(esc(CuttingGuideText.metaLine(gem))).append("</p>\n")
            if (overviewPng != null) {
                append("<img src=\"data:image/png;base64,")
                    .append(Base64.getEncoder().encodeToString(overviewPng))
                    .append("\" alt=\"")
                    .append(esc(CompilerTexts.get("guide.image.alt")))
                    .append("\">\n")
            }
            if (gem.design.notes.isNotEmpty()) {
                append("<h2>").append(esc(CompilerTexts.get("guide.notes.heading"))).append("</h2>\n")
                for (note in CuttingGuideText.notes(gem)) {
                    append("<p>").append(esc(note)).append("</p>\n")
                }
            }
            append("<table>\n<thead>\n<tr>")
            append("<th class=\"num\">")
                .append(CompilerTexts.get("guide.column.number"))
                .append("</th><th>")
                .append(CompilerTexts.get("guide.column.tier"))
                .append("</th><th>")
                .append(CompilerTexts.get("guide.column.facet"))
                .append("</th><th class=\"num\">")
                .append(CompilerTexts.get("guide.column.angle"))
                .append("</th>")
            // Index stays left-aligned: long index lists wrap, and right-aligned wraps are hard to read at the machine.
            append("<th>")
                .append(CompilerTexts.get("guide.column.index"))
                .append("</th><th>")
                .append(CompilerTexts.get("guide.column.cut"))
                .append("</th><th class=\"num\">")
                .append(CompilerTexts.get("guide.column.count"))
                .append("</th>")
            append("</tr>\n</thead>\n<tbody>\n")
            for (step in guide.steps) {
                append("<tr><td class=\"num\">")
                    .append(step.number)
                    .append("</td><td>")
                    .append(esc(step.tierLabel))
                    .append("</td><td>")
                    .append(esc(step.name))
                    .append("</td><td class=\"num\">")
                    .append(esc(CuttingGuideText.angleText(step)))
                    .append("</td><td>")
                    .append(esc(CuttingGuideText.indexText(step)))
                    .append("</td><td>")
                    .append(esc(CuttingGuideText.cutText(step)))
                    .append("</td><td class=\"num\">")
                    .append(step.facetCount)
                    .append("</td></tr>\n")
            }
            append("</tbody>\n</table>\n")
            CuttingGuideText.frostedNote(guide.steps)?.let { append("<p>").append(esc(it)).append("</p>\n") }
            CuttingGuideText.preformNote(guide.steps)?.let { append("<p>").append(esc(it)).append("</p>\n") }
            append(
                "<h2>",
            ).append(CompilerTexts.get("guide.measurements")).append("</h2>\n<pre>").append(esc(Summary.write(gem))).append("</pre>\n")
            append("<footer><p>").append(esc(CompilerTexts.get("guide.footer"))).append("</p></footer>\n")
            append("</body>\n</html>\n")
        }
    }
}
