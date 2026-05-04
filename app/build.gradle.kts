plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.repro"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.repro"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)

    implementation(libs.remote.creation.compose)
    implementation(libs.remote.creation.android)
    implementation(libs.remote.player.compose)
    implementation(libs.remote.player.view)
    implementation(libs.remote.player.core)
}
