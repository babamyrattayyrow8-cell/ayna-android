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
        versionCode = 4
        versionName = "1.4"
    }
}
