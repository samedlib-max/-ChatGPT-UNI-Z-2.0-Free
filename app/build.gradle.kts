plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "az.uniz.assistant"
    compileSdk = 35
    defaultConfig {
        applicationId = "az.uniz.assistant"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "2.0.0-free"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
