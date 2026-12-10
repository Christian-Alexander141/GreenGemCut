// Photo scan of rough stones: scan sheet with markers, camera calibration, silhouettes, visual hull.
plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":gem-rough"))
    implementation(libs.boofcv.recognition)
    implementation(libs.boofcv.geo)
}

tasks.test {
    // The tests render synthetic photos; no display needed.
    systemProperty("java.awt.headless", "true")
    maxHeapSize = "2g"
}
