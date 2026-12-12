package org.greengemcut.plugin

import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class PluginDescriptorTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    fun testPluginIsLoaded() {
        val plugin = PluginManagerCore.getPlugin(PluginId.getId("org.greengemcut"))

        assertNotNull("plugin.xml was not loaded", plugin)
        assertEquals("GreenGemCut", plugin!!.name)
    }
}
