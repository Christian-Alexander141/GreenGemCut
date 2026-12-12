package org.greengemcut.plugin

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.NonNls
import org.jetbrains.annotations.PropertyKey

@NonNls
private const val BUNDLE = "messages.GreenGemCutBundle"

/**
 * Texts of the plugin user interface: English base file, German in the `_de` file. The platform loads it when
 * its locale is German, which the language pack plugin "GreenGemCut Deutsch" makes selectable (ADR 0018).
 */
object GreenGemCutBundle : DynamicBundle(GreenGemCutBundle::class.java, BUNDLE) {
    @Nls
    fun message(
        @PropertyKey(resourceBundle = BUNDLE) key: String,
        vararg params: Any,
    ): String = getMessage(key, *params)
}
