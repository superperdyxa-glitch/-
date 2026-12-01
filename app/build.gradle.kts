plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.quietmax.blocker"
    compileSdk = 35
    // Уже скачан в temp — не даём Gradle тянуть другие версии
    buildToolsVersion = "35.0.1"

    defaultConfig {
        applicationId = "app.quietmax.blocker"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0-kotlin"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Только platform — приложение без сторонних библиотек
}
