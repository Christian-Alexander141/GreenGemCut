package org.greengemcut.plugin.lang

import com.intellij.icons.AllIcons
import com.intellij.ide.structureView.StructureViewBuilder
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewModelBase
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.lang.PsiStructureViewFactory
import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.greengemcut.lang.CenterCut
import org.greengemcut.lang.DepthCut
import org.greengemcut.lang.FacetDecl
import org.greengemcut.lang.GirdleCut
import org.greengemcut.lang.LevelCut
import org.greengemcut.lang.MeetCut
import org.greengemcut.lang.Span
import org.greengemcut.lang.TableCut
import org.greengemcut.lang.TierKind
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.plugin.GreenGemCutIcons
import org.greengemcut.texts.Texts
import javax.swing.Icon

/** Structure view (Alt+7) of a Greencode file: the stone with its properties, tiers and facet lines in cutting order. */
class GreencodeStructureViewFactory : PsiStructureViewFactory {
    override fun getStructureViewBuilder(psiFile: PsiFile): StructureViewBuilder =
        object : TreeBasedStructureViewBuilder() {
            override fun createStructureViewModel(editor: Editor?): StructureViewModel = GreencodeStructureViewModel(psiFile, editor)

            override fun isRootNodeShown(): Boolean = false
        }
}

class GreencodeStructureViewModel(
    file: PsiFile,
    editor: Editor?,
) : StructureViewModelBase(file, editor, GreencodeStructureElement.root(file)),
    StructureViewModel.ElementInfoProvider {
    override fun isAlwaysShowsPlus(element: StructureViewTreeElement): Boolean = false

    override fun isAlwaysLeaf(element: StructureViewTreeElement): Boolean = (element as? GreencodeStructureElement)?.isLeaf == true
}

/** One node: [span] is where the element is declared; its value is the token there, so the caret can select it. */
class GreencodeStructureElement private constructor(
    private val file: PsiFile,
    private val text: String,
    private val location: String?,
    private val icon: Icon?,
    private val span: Span?,
    private val children: () -> List<GreencodeStructureElement>,
    val isLeaf: Boolean,
) : StructureViewTreeElement,
    ItemPresentation {
    override fun getValue(): PsiElement = span?.let { file.findElementAt(it.start) } ?: file

    override fun getPresentation(): ItemPresentation = this

    override fun getChildren(): Array<StructureViewTreeElement> = children().toTypedArray()

    override fun navigate(requestFocus: Boolean) {
        val virtualFile = file.virtualFile ?: return
        OpenFileDescriptor(file.project, virtualFile, span?.start ?: 0).navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = span != null && file.virtualFile != null

    override fun canNavigateToSource(): Boolean = canNavigate()

    override fun getPresentableText(): String = text

    override fun getLocationString(): String? = location

    override fun getIcon(unused: Boolean): Icon? = icon

    override fun toString(): String = if (location == null) text else "$text $location"

    companion object {
        fun root(file: PsiFile): GreencodeStructureElement =
            GreencodeStructureElement(file, file.name, null, GreenGemCutIcons.GREENCODE_FILE, null, { stone(file) }, isLeaf = false)

        private fun stone(file: PsiFile): List<GreencodeStructureElement> {
            val stone = GreencodeSyntaxTree.of(file).file.stone ?: return emptyList()
            val source = file.text
            val properties =
                stone.properties.map { property ->
                    val words = source.substring(property.span.start, property.span.end).split(Regex("\\s+"), limit = 2)
                    leaf(file, words[0], words.getOrNull(1), AllIcons.Nodes.Parameter, property.span)
                }
            val tiers =
                stone.tiers.map { tier ->
                    val name = if (tier.kind == TierKind.PAVILION) message("tier.pavilion") else message("tier.crown")
                    GreencodeStructureElement(
                        file,
                        name,
                        message("structure.tierLines", tier.facets.size),
                        AllIcons.Nodes.Folder,
                        tier.span,
                        { tier.facets.map { facet(file, it) } },
                        isLeaf = false,
                    )
                }
            val element =
                GreencodeStructureElement(
                    file,
                    stone.name,
                    null,
                    GreenGemCutIcons.GREENCODE_FILE,
                    stone.nameSpan,
                    { properties + tiers },
                    false,
                )
            return listOf(element)
        }

        private fun facet(
            file: PsiFile,
            facet: FacetDecl,
        ): GreencodeStructureElement {
            val details =
                buildList {
                    facet.angle?.let { angle -> add((Texts.number(angle, 2) + "°").replace(Regex("[.,]00°"), "°")) }
                    if (facet.indexes.isNotEmpty()) {
                        add(
                            message("structure.index", facet.indexes.joinToString(", ") { it.value.toString() }),
                        )
                    }
                    add(
                        when (val cut = facet.cut) {
                            is CenterCut -> "center"
                            is GirdleCut -> "girdle"
                            is LevelCut -> "level ${cut.millimetres} mm"
                            is DepthCut -> "depth ${cut.millimetres} mm"
                            is MeetCut -> "meet " + cut.targets.joinToString(", ") { it.name }
                            is TableCut -> message("structure.tableCut", cut.percent)
                        },
                    )
                }
            return leaf(file, facet.name, details.joinToString(" · "), AllIcons.Nodes.Property, facet.nameSpan)
        }

        private fun leaf(
            file: PsiFile,
            text: String,
            location: String?,
            icon: Icon,
            span: Span,
        ) = GreencodeStructureElement(file, text, location, icon, span, { emptyList() }, isLeaf = true)
    }
}
