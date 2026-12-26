plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val winlator = rootProject.file("third_party/winlator-app/app/src/main")

android {
    // Keep Winlator's package namespace so its generated R IDs are available as app constants.
    namespace = "com.winlator"
    compileSdk = 35
    ndkVersion = "24.0.8215888"

    defaultConfig {
        applicationId = "com.eternal.minipc"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake { cppFlags += listOf("-std=c++17") }
        }
    }

    sourceSets {
        getByName("main") {
            java.srcDirs("src/main/java", winlator.resolve("java"))
            res.srcDirs("src/main/res", winlator.resolve("res"))
            assets.srcDirs("src/main/assets", winlator.resolve("assets"))
            jniLibs.srcDirs("src/main/jniLibs", winlator.resolve("jniLibs"))
        }
    }

    externalNativeBuild {
        cmake {
            path = winlator.resolve("cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.4.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("com.google.android.material:material:1.4.0")
    implementation("com.github.luben:zstd-jni:1.5.6-10")
    implementation("org.tukaani:xz:1.12")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("androidx.lifecycle:lifecycle-process:2.5.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.browser:browser:1.8.0")
}
