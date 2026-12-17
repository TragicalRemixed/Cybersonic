// app/build.gradle.kts — v0.3.0
// v0.2.0: feature — kotlinx.serialization plugin (was listed as v0.2.0 in commit ledger)
// v0.3.0: FEATURE — release signing from env vars; versionName 0.1.0, versionCode 2
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.flames.flamecast"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.flames.flamecast"
        minSdk = 29
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 3) + 3
        versionName = "0.2.0-r${System.getenv("GITHUB_RUN_NUMBER") ?: "local"}"
    }

    signingConfigs {
        create("release") {
            // Filled from environment variables injected by CI (never hardcode secrets!)
            storeFile = System.getenv("KEYSTORE_FILE")?.let { file(it) }
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS") ?: "flamecast"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.material3)
    implementation(libs.material.icons.extended)
    implementation(libs.navigation.compose)
    implementation(libs.ui.tooling.preview)
    debugImplementation(libs.ui.tooling)
    ksp("androidx.room:room-compiler:2.6.1")

    // Media3 — playback + media session
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.datasource)
    implementation(libs.media3.exoplayer.offline)

    // Networking
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.coil.compose)

    // Storage
    implementation(libs.datastore.preferences)
}
