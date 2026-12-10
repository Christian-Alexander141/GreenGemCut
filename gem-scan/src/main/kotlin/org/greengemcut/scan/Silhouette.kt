package org.greengemcut.scan

import java.awt.image.BufferedImage
import java.util.BitSet
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Outline of the object (stone with wax, dop and stand) in one photo of [imageWidth] × [imageHeight] pixels.
 * Object pixels lie in the rectangle [x0], [y0], [width], [height] and are marked in [inside]; every other pixel of
 * the photo is background. Positions outside the photo are unknown and count as object, so they never cut anything.
 */
internal class Silhouette(
    val imageWidth: Int,
    val imageHeight: Int,
    val x0: Int,
    val y0: Int,
    val width: Int,
    val height: Int,
    private val inside: BitSet,
) {
    // Coarse cells with a ring of padding cells around the rectangle
    private val coarseWidth = (width + COARSE - 1) / COARSE + 2
    private val coarseHeight = (height + COARSE - 1) / COARSE + 2

    /** Per coarse cell: distance (in cells) to the nearest cell that is not completely object. */
    private val insideDistance: FloatArray

    /** Per coarse cell: distance (in cells) to the nearest cell that is not completely background. */
    private val outsideDistance: FloatArray

    init {
        val count = IntArray(coarseWidth * coarseHeight)
        val total = IntArray(coarseWidth * coarseHeight)
        for (y in 0 until height) {
            for (x in 0 until width) total[(y / COARSE + 1) * coarseWidth + x / COARSE + 1]++
        }
        var bit = inside.nextSetBit(0)
        while (bit >= 0) {
            count[(bit / width / COARSE + 1) * coarseWidth + bit % width / COARSE + 1]++
            bit = inside.nextSetBit(bit + 1)
        }
        val notAllInside = BooleanArray(count.size) { total[it] == 0 || count[it] < total[it] }
        val notAllOutside = BooleanArray(count.size) { count[it] > 0 }
        insideDistance = DistanceTransform.distances(notAllInside, coarseWidth, coarseHeight)
        outsideDistance = DistanceTransform.distances(notAllOutside, coarseWidth, coarseHeight)
    }

    /** Number of object pixels. */
    val area: Int get() = inside.cardinality()

    /** Whether the object touches the edge of the photo, i.e. is probably cut off. */
    val touchesImageEdge: Boolean
        get() {
            if (x0 > 0 && y0 > 0 && x0 + width < imageWidth && y0 + height < imageHeight) return false
            for (y in 0 until height) {
                for (x in 0 until width) {
                    if (!inside[y * width + x]) continue
                    val px = x0 + x
                    val py = y0 + y
                    if (px == 0 || py == 0 || px == imageWidth - 1 || py == imageHeight - 1) return true
                }
            }
            return false
        }

    /** Whether the pixel position (u, v) shows the object; true outside the photo. */
    fun contains(
        u: Double,
        v: Double,
    ): Boolean {
        if (u < 0 || v < 0 || u >= imageWidth || v >= imageHeight) return true
        val x = floor(u).toInt() - x0
        val y = floor(v).toInt() - y0
        if (x < 0 || y < 0 || x >= width || y >= height) return false
        return inside[y * width + x]
    }

    /**
     * For the disc of radius [r] pixels around (u, v): 1 if it shows only object (or lies outside the photo),
     * -1 if only background, 0 if mixed or unknown.
     */
    fun classify(
        u: Double,
        v: Double,
        r: Double,
    ): Int {
        if (u + r < 0 || v + r < 0 || u - r >= imageWidth || v - r >= imageHeight) return 1
        if (u - r < 0 || v - r < 0 || u + r >= imageWidth || v + r >= imageHeight) return 0
        val gx = floor((u - x0) / COARSE).toInt() + 1
        val gy = floor((v - y0) / COARSE).toInt() + 1
        if (gx < 0 || gy < 0 || gx >= coarseWidth || gy >= coarseHeight) {
            val dx = max(max(x0 - u, 0.0), u - (x0 + width))
            val dy = max(max(y0 - v, 0.0), v - (y0 + height))
            return if (dx * dx + dy * dy > r * r) -1 else 0
        }
        val reach = r / COARSE + SQRT2
        val index = gy * coarseWidth + gx
        if (insideDistance[index] > reach) return 1
        if (outsideDistance[index] > reach) return -1
        return 0
    }

    /** Object pixels with a background neighbour, as (x, y) pairs in photo pixels. */
    fun outline(): List<IntArray> {
        val points = ArrayList<IntArray>()
        var bit = inside.nextSetBit(0)
        while (bit >= 0) {
            val x = bit % width
            val y = bit / width
            val edge =
                x == 0 ||
                    y == 0 ||
                    x == width - 1 ||
                    y == height - 1 ||
                    !inside[bit - 1] ||
                    !inside[bit + 1] ||
                    !inside[bit - width] ||
                    !inside[bit + width]
            if (edge) points += intArrayOf(x0 + x, y0 + y)
            bit = inside.nextSetBit(bit + 1)
        }
        return points
    }

    companion object {
        const val COARSE = 8
        private val SQRT2 = sqrt(2.0)
    }
}

