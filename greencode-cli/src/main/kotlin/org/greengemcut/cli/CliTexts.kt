package org.greengemcut.cli

import org.greengemcut.texts.TextBundle

/** User-facing texts of the CLI (ADR 0018): `texts.properties` = English, `texts_de.properties` = German. */
internal object CliTexts {
    private val bundle = TextBundle("org.greengemcut.cli.texts", CliTexts::class.java.classLoader)

    fun get(
        key: String,
        vararg args: Any?,
    ): String = bundle.get(key, *args)
}
