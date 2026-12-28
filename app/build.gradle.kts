// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.ilyapslabs.nexoweb"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.ilyapslabs.nexoweb"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 5
        versionName = "2.3.0"
    }

    signingConfigs {
        create("release") {
            val keystoreFile = file("release.keystore")
            val storePass = System.getenv("SIGNING_STORE_PASSWORD")
            val alias = System.getenv("SIGNING_KEY_ALIAS")
            val keyPass = System.getenv("SIGNING_KEY_PASSWORD")
            if (keystoreFile.exists() && !storePass.isNullOrBlank() && !alias.isNullOrBlank() && !keyPass.isNullOrBlank()) {
                storeFile = keystoreFile
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val releaseCfg = signingConfigs.findByName("release")
            signingConfig = if (releaseCfg?.storeFile?.exists() == true) releaseCfg else signingConfigs.getByName("debug")
        }
        getByName("debug") {
            val releaseCfg = signingConfigs.findByName("release")
            if (releaseCfg?.storeFile?.exists() == true) {
                signingConfig = releaseCfg
            }
        }
    }

    flavorDimensions += "engine"

    productFlavors {
        create("lite") {
            dimension = "engine"
            applicationIdSuffix = ".lite"
            resValue("string", "app_name", "NexoWeb Lite")
        }
        create("pro") {
            dimension = "engine"
            applicationIdSuffix = ".pro"
            resValue("string", "app_name", "NexoWeb Pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":core-engine-api"))
    "liteImplementation"(project(":engine-webview"))
    "proImplementation"(project(":engine-gecko"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.language.id)
    implementation(libs.androidx.recyclerview)
    implementation(libs.zxing.embedded)
    implementation(libs.androidx.lifecycle.runtime.ktx)
}
