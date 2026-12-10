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

    testImplementation(libs.junit4)

    intellijPlatform {
        intellijIdea(libs.versions.intellijIdea.get())
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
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
