plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.wuvilo.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.wuvilo.browser"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            val ksFile = file("wuvilo-release.jks")
            if (ksFile.exists()) {
                signingConfigs.create("release") {
                    storeFile = ksFile
                    storePassword = System.getenv("WUVILO_KEYSTORE_PASSWORD")
                    keyAlias = System.getenv("WUVILO_KEY_ALIAS")
                    keyPassword = System.getenv("WUVILO_KEY_PASSWORD")
                }
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Core
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:security"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:browser-state"))
    implementation(project(":core:browser-engine"))

    // Browser domain
    implementation(project(":browser:tabs"))
    implementation(project(":browser:toolbar"))
    implementation(project(":browser:navigation"))
    implementation(project(":browser:search"))
    implementation(project(":browser:history"))
    implementation(project(":browser:bookmarks"))
    implementation(project(":browser:downloads"))

    // Extensions (Maximum Compatibility)
    implementation(project(":extensions:manager"))
    implementation(project(":extensions:repository"))
    implementation(project(":extensions:compatibility"))
    implementation(project(":extensions:installer"))
    implementation(project(":extensions:permissions"))

    // Features
    implementation(project(":features:home"))
    implementation(project(":features:settings"))
    implementation(project(":features:private-mode"))
    implementation(project(":features:reading-mode"))
    implementation(project(":features:customization"))

    // Design System
    implementation(project(":design-system:theme"))
    implementation(project(":design-system:components"))
    implementation(project(":design-system:icons"))

    // Security-pinned Guava (mitigates CVE-2026-102554)
    constraints {
        implementation(libs.guava.android) {
            because("Fixes CVE-2026-102554 in transitive Guava dependency")
        }
    }

    // AndroidX & Compose
    implementation(libs.androidx.core.ktx)
    implementation("androidx.webkit:webkit:1.13.0")
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
