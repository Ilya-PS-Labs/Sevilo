plugins {
    id("wuvilo.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.wuvilo.core.datastore"
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
}
