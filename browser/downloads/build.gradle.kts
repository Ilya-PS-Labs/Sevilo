plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.browser.downloads"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(libs.kotlinx.coroutines.core)
}
