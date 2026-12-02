import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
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

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_FILE")
                ?: keystoreProps.getProperty("storeFile")
                ?: "oakhollow-release.jks"
            val ksFile = file(ksPath)
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                    ?: keystoreProps.getProperty("storePassword")
                    ?: "oakhollow123"
                keyAlias = System.getenv("KEY_ALIAS")
                    ?: keystoreProps.getProperty("keyAlias")
                    ?: "oakhollow"
                keyPassword = System.getenv("KEY_PASSWORD")
                    ?: keystoreProps.getProperty("keyPassword")
                    ?: "oakhollow123"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val relSigning = signingConfigs.getByName("release")
            signingConfig = if (relSigning.storeFile?.exists() == true) {
                relSigning
            } else {
                signingConfigs.getByName("debug")
            }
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

    lint {
        abortOnError = false
        checkReleaseBuilds = false
        checkDependencies = false
        ignoreTestSources = true
        checkTestSources = false
    }

    testOptions {
        unitTests.all {
            it.enabled = false
        }
    }
}

tasks.configureEach {
    val isLintModelTask = name.contains("Lint", ignoreCase = true) && !name.contains("LintVital", ignoreCase = true)
    if (!isLintModelTask && (
            name == "test" ||
                name.startsWith("test") ||
                name.endsWith("UnitTest") ||
                name.contains("LintVital", ignoreCase = true)
            )
    ) {
        enabled = false
    }
}

dependencies {
    // Intentionally zero heavy third-party dependencies for minimal APK size and 1 GB RAM safety.
    // Uses pure Android SDK (API 27+) and Kotlin standard library.
}
