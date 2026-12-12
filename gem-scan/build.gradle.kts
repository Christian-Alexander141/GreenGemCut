// Photo scan of rough stones: scan sheet with markers, camera calibration, silhouettes, visual hull.
plugins {
    id("greengemcut.kotlin-library")
    // SyntheticScene and friends are shared with the intellij-plugin tests (wizard photo capture).
    id("java-test-fixtures")
}

dependencies {
    api(project(":gem-rough"))
    api(project(":gem-texts"))
    implementation(libs.boofcv.recognition)
    implementation(libs.boofcv.geo)

    testFixturesImplementation(kotlin("stdlib"))
    testFixturesImplementation(project(":gem-geometry"))
}

tasks.test {
    // The tests render synthetic photos; no display needed.
    systemProperty("java.awt.headless", "true")
    maxHeapSize = "2g"
}
