plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.browser.toolbar"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.core)
}