/** A convex region of a photo: for each row from [y0] on, the columns `starts[row] until ends[row]`. */
internal class ImageRegion(
    val x0: Int,
    val y0: Int,
    val width: Int,
    val height: Int,
    val starts: IntArray,
    val ends: IntArray,
) {
    companion object {
        /**
         * The convex hull of [points] (pixel positions), grown by [margin] pixels and clipped to the photo; null if
         * nothing of it lies in the photo.
         */
        fun convexHull(
            points: List<DoubleArray>,
            imageWidth: Int,
            imageHeight: Int,
            margin: Double,
        ): ImageRegion? {
            if (points.size < 3) return null
            val hull = hull2d(points)
            val cx = hull.sumOf { it[0] } / hull.size
            val cy = hull.sumOf { it[1] } / hull.size
            val grown =
                hull.map {
                    val dx = it[0] - cx
                    val dy = it[1] - cy
                    val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-9)
                    doubleArrayOf(it[0] + dx / length * margin, it[1] + dy / length * margin)
                }
            val top = max(0, floor(grown.minOf { it[1] }).toInt())
            val bottom = min(imageHeight, ceil(grown.maxOf { it[1] }).toInt())
            if (bottom <= top) return null
            val rows = bottom - top
            val starts = IntArray(rows) { imageWidth }
            val ends = IntArray(rows)
            for (row in 0 until rows) {
                val y = top + row + 0.5
                var low = Double.POSITIVE_INFINITY
                var high = Double.NEGATIVE_INFINITY
                for (n in grown.indices) {
                    val a = grown[n]
                    val b = grown[(n + 1) % grown.size]
                    if ((a[1] <= y && b[1] >= y) || (b[1] <= y && a[1] >= y)) {
                        val x = if (abs(b[1] - a[1]) < 1e-12) min(a[0], b[0]) else a[0] + (y - a[1]) / (b[1] - a[1]) * (b[0] - a[0])
                        val x2 = if (abs(b[1] - a[1]) < 1e-12) max(a[0], b[0]) else x
                        low = min(low, x)
                        high = max(high, x2)
                    }
                }
                if (low <= high) {
                    starts[row] = max(0, ceil(low - 0.5).toInt())
                    ends[row] = min(imageWidth, floor(high - 0.5).toInt() + 1)
                }
            }
            val left = starts.filterIndexed { i, s -> s < ends[i] }.minOrNull() ?: return null
            val right = ends.filterIndexed { i, e -> starts[i] < e }.maxOrNull() ?: return null
            return ImageRegion(left, top, right - left, rows, starts, ends)
        }

        private fun hull2d(points: List<DoubleArray>): List<DoubleArray> {
            val sorted = points.sortedWith(compareBy<DoubleArray> { it[0] }.thenBy { it[1] })

            fun cross(
                o: DoubleArray,
                a: DoubleArray,
                b: DoubleArray,
            ) = (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
            val lower = ArrayList<DoubleArray>()
            for (p in sorted) {
                while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0) lower.removeAt(lower.size - 1)
                lower += p
            }
            val upper = ArrayList<DoubleArray>()
            for (p in sorted.asReversed()) {
                while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0) upper.removeAt(upper.size - 1)
                upper += p
            }
            return lower.dropLast(1) + upper.dropLast(1)
        }
    }
}

/**
 * Separates the object from the background in a photo. The background must be bright and even (paper, white card,
 * tablet); the object is darker or has another colour. Transparent stones show at least a dark rim; the inside of
 * an outline is filled.
 */
