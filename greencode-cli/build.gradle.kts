plugins {
    id("greengemcut.kotlin-library")
    id("greengemcut.legal-files")
    application
}

dependencies {
    implementation(project(":greencode-compiler"))
    implementation(project(":gem-texts"))
    implementation(project(":gem-viewer"))
    implementation(project(":gem-scan"))
    implementation(project(":gem-optimizer"))
}

application {
    mainClass = "org.greengemcut.cli.MainKt"
    applicationName = "greencode"
}

tasks.processResources {
    val projectVersion = project.version.toString()
    inputs.property("version", projectVersion)
    filesMatching("greencode-cli.properties") {
        expand("version" to projectVersion)
    }
    // 3D viewer for the HTML export
    from(rootProject.layout.projectDirectory.dir("emulator-web")) {
        include("index.html", "viewer.js")
        into("org/greengemcut/cli/emulator")
    }
}

// LICENSE, NOTICE and licenses/ (with the sources of trove4j) at the top of the installed tool and its archives
distributions {
    main {
        contents {
            from(tasks.named("legalFiles"))
        }
    }
}
