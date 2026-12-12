package org.greengemcut.plugin

import com.intellij.DynamicBundle
import com.intellij.l10n.LocalizationStateService

/**
 * Sets the platform language for plugin tests (ADR 0018, Aufgabe 28): the plugin bundle and – via
 * [org.greengemcut.texts.Texts.source], which [GreenGemCutLanguageListener] sets from the platform – the core
 * texts both follow the locale of [LocalizationStateService]. The language pack plugin "GreenGemCut Deutsch"
 * (org.greengemcut.l10n.de, in the test sandbox via the languagePack task) provides the "de" locale.
 * The second argument of setSelectedLocale keeps `restartRequired` false, so [DynamicBundle.getLocale] reports
 * the new locale immediately.
 *
 * In plain unit tests (no running application) there is no service to set; the base bundle (English) is used.
 * LocalizationStateService is internal API; that is acceptable in tests only (the plugin itself opens the
 * settings page instead, see GermanHint).
 */
object PluginTestLocale {
    fun use(languageTag: String) {
        LocalizationStateService.getInstance()?.setSelectedLocale(languageTag, true)
        DynamicBundle.clearCache()
    }

    fun useGerman() = use("de")

    fun useEnglish() = use("en")
}
