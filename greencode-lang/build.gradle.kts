plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":gem-texts"))
}

// The reference cuts of the specification check that the editor lexer agrees with the parser's lexer.
tasks.test {
    val referenceCuts = rootProject.layout.projectDirectory.dir("docs/spec/referenzschliffe")
    inputs.dir(referenceCuts).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("referenceCuts")
    systemProperty("greengemcut.referenceCuts", referenceCuts.asFile.absolutePath)
}
