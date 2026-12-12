package org.greengemcut.lang

import kotlin.test.Test
import kotlin.test.assertEquals

class CompletionAnalyzerTest {
    /** Analyses [text] at the position of `|`. */
    private fun at(text: String): CompletionAnalysis {
        val offset = text.indexOf('|')
        return CompletionAnalyzer.analyze(text.replace("|", ""), offset)
    }

    private val head = "greencode 0.1\nstone \"Probe\" {\n"

    @Test
    fun `file start offers the header, then the stone`() {
        assertEquals(listOf("greencode"), at("|").keywords)
        assertEquals(listOf("stone"), at("greencode 0.1\n|").keywords)
        assertEquals(listOf("stone"), at("greencode 0.1\nst|").keywords)
    }

    @Test
    fun `stone block offers the unused properties and the tiers`() {
        assertEquals(
            listOf("material", "color", "gear", "symmetry", "outline", "girdle", "designer", "date", "notes", "pavilion", "crown"),
            at("$head    |\n}").keywords,
        )
        assertEquals(
            listOf("color", "symmetry", "outline", "girdle", "designer", "date", "notes", "pavilion", "crown"),
            at("$head    material quartz\n    gear 96\n    |\n}").keywords,
        )
    }

    @Test
    fun `notes is offered again after it was used, designer and date are not`() {
        assertEquals(
            listOf("material", "color", "gear", "symmetry", "outline", "girdle", "notes", "pavilion", "crown"),
            at("$head    designer \"A\"\n    date \"2026\"\n    notes \"x\"\n    |\n}").keywords,
        )
        assertEquals(
            listOf("material", "color", "gear", "symmetry", "outline", "girdle", "notes", "pavilion", "crown"),
            at("$head    designer \"A\"\n    date \"2026-12-12\"\n    notes \"x\"\n    notes \"y\"\n    |\n}").keywords,
        )
    }

    @Test
    fun `color offers hues and then tones`() {
        assertEquals(CompletionSlot.COLOR, at("$head    color |").slot)
        assertEquals(CompletionSlot.COLOR, at("$head    color vio|").slot)
        assertEquals(CompletionSlot.TONE, at("$head    color violet |").slot)
        assertEquals(CompletionSlot.NONE, at("$head    color \"#7C42B8\" |").slot)
    }

    @Test
    fun `prefix is the word typed so far`() {
        val analysis = at("$head    mat|")
        assertEquals(CompletionSlot.KEYWORDS, analysis.slot)
        assertEquals(head.length + 4, analysis.prefixStart)
    }

    @Test
    fun `property values`() {
        assertEquals(CompletionSlot.MATERIAL, at("$head    material |").slot)
        assertEquals(CompletionSlot.MATERIAL, at("$head    material qu|").slot)
        assertEquals(listOf("round", "oval", "rectangle", "square", "pear", "marquise"), at("$head    outline |").keywords)
        assertEquals(listOf("mirror"), at("$head    symmetry 8 |").keywords)
        assertEquals(listOf("mm"), at("$head    outline round 10 |").keywords)
        assertEquals(CompletionSlot.NONE, at("$head    outline oval 10 |").slot)
        assertEquals(listOf("mm"), at("$head    outline oval 10 x 8 |").keywords)
        assertEquals(listOf("mm"), at("$head    girdle 0.2 |").keywords)
    }

    @Test
    fun `facet lines`() {
        val tier = "$head    pavilion {\n        G1 angle 90 index 96 girdle\n        P1 angle 43 index 96 center\n"
        assertEquals(CompletionSlot.NONE, at("$tier        |").slot)
        assertEquals(listOf("angle", "table"), at("$tier        P2 |").keywords)
        assertEquals(listOf("index"), at("$tier        P2 angle 44.5 |").keywords)
        assertEquals(listOf("index"), at("$tier        P2 angle 44.5° |").keywords)
        assertEquals(listOf("center", "girdle", "level", "depth", "meet"), at("$tier        P2 angle 44.5 index 3 |").keywords)
        assertEquals(listOf("center", "girdle", "level", "depth", "meet"), at("$tier        P2 angle 44.5 index 3, 9 |").keywords)
        assertEquals(listOf("mm"), at("$tier        P2 angle 44.5 index 3 level 1.2 |").keywords)
        assertEquals(listOf("ratio"), at("$tier        T table |").keywords)
        assertEquals(CompletionSlot.NONE, at("$tier        P2 angle |").slot)
    }

