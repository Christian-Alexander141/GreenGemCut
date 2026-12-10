// Core library module: Kotlin/JVM without IntelliJ dependency, tested with JUnit.

plugins {
    id("greengemcut.kotlin-base")
    `java-library`
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    // The IntelliJ Platform settings plugin disables the implicit stdlib dependency for all projects
    // (kotlin.stdlib.default.dependency=false). Core modules need it; the IDE plugin excludes it again.
    implementation(kotlin("stdlib"))

    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testImplementation(kotlin("test"))
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
