package org.greengemcut.viewer

import org.greengemcut.compiler.GemModel
import org.greengemcut.geometry.Vec3
import java.awt.geom.Path2D
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * One facet of the stone in screen coordinates.
 *
 * [viewNormal] is the outward normal in view space (x right, y up, z towards the viewer);
 * the facet faces the viewer if its z component is positive.
 */
class ProjectedFacet(
    /** Position of the facet in [GemModel.facets]. */
    val index: Int,
    val outline: Path2D.Double,
    /** Mean distance towards the viewer; larger is closer. */
    val depth: Double,
    val viewNormal: Vec3,
) {
    val facesViewer: Boolean get() = viewNormal.z > FACING_EPSILON

    private companion object {
        const val FACING_EPSILON = 1e-9
    }
}

/**
 * The stone as seen through a [Camera] in a view of [width] × [height] pixels.
 *
 * The stone is convex, so the facets facing the viewer never overlap: they alone make up the visible
 * surface, and a point hits at most one of them. [facets] is ordered from back to front.
 */
class GemProjection private constructor(
    val facets: List<ProjectedFacet>,
    /** Pixels per millimetre. */
    val scale: Double,
) {
    /** Index (in [GemModel.facets]) of the visible facet at the screen point, or null if the point misses the stone. */
    fun facetAt(
        x: Double,
        y: Double,
    ): Int? = facets.lastOrNull { it.facesViewer && it.outline.contains(x, y) }?.index

    companion object {
        fun of(
            model: GemModel,
            camera: Camera,
            width: Int,
            height: Int,
        ): GemProjection {
            val frame = ViewFrame.of(model, camera, width, height) ?: return GemProjection(emptyList(), 1.0)
            val center = frame.center
            val scale = frame.scale
            val rotation = frame.rotation
            val originX = frame.originX
            val originY = frame.originY

            val projected =
                model.facets.mapIndexedNotNull { index, facet ->
                    if (facet.vertices.size < 3) return@mapIndexedNotNull null
                    val outline = Path2D.Double()
                    var depth = 0.0
                    facet.vertices.forEachIndexed { k, vertex ->
                        val v = rotation.apply(vertex - center)
                        val sx = originX + v.x * scale
                        val sy = originY - v.y * scale
                        if (k == 0) outline.moveTo(sx, sy) else outline.lineTo(sx, sy)
                        depth += v.z
                    }
                    outline.closePath()
                    ProjectedFacet(index, outline, depth / facet.vertices.size, rotation.apply(facet.normal))
                }
            return GemProjection(projected.sortedBy { it.depth }, scale)
        }
    }
}

/**
 * Where the stone lies in a view of [width] × [height] pixels: the model point [center] is drawn at
 * ([originX], [originY]), [scale] pixels per millimetre, turned by [rotation]. Shared by the drawing and the
 * realistic view, so that both show the stone at the same place.
 */
internal class ViewFrame(
    val center: Vec3,
    val radius: Double,
    val scale: Double,
    val originX: Double,
    val originY: Double,
    val rotation: ViewRotation,
) {
    companion object {
        /** Share of the shorter view side that the stone fills at zoom 1. */
        private const val FILL = 0.84

        /** Null if the stone has no corners or the view is empty. */
        fun of(
            model: GemModel,
            camera: Camera,
            width: Int,
            height: Int,
        ): ViewFrame? {
            val corners = model.facets.flatMap { it.vertices }
            if (corners.isEmpty() || width <= 0 || height <= 0) return null
            val center = boundingBoxCenter(corners)
            val radius = corners.maxOf { it.distanceTo(center) }.coerceAtLeast(1e-6)
            val scale = min(width, height) * FILL / 2.0 / radius * camera.zoom
            return ViewFrame(center, radius, scale, width / 2.0, height / 2.0, ViewRotation(camera))
        }

        private fun boundingBoxCenter(points: List<Vec3>): Vec3 {
            var minX = Double.MAX_VALUE
            var minY = Double.MAX_VALUE
            var minZ = Double.MAX_VALUE
            var maxX = -Double.MAX_VALUE
            var maxY = -Double.MAX_VALUE
            var maxZ = -Double.MAX_VALUE
            for (p in points) {
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                minZ = min(minZ, p.z)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
                maxZ = max(maxZ, p.z)
            }
            return Vec3((minX + maxX) / 2.0, (minY + maxY) / 2.0, (minZ + maxZ) / 2.0)
        }
    }
}

/**
 * Rotation from model coordinates (z = stone axis, index 0 along +x) into view coordinates
 * (x right, y up, z towards the viewer): first [Camera.yawDegrees] around the stone axis, then the side view
 * across index 0, then [Camera.pitchDegrees] towards the top.
 */
internal class ViewRotation(
    camera: Camera,
) {
    private val cosYaw = cos(Math.toRadians(camera.yawDegrees))
    private val sinYaw = sin(Math.toRadians(camera.yawDegrees))
    private val cosPitch = cos(Math.toRadians(camera.pitchDegrees))
    private val sinPitch = sin(Math.toRadians(camera.pitchDegrees))

    /** Screen axes in model coordinates: right, up and towards the viewer (the rows of the rotation). */
    val axes: Triple<Vec3, Vec3, Vec3>
        get() {
            val x = apply(Vec3.UNIT_X)
            val y = apply(Vec3.UNIT_Y)
            val z = apply(Vec3.UNIT_Z)
            return Triple(Vec3(x.x, y.x, z.x), Vec3(x.y, y.y, z.y), Vec3(x.z, y.z, z.z))
        }

    fun apply(v: Vec3): Vec3 {
        // Turn the stone around its axis.
        val x1 = v.x * cosYaw - v.y * sinYaw
        val y1 = v.x * sinYaw + v.y * cosYaw
        // Side view: model z is up, model -y points towards the viewer.
        val up = v.z
        val towards = -y1
        // Tilt: at 90° the stone axis points towards the viewer.
        return Vec3(x1, up * cosPitch - towards * sinPitch, up * sinPitch + towards * cosPitch)
    }
}
