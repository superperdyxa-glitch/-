plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.quietmax.blocker"
    compileSdk = 35
    // РЈР¶Рµ СЃРєР°С‡Р°РЅ РІ temp вЂ” РЅРµ РґР°С‘Рј Gradle С‚СЏРЅСѓС‚СЊ РґСЂСѓРіРёРµ РІРµСЂСЃРёРё
    buildToolsVersion = "35.0.1"

    defaultConfig {
        applicationId = "app.quietmax.blocker"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "2.8-kotlin"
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
    // РўРѕР»СЊРєРѕ platform вЂ” РїСЂРёР»РѕР¶РµРЅРёРµ Р±РµР· СЃС‚РѕСЂРѕРЅРЅРёС… Р±РёР±Р»РёРѕС‚РµРє
}

