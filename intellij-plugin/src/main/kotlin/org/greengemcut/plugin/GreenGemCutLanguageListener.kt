package org.greengemcut.plugin

import com.intellij.DynamicBundle
import com.intellij.ide.AppLifecycleListener
import com.intellij.ide.util.PropertiesComponent
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.util.Locale

/**
 * Language of the plugin (ADR 0018): the platform decides via the `languageBundle` entry of the language pack
 * plugin "GreenGemCut Deutsch" (org.greengemcut.l10n.de) whether the bundle texts are English (base file) or
 * German (`_de` file, kept in this plugin). The core texts (gem-texts) follow the same locale, so
 * [Texts.source] asks the platform on every access.
 */
internal class GreenGemCutLanguageListener : AppLifecycleListener {
    override fun appFrameCreated(commandLineArgs: List<String>) {
        Texts.source = { UiLanguage.fromLocale(DynamicBundle.getLocale()) }
    }
}

/**
 * Shows the German-language hint once when a project opens. Registered as `postStartupActivity`:
 * `AppLifecycleListener.appStarted` is internal API (verifyPlugin), a [ProjectActivity] is not.
 */
class GermanHintStartup : ProjectActivity {
    override suspend fun execute(project: Project) {
        val application = ApplicationManager.getApplication()
        if (application.isUnitTestMode || application.isHeadlessEnvironment) return
        GermanHint.maybeSuggest(project)
    }
}

/**
 * First-start hint, always in German: it is only shown to users whose operating system is German but who run the
 * IDE in English, so the texts are fixed German strings (not from the bundle, which is English at that moment).
 */
internal object GermanHint {
    const val SUGGESTED_KEY = "greengemcut.language.suggested"

    /** The platform page Settings › Appearance & Behavior › System Settings › Language and Region. */
    const val LANGUAGE_SETTINGS_ID = "preferences.language.and.region"

    /**
     * The hint applies only if the system locale is German, the IDE runs in English and it was not shown yet.
     * Exception: a system locale of exactly `de` without country – then the platform shows its own
     * "Deutsch is available" hint (LanguagePluginDetectionStartupActivity compares Locale("de") with the
     * default locale), and ours would be a duplicate.
     */
    fun shouldSuggest(
        systemLocale: Locale,
        ideLanguage: String,
        alreadySuggested: Boolean,
    ): Boolean {
        if (systemLocale == Locale.GERMAN) return false
        return systemLocale.language == "de" && ideLanguage == "en" && !alreadySuggested
    }

    fun maybeSuggest(project: Project) {
        val properties = PropertiesComponent.getInstance()
        val alreadySuggested = properties.getValue(SUGGESTED_KEY) != null
        if (!shouldSuggest(Locale.getDefault(), DynamicBundle.getLocale().language, alreadySuggested)) return
        // Shown at most once; the key is set no matter which button is pressed.
        properties.setValue(SUGGESTED_KEY, "shown")
        val notification =
            NotificationGroupManager
                .getInstance()
                .getNotificationGroup("GreenGemCut")
                .createNotification(
                    "GreenGemCut gibt es auch auf Deutsch. Unter „Language and Region“ „Deutsch“ wählen; " +
                        "nach dem Neustart sind die Texte von GreenGemCut deutsch.",
                    NotificationType.INFORMATION,
                )
        // Opens the platform page instead of setting the locale directly: LocalizationStateService is internal API.
        // The page itself offers the restart after "Deutsch" is chosen.
        notification.addAction(
            NotificationAction.createSimpleExpiring("Auf Deutsch umstellen …") {
                ShowSettingsUtil.getInstance().showSettingsDialog(
                    null,
                    { configurable -> (configurable as? SearchableConfigurable)?.id == LANGUAGE_SETTINGS_ID },
                    null,
                )
            },
        )
        notification.addAction(NotificationAction.createSimpleExpiring("Englisch behalten") {})
        notification.notify(project)
    }
}
