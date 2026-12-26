plugins {
    id("com.android.library")
}

val upstream = rootProject.file("third_party/winlator-app/app/src/main")

android {
    namespace = "com.winlator"
    compileSdk = 35
    ndkVersion = "24.0.8215888"

    defaultConfig {
        minSdk = 26
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17")
            }
        }
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile("src/main/AndroidManifest.xml")
            java.setSrcDirs(listOf(upstream.resolve("java")))
            res.setSrcDirs(listOf(upstream.resolve("res")))
            assets.setSrcDirs(listOf(upstream.resolve("assets")))
            jniLibs.setSrcDirs(listOf(upstream.resolve("jniLibs")))
        }
    }

    externalNativeBuild {
        cmake {
            path = upstream.resolve("cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.4.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("com.google.android.material:material:1.4.0")
    implementation("com.github.luben:zstd-jni:1.5.6-10")
    implementation("org.tukaani:xz:1.12")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("androidx.lifecycle:lifecycle-process:2.5.1")
}