internal object Segmentation {
    fun silhouette(
        image: BufferedImage,
        region: ImageRegion,
    ): Silhouette {
        val w = region.width
        val h = region.height
        val rgb = image.getRGB(region.x0, region.y0, w, h, null, 0, w)
        val roi = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in region.starts[y] - region.x0 until region.ends[y] - region.x0) roi[y * w + x] = true
        }
        val background = background(rgb, roi, w, h)
        val score = FloatArray(w * h)
        val histogram = IntArray(HISTOGRAM)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (!roi[i]) continue
                val bg = background.at(x, y)
                val p = rgb[i]
                val r = (p shr 16 and 0xff).toFloat()
                val g = (p shr 8 and 0xff).toFloat()
                val b = (p and 0xff).toFloat()
                var s = max(max((bg[0] - r) / max(bg[0], 20f), (bg[1] - g) / max(bg[1], 20f)), (bg[2] - b) / max(bg[2], 20f))
                val sum = r + g + b
                val bgSum = bg[0] + bg[1] + bg[2]
                if (sum > 90f && bgSum > 90f) {
                    val chroma = abs(r / sum - bg[0] / bgSum) + abs(g / sum - bg[1] / bgSum) + abs(b / sum - bg[2] / bgSum)
                    s = max(s, 1.5f * chroma)
                }
                s = s.coerceIn(0f, 1f)
                score[i] = s
                histogram[min(HISTOGRAM - 1, (s * HISTOGRAM).toInt())]++
            }
        }
        val threshold = otsu(histogram).coerceIn(0.12, 0.45).toFloat()
        var mask = BooleanArray(w * h) { roi[it] && score[it] >= threshold }
        mask = Morphology.close(mask, w, h, 2)
        fillHoles(mask, roi, w, h)
        mask = Morphology.open(mask, w, h, 1)
        mask = refineEdges(mask, score, roi, w, h)
        fillHoles(mask, roi, w, h)
        removeSmallParts(mask, w, h)

        var left = w
        var right = -1
        var top = h
        var bottom = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!mask[y * w + x]) continue
                left = min(left, x)
                right = max(right, x)
                top = min(top, y)
                bottom = max(bottom, y)
            }
        }
        if (right < 0) return Silhouette(image.width, image.height, region.x0, region.y0, 1, 1, BitSet())
        val bw = right - left + 1
        val bh = bottom - top + 1
        val bits = BitSet(bw * bh)
        for (y in 0 until bh) {
            for (x in 0 until bw) if (mask[(top + y) * w + left + x]) bits.set(y * bw + x)
        }
        return Silhouette(image.width, image.height, region.x0 + left, region.y0 + top, bw, bh, bits)
    }

    private const val HISTOGRAM = 256

    /** Smooth estimate of the background colour, from the brighter pixels of coarse cells. */
    private class Background(
        val cell: Int,
        val gw: Int,
        val gh: Int,
        val channels: Array<FloatArray>,
    ) {
        private val out = FloatArray(3)

        fun at(
            x: Int,
            y: Int,
        ): FloatArray {
            val fx = ((x + 0.5) / cell - 0.5).coerceIn(0.0, gw - 1.0)
            val fy = ((y + 0.5) / cell - 0.5).coerceIn(0.0, gh - 1.0)
            val ix = min(fx.toInt(), gw - 2).coerceAtLeast(0)
            val iy = min(fy.toInt(), gh - 2).coerceAtLeast(0)
            val tx = (fx - ix).toFloat().coerceIn(0f, 1f)
            val ty = (fy - iy).toFloat().coerceIn(0f, 1f)
            val ix1 = min(ix + 1, gw - 1)
            val iy1 = min(iy + 1, gh - 1)
            for (c in 0..2) {
                val g = channels[c]
                val top = g[iy * gw + ix] * (1 - tx) + g[iy * gw + ix1] * tx
                val bottom = g[iy1 * gw + ix] * (1 - tx) + g[iy1 * gw + ix1] * tx
                out[c] = top * (1 - ty) + bottom * ty
            }
            return out
        }
    }

    private fun background(
        rgb: IntArray,
        roi: BooleanArray,
        w: Int,
        h: Int,
    ): Background {
        val cell = max(8, ceil(max(w, h) / 64.0).toInt())
        val gw = (w + cell - 1) / cell
        val gh = (h + cell - 1) / cell
        val channels = Array(3) { FloatArray(gw * gh) }
        val valid = BooleanArray(gw * gh)
        val stride = max(1, cell / 16)
        val lum = FloatArray((cell / stride + 1) * (cell / stride + 1))
        val pix = IntArray(lum.size)
        for (gy in 0 until gh) {
            for (gx in 0 until gw) {
                var n = 0
                var y = gy * cell
                while (y < min(h, (gy + 1) * cell)) {
                    var x = gx * cell
                    while (x < min(w, (gx + 1) * cell)) {
                        val i = y * w + x
                        if (roi[i]) {
                            val p = rgb[i]
                            lum[n] = 0.299f * (p shr 16 and 0xff) + 0.587f * (p shr 8 and 0xff) + 0.114f * (p and 0xff)
                            pix[n] = p
                            n++
                        }
                        x += stride
                    }
                    y += stride
                }
                if (n < 8) continue
                val sorted = lum.copyOf(n).also { it.sort() }
                val limit = sorted[(n * 0.8).toInt().coerceAtMost(n - 1)]
                var r = 0f
                var g = 0f
                var b = 0f
                var m = 0
                for (k in 0 until n) {
                    if (lum[k] < limit) continue
                    r += (pix[k] shr 16 and 0xff)
                    g += (pix[k] shr 8 and 0xff)
                    b += (pix[k] and 0xff)
                    m++
                }
                val index = gy * gw + gx
                channels[0][index] = r / m
                channels[1][index] = g / m
                channels[2][index] = b / m
                valid[index] = true
            }
        }
        if (valid.none { it }) {
            for (c in 0..2) channels[c].fill(255f)
            return Background(cell, gw, gh, channels)
        }
        // Cells without region pixels take the colour of their nearest neighbours
        val queue = ArrayDeque<Int>()
        for (i in valid.indices) if (valid[i]) queue += i
        val filled = valid.copyOf()
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            val gx = i % gw
            val gy = i / gw
            for ((dx, dy) in NEIGHBOURS) {
                val nx = gx + dx
                val ny = gy + dy
                if (nx < 0 || ny < 0 || nx >= gw || ny >= gh) continue
                val j = ny * gw + nx
                if (filled[j]) continue
                for (c in 0..2) channels[c][j] = channels[c][i]
                filled[j] = true
                queue += j
            }
        }
        // Closing removes dark objects narrower than the window: what remains is the background
        val radius = max(2, ceil(0.15 * max(gw, gh)).toInt())
        for (c in 0..2) {
            channels[c] = Morphology.minFilter(Morphology.maxFilter(channels[c], gw, gh, radius), gw, gh, radius)
        }
        return Background(cell, gw, gh, channels)
    }

    private val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    /** Otsu's threshold for the scores in [histogram] (bins over [0, 1]). */
    private fun otsu(histogram: IntArray): Double {
        val total = histogram.sum().toDouble()
        if (total == 0.0) return 0.5
        var sum = 0.0
        for (i in histogram.indices) sum += i * histogram[i].toDouble()
        var sumBelow = 0.0
        var weightBelow = 0.0
        var best = -1.0
        var bestIndex = 0
        for (i in histogram.indices) {
            weightBelow += histogram[i]
            if (weightBelow == 0.0) continue
            val weightAbove = total - weightBelow
            if (weightAbove == 0.0) break
            sumBelow += i * histogram[i].toDouble()
            val meanBelow = sumBelow / weightBelow
            val meanAbove = (sum - sumBelow) / weightAbove
            val between = weightBelow * weightAbove * (meanBelow - meanAbove) * (meanBelow - meanAbove)
            if (between > best) {
                best = between
                bestIndex = i
            }
        }
        return (bestIndex + 1.0) / histogram.size
    }

    /**
     * Moves the outline to where the score is halfway between object and background nearby. A blurred or
     * anti-aliased edge is then found at its middle, whatever the contrast of the stone; a single threshold for the
     * whole photo would shift faint edges inwards and strong ones outwards.
     */
    private fun refineEdges(
        mask: BooleanArray,
        score: FloatArray,
        roi: BooleanArray,
        w: Int,
        h: Int,
    ): BooleanArray {
        val coreObject = Morphology.erode(mask, w, h, 2)
        val grown = Morphology.dilate(mask, w, h, 2)
        val result = mask.copyOf()
        val objectScores = FloatArray((2 * EDGE_WINDOW + 1) * (2 * EDGE_WINDOW + 1))
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (!roi[i] || !grown[i] || coreObject[i]) continue
                var objects = 0
                var backgroundSum = 0.0
                var backgrounds = 0
                for (dy in -EDGE_WINDOW..EDGE_WINDOW) {
                    val ny = y + dy
                    if (ny < 0 || ny >= h) continue
                    for (dx in -EDGE_WINDOW..EDGE_WINDOW) {
                        val nx = x + dx
                        if (nx < 0 || nx >= w) continue
                        val j = ny * w + nx
                        if (!roi[j]) continue
                        if (coreObject[j]) {
                            objectScores[objects++] = score[j]
                        } else if (!grown[j]) {
                            backgroundSum += score[j]
                            backgrounds++
                        }
                    }
                }
                if (objects < 3 || backgrounds < 3) continue
                java.util.Arrays.sort(objectScores, 0, objects)
                val objectLevel = objectScores[(objects * 3) / 4]
                val level = 0.5 * (objectLevel + backgroundSum / backgrounds)
                if (objectLevel - backgroundSum / backgrounds < 0.05) continue
                result[i] = score[i] >= level
            }
        }
        return result
    }

    private const val EDGE_WINDOW = 4

    /** Background pixels that cannot be reached from the edge of the region become object (holes in the outline). */
    private fun fillHoles(
        mask: BooleanArray,
        roi: BooleanArray,
        w: Int,
        h: Int,
    ) {
        val reached = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        for (i in 0 until w * h) {
            val x = i % w
            val y = i / w
            val seed = !mask[i] && (!roi[i] || x == 0 || y == 0 || x == w - 1 || y == h - 1)
            if (seed) {
                reached[i] = true
                queue[tail++] = i
            }
        }
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            val y = i / w
            if (x > 0) tail = visit(i - 1, mask, reached, queue, tail)
            if (x < w - 1) tail = visit(i + 1, mask, reached, queue, tail)
            if (y > 0) tail = visit(i - w, mask, reached, queue, tail)
            if (y < h - 1) tail = visit(i + w, mask, reached, queue, tail)
        }
        for (i in 0 until w * h) if (!mask[i] && !reached[i]) mask[i] = true
    }

    private fun visit(
        j: Int,
        mask: BooleanArray,
        reached: BooleanArray,
        queue: IntArray,
        tail: Int,
    ): Int {
        if (mask[j] || reached[j]) return tail
        reached[j] = true
        queue[tail] = j
        return tail + 1
    }

    /** Keeps the connected object parts that are not tiny compared to the largest one. */
    private fun removeSmallParts(
        mask: BooleanArray,
        w: Int,
        h: Int,
    ) {
        val label = IntArray(w * h) { -1 }
        val sizes = ArrayList<Int>()
        val queue = IntArray(w * h)
        for (start in 0 until w * h) {
            if (!mask[start] || label[start] >= 0) continue
            val id = sizes.size
            var head = 0
            var tail = 0
            queue[tail++] = start
            label[start] = id
            while (head < tail) {
                val i = queue[head++]
                val x = i % w
                val y = i / w
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nx = x + dx
                        val ny = y + dy
                        if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                        val j = ny * w + nx
                        if (mask[j] && label[j] < 0) {
                            label[j] = id
                            queue[tail++] = j
                        }
                    }
                }
            }
            sizes += tail
        }
        if (sizes.isEmpty()) return
        val keep = max(64, (sizes.max() * 0.02).toInt())
        for (i in 0 until w * h) if (mask[i] && sizes[label[i]] < keep) mask[i] = false
    }
}

