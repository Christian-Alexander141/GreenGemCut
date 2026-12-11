package org.greengemcut.viewer

import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.geometry.Vec3
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.TexturePaint
import java.awt.image.BufferedImage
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

    /** Frosted facets stay at least this opaque in see-through: they do not let a clear image through. */
    private const val FROSTED_ALPHA = 0.85f

    /** Light grey-white that a frosted facet's base colour is mixed towards. */
    private val FROSTED_TINT = Color(0xE6EAED)

    /** Opacity of the grain on frosted facets. */
    private const val GRAIN_ALPHA = 0.55f

    /** 8×8 tile with 14 white dots (fixed seed, so pictures stay reproducible) for the grain on frosted facets. */
    private val GRAIN_TEXTURE: TexturePaint by lazy {
        val tile = BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB)
        val g = tile.createGraphics()
        val random = java.util.Random(7)
        repeat(14) {
            g.color = Color(255, 255, 255, 255)
            g.fillRect(random.nextInt(8), random.nextInt(8), 1, 1)
        }
        g.dispose()
        TexturePaint(
            tile,
            java.awt.geom.Rectangle2D
                .Double(0.0, 0.0, 8.0, 8.0),
        )
    }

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
                    // Frosted facets stay more opaque in see-through: they do not let a clear image through.
                    val facetAlpha = if (model.facets[facet.index].frosted) max(FAR_ALPHA, FROSTED_ALPHA) else FAR_ALPHA
                    g2.composite = alpha(facetAlpha * opacity)
                    g2.color = shade(base, -facet.viewNormal, far = true, frosted = model.facets[facet.index].frosted)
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
                val frosted = model.facets[facet.index].frosted
                val facetAlpha = if (frosted) max(nearAlpha, FROSTED_ALPHA) else nearAlpha
                g2.composite = alpha(facetAlpha * opacity)
                g2.color = shade(base, facet.viewNormal, far = false, frosted = frosted)
                g2.fill(facet.outline)
                if (frosted) {
                    // A fine grain so frosted facets are recognizable even where little light falls.
                    val previousPaint = g2.paint
                    g2.composite = alpha(GRAIN_ALPHA * opacity)
                    g2.paint = GRAIN_TEXTURE
                    g2.fill(facet.outline)
                    g2.paint = previousPaint
                }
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
            when {
                facet.kind == FacetKind.RAW -> GemStyle.RAW_BLOCK
                // A frosted (unpolished) facet: silky white-grey, no specular highlight.
                facet.frosted -> mix(stoneColor, FROSTED_TINT, 0.45)
                // A ground but unpolished girdle looks frosted.
                facet.kind == FacetKind.GIRDLE -> mix(stoneColor, Color(0xB8BEC2), 0.55)
                else -> stoneColor
            }
        return when {
            selection.facet == index -> GemStyle.HIGHLIGHT
            selection.group != null && selection.group == facet.name -> mix(body, GemStyle.HIGHLIGHT, 0.5)
            else -> body
        }
    }

    /** Lambert lighting with two lights plus a specular highlight from the key light; frosted facets get no highlight. */
    private fun shade(
        base: Color,
        normal: Vec3,
        far: Boolean,
        frosted: Boolean = false,
    ): Color {
        val diffuse = 0.20 + 0.72 * max(0.0, normal dot KEY_LIGHT) + 0.28 * max(0.0, normal dot FILL_LIGHT)
        // Frosted facets get flatter, brighter light, so they stay recognizable even in dim areas.
        val lit = if (frosted) 0.45 + 0.55 * diffuse else diffuse
        val specular = if (far || frosted) 0.0 else max(0.0, normal dot HALF_VECTOR).pow(60) * 0.75
        val factor = if (far) lit * 0.6 else lit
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
