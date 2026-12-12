package org.greengemcut.lang

import org.greengemcut.texts.TextBundle

/** User-facing texts of greencode-lang (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object LangTexts {
    private val bundle = TextBundle("org.greengemcut.lang.texts", LangTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
