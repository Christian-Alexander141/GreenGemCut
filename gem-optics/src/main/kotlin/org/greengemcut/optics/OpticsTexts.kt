package org.greengemcut.optics

import org.greengemcut.texts.TextBundle

/** User-facing texts of gem-optics (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object OpticsTexts {
    private val bundle = TextBundle("org.greengemcut.optics.texts", OpticsTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
