import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("greengemcut.kotlin-base")
    id("org.jetbrains.intellij.platform")
}

dependencies {
    implementation(project(":greencode-compiler")) {
        // The IDE ships its own Kotlin runtime; bundling a second copy causes conflicts.
        exclude(group = "org.jetbrains.kotlin")
    }
    implementation(project(":gem-viewer")) {
        exclude(group = "org.jetbrains.kotlin")
    }
    implementation(project(":gem-scan")) {
        exclude(group = "org.jetbrains.kotlin")
    }
    implementation(project(":gem-optimizer")) {
        exclude(group = "org.jetbrains.kotlin")
    }

    testImplementation(libs.junit4)

    intellijPlatform {
        intellijIdea(libs.versions.intellijIdea.get())
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    // Name of the plugin folder and ZIP archive (instead of the Gradle module name)
    projectName = "GreenGemCut"

    pluginConfiguration {
        version = project.version.toString()
        ideaVersion {
            sinceBuild = "263"
        }
    }
    pluginVerification {
        ides {
            recommended()
        }
    }
}
