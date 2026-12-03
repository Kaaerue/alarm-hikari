plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.hikari.alarm"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hikari.alarm"
        minSdk = 26
        targetSdk = 35
        // Nomor run CI naik setiap build, jadi APK baru selalu bisa menimpa yang lama.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0.${versionCode}"
    }

    // Kunci tetap yang ikut di repo, supaya semua build punya tanda tangan yang sama dan bisa diperbarui.
    signingConfigs {
        create("shared") {
            storeFile = file("hikari.keystore")
            storePassword = "hikari-debug"
            keyAlias = "hikari"
            keyPassword = "hikari-debug"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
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
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}