    @Test
    fun `meet offers the facets declared before, without the own name and those already named`() {
        val tier = "$head    pavilion {\n        G1 angle 90 index 96 girdle\n        P1 angle 43 index 96 center\n"
        val first = at("$tier        P2 angle 44.5 index 3 meet |\n        P3 angle 40 index 6 center\n    }\n}")
        assertEquals(CompletionSlot.FACET_NAME, first.slot)
        assertEquals(listOf("G1", "P1"), first.facetNames)
        assertEquals(listOf("G1"), at("$tier        P2 angle 44.5 index 3 meet P1, |").facetNames)
    }

    @Test
    fun `facet names of an earlier tier count`() {
        val text =
            "$head    pavilion {\n        G1 angle 90 index 96 girdle\n    }\n    crown {\n        C1 angle 38 index 96 girdle\n" +
                "        T table ratio 56 %\n        C2 angle 24 index 6 meet C1, |\n    }\n}"
        assertEquals(listOf("G1", "T"), at(text).facetNames)
    }

    @Test
    fun `nothing inside numbers, strings and outside the stone`() {
        assertEquals(CompletionSlot.NONE, at("$head    gear 9|").slot)
        assertEquals(CompletionSlot.NONE, at("$head    gear 96\n}\n|").slot)
    }

    @Test
    fun `frosted and preform are offered after a complete cut spec, and not before`() {
        val tier = "$head    pavilion {\n        G1 angle 90 index 96 girdle\n"
        assertEquals(listOf("frosted", "preform"), at("$tier        P1 angle 43 index 96 center |").keywords)
        assertEquals(listOf("frosted", "preform"), at("$tier        P1 angle 43 index 96 girdle |").keywords)
        assertEquals(listOf("frosted", "preform"), at("$tier        P1 angle 43 index 96 level 1.2 mm |").keywords)
        assertEquals(listOf("frosted", "preform"), at("$tier        P1 angle 43 index 96 meet G1, P2 |").keywords)
        // The table cannot be a preform (GC-E057): only frosted.
        assertEquals(listOf("frosted"), at("$head    crown {\n        T table ratio 55 % |").keywords)
        assertEquals(emptyList(), at("$head    crown {\n        T table ratio 55 % frosted |").keywords)
        // Only the one that is not on the line yet; none when both are there.
        assertEquals(listOf("preform"), at("$tier        P1 angle 43 index 96 center frosted |").keywords)
        assertEquals(listOf("frosted"), at("$tier        P1 angle 43 index 96 center preform |").keywords)
        assertEquals(emptyList(), at("$tier        P1 angle 43 index 96 center frosted preform |").keywords)
        assertEquals(emptyList(), at("$tier        P1 angle 43 index 96 center preform frosted |").keywords)
        // Not after `angle 43` (no cut spec yet).
        assertEquals(listOf("index"), at("$tier        P1 angle 43 |").keywords)
    }
}

class OutlineCompletionTest {
    private val head = "greencode 0.1\nstone \"A\" {\n    gear 96\n"

    @Test
    fun `after outline all six shapes are offered`() {
        val shapes =
            org.greengemcut.lang.CompletionAnalyzer.analyze("$head    outline |\n}", 0).let { a ->
                val caret = "$head    outline |\n}".indexOf('|')
                org.greengemcut.lang.CompletionAnalyzer
                    .analyze("$head    outline |\n}".replace("|", ""), caret)
                    .keywords
            }
        assertEquals(listOf("round", "oval", "rectangle", "square", "pear", "marquise"), shapes)
    }
}
