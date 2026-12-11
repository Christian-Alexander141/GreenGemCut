package org.greengemcut.plugin.lang

import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.greengemcut.lang.FacetDecl
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.MeetCut
import org.greengemcut.lang.NameRef
import org.greengemcut.lang.ParseResult
import org.greengemcut.lang.TierBlock

/** Syntax tree of a Greencode file from the core parser, cached until the file changes. */
object GreencodeSyntaxTree {
    fun of(file: PsiFile): ParseResult =
        CachedValuesManager.getCachedValue(file) {
            CachedValueProvider.Result.create(GreencodeParser.parse(file.text), file)
        }

    fun tiers(file: PsiFile): List<TierBlock> =
        of(file)
            .file.stone
            ?.tiers
            .orEmpty()

    fun facets(file: PsiFile): List<FacetDecl> = tiers(file).flatMap { it.facets }

    /** Facet names used in `meet` lists. */
    fun references(file: PsiFile): List<NameRef> = facets(file).flatMap { (it.cut as? MeetCut)?.targets.orEmpty() }

    /** The declaration a facet name in a `meet` list refers to: the first facet line with that name. */
    fun declarationOf(
        file: PsiFile,
        reference: NameRef,
    ): FacetDecl? = facets(file).firstOrNull { it.name == reference.name }
}
