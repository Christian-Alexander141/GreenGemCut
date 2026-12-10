package org.greengemcut.scan

import org.greengemcut.geometry.Vec3
import org.greengemcut.rough.VoxelGrid
import java.util.concurrent.CancellationException
import java.util.stream.Collectors
import java.util.stream.IntStream
import kotlin.math.min
import kotlin.math.sqrt

/** A calibrated photo with the outline of the object in it. */
internal class CarvingView(
    val photo: CalibratedPhoto,
    val silhouette: Silhouette,
)

/**
 * Space carving: keeps the cells of a box whose centre lies inside the outline in every photo. Works on blocks of
 * cells first and only splits blocks that straddle an outline, so fine grids stay fast.
 */
internal object VisualHull {
    private const val BLOCK = 16

    /**
     * Carves the box of [nx] × [ny] × [nz] cells of edge [cellSize] from [origin], given in a frame that [toSheet]
     * maps to the sheet frame.
     */
    fun carve(
        views: List<CarvingView>,
        origin: Vec3,
        cellSize: Double,
        nx: Int,
        ny: Int,
        nz: Int,
        toSheet: RigidMotion,
        cancelled: () -> Boolean = { false },
    ): VoxelGrid {
        val grid = VoxelGrid(origin, cellSize, nx, ny, nz)
        val toCamera = views.map { toSheet.then(it.photo.pose) }
        val bx = (nx + BLOCK - 1) / BLOCK
        val by = (ny + BLOCK - 1) / BLOCK
        val bz = (nz + BLOCK - 1) / BLOCK
        val runs =
            IntStream
                .range(0, bx * by * bz)
                .parallel()
                .mapToObj { block ->
                    if (cancelled()) throw CancellationException()
                    val carver = Carver(views, toCamera, origin, cellSize, nx, ny, nz)
                    carver.visit(block % bx * BLOCK, block / bx % by * BLOCK, block / (bx * by) * BLOCK, BLOCK, IntArray(views.size) { it })
                    carver.runs
                }.collect(Collectors.toList())
        for (list in runs) {
            var n = 0
            while (n < list.size) {
                grid.fillRow(list[n + 2], list[n + 3], list[n], list[n + 1])
                n += 4
            }
        }
        return grid
    }

    private class Carver(
        private val views: List<CarvingView>,
        private val toCamera: List<RigidMotion>,
        private val origin: Vec3,
        private val cellSize: Double,
        private val nx: Int,
        private val ny: Int,
        private val nz: Int,
    ) {
        /** Filled runs as (j, k, i0, i1) quadruples. */
        val runs = IntList()
        private val pixel = DoubleArray(2)

        fun visit(
            i0: Int,
            j0: Int,
            k0: Int,
            size: Int,
            undecided: IntArray,
        ) {
            if (i0 >= nx || j0 >= ny || k0 >= nz) return
            val si = min(size, nx - i0)
            val sj = min(size, ny - j0)
            val sk = min(size, nz - k0)
            val x = origin.x + (i0 + si / 2.0) * cellSize
            val y = origin.y + (j0 + sj / 2.0) * cellSize
            val z = origin.z + (k0 + sk / 2.0) * cellSize
            val radius = 0.5 * cellSize * sqrt((si * si + sj * sj + sk * sk).toDouble())
            val still = IntArray(undecided.size)
            var count = 0
            for (v in undecided) {
                val m = toCamera[v]
                val r = m.rotation
                val t = m.translation
                val cx = r[0] * x + r[1] * y + r[2] * z + t.x
                val cy = r[3] * x + r[4] * y + r[5] * z + t.y
                val cz = r[6] * x + r[7] * y + r[8] * z + t.z
                val camera = views[v].photo.camera
                if (!camera.project(cx, cy, cz, pixel)) {
                    // Not visible from this photo: no information
                    if (size > 1) still[count++] = v
                    continue
                }
                val silhouette = views[v].silhouette
                if (size == 1) {
                    if (!silhouette.contains(pixel[0], pixel[1])) return
                    continue
                }
                val pixels = radius * camera.focal / (cz - radius).coerceAtLeast(cz * 0.5) * 1.15 + 1.0
                when (silhouette.classify(pixel[0], pixel[1], pixels)) {
                    -1 -> return
                    0 -> still[count++] = v
                }
            }
            if (count == 0) {
                for (k in k0 until k0 + sk) {
                    for (j in j0 until j0 + sj) runs.add(j, k, i0, i0 + si)
                }
                return
            }
            val decided = still.copyOf(count)
            val half = size / 2
            for (dk in 0..1) {
                for (dj in 0..1) {
                    for (di in 0..1) visit(i0 + di * half, j0 + dj * half, k0 + dk * half, half, decided)
                }
            }
        }
    }

    /** A growing list of ints, four per run. */
    class IntList {
        private var data = IntArray(256)
        var size = 0
            private set

        fun add(
            a: Int,
            b: Int,
            c: Int,
            d: Int,
        ) {
            if (size + 4 > data.size) data = data.copyOf(data.size * 2)
            data[size] = a
            data[size + 1] = b
            data[size + 2] = c
            data[size + 3] = d
            size += 4
        }

        operator fun get(index: Int) = data[index]
    }
}
