// GreenGemCut – web addresses the GreenGemCut IDE links to (bug reports, downloads, getting started).
// Licensed under Apache-2.0, see LICENSE in the GreenGemCut repository.
package org.greengemcut.ide

import com.intellij.platform.ide.customization.ExternalProductResourceUrls
import com.intellij.util.Url
import com.intellij.util.Urls

/**
 * Points the help menu of the IDE to the GreenGemCut repository on GitHub instead of JetBrains pages.
 *
 * There is no update server and no online help yet, so the update and help URLs stay unset; the platform
 * then hides or disables the corresponding actions.
 */
internal class GreenGemCutExternalResourceUrls : ExternalProductResourceUrls {
  override val bugReportUrl: (String) -> Url
    get() = ::newIssue

  override val technicalSupportUrl: (String) -> Url
    get() = ::newIssue

  override val downloadPageUrl: Url
    get() = REPOSITORY.resolve("releases")

  override val gettingStartedPageUrl: Url
    get() = REPOSITORY.resolve("blob/main/README.md")

  private fun newIssue(description: String): Url = REPOSITORY.resolve("issues/new").addParameters(mapOf("body" to description))

  private companion object {
    val REPOSITORY: Url = Urls.newFromEncoded("https://github.com/Christian-Alexander141/GreenGemCut")
  }
}
