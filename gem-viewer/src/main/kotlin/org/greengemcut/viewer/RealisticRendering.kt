package org.greengemcut.viewer

import org.greengemcut.compiler.FacetKind
import org.greengemcut.compiler.GemModel
import org.greengemcut.geometry.Plane
import org.greengemcut.materials.BodyColor
import org.greengemcut.materials.Hue
import org.greengemcut.optics.GemRenderer
import org.greengemcut.optics.OpticalStone
import org.greengemcut.optics.RenderOptics
import org.greengemcut.optics.RenderSettings
import org.greengemcut.optics.RenderView
import java.awt.image.BufferedImage

/**
 * The realistic view of a stone: ray traced with its material's refraction and dispersion and its body colour
 * (see [GemRenderer]), placed exactly where the drawn view shows the stone.
 */
object RealisticRendering {
    /** Refractive index and dispersion for stones without material: those of quartz, a common cutting material. */
    private const val DEFAULT_INDEX = 1.548
    private const val DEFAULT_DISPERSION = 0.013

    /**
     * The colour of the script or the view is the colour seen through this multiple of the stone's width.
     * Light inside a faceted stone travels about this far, so the stone shows roughly that colour.
     */
    private const val COLOR_PATH_PER_WIDTH = 1.6

    /**
     * Renders [model] through [camera] into [width] × [height] pixels; transparent where the stone is not.
     * [samples] rays per pixel side smooth the edges (1 for a quick preview). Null if [cancelled] or if the stone
     * is open (uncut parts of the raw block cannot be shown realistically).
     */
    fun render(
        model: GemModel,
        camera: Camera,
        width: Int,
        height: Int,
        style: GemStyle = GemStyle(),
        samples: Int = 2,
        cancelled: () -> Boolean = { false },
    ): BufferedImage? {
        if (!canRender(model)) return null
        val frame = ViewFrame.of(model, camera, width, height) ?: return null
        val (right, up, towards) = frame.rotation.axes
        val view = RenderView(frame.center, right, up, towards, frame.scale, frame.originX, frame.originY)
        val stone =
            OpticalStone(
                model.facets.map { Plane(it.normal, it.normal dot it.vertices.first()) },
                model.facets.flatMap { it.vertices },
                model.facets.map { it.frosted },
            )
        val settings = if (samples <= 1) RenderSettings.PREVIEW else RenderSettings.FINAL.copy(samples = samples)
        val rendered = GemRenderer.render(stone, optics(model, style), view, width, height, settings, cancelled) ?: return null
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, width, height, rendered.argb, 0, width)
        return image
    }

    /** Only closed stones: an open raw block has no facets on all sides. */
    fun canRender(model: GemModel): Boolean = model.facets.size >= 4 && model.facets.none { it.kind == FacetKind.RAW }

    internal fun optics(
        model: GemModel,
        style: GemStyle,
    ): RenderOptics {
        val material = model.material
        val index = material?.let { (it.refractiveIndex.min + it.refractiveIndex.max) / 2.0 } ?: DEFAULT_INDEX
        val dispersion = material?.dispersion ?: DEFAULT_DISPERSION
        val chosen = style.color
        val own = model.bodyColor
        val rgb =
            when {
                chosen == GemColor.COLORLESS -> null
                chosen != null -> chosen.rgb
                own == null || (own is BodyColor.Named && own.hue == Hue.COLORLESS) -> null
                else -> own.rgb
            }
        val width = maxOf(model.measurements.width, model.measurements.length).coerceAtLeast(0.1)
        return RenderOptics.of(index, dispersion, rgb, width * COLOR_PATH_PER_WIDTH)
    }
}
