package org.greengemcut.plugin

import com.intellij.ide.util.PropertiesComponent
import com.intellij.l10n.LocalizationUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import java.util.Locale

/** Language of the plugin UI (ADR 0018, Aufgabe 28): English base bundle, German via the languageBundle entry. */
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
        // The <languageBundle locale="de" displayName="Deutsch"/> entry from plugin.xml.
        val ep = LocalizationUtil.findLanguageBundle(Locale.GERMAN)
        assertNotNull(ep)
        assertEquals("de", ep!!.locale)
        assertEquals("Deutsch", ep.displayName)
    }

    fun testBundlePairIsCompleteAndConsistent() {
        val problems = TextBundleCheck.problems("messages.GreenGemCutBundle", GreenGemCutBundle::class.java.classLoader)
        assertTrue(problems.toString(), problems.isEmpty())
    }

    fun testHintAppliesOnlyForGermanSystemAndEnglishIde() {
        assertTrue(GermanHint.shouldSuggest("de", "en", alreadySuggested = false))
        assertFalse(GermanHint.shouldSuggest("de", "en", alreadySuggested = true))
        assertFalse(GermanHint.shouldSuggest("de", "de", alreadySuggested = false))
        assertFalse(GermanHint.shouldSuggest("en", "en", alreadySuggested = false))
    }

    fun testHintIsMarkedAsShownWhenTheConditionsHold() {
        // German system locale, IDE language English, hint not shown yet.
        val previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            PluginTestLocale.useEnglish()
            PropertiesComponent.getInstance().unsetValue(GermanHint.SUGGESTED_KEY)

            GermanHint.maybeSuggest()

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

            GermanHint.maybeSuggest()

            assertNull(PropertiesComponent.getInstance().getValue(GermanHint.SUGGESTED_KEY))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }
}
