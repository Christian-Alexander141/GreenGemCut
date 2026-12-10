package org.greengemcut.plugin.emulator

import org.greengemcut.lang.FacetDecl
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.SourceFile
import org.greengemcut.lang.Span

/**
 * Where the facet groups of a script are declared: links facets in the 3D view to lines in the editor.
 * Built from the syntax tree, so it also works while the script has semantic errors.
 */
class FacetDeclarations private constructor(
    private val source: SourceFile,
    private val declarations: List<FacetDecl>,
) {
    /** Span of the line that declares facet group [name]. */
    fun spanOf(name: String): Span? = declarations.firstOrNull { it.name == name }?.span

    /** Name of the facet group declared on the line of [offset], or null if the line declares none. */
    fun nameAt(offset: Int): String? {
        val line = source.position(offset).line
        return declarations.firstOrNull { source.position(it.span.start).line == line }?.name
    }

    companion object {
        val EMPTY = FacetDeclarations(SourceFile("", ""), emptyList())

        fun of(text: String): FacetDeclarations {
            val stone = GreencodeParser.parse(text).file.stone
            return FacetDeclarations(SourceFile("", text), stone?.tiers?.flatMap { it.facets }.orEmpty())
        }
    }
}
