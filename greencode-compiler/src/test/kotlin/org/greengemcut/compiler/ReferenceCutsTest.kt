package org.greengemcut.compiler

import org.greengemcut.lang.SourceFile
import org.greengemcut.lang.format
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Every reference cut of the specification compiles without findings and yields a closed, convex stone. */
class ReferenceCutsTest {
    private val directory =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))

    private val expectedFacets =
        mapOf(
            "01-einfacher-rundschliff.grcode" to 25,
            "02-rundbrillant.grcode" to 73,
            "03-treppenschliff.grcode" to 49,
            "04-ovalschliff.grcode" to 49,
            "05-kissenschliff.grcode" to 49,
            "06-navette.grcode" to 59,
            "07-tropfen.grcode" to 58,
        )

    private fun compile(file: File) = GreencodeCompiler.compile(SourceFile(file.name, file.readText()))

    @Test
    fun `all reference cuts are covered`() {
        val files =
            directory
                .listFiles { file -> file.extension == "grcode" }
                .orEmpty()
                .map { it.name }
                .sorted()
        assertEquals(expectedFacets.keys.sorted(), files)
    }

    @Test
    fun `reference cuts compile without errors or warnings`() {
        for (name in expectedFacets.keys) {
            val result = compile(File(directory, name))
            assertEquals(emptyList(), result.diagnostics.map { it.format(result.source) }, name)
            val gem = assertNotNull(result.gem, name)
            assertEquals(expectedFacets.getValue(name), gem.facetCount, name)
            assertEquals(0, gem.facetCount(FacetKind.RAW), "$name: stone is not closed")
        }
    }

    @Test
    fun `reference cuts are convex and their facets are flat`() {
        for (name in expectedFacets.keys) {
            val gem = assertNotNull(compile(File(directory, name)).gem, name)
            val planes = gem.facets.map { it.normal to (it.normal dot it.vertices.first()) }
            for (facet in gem.facets) {
                val offset = facet.normal dot facet.vertices.first()
                for (vertex in facet.vertices) {
                    assertTrue(abs((facet.normal dot vertex) - offset) < 1e-6, "$name: ${facet.name} is not flat")
                    for ((normal, planeOffset) in planes) {
                        assertTrue((normal dot vertex) <= planeOffset + 1e-6, "$name: corner of ${facet.name} outside the stone")
                    }
                }
            }
            val surface = gem.facets.sumOf { it.area }
            assertTrue(surface > 0.0 && gem.measurements.volume > 0.0, name)
        }
    }

    @Test
    fun `mirror symmetric facets have equal areas`() {
        val gem = assertNotNull(compile(File(directory, "02-rundbrillant.grcode")).gem)

        // With 8-fold mirror symmetry on gear 96, index i is equivalent to i ± 12 and to its mirror image.
        fun symmetryClass(index: Int?) = index?.let { minOf(it % 12, (12 - it % 12) % 12) }
        for ((key, facets) in gem.facets.groupBy { it.name to symmetryClass(it.index) }) {
            val areas = facets.map { it.area }
            assertTrue(areas.max() - areas.min() < 1e-6, "$key: areas differ: $areas")
        }
    }
}
