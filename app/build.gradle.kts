plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "tm.ayna.assistant"
    compileSdk = 34

    defaultConfig {
        applicationId = "tm.ayna.assistant"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "1.7"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
