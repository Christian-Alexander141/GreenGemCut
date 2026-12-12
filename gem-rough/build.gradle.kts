// Rough stones: 3D model (voxel grid and convex hull), import from STL, file format.
plugins {
    id("greengemcut.kotlin-library")
}

dependencies {
    api(project(":gem-geometry"))
    api(project(":gem-materials"))
    api(project(":gem-texts"))
}
