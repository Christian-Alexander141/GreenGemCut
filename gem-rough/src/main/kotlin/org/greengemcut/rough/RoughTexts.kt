package org.greengemcut.rough

import org.greengemcut.texts.TextBundle

/** User-facing texts of gem-rough (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object RoughTexts {
    private val bundle = TextBundle("org.greengemcut.rough.texts", RoughTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
