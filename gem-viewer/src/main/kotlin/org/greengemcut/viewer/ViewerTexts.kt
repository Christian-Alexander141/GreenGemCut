package org.greengemcut.viewer

import org.greengemcut.texts.TextBundle

/** User-facing texts of gem-viewer (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object ViewerTexts {
    private val bundle = TextBundle("org.greengemcut.viewer.texts", ViewerTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
