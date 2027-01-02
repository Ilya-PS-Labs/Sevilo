plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.browser.tabs"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:browser-state"))
    implementation(project(":core:browser-engine"))
    implementation(libs.kotlinx.coroutines.core)
}
