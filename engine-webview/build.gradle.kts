// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.ilyapslabs.nexoweb.engine.webview"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.minSdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    api(project(":core-engine-api"))
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.coroutines.android)
}
