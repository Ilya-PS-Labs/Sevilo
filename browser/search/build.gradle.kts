plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.browser.search"
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.kotlinx.coroutines.core)
}
