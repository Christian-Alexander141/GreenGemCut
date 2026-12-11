// GreenGemCut – privacy defaults of the GreenGemCut IDE.
// Licensed under Apache-2.0, see LICENSE in the GreenGemCut repository.
package org.greengemcut.ide

import com.intellij.ide.AppLifecycleListener
import com.intellij.ide.util.PropertiesComponent

/**
 * The platform looks for plugin updates on the JetBrains Marketplace and sends an anonymized machine ID with
 * that request (a hash of machine and user name). GreenGemCut does not need it, so it switches it off before
 * the first update check, which runs in `appStarted`. The update check itself stays as set under
 * Settings › Appearance & Behavior › System Settings › Updates (see docs/datenschutz.md).
 */
internal class GreenGemCutPrivacyDefaults : AppLifecycleListener {
  override fun appFrameCreated(commandLineArgs: List<String>) {
    PropertiesComponent.getInstance().setValue(MACHINE_ID_DISABLED_PROPERTY, true)
  }

  private companion object {
    // Same as com.intellij.openapi.updateSettings.impl.UpdateCheckerFacade.MACHINE_ID_DISABLED_PROPERTY
    // (module intellij.platform.ide.impl), copied to keep this module's compile dependencies small.
    const val MACHINE_ID_DISABLED_PROPERTY = "machine.id.disabled"
  }
}