/** Square-window morphology on masks and grey grids. */
internal object Morphology {
    /** Dilation with a (2r+1)² square; outside the grid counts as false. */
    fun dilate(
        mask: BooleanArray,
        w: Int,
        h: Int,
        r: Int,
    ): BooleanArray {
        val horizontal = BooleanArray(w * h)
        for (y in 0 until h) {
            var count = 0
            for (x in 0 until min(r, w)) if (mask[y * w + x]) count++
            for (x in 0 until w) {
                if (x + r < w && mask[y * w + x + r]) count++
                if (x - r - 1 >= 0 && mask[y * w + x - r - 1]) count--
                horizontal[y * w + x] = count > 0
            }
        }
        val out = BooleanArray(w * h)
        for (x in 0 until w) {
            var count = 0
            for (y in 0 until min(r, h)) if (horizontal[y * w + x]) count++
            for (y in 0 until h) {
                if (y + r < h && horizontal[(y + r) * w + x]) count++
                if (y - r - 1 >= 0 && horizontal[(y - r - 1) * w + x]) count--
                out[y * w + x] = count > 0
            }
        }
        return out
    }

    /** Erosion with a (2r+1)² square; outside the grid counts as true. */
    fun erode(
        mask: BooleanArray,
        w: Int,
        h: Int,
        r: Int,
    ): BooleanArray {
        val inverted = BooleanArray(mask.size) { !mask[it] }
        val grown = dilate(inverted, w, h, r)
        return BooleanArray(mask.size) { !grown[it] }
    }

