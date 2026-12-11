package org.greengemcut.plugin.lang

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.greengemcut.plugin.GreenGemCutBundle
import org.greengemcut.plugin.GreenGemCutIcons
import javax.swing.Icon

/** Colours of Greencode; each falls back to a colour of the platform's default scheme. */
object GreencodeColors {
    val KEYWORD = createTextAttributesKey("GREENCODE_KEYWORD", DefaultLanguageHighlighterColors.KEYWORD)
    val NUMBER = createTextAttributesKey("GREENCODE_NUMBER", DefaultLanguageHighlighterColors.NUMBER)
    val STRING = createTextAttributesKey("GREENCODE_STRING", DefaultLanguageHighlighterColors.STRING)
    val COMMENT = createTextAttributesKey("GREENCODE_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT)
    val BRACES = createTextAttributesKey("GREENCODE_BRACES", DefaultLanguageHighlighterColors.BRACES)
    val COMMA = createTextAttributesKey("GREENCODE_COMMA", DefaultLanguageHighlighterColors.COMMA)
    val UNIT = createTextAttributesKey("GREENCODE_UNIT", DefaultLanguageHighlighterColors.OPERATION_SIGN)
    val IDENTIFIER = createTextAttributesKey("GREENCODE_IDENTIFIER", DefaultLanguageHighlighterColors.IDENTIFIER)
    val BAD_CHARACTER = createTextAttributesKey("GREENCODE_BAD_CHARACTER", HighlighterColors.BAD_CHARACTER)

    /** Set by [GreencodeSemanticAnnotator] from the syntax tree. */
    val FACET_DECLARATION = createTextAttributesKey("GREENCODE_FACET_DECLARATION", DefaultLanguageHighlighterColors.FUNCTION_DECLARATION)
    val FACET_REFERENCE = createTextAttributesKey("GREENCODE_FACET_REFERENCE", DefaultLanguageHighlighterColors.FUNCTION_CALL)
    val MATERIAL = createTextAttributesKey("GREENCODE_MATERIAL", DefaultLanguageHighlighterColors.CONSTANT)
}

class GreencodeSyntaxHighlighter : SyntaxHighlighterBase() {
    override fun getHighlightingLexer(): Lexer = GreencodeLexerAdapter()

    override fun getTokenHighlights(tokenType: IElementType): Array<TextAttributesKey> =
        pack(
            when (tokenType) {
                GreencodeTokenTypes.KEYWORD -> GreencodeColors.KEYWORD
                GreencodeTokenTypes.NUMBER -> GreencodeColors.NUMBER
                GreencodeTokenTypes.STRING -> GreencodeColors.STRING
                GreencodeTokenTypes.COMMENT -> GreencodeColors.COMMENT
                GreencodeTokenTypes.LEFT_BRACE, GreencodeTokenTypes.RIGHT_BRACE -> GreencodeColors.BRACES
                GreencodeTokenTypes.COMMA -> GreencodeColors.COMMA
                GreencodeTokenTypes.PERCENT, GreencodeTokenTypes.DEGREE, GreencodeTokenTypes.TIMES -> GreencodeColors.UNIT
                GreencodeTokenTypes.IDENTIFIER -> GreencodeColors.IDENTIFIER
                TokenType.BAD_CHARACTER -> GreencodeColors.BAD_CHARACTER
                else -> null
            },
        )
}

class GreencodeSyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    override fun getSyntaxHighlighter(
        project: Project?,
        virtualFile: VirtualFile?,
    ): SyntaxHighlighter = GreencodeSyntaxHighlighter()
}

/** Settings › Editor › Color Scheme › Greencode. */
class GreencodeColorSettingsPage : ColorSettingsPage {
    override fun getDisplayName(): String = "Greencode"

    override fun getIcon(): Icon = GreenGemCutIcons.GREENCODE_FILE

    override fun getHighlighter(): SyntaxHighlighter = GreencodeSyntaxHighlighter()

    override fun getDemoText(): String =
        """
        greencode 0.1

        // Rundbrillant aus Quarz
        stone "Rundbrillant" {
            material  <material>quartz</material>
            gear      96
            symmetry  8 mirror
            outline   oval 12 x 9 mm
            girdle    2 %

            pavilion {
                <decl>G1</decl>  angle 90.0°  index 96, 6  girdle
                <decl>P1</decl>  angle 43.0   index 96     center
                <decl>P2</decl>  angle 44.5   index 3      meet <ref>P1</ref>, <ref>G1</ref>
            }
            crown {
                <decl>T</decl>   table ratio 56 %
            }
        }
        """.trimIndent()

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey> =
        mapOf(
            "decl" to GreencodeColors.FACET_DECLARATION,
            "ref" to GreencodeColors.FACET_REFERENCE,
            "material" to GreencodeColors.MATERIAL,
        )

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> =
        listOf(
            "colors.keyword" to GreencodeColors.KEYWORD,
            "colors.number" to GreencodeColors.NUMBER,
            "colors.unit" to GreencodeColors.UNIT,
            "colors.string" to GreencodeColors.STRING,
            "colors.comment" to GreencodeColors.COMMENT,
            "colors.braces" to GreencodeColors.BRACES,
            "colors.comma" to GreencodeColors.COMMA,
            "colors.identifier" to GreencodeColors.IDENTIFIER,
            "colors.facetDeclaration" to GreencodeColors.FACET_DECLARATION,
            "colors.facetReference" to GreencodeColors.FACET_REFERENCE,
            "colors.material" to GreencodeColors.MATERIAL,
            "colors.badCharacter" to GreencodeColors.BAD_CHARACTER,
        ).map { (key, attributes) -> AttributesDescriptor(GreenGemCutBundle.message(key), attributes) }.toTypedArray()

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY
}
