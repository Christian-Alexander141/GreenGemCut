package org.greengemcut.viewer

import org.greengemcut.compiler.FacetKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GemProjectionTest {
    private val size = 400

    @Test
    fun `crown view shows exactly the crown and the table`() {
        val gem = ReferenceCuts.brilliant
        val visible = GemProjection.of(gem, Camera.of(StandardView.CROWN), size, size).facets.filter { it.facesViewer }
        val kinds = visible.map { gem.facets[it.index].kind }.toSet()
        assertEquals(setOf(FacetKind.CROWN, FacetKind.TABLE), kinds)
        assertEquals(gem.facetCount(FacetKind.CROWN) + gem.facetCount(FacetKind.TABLE), visible.size)
    }

    @Test
    fun `pavilion view shows exactly the pavilion`() {
        val gem = ReferenceCuts.brilliant
        val visible = GemProjection.of(gem, Camera.of(StandardView.PAVILION), size, size).facets.filter { it.facesViewer }
        assertEquals(setOf(FacetKind.PAVILION), visible.map { gem.facets[it.index].kind }.toSet())
        assertEquals(gem.facetCount(FacetKind.PAVILION), visible.size)
    }

    @Test
    fun `a click in the middle of the crown view hits the table`() {
        val gem = ReferenceCuts.brilliant
        val projection = GemProjection.of(gem, Camera.of(StandardView.CROWN), size, size)
        val hit = assertNotNull(projection.facetAt(size / 2.0 + 0.37, size / 2.0 + 0.21))
        assertEquals(FacetKind.TABLE, gem.facets[hit].kind)
        assertNull(projection.facetAt(2.0, 2.0), "a click into the corner misses the stone")
    }

    @Test
    fun `facets are ordered from back to front`() {
        val facets = GemProjection.of(ReferenceCuts.brilliant, Camera(), size, size).facets
        assertEquals(facets.map { it.depth }.sorted(), facets.map { it.depth })
    }

    @Test
    fun `visible facets never overlap, for every reference cut and several angles`() {
        val cameras = StandardView.entries.map { Camera.of(it) } + Camera(yawDegrees = 17.0, pitchDegrees = -41.0)
        for (gem in ReferenceCuts.all()) {
            for (camera in cameras) {
                val visible = GemProjection.of(gem, camera, size, size).facets.filter { it.facesViewer }
                var covered = 0
                // A grid with odd offsets, so that no sample point lies exactly on an edge.
                for (i in 0 until 80) {
                    for (j in 0 until 80) {
                        val x = 3.137 + i * 4.93
                        val y = 2.719 + j * 4.97
                        val hits = visible.count { it.outline.contains(x, y) }
                        assertTrue(hits <= 1, "${gem.name}, $camera: $hits facets at ($x, $y)")
                        covered += hits
                    }
                }
                assertTrue(covered > 400, "${gem.name}, $camera: the stone should fill a good part of the view")
            }
        }
    }

    @Test
    fun `zoom scales the stone`() {
        val gem = ReferenceCuts.brilliant
        val normal = GemProjection.of(gem, Camera(), size, size).scale
        val zoomed = GemProjection.of(gem, Camera(zoom = 2.0), size, size).scale
        assertEquals(2.0 * normal, zoomed, 1e-9)
    }
}