    fun close(
        mask: BooleanArray,
        w: Int,
        h: Int,
        r: Int,
    ) = erode(dilate(mask, w, h, r), w, h, r)

    fun open(
        mask: BooleanArray,
        w: Int,
        h: Int,
        r: Int,
    ) = dilate(erode(mask, w, h, r), w, h, r)

    fun maxFilter(
        grid: FloatArray,
        w: Int,
        h: Int,
        r: Int,
    ) = filter(grid, w, h, r, true)

    fun minFilter(
        grid: FloatArray,
        w: Int,
        h: Int,
        r: Int,
    ) = filter(grid, w, h, r, false)

    private fun filter(
        grid: FloatArray,
        w: Int,
        h: Int,
        r: Int,
        maximum: Boolean,
    ): FloatArray {
        fun pick(
            a: Float,
            b: Float,
        ) = if (maximum) max(a, b) else min(a, b)
        val horizontal = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var v = grid[y * w + x]
                for (k in max(0, x - r)..min(w - 1, x + r)) v = pick(v, grid[y * w + k])
                horizontal[y * w + x] = v
            }
        }
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var v = horizontal[y * w + x]
                for (k in max(0, y - r)..min(h - 1, y + r)) v = pick(v, horizontal[k * w + x])
                out[y * w + x] = v
            }
        }
        return out
    }
}

