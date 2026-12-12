plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":gem-texts"))
    api(project(":greencode-lang"))
    api(project(":gem-geometry"))
    api(project(":gem-materials"))
}

// The reference cuts of the specification are part of the test suite: each must compile without findings.
tasks.test {
    val referenceCuts = rootProject.layout.projectDirectory.dir("docs/spec/referenzschliffe")
    inputs.dir(referenceCuts).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("referenceCuts")
    systemProperty("greengemcut.referenceCuts", referenceCuts.asFile.absolutePath)
}
