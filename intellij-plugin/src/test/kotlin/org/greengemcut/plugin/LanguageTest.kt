package org.greengemcut.plugin

import com.intellij.ide.util.PropertiesComponent
import com.intellij.l10n.LocalizationUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.util.Locale

/** Language of the plugin UI (ADR 0018, Aufgabe 28/31): English base bundle, German via the language pack plugin. */
class LanguageTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    override fun tearDown() {
        try {
            PluginTestLocale.useGerman()
            Texts.reset()
            PropertiesComponent.getInstance().unsetValue(GermanHint.SUGGESTED_KEY)
        } finally {
            super.tearDown()
        }
    }

    fun testEnglishActionAndToolWindowTexts() {
        PluginTestLocale.useEnglish()
        // What the platform does at startup (registered in plugin.xml); afterwards the core texts follow it.
        GreenGemCutLanguageListener().appFrameCreated(emptyList())

        assertEquals("Cut Wizard …", message("action.GreenGemCut.CutWizard.text"))
        assertEquals("Cut Wizard", message("toolwindow.stripe.GreenGemCut.CutWizard"))
        assertEquals("Rough stone", message("group.GreenGemCut.RoughMenu.text"))
        // The core texts follow the platform language as well (GreenGemCutLanguageListener sets Texts.source).
        assertEquals(UiLanguage.ENGLISH, Texts.language)
    }

    fun testGermanTexts() {
        PluginTestLocale.useGerman()

        assertEquals("Schliff-Assistent …", message("action.GreenGemCut.CutWizard.text"))
        assertEquals("Schliff-Assistent", message("toolwindow.stripe.GreenGemCut.CutWizard"))
        assertEquals("Rohstein", message("group.GreenGemCut.RoughMenu.text"))
        assertEquals(UiLanguage.GERMAN, Texts.language)
    }

    fun testGermanLanguageBundleIsRegisteredWithThePlatform() {
        // The <languageBundle locale="de" displayName="Deutsch"/> entry of the language pack plugin
        // "GreenGemCut Deutsch" (org.greengemcut.l10n.de) – not of the main plugin (its file templates would be
        // skipped in other languages, Aufgabe 31).
        val ep = LocalizationUtil.findLanguageBundle(Locale.GERMAN)
        assertNotNull(ep)
        assertEquals("de", ep!!.locale)
        assertEquals("Deutsch", ep.displayName)
        assertEquals("org.greengemcut.l10n.de", ep.pluginDescriptor?.pluginId?.idString)
    }

    fun testMainPluginXmlHasNoLanguageBundle() {
        // A languageBundle entry in the main plugin.xml makes the platform treat the whole plugin as a language
        // pack and skip its file templates while another language is active (FileTemplatesLoader), which broke
        // "File > New > Greencode cut" in an English IDE (Aufgabe 31).
        // Other plugins on the test class path have a META-INF/plugin.xml too, and ours is there more than once
        // (sandbox jar, test resources): check every copy with our id.
        val ours =
            GreenGemCutBundle::class.java.classLoader
                .getResources("META-INF/plugin.xml")
                .toList()
                .map { it.readText() }
                .filter { it.contains("<id>org.greengemcut</id>") }
        assertFalse("plugin.xml of org.greengemcut not found on the class path", ours.isEmpty())
        assertTrue("main plugin.xml must not contain a languageBundle element", ours.none { it.contains("<languageBundle") })
    }

    fun testBundlePairIsCompleteAndConsistent() {
        val problems = TextBundleCheck.problems("messages.GreenGemCutBundle", GreenGemCutBundle::class.java.classLoader)
        assertTrue(problems.toString(), problems.isEmpty())
    }

    fun testHintAppliesOnlyForGermanSystemAndEnglishIde() {
        assertTrue(GermanHint.shouldSuggest(Locale.GERMANY, "en", alreadySuggested = false))
        assertTrue(GermanHint.shouldSuggest(Locale("de", "AT"), "en", alreadySuggested = false))
        assertFalse(GermanHint.shouldSuggest(Locale.GERMANY, "en", alreadySuggested = true))
        // Exactly "de" without country: the platform shows its own hint (LanguagePluginDetectionStartupActivity).
        assertFalse(GermanHint.shouldSuggest(Locale.GERMAN, "en", alreadySuggested = false))
        assertFalse(GermanHint.shouldSuggest(Locale.GERMANY, "de", alreadySuggested = false))
        assertFalse(GermanHint.shouldSuggest(Locale.US, "en", alreadySuggested = false))
    }

    fun testHintIsMarkedAsShownWhenTheConditionsHold() {
        // German system locale, IDE language English, hint not shown yet.
        val previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            PluginTestLocale.useEnglish()
            PropertiesComponent.getInstance().unsetValue(GermanHint.SUGGESTED_KEY)

            GermanHint.maybeSuggest(project)

            assertEquals("shown", PropertiesComponent.getInstance().getValue(GermanHint.SUGGESTED_KEY))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    fun testHintIsNotShownWhenTheIdeRunsGerman() {
        val previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            PluginTestLocale.useGerman()
            PropertiesComponent.getInstance().unsetValue(GermanHint.SUGGESTED_KEY)

            GermanHint.maybeSuggest(project)

            assertNull(PropertiesComponent.getInstance().getValue(GermanHint.SUGGESTED_KEY))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }
}
