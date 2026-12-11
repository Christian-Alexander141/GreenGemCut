// GreenGemCut – entry point that builds the installers of the GreenGemCut IDE.
// Licensed under Apache-2.0, see LICENSE in the GreenGemCut repository.
// Adapted from build/src/OpenSourceCommunityInstallersBuildTarget.kt of intellij-community:
// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.

import kotlinx.collections.immutable.persistentListOf
import org.greengemcut.build.GreenGemCutProperties
import org.jetbrains.intellij.build.BuildLifetime
import org.jetbrains.intellij.build.BuildOptions
import org.jetbrains.intellij.build.BuildPaths.Companion.COMMUNITY_ROOT
import org.jetbrains.intellij.build.JvmArchitecture
import org.jetbrains.intellij.build.OsFamily
import org.jetbrains.intellij.build.impl.buildDistributions
import org.jetbrains.intellij.build.impl.createBuildContext

object GreenGemCutInstallersBuildTarget {
  @JvmStatic
  fun main(args: Array<String>) {
    BuildLifetime().use { lifetime ->
      val options = BuildOptions().apply {
        incrementalCompilation = true
        useCompiledClassesFromProjectOutput = false
        // Linux (tar.gz, turned into a .deb by ide/scripts/package-deb.sh) and Windows (.exe) unless asked otherwise.
        if (System.getProperty(BuildOptions.TARGET_OS_PROPERTY).isNullOrBlank()) {
          targetOs = persistentListOf(OsFamily.LINUX, OsFamily.WINDOWS)
        }
        if (System.getProperty(BuildOptions.TARGET_ARCH_PROPERTY).isNullOrBlank()) {
          targetArch = JvmArchitecture.x64
        }
        buildStepsToSkip += listOf(
          BuildOptions.MAC_SIGN_STEP,
          BuildOptions.WIN_SIGN_STEP,
          BuildOptions.CROSS_PLATFORM_DISTRIBUTION_STEP,
          BuildOptions.WINDOWS_ZIP_STEP,
          BuildOptions.SOURCES_ARCHIVE_STEP,
          BuildOptions.MAVEN_ARTIFACTS_STEP,
          BuildOptions.NON_BUNDLED_PLUGINS_STEP,
          BuildOptions.LINUX_TAR_GZ_WITHOUT_BUNDLED_RUNTIME_STEP,
        )
      }
      val context = createBuildContext(
        projectHome = COMMUNITY_ROOT.communityRoot,
        productProperties = GreenGemCutProperties(COMMUNITY_ROOT.communityRoot),
        options = options,
        lifetime = lifetime,
      )
      buildDistributions(context)
    }
  }
}
