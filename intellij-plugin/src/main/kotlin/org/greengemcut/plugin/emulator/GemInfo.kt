package org.greengemcut.plugin.emulator

import com.intellij.openapi.util.text.StringUtil
import org.greengemcut.compiler.GemModel
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.texts.Texts

/** The measurements of a stone and the values of the selected facet, as HTML for the tool window. */
internal object GemInfo {
    fun html(
        gem: GemModel,
        selectedFacet: Int?,
        /** Colour for labels and secondary text, as `#rrggbb`. */
        secondaryColor: String,
    ): String {
        val m = gem.measurements

        fun pct(part: Double) = number(part / m.width * 100.0, 1)
        val rows =
            buildList {
                add(message("emulator.info.facets") to "${gem.facetCount}")
                add(message("emulator.info.size") to "${number(m.length)} × ${number(m.width)} × ${number(m.totalHeight)} mm")
                add(message("emulator.info.crown") to "${number(m.crownHeight)} mm (${pct(m.crownHeight)} %)")
                add(message("emulator.info.pavilion") to "${number(m.pavilionDepth)} mm (${pct(m.pavilionDepth)} %)")
                add(message("emulator.info.girdle") to "${number(m.girdleThickness)} mm")
                add(message("emulator.info.table") to (m.tableRatio?.let { "${number(it * 100.0, 1)} %" } ?: "–"))
                add(message("emulator.info.volume") to "${number(m.volume)} mm³")
                add(message("emulator.info.weight") to (m.caratWeight?.let { "ca. ${number(it)} ct" } ?: "–"))
                gem.material?.let { add(message("emulator.info.criticalAngle") to "${number(it.criticalAngleDegrees, 1)}°") }
                gem.bodyColor?.let {
                    add(
                        message("emulator.info.color") to
                            if (gem.color !=
                                null
                            ) {
                                it.label(Texts.language)
                            } else {
                                message("emulator.info.color.typical", it.label(Texts.language))
                            },
                    )
                }
            }
        val subtitle =
            message(
                "emulator.info.subtitle",
                gem.materialLabel ?: message("emulator.info.noMaterial"),
                gem.gear,
                gem.symmetry.toString(),
            )
        return buildString {
            append("<html><body>")
            append("<b>").append(escape(gem.name)).append("</b><br>")
            append("<font color='")
                .append(secondaryColor)
                .append("'>")
                .append(escape(subtitle))
                .append("</font>")
            appendTable(rows, secondaryColor)
            append("<br>")
            val facet = selectedFacet?.let { gem.facets.getOrNull(it) }
            if (facet == null) {
                append(
                    "<font color='",
                ).append(secondaryColor).append("'>").append(escape(message("emulator.info.selectHint"))).append("</font>")
            } else {
                val title =
                    if (facet.index == null) {
                        message("emulator.info.facet.title", facet.name)
                    } else {
                        message("emulator.info.facet.titleIndex", facet.name, facet.index!!)
                    }
                val groupSize = gem.facets.count { it.name == facet.name }
                append("<b>").append(escape(title)).append("</b>")
                appendTable(
                    buildList {
                        add(message("emulator.info.facet.tier") to facet.kind.label)
                        add(
                            message("emulator.info.facet.angle") to
                                (facet.angle?.let { "${number(it)}°" } ?: message("emulator.info.facet.tableAngle")),
                        )
                        if (facet.frosted) add(message("emulator.info.facet.finish") to message("emulator.info.facet.frosted"))
                        add(message("emulator.info.facet.area") to "${number(facet.area, 3)} mm²")
                        add(message("emulator.info.facet.corners") to "${facet.vertices.size}")
                        add(message("emulator.info.facet.group", facet.name) to message("emulator.info.facet.groupSize", groupSize))
                    },
                    secondaryColor,
                )
            }
            append("</body></html>")
        }
    }

    private fun StringBuilder.appendTable(
        rows: List<Pair<String, String>>,
        secondaryColor: String,
    ) {
        append("<table cellpadding='1' cellspacing='0'>")
        for ((label, value) in rows) {
            append("<tr><td><font color='")
                .append(secondaryColor)
                .append("'>")
                .append(escape(label))
                .append("</font></td>")
            append("<td>&nbsp;&nbsp;").append(escape(value)).append("</td></tr>")
        }
        append("</table>")
    }

    private fun number(
        value: Double,
        digits: Int = 2,
    ): String = Texts.number(value, digits)

    private fun escape(text: String): String = StringUtil.escapeXmlEntities(text)
}
