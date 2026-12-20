plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Numero di versione automatico: ogni compilazione su GitHub è una versione nuova
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

// Firma fissa: viene usata solo se la chiave è presente (segreti del repository GitHub)
val keystoreFile = System.getenv("KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
val keystorePassword = System.getenv("KEYSTORE_PASSWORD")
// Password della chiave: se non è impostata a parte, è la stessa del keystore
val signingKeyPassword = System.getenv("KEY_PASSWORD")?.takeIf { it.isNotEmpty() } ?: keystorePassword

android {
    namespace = "it.ananas.timer"
    compileSdk = 36

    defaultConfig {
        applicationId = "it.ananas.timer"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.$buildNumber"
    }

    signingConfigs {
        if (keystoreFile != null && keystorePassword != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = keystorePassword
                keyAlias = "ananas"
                keyPassword = signingKeyPassword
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
