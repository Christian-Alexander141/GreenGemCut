package org.greengemcut.plugin.lang

import com.intellij.ide.fileTemplates.FileTemplateManager
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.lang.folding.LanguageFolding
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.plugin.emulator.TestScripts.ROUND

class GreencodeEditorTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private val brilliant =
        """
        greencode 0.1
        stone "Brillant" {
            material quartz
            gear 96
            symmetry 8 mirror
            outline round 10 mm
            pavilion {
                G1 angle 90 index 96, 6 girdle
                P1 angle 43 index 96 center
                P2 angle 44.5 index 3 meet P1, G1
            }
            crown {
                C1 angle 38 index 96 girdle
                T table ratio 56 %
                C2 angle 24 index 6 meet C1, T
                C3 angle 42 index 3 meet C1, G1
            }
        }
        """.trimIndent()

    private fun open(text: String) = myFixture.configureByText("probe.grcode", text)

    // --- Syntax and compiler messages -----------------------------------------------------------------------------

    fun testFilesAreGreencodePsi() {
        assertInstanceOf(open(ROUND), GreencodePsiFile::class.java)
    }

    fun testKeywordsAndNumbersHaveTheirColours() {
        val highlighter = GreencodeSyntaxHighlighter()
        assertEquals(GreencodeColors.KEYWORD, highlighter.getTokenHighlights(GreencodeTokenTypes.KEYWORD).single())
        assertEquals(GreencodeColors.NUMBER, highlighter.getTokenHighlights(GreencodeTokenTypes.NUMBER).single())
        assertEquals(GreencodeColors.COMMENT, highlighter.getTokenHighlights(GreencodeTokenTypes.COMMENT).single())
    }

    fun testCompilerErrorsAppearAtTheirPositionWithCode() {
        open(ROUND.replace("P1  angle 43.0", "P1  angel 43.0"))

        val errors = myFixture.doHighlighting(HighlightSeverity.ERROR)

        val error = errors.single()
        assertTrue(error.description, error.description.startsWith("GC-E019: "))
        assertEquals("angel", myFixture.file.text.substring(error.startOffset, error.endOffset))
    }

    fun testCompilerWarningsAppearToo() {
        open(ROUND.replace("    material  quartz\n", ""))

        val warnings = myFixture.doHighlighting(HighlightSeverity.WARNING).filter { it.severity == HighlightSeverity.WARNING }

        val warning = warnings.single()
        assertTrue(warning.description, warning.description.startsWith("GC-W001: "))
        assertEquals("\"Einfacher Rundschliff\"", myFixture.file.text.substring(warning.startOffset, warning.endOffset))
    }

    fun testAReferenceCutHasNoFindings() {
        open(brilliant)

        assertEmpty(myFixture.doHighlighting(HighlightSeverity.WARNING).filter { it.severity >= HighlightSeverity.WARNING })
    }

    fun testFacetNamesAndMaterialAreColouredFromTheSyntaxTree() {
        open(brilliant)
        val infos = myFixture.doHighlighting()
        val text = myFixture.file.text

        fun keyAt(offset: Int) = infos.filter { it.startOffset == offset }.mapNotNull { it.forcedTextAttributesKey }

        assertContainsElements(keyAt(text.indexOf("P1 angle")), GreencodeColors.FACET_DECLARATION)
        assertContainsElements(keyAt(text.indexOf("P1, G1")), GreencodeColors.FACET_REFERENCE)
        assertContainsElements(keyAt(text.indexOf("quartz")), GreencodeColors.MATERIAL)
    }

    // --- Editing ------------------------------------------------------------------------------------------------

    fun testLineCommentWithCtrlSlash() {
        open("greencode 0.1\n<caret>stone \"A\" {\n}")

        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)

        myFixture.checkResult("greencode 0.1\n// stone \"A\" {\n}")
    }

    fun testBlocksCanBeFolded() {
        val file = open(brilliant)
        assertTrue(LanguageFolding.INSTANCE.allForLanguage(GreencodeIdeLanguage).any { it is GreencodeFoldingBuilder })

        val regions = GreencodeFoldingBuilder().buildFoldRegions(file, myFixture.editor.document, false)

        val text = file.text
        assertEquals(
            listOf(text.indexOf("{"), text.indexOf("{", text.indexOf("pavilion")), text.indexOf("{", text.indexOf("crown"))),
            regions.map { it.range.startOffset },
        )
        assertTrue(regions.all { text[it.range.endOffset - 1] == '}' })
    }

    // --- Completion ---------------------------------------------------------------------------------------------

    fun testCompletesKeywordsThatFitAtTheCaret() {
        open("greencode 0.1\nstone \"A\" {\n    material quartz\n    <caret>\n}")

        val items = myFixture.completeBasic().map { it.lookupString }

        assertEquals(listOf("color", "gear", "symmetry", "outline", "girdle", "designer", "date", "notes", "pavilion", "crown"), items)
    }

    fun testCompletingAKeywordAddsASpace() {
        open("greencode 0.1\nstone \"A\" {\n    mat<caret>\n}")

        myFixture.completeBasic()

        myFixture.checkResult("greencode 0.1\nstone \"A\" {\n    material <caret>\n}")
    }

    fun testCompletesMaterials() {
        open("greencode 0.1\nstone \"A\" {\n    material <caret>\n}")

        val items = myFixture.completeBasic().map { it.lookupString }

        assertContainsElements(items, "quartz", "beryl", "corundum", "amethyst", "smoky-quartz", "emerald")
    }

    fun testCompletesHuesAndTonesAfterColor() {
        open("greencode 0.1\nstone \"A\" {\n    color <caret>\n}")
        assertContainsElements(myFixture.completeBasic().map { it.lookupString }, "violet", "blue", "colorless", "black")

        open("greencode 0.1\nstone \"A\" {\n    color violet <caret>\n}")
        assertEquals(listOf("dark", "light", "medium"), myFixture.completeBasic().map { it.lookupString }.sorted())
    }

    fun testCompletesFacetNamesAfterMeet() {
        open(brilliant.replace("P2 angle 44.5 index 3 meet P1, G1", "P2 angle 44.5 index 3 meet <caret>"))

        val items = myFixture.completeBasic().map { it.lookupString }

        assertEquals(listOf("G1", "P1"), items.sorted())
    }

    // --- Navigation and help ------------------------------------------------------------------------------------

    fun testCtrlClickOnAFacetInMeetJumpsToItsLine() {
        open(brilliant)
        val text = myFixture.file.text
        val use = text.indexOf("P1, G1")

        val targets = GreencodeGotoDeclarationHandler().getGotoDeclarationTargets(myFixture.file.findElementAt(use), use, myFixture.editor)

        assertEquals(text.indexOf("P1 angle"), targets!!.single().textRange.startOffset)
    }

    fun testQuickDocumentationForKeywordsMaterialsAndFacets() {
        open(brilliant)
        val provider = GreencodeDocumentationProvider()
        val text = myFixture.file.text

        fun doc(word: String): String {
            val element = myFixture.file.findElementAt(text.indexOf(word))!!
            val target = provider.getCustomDocumentationElement(myFixture.editor, myFixture.file, element, element.textOffset)
            return provider.generateDoc(target, element) ?: ""
        }

        assertTrue(doc("meet"), doc("meet").contains("Abschnitt 8.5"))
        assertTrue(doc("quartz"), doc("quartz").contains("Kritischer Winkel"))
        assertTrue(doc("quartz"), doc("quartz").contains("Quarz"))
        assertTrue(doc("quartz"), doc("quartz").contains("Rauchquarz"))
        assertTrue(doc("P1, G1"), doc("P1, G1").contains("P1 angle 43 index 96 center"))
        assertNull(
            provider.getCustomDocumentationElement(myFixture.editor, myFixture.file, myFixture.file.findElementAt(text.indexOf("96")), 0),
        )
    }

    fun testStructureViewShowsStoneTiersAndFacets() {
        val file = open(brilliant)
        val builder = GreencodeStructureViewFactory().getStructureViewBuilder(file) as TreeBasedStructureViewBuilder
        val model = builder.createStructureViewModel(myFixture.editor)
        try {
            val stone = model.root.children.single()
            assertEquals("Brillant", stone.presentation.presentableText)
            val children = stone.children.map { it.presentation.presentableText }
            assertEquals(listOf("material", "gear", "symmetry", "outline", "Pavillon", "Krone"), children)
            val pavilion = stone.children.first { it.presentation.presentableText == "Pavillon" }
            assertEquals(listOf("G1", "P1", "P2"), pavilion.children.map { it.presentation.presentableText })
            assertEquals("43° · Index 96 · center", pavilion.children[1].presentation.locationString)
        } finally {
            model.dispose()
        }
    }

    // --- Templates ----------------------------------------------------------------------------------------------

    fun testFileTemplatesCompileWithoutFindings() {
        for (name in listOf(NewGreencodeFileAction.TEMPLATE_ROUND, NewGreencodeFileAction.TEMPLATE_EMPTY)) {
            val template = FileTemplateManager.getInstance(project).getInternalTemplate(name)
            // Render like the IDE does: NAME from the dialog plus the platform defaults (YEAR, MONTH, DAY …).
            val attributes = FileTemplateManager.getInstance(project).defaultProperties
            attributes.setProperty("NAME", "Probe")
            val text = template.getText(attributes)
            val result = GreencodeCompiler.compile(SourceFile("$name.grcode", text))
            if (name == NewGreencodeFileAction.TEMPLATE_ROUND) {
                assertEmpty(result.diagnostics.map { it.code + " " + it.message })
            } else {
                // An empty stone has no facets yet; that is all that may be reported.
                assertEquals(listOf("GC-W012"), result.diagnostics.map { it.code })
            }
            assertTrue(text.contains("stone \"Probe\""))
        }
    }
}
