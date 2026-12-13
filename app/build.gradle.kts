plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "uz.diyor.nokia"
    compileSdk = 34

    defaultConfig {
        applicationId = "uz.diyor.nokia"
        minSdk = 26
        targetSdk = 34
        // Har bir GitHub yig'ishida versiya o'sadi — telefonda qaysi APK turganini bilish uchun
        val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = run
        versionName = "0.$run"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
// Kutubxona yo'q: faqat Android SDK — APK yengil bo'ladi
