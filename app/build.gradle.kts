plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// One signing key for every build so updates install over the old app.
// CI makes it once and keeps it in the Actions cache; a local build uses it too if present.
val sharedKey = file(System.getProperty("user.home") + "/.todotxt/todotxt.keystore")

android {
    namespace = "com.hardyfinn.todotxt"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hardyfinn.todotxt"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.8.1"

        // Only 64-bit ARM phones (keeps the build small and fast).
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                // Whisper must be optimised even in the debug APK, or transcription is far too slow.
                arguments += listOf("-DCMAKE_BUILD_TYPE=Release")
                cppFlags += "-O3"
                cFlags += "-O3"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    // The Whisper model (assets/ggml-base.en-q8_0.bin, fetched by CI) is copied out once; don't compress it.
    androidResources {
        noCompress += "bin"
    }

    signingConfigs {
        create("shared") {
            if (sharedKey.exists()) {
                storeFile = sharedKey
                storePassword = "android"
                keyAlias = "todotxt"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            if (sharedKey.exists()) signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    // Drag-to-reorder for LazyColumn (auto-scroll, long drags, first-row handling). Apache 2.0.
    implementation("sh.calvin.reorderable:reorderable:2.5.1")
}
