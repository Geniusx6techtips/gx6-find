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
        versionCode = 8
        versionName = "1.7"
    }

    // Two distribution flavours, same app:
    //  - github: in-app updater (checks GitHub Releases, downloads APK)
    //  - fdroid: updater compiled out (src/fdroid stubs, no update
    //    network code), REQUEST_INSTALL_PACKAGES removed in the fdroid
    //    manifest overlay; updates come from F-Droid itself. INTERNET
    //    stays in both: the core Apple-device page needs it.
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
        }
        create("fdroid") {
            dimension = "distribution"
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
        }
    }

    buildFeatures {
        buildConfig = true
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
