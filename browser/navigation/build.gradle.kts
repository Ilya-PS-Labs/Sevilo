plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.browser.navigation"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:browser-engine"))
    implementation(project(":core:browser-state"))
    implementation(libs.kotlinx.coroutines.core)
}
