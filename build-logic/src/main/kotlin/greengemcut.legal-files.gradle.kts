// License files for every distribution (command line tool, plugin ZIP, IDE): LICENSE, NOTICE, the license
// texts in licenses/ and the source code of the bundled LGPL library trove4j, which LGPL 2.1 (section 4)
// requires to be passed on together with the library. See docs/rechtspruefung.md.
//
// Task `legalFiles` collects them in build/legal; the distribution tasks of the modules copy that directory.

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val trove4j = libs.findLibrary("trove4j").get().get()
val trove4jVersion = trove4j.versionConstraint.requiredVersion

/** Source archives of the LGPL libraries. */
val lgplSources: Configuration by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    lgplSources("${trove4j.module}:$trove4jVersion:sources")
}

val runtimeJarNames: Provider<List<String>> =
    configurations.named("runtimeClasspath").flatMap { classpath ->
        classpath.incoming.artifacts.resolvedArtifacts.map { artifacts -> artifacts.map { it.file.name }.sorted() }
    }

tasks.register<Sync>("legalFiles") {
    group = "distribution"
    description = "Collects LICENSE, NOTICE, the license texts and the sources of LGPL libraries for the distribution."
    into(layout.buildDirectory.dir("legal"))
    from(rootProject.layout.projectDirectory.file("LICENSE"))
    from(rootProject.layout.projectDirectory.file("NOTICE"))
    into("licenses") {
        from(rootProject.layout.projectDirectory.dir("licenses"))
        from(lgplSources)
    }

    // The sources must belong to exactly the trove4j version that is shipped.
    val jars = runtimeJarNames
    val expected = "trove4j-$trove4jVersion.jar"
    inputs.property("runtimeJarNames", jars)
    doFirst {
        val shipped = jars.get().filter { it.startsWith("trove4j-") }
        check(shipped.all { it == expected }) {
            "Shipped LGPL library $shipped, but sources are packed for $expected: " +
                "set the version 'trove4j' in gradle/libs.versions.toml to the shipped one."
        }
    }
}
