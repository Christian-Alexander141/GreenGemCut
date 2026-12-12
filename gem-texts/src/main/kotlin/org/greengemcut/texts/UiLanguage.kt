package org.greengemcut.texts

import java.util.Locale

/** The languages GreenGemCut speaks (ADR 0018): German and English; English is the base language of the files. */
enum class UiLanguage(
    val tag: String,
    val locale: Locale,
) {
    GERMAN("de", Locale.GERMAN),
    ENGLISH("en", Locale.ENGLISH),
    ;

    companion object {
        /** "de", "de-DE", "DE" → GERMAN; "en", "en-US" → ENGLISH; anything else or null → null. */
        fun fromTag(tag: String?): UiLanguage? =
            when (tag?.lowercase()?.substringBefore('-')) {
                "de" -> GERMAN
                "en" -> ENGLISH
                else -> null
            }

        /** German for language "de", English for everything else. */
        fun fromLocale(locale: Locale): UiLanguage = if (locale.language == "de") GERMAN else ENGLISH

        /** System property `greengemcut.language` (via [fromTag]) if set and valid, otherwise [fromLocale] of the default locale. */
        fun fromSystem(): UiLanguage = fromTag(System.getProperty("greengemcut.language")) ?: fromLocale(Locale.getDefault())
    }
}
