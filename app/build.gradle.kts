// GX6 Find — native Kotlin, no third-party app libraries (no AndroidX, no maps SDK,
// no analytics). Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.geniusx6.gx6find"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.geniusx6.gx6find"
        minSdk = 26          // Android 8.0+
        targetSdk = 34
        versionCode = 6
        versionName = "1.5"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Deliberately empty of third-party app libraries. The Kotlin
    // standard library (Apache-2.0) is bundled by the Kotlin compiler;
    // see THIRD-PARTY-LICENSES.md.
}
