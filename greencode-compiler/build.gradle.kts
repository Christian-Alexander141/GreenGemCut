plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":greencode-lang"))
    api(project(":gem-geometry"))
    api(project(":gem-materials"))
}
