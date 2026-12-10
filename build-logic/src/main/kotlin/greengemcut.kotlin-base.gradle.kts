// Shared Kotlin setup for every module: compiler target and code style.

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jlleitschuh.gradle.ktlint")
}

// Bytecode level of the JetBrains Runtime that loads the plugin and the core modules.
// Compiling with --release keeps newer JDKs on the developer machine usable.
val javaRelease = 21

java {
    sourceCompatibility = JavaVersion.toVersion(javaRelease)
    targetCompatibility = JavaVersion.toVersion(javaRelease)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = javaRelease
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget(javaRelease.toString())
        freeCompilerArgs.add("-Xjdk-release=$javaRelease")
    }
}
