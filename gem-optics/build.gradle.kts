// Light simulation: traces rays through a faceted stone and rates how much light it returns to the viewer.
plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":gem-geometry"))
    api(project(":gem-texts"))
    testImplementation(project(":greencode-compiler"))
}

tasks.test {
    val referenceCuts = rootProject.layout.projectDirectory.dir("docs/spec/referenzschliffe")
    inputs.dir(referenceCuts).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("referenceCuts")
    systemProperty("greengemcut.referenceCuts", referenceCuts.asFile.absolutePath)
}
