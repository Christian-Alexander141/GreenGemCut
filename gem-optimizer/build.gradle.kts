// Automatic cut search: fits cut designs into a rough stone and picks the ones with the best light performance.
plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":greencode-compiler"))
    api(project(":gem-rough"))
    api(project(":gem-optics"))
    api(project(":gem-texts"))
}
