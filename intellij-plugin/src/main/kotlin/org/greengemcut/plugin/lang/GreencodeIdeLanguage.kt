package org.greengemcut.plugin.lang

import com.intellij.lang.Language
import org.greengemcut.lang.GreencodeLanguage

/** The Greencode language for the IntelliJ Platform: editor features are registered for it in plugin.xml. */
object GreencodeIdeLanguage : Language(GreencodeLanguage.NAME) {
    private fun readResolve(): Any = GreencodeIdeLanguage

    override fun getDisplayName(): String = GreencodeLanguage.NAME

    override fun isCaseSensitive(): Boolean = true
}
