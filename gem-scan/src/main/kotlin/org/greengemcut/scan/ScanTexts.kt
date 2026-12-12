package org.greengemcut.scan

import org.greengemcut.texts.TextBundle

/** User-facing texts of gem-scan (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object ScanTexts {
    private val bundle = TextBundle("org.greengemcut.scan.texts", ScanTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
