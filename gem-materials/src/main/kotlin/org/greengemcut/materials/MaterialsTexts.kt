package org.greengemcut.materials

import org.greengemcut.texts.TextBundle
import org.greengemcut.texts.UiLanguage

/** User-facing texts of gem-materials (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object MaterialsTexts {
    private val bundle = TextBundle("org.greengemcut.materials.texts", MaterialsTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)

    fun get(
        language: UiLanguage,
        key: String,
        vararg args: Any?,
    ): String = bundle.get(language, key, *args)
}
