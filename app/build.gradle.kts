plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.tafu.macrorifyclone"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tafu.macrorifyclone"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-full"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = true }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Phase 9: OpenCV (community Maven mirror — Android SDK ทางการไม่มีบน Maven Central)
    implementation("org.opencv:opencv:4.10.0")

    // Phase 10: ML Kit Text Recognition (on-device, Latin)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
}
