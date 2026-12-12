package org.greengemcut.compiler

import org.greengemcut.texts.TextBundle

/** User-facing texts of greencode-compiler (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object CompilerTexts {
    private val bundle = TextBundle("org.greengemcut.compiler.texts", CompilerTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
