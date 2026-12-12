import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask

plugins {
    id("greengemcut.kotlin-base")
    id("greengemcut.legal-files")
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
    testImplementation(testFixtures(project(":gem-scan")))

    intellijPlatform {
        intellijIdea(libs.versions.intellijIdea.get())
        // Commit dialog options and checkin handler (plugin.xml: <depends>com.intellij.platform.vcs</depends>)
        bundledPlugin("com.intellij.platform.vcs")
        // VcsException and CommitContext live in this platform module of the VCS plugin
        bundledModule("intellij.platform.vcs.core")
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

// LICENSE, NOTICE and licenses/ (with the sources of trove4j) in the plugin folder; the IDE build copies them
// from there into license/ of the IDE (ide/product/build/src/org/greengemcut/build/GreenGemCutProperties.kt).
tasks.prepareSandbox {
    from(tasks.named("legalFiles")) {
        into(intellijPlatform.projectName)
    }
}

// Language pack plugin "GreenGemCut Deutsch" (ADR 0018, Aufgabe 31): only the languageBundle entry; the German
// bundle files stay in the main plugin. Built as its own plugin folder so runIde, the tests and the IDE build
// (ide/scripts/build.sh) all load it.
val languagePackJar =
    tasks.register<Jar>("languagePackJar") {
        // Local val: the configuration cache cannot serialize script-object fields captured by the lambda.
        val pluginVersion: String = version.toString()
        archiveFileName = "greengemcut-l10n-de.jar"
        from("src/languagePack")
        filesMatching("META-INF/plugin.xml") {
            expand("version" to pluginVersion)
        }
    }

val languagePack =
    tasks.register<Sync>("languagePack") {
        into(layout.buildDirectory.dir("languagePack/GreenGemCut-Deutsch"))
        into("lib") {
            from(languagePackJar)
        }
    }

// Every sandbox (runIde, tests): the language pack next to the main plugin, as in the built IDE.
tasks.withType<PrepareSandboxTask>().configureEach {
    from(languagePack) {
        into("GreenGemCut-Deutsch")
    }
}

tasks.withType<Test>().configureEach {
    // Tests run in German, so the core texts stay German in the plugin tests until Aufgabe 28 (ADR 0018).
    systemProperty("greengemcut.language", "de")
}
