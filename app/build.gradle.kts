import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val ciBuild = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toIntOrNull() ?: 1
val releaseKeystore: String? = System.getenv("RADIOLA_KEYSTORE")

android {
    namespace = "pl.radiola.player"
    compileSdk = 36

    defaultConfig {
        applicationId = "pl.radiola.player"
        minSdk = 26
        targetSdk = 36
        versionCode = ciBuild
        versionName = "1.0.$ciBuild"
    }

    signingConfigs {
        create("release") {
            if (releaseKeystore != null && file(releaseKeystore).exists()) {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("RADIOLA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RADIOLA_KEY_ALIAS")
                keyPassword = System.getenv("RADIOLA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (releaseKeystore != null && file(releaseKeystore).exists())
                signingConfigs.getByName("release")
            else
                signingConfigs.getByName("debug")
        }
    }

    // Osobne APK dla architektur (libVLC jest duże) + jedno uniwersalne
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.media:media:1.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Silnik odtwarzania: VLC (praktycznie wszystkie formaty audio/wideo i strumienie)
    implementation("org.videolan.android:libvlc-all:3.6.0")
}
