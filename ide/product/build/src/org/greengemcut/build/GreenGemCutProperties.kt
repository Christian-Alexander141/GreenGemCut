// GreenGemCut – product definition of the GreenGemCut IDE for the IntelliJ Platform build scripts.
// Licensed under Apache-2.0, see LICENSE in the GreenGemCut repository.
// Adapted from build/src/org/jetbrains/intellij/build/IdeaCommunityProperties.kt of intellij-community:
// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.greengemcut.build

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.plus
import org.jetbrains.intellij.build.ApplicationInfoProperties
import org.jetbrains.intellij.build.BuildContext
import org.jetbrains.intellij.build.LinuxDistributionCustomizer
import org.jetbrains.intellij.build.MacDistributionCustomizer
import org.jetbrains.intellij.build.PRESIGNED_NATIVE_LIBS
import org.jetbrains.intellij.build.ProductProperties
import org.jetbrains.intellij.build.WindowsDistributionCustomizer
import org.jetbrains.intellij.build.io.copyFileToDir
import org.jetbrains.intellij.build.knownMissingModuleDependencies
import org.jetbrains.intellij.build.productLayout.CommunityModuleSets
import org.jetbrains.intellij.build.productLayout.CommunityProductFragments
import org.jetbrains.intellij.build.productLayout.ProductModulesContentSpec
import org.jetbrains.intellij.build.productLayout.productModules
import org.jetbrains.intellij.build.windowsCustomizer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * The GreenGemCut IDE: the IntelliJ Platform without Java support, with a small set of general plugins
 * and the GreenGemCut plugin (built with Gradle in the GreenGemCut repository) bundled.
 *
 * The product sources live in `<intellij-community>/greengemcut`; `ide/scripts/setup.sh` of the GreenGemCut
 * repository copies them there.
 */
class GreenGemCutProperties(private val communityHome: Path) : ProductProperties() {
  override val baseFileName: String
    get() = "greengemcut"

  private val productHome: Path = communityHome.resolve("greengemcut")

  init {
    platformPrefix = "GreenGemCut"
    applicationInfoModule = "intellij.greengemcut"
    brandingResourcePaths = listOf(productHome.resolve("resources"))
    imagesDirectoryPath = productHome.resolve("build/images")
    customJvmMemoryOptions = persistentMapOf("-Xms" to "256m", "-Xmx" to "1500m")
    scrambleMainJar = false
    useSplash = true
    buildCrossPlatformDistribution = false

    productLayout.productImplementationModules = listOf(
      "intellij.platform.starter",
      "intellij.greengemcut",
    )
    productLayout.bundledPluginModules += Files.readAllLines(productHome.resolve("build/plugin-list.txt"))
      .map(String::trim)
      .filter { it.isNotEmpty() && !it.startsWith("#") }
    productLayout.skipUnresolvedContentModules = true
    // The GitHub plugin (intellij.vcs.github, from plugin-list.txt) is shipped without its Ultimate modules:
    // ide/patches/0003-github-without-ultimate-modules.patch removes them from the plugin descriptor, and
    // skipUnresolvedContentModules above drops them from the built plugin.xml.

    // Same layout as the JetBrains products: native libraries (JNA, pty4j, ...) are unpacked next to their jars
    // (the launchers and product-info.json expect them there), and the NIO file system module goes to the boot class path.
    presignedNativeLibs = PRESIGNED_NATIVE_LIBS
    productLayout.addPlatformSpec { layout -> layout.withModule(IJENT_BOOT_CLASSPATH_MODULE, PLATFORM_CORE_NIO_FS) }
  }

  override fun getProductContentDescriptor(): ProductModulesContentSpec = productModules {
    include(CommunityProductFragments.platformCoreFragment())
    alias("com.intellij.modules.greengemcut")

    moduleSet(CommunityModuleSets.ideCommon())
    moduleSet(CommunityModuleSets.composeRuntime())
    moduleSet(CommunityModuleSets.platformResourceDefaults())
    moduleSet(CommunityModuleSets.rdCommon())

    deprecatedInclude("intellij.greengemcut", "META-INF/greengemcut-core.xml")
    embeddedModule("intellij.greengemcut.customization")

    allowMissingDependencies(knownMissingModuleDependencies)
    allowMissingDependencies("intellij.platform.commercial.dependencies")
    allowMissingDependencies("intellij.libraries.kotlin.logging")
    bundledPlugins(productLayout.bundledPluginModules)
  }

