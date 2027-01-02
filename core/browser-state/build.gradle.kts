plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.core.browser.state"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.mozilla.browser.state)
    implementation(libs.mozilla.session.storage)
    implementation(libs.kotlinx.coroutines.core)
}
