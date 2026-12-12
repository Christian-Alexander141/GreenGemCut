package org.greengemcut.plugin.emulator

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.PluginTestLocale

class GemInfoTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private fun modelWithP1(frosted: Boolean): Pair<org.greengemcut.compiler.GemModel, Int> {
        val model =
            GreencodeCompiler
                .compile(SourceFile("rund.grcode", TestScripts.ROUND))
                .gem!!
        val p1 = model.facets.indexOfFirst { it.name == "P1" }
        val facets = if (frosted) model.facets.map { if (it.name == "P1") it.copy(frosted = true) else it } else model.facets
        return model.copy(facets = facets) to p1
    }

    fun testFrostedFacetShowsItsFinish() {
        val (model, p1) = modelWithP1(frosted = true)
        val html = GemInfo.html(model, p1, "#888888")
        assertTrue(html, html.contains("Oberfläche"))
        assertTrue(html, html.contains("mattiert"))
    }

    fun testPolishedFacetShowsNoFinish() {
        val (model, p1) = modelWithP1(frosted = false)
        val html = GemInfo.html(model, p1, "#888888")
        assertFalse(html, html.contains("Oberfläche"))
    }
}