  /**
   * The GreenGemCut plugin and the language pack plugin "GreenGemCut Deutsch" are built with Gradle outside of
   * this source tree; their unpacked distribution directories (with the jar files in `lib`) are passed in with
   * `-Dgreengemcut.plugin.dir=...` (the main plugin; the language pack is expected next to it, see
   * ide/scripts/build.sh).
   */
  override fun getAdditionalPluginPaths(context: BuildContext): List<Path> = listOf(greenGemCutPluginDir(), germanLanguagePackDir())

  private fun greenGemCutPluginDir(): Path {
    val pluginDir = System.getProperty(PLUGIN_DIR_PROPERTY)?.takeIf { it.isNotBlank() }?.let(Path::of)
      ?: error("Please pass the unpacked GreenGemCut plugin with -D$PLUGIN_DIR_PROPERTY=<dir> (see ide/scripts/build.sh)")
    check(Files.isDirectory(pluginDir.resolve("lib"))) { "No 'lib' directory in GreenGemCut plugin dir $pluginDir" }
    return pluginDir
  }

  private fun germanLanguagePackDir(): Path {
    val packDir = greenGemCutPluginDir().resolveSibling("GreenGemCut-Deutsch")
    check(Files.isDirectory(packDir.resolve("lib"))) {
      "No 'lib' directory in language pack dir $packDir – run :intellij-plugin:languagePack (see ide/scripts/build.sh)"
    }
    return packDir
  }

  /**
   * License files in `license/`: those of the platform, and those of GreenGemCut that the Gradle build packs
   * into the plugin (task `legalFiles`): LICENSE, NOTICE, the LGPL text and the source code of trove4j.
   */
  override fun copyAdditionalFiles(targetDir: Path, context: BuildContext) {
    val licenseTargetDir = targetDir.resolve("license")
    copyFileToDir(context.paths.communityHomeDir.resolve("LICENSE.txt"), licenseTargetDir)
    copyFileToDir(context.paths.communityHomeDir.resolve("NOTICE.txt"), licenseTargetDir)
    val pluginDir = greenGemCutPluginDir()
    val licenses = pluginDir.resolve("licenses")
    check(Files.isDirectory(licenses)) { "No 'licenses' directory in GreenGemCut plugin dir $pluginDir (Gradle task legalFiles)" }
    val files = listOf(pluginDir.resolve("LICENSE"), pluginDir.resolve("NOTICE")) +
      Files.list(licenses).use { stream -> stream.filter(Files::isRegularFile).sorted().toList() }
    for (file in files) {
      check(Files.isRegularFile(file)) { "License file $file is missing in the GreenGemCut plugin (Gradle task legalFiles)" }
      val name = file.fileName.toString()
      val targetName = "GreenGemCut-" + if ('.' in name) name else "$name.txt"
      Files.copy(file, licenseTargetDir.resolve(targetName), StandardCopyOption.REPLACE_EXISTING)
    }
  }

  override fun getSystemSelector(appInfo: ApplicationInfoProperties, buildNumber: String): String =
    "GreenGemCut${appInfo.majorVersion}.${appInfo.minorVersionMainPart}"

  override fun getBaseArtifactName(appInfo: ApplicationInfoProperties, buildNumber: String): String =
    "greengemcut-$buildNumber"

  override fun getOutputDirectoryName(appInfo: ApplicationInfoProperties): String = "greengemcut"

  override fun createWindowsCustomizer(projectHome: Path): WindowsDistributionCustomizer = windowsCustomizer(communityHome) {
    fileAssociations = listOf("grcode")
    associateIpr = false
    buildZipArchiveWithBundledJre = false
    fullName { "GreenGemCut" }
    installDirNameHandler { "GreenGemCut" }
  }

  override fun createLinuxCustomizer(projectHome: Path): LinuxDistributionCustomizer = object : LinuxDistributionCustomizer() {
    override fun getRootDirectoryName(appInfo: ApplicationInfoProperties, buildNumber: String): String = "greengemcut"
  }

  /** No macOS build for now: there is no Mac to test on, and an unsigned app would not start there anyway. */
  override fun createMacCustomizer(projectHome: Path): MacDistributionCustomizer? = null

  companion object {
    const val PLUGIN_DIR_PROPERTY: String = "greengemcut.plugin.dir"

    // Copied from com.intellij.platform.ijent.community.buildConstants and PlatformJarNames,
    // to keep the dependencies of this module small.
    private const val IJENT_BOOT_CLASSPATH_MODULE = "intellij.platform.core.nio.fs"
    private const val PLATFORM_CORE_NIO_FS = "nio-fs.jar"
  }
}
