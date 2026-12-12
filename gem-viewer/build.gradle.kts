// 3D view of a compiled stone with Java2D, drawn or realistic (ray traced): used by the IDE tool window and the PNG export of the CLI.
plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":greencode-compiler"))
    api(project(":gem-texts"))
    implementation(project(":gem-optics"))
}

tasks.test {
    // Rendering tests draw into images; no display needed.
    systemProperty("java.awt.headless", "true")
    val referenceCuts = rootProject.layout.projectDirectory.dir("docs/spec/referenzschliffe")
    inputs.dir(referenceCuts).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("referenceCuts")
    systemProperty("greengemcut.referenceCuts", referenceCuts.asFile.absolutePath)
    // RenderTimingTest measures only when this is set, e.g. -Pgreengemcut.benchmark=true
    systemProperty("greengemcut.benchmark", providers.gradleProperty("greengemcut.benchmark").getOrElse("false"))
}
