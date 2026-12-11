package org.greengemcut.viewer

import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.geometry.Vec3
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import kotlin.math.max
import kotlin.math.pow

/**
 * Draws a [GemProjection] with flat-shaded facets.
 *
 * Two lights are fixed relative to the viewer (key light from the upper left, fill light from the lower right),
 * so the visible side of the stone is always lit. With [GemStyle.seeThrough] the far facets are drawn first,
 * darker, and the near facets slightly transparent on top.
 */
object GemPainter {
    private val KEY_LIGHT = Vec3(-0.45, 0.55, 0.70).normalized()
    private val FILL_LIGHT = Vec3(0.55, -0.35, 0.75).normalized()
    private val HALF_VECTOR = (KEY_LIGHT + Vec3.UNIT_Z).normalized()
    private const val NEAR_ALPHA_SEE_THROUGH = 0.82f
    private const val FAR_ALPHA = 0.55f
    private const val FAR_EDGE_ALPHA = 0.22f

    fun paint(
        g: Graphics2D,
        model: GemModel,
        projection: GemProjection,
        style: GemStyle = GemStyle(),
        selection: GemSelection = GemSelection.NONE,
        /** Overall opacity, e.g. to show an outdated stone faintly. */
        opacity: Float = 1f,
    ) {
        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            val body = style.bodyColor(model)
            val edgeColor = scale(body, 0.35)
            val thin = BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

            if (style.seeThrough) {
                for (facet in projection.facets.filter { !it.facesViewer }) {
                    val base = baseColor(model, facet.index, body, selection)
                    g2.composite = alpha(FAR_ALPHA * opacity)
                    g2.color = shade(base, -facet.viewNormal, far = true)
                    g2.fill(facet.outline)
                    if (style.edges) {
                        g2.composite = alpha(FAR_EDGE_ALPHA * opacity)
                        g2.color = edgeColor
                        g2.stroke = thin
                        g2.draw(facet.outline)
                    }
                }
            }

            val nearAlpha = if (style.seeThrough) NEAR_ALPHA_SEE_THROUGH else 1f
            for (facet in projection.facets.filter { it.facesViewer }) {
                val base = baseColor(model, facet.index, body, selection)
                g2.composite = alpha(nearAlpha * opacity)
                g2.color = shade(base, facet.viewNormal, far = false)
                g2.fill(facet.outline)
                if (style.edges) {
                    g2.composite = alpha(opacity)
                    g2.color = edgeColor
                    g2.stroke = thin
                    g2.draw(facet.outline)
                }
            }

            // Outline of the selected facet on top, so it stays visible at every angle.
            val selected = selection.facet?.let { index -> projection.facets.firstOrNull { it.index == index && it.facesViewer } }
            if (selected != null) {
                g2.composite = alpha(opacity)
                g2.color = scale(GemStyle.HIGHLIGHT, 0.55)
                g2.stroke = BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                g2.draw(selected.outline)
            }
        } finally {
            g2.dispose()
        }
    }

    private fun baseColor(
        model: GemModel,
        index: Int,
        stoneColor: Color,
        selection: GemSelection,
    ): Color {
        val facet = model.facets[index]
        val body =
            when (facet.kind) {
                FacetKind.RAW -> GemStyle.RAW_BLOCK
                // A ground but unpolished girdle looks frosted.
                FacetKind.GIRDLE -> mix(stoneColor, Color(0xB8BEC2), 0.55)
                else -> stoneColor
            }
        return when {
            selection.facet == index -> GemStyle.HIGHLIGHT
            selection.group != null && selection.group == facet.name -> mix(body, GemStyle.HIGHLIGHT, 0.5)
            else -> body
        }
    }

    /** Lambert lighting with two lights plus a specular highlight from the key light. */
    private fun shade(
        base: Color,
        normal: Vec3,
        far: Boolean,
    ): Color {
        val diffuse = 0.20 + 0.72 * max(0.0, normal dot KEY_LIGHT) + 0.28 * max(0.0, normal dot FILL_LIGHT)
        val specular = if (far) 0.0 else max(0.0, normal dot HALF_VECTOR).pow(60) * 0.75
        val factor = if (far) diffuse * 0.6 else diffuse
        return Color(
            channel(base.red * factor + 255 * specular),
            channel(base.green * factor + 255 * specular),
            channel(base.blue * factor + 255 * specular),
        )
    }

    private fun alpha(value: Float) = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, value.coerceIn(0f, 1f))

    private fun channel(value: Double) = value.toInt().coerceIn(0, 255)

    private fun scale(
        color: Color,
        factor: Double,
    ) = Color(channel(color.red * factor), channel(color.green * factor), channel(color.blue * factor))

    private fun mix(
        a: Color,
        b: Color,
        share: Double,
    ) = Color(
        channel(a.red * (1 - share) + b.red * share),
        channel(a.green * (1 - share) + b.green * share),
        channel(a.blue * (1 - share) + b.blue * share),
    )
}
