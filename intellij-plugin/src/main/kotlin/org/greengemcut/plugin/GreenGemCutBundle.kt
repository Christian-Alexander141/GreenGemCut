package org.greengemcut.plugin

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.NonNls
import org.jetbrains.annotations.PropertyKey

@NonNls
private const val BUNDLE = "messages.GreenGemCutBundle"

/** Texts of the plugin user interface (German for now, translatable later). */
object GreenGemCutBundle : DynamicBundle(GreenGemCutBundle::class.java, BUNDLE) {
    @Nls
    fun message(
        @PropertyKey(resourceBundle = BUNDLE) key: String,
        vararg params: Any,
    ): String = getMessage(key, *params)
}
