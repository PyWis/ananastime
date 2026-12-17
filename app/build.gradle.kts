plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Numero di versione automatico: ogni compilazione su GitHub è una versione nuova
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

// Firma fissa: viene usata solo se la chiave è presente (segreti del repository GitHub)
val keystoreFile = System.getenv("KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
val keystorePassword = System.getenv("KEYSTORE_PASSWORD")

android {
    namespace = "it.ananas.timer"
    compileSdk = 34

    defaultConfig {
        applicationId = "it.ananas.timer"
        minSdk = 26
        targetSdk = 34
        versionCode = buildNumber
        versionName = "1.$buildNumber"
    }

    signingConfigs {
        if (keystoreFile != null && keystorePassword != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = keystorePassword
                keyAlias = "ananas"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
