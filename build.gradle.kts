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

dependencies {
    add("commonMainApi", project(":shared"))
}
