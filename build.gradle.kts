import korlibs.korge.gradle.*

plugins {
    alias(libs.plugins.korge)
}

korge {
    id = "io.github.collide2954.emberwood"
    name = "Emberwood"
    title = "Emberwood"
    orientation = Orientation.LANDSCAPE
    androidMinSdk = 24
    targetJvm()
    targetAndroid()
    serializationJson()
}

allprojects {
    val mirror = repositories.maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "MavenCentralMirror" }
    repositories.remove(mirror)
    repositories.addFirst(mirror)
}

dependencies {
    add("commonMainApi", project(":shared"))
}
