plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.oakhollow.rpg"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.oakhollow.rpg"
        minSdk = 27 // Android 8.1 Oreo
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0-milestone1"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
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
    // Intentionally zero heavy third-party dependencies for minimal APK size and 1 GB RAM safety.
    // Uses pure Android SDK (API 27+) and Kotlin standard library.
}
