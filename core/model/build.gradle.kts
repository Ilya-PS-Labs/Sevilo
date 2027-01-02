plugins {
    id("wuvilo.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.wuvilo.core.model"
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}
