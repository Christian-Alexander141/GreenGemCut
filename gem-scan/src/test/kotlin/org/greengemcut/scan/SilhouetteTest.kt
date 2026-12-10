package org.greengemcut.scan

import java.util.BitSet
import java.util.Random
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SilhouetteTest {
    @Test
    fun `distance transform is exact`() {
        val random = Random(3)
        val w = 37
        val h = 23
        val feature = BooleanArray(w * h) { random.nextDouble() < 0.03 }
        val d = DistanceTransform.distances(feature, w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var best = Double.MAX_VALUE
                for (j in 0 until h) {
                    for (i in 0 until w) {
                        if (feature[j * w + i]) best = minOf(best, sqrt(((i - x) * (i - x) + (j - y) * (j - y)).toDouble()))
                    }
                }
                assertEquals(best.toFloat(), d[y * w + x], 1e-4f)
            }
        }
    }

    @Test
    fun `disc classification never contradicts the pixels`() {
        // A filled circle of radius 120 px in a 1000 x 800 photo
        val x0 = 300
        val y0 = 250
        val size = 260
        val bits = BitSet()
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x + 0.5 - size / 2.0
                val dy = y + 0.5 - size / 2.0
                if (dx * dx + dy * dy <= 120.0 * 120.0) bits.set(y * size + x)
            }
        }
        val silhouette = Silhouette(1000, 800, x0, y0, size, size, bits)
        val random = Random(5)
        var decided = 0
        repeat(4000) {
            val u = random.nextDouble() * 1000
            val v = random.nextDouble() * 800
            val r = random.nextDouble() * 80
            val verdict = silhouette.classify(u, v, r)
            if (verdict == 0) return@repeat
            decided++
            repeat(40) {
                val angle = random.nextDouble() * 2 * Math.PI
                val distance = sqrt(random.nextDouble()) * r
                val pu = u + distance * Math.cos(angle)
                val pv = v + distance * Math.sin(angle)
                assertEquals(verdict == 1, silhouette.contains(pu, pv), "Disc at $u, $v radius $r")
            }
        }
        assertTrue(decided > 2000)
    }
}
