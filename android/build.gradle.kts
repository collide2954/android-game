plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

val natives: Configuration by configurations.creating

android {
    namespace = "io.github.collide2954.emberwood"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.collide2954.emberwood"
        minSdk = 24
        targetSdk = 35
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("versionName") as String?) ?: "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("natives"))

    signingConfigs {
        create("release") {
            val path = System.getenv("EMBERWOOD_KEYSTORE")
            if (path != null) {
                storeFile = file(path)
                storePassword = System.getenv("EMBERWOOD_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("EMBERWOOD_KEY_ALIAS")
                keyPassword = System.getenv("EMBERWOOD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (System.getenv("EMBERWOOD_KEYSTORE") != null) signingConfigs["release"] else signingConfigs["debug"]
        }
    }

    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.gdx.backend.android)
    listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64").forEach {
        natives(variantOf(libs.gdx.platform) { classifier("natives-$it") })
    }
}

val copyAndroidNatives by tasks.registering {
    val nativeJars = natives
    val out = layout.buildDirectory.dir("natives")
    inputs.files(nativeJars)
    outputs.dir(out)
    doLast {
        nativeJars.files.forEach { jar ->
            val abi = jar.name.substringAfter("natives-").substringBefore(".jar")
            copy {
                from(zipTree(jar))
                into(out.get().dir(abi))
                include("*.so")
            }
        }
    }
}

tasks.matching { it.name.contains("merge") && it.name.contains("JniLib") }.configureEach { dependsOn(copyAndroidNatives) }
tasks.matching { it.name.startsWith("pre") && it.name.endsWith("Build") }.configureEach { dependsOn(copyAndroidNatives) }