/** Exact Euclidean distance transform (Felzenszwalb and Huttenlocher). */
internal object DistanceTransform {
    private const val FAR = 1e20

    /** Distance from each cell of a [w] × [h] grid to the nearest cell marked in [feature], in cells. */
    fun distances(
        feature: BooleanArray,
        w: Int,
        h: Int,
    ): FloatArray {
        val f = DoubleArray(w * h) { if (feature[it]) 0.0 else FAR }
        val n = max(w, h)
        val line = DoubleArray(n)
        val result = DoubleArray(n)
        val v = IntArray(n)
        val z = DoubleArray(n + 1)
        for (x in 0 until w) {
            for (y in 0 until h) line[y] = f[y * w + x]
            transform(line, h, result, v, z)
            for (y in 0 until h) f[y * w + x] = result[y]
        }
        for (y in 0 until h) {
            for (x in 0 until w) line[x] = f[y * w + x]
            transform(line, w, result, v, z)
            for (x in 0 until w) f[y * w + x] = result[x]
        }
        return FloatArray(w * h) { if (f[it] >= FAR / 2) Float.MAX_VALUE else sqrt(f[it]).toFloat() }
    }

    private fun transform(
        f: DoubleArray,
        n: Int,
        d: DoubleArray,
        v: IntArray,
        z: DoubleArray,
    ) {
        var k = 0
        v[0] = 0
        z[0] = Double.NEGATIVE_INFINITY
        z[1] = Double.POSITIVE_INFINITY
        for (q in 1 until n) {
            var s = ((f[q] + q.toDouble() * q) - (f[v[k]] + v[k].toDouble() * v[k])) / (2.0 * q - 2.0 * v[k])
            while (s <= z[k]) {
                k--
                s = ((f[q] + q.toDouble() * q) - (f[v[k]] + v[k].toDouble() * v[k])) / (2.0 * q - 2.0 * v[k])
            }
            k++
            v[k] = q
            z[k] = s
            z[k + 1] = Double.POSITIVE_INFINITY
        }
        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) k++
            val dq = (q - v[k]).toDouble()
            d[q] = dq * dq + f[v[k]]
        }
    }
}
