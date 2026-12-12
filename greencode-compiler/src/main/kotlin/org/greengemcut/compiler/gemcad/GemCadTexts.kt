package org.greengemcut.compiler.gemcad

import org.greengemcut.texts.TextBundle

/** User-facing texts of the GemCad import (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object GemCadTexts {
    private val bundle = TextBundle("org.greengemcut.compiler.gemcad.texts", GemCadTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
