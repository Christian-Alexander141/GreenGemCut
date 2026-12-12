import org.jetbrains.intellij.platform.gradle.extensions.intellijPlatform

rootProject.name = "GreenGemCut"

pluginManagement {
    // Convention plugins shared by all modules
    includeBuild("build-logic")
}

plugins {
    id("org.jetbrains.intellij.platform.settings") version "2.20.1"
}

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        intellijPlatform {
            defaultRepositories()
        }
    }
}

// Core modules: plain Kotlin/JVM, no dependency on the IntelliJ Platform
include(
    "gem-texts",
    "greencode-lang",
    "gem-geometry",
    "gem-materials",
    "greencode-compiler",
    "gem-viewer",
    "gem-optics",
    "gem-rough",
    "gem-optimizer",
    "gem-scan",
    "greencode-cli",
)

// The IDE plugin needs a full IntelliJ IDEA download (several GB).
// Work on the core modules without it: ./gradlew build -Pgreengemcut.withoutIde=true
if (providers.gradleProperty("greengemcut.withoutIde").orNull != "true") {
    include("intellij-plugin")
}
