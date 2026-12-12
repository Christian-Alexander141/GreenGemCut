package org.greengemcut.optimizer

import org.greengemcut.texts.TextBundle

/** User-facing texts of gem-optimizer (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object OptimizerTexts {
    private val bundle = TextBundle("org.greengemcut.optimizer.texts", OptimizerTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
