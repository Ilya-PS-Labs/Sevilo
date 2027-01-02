plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.extensions.repository"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(libs.kotlinx.coroutines.core)
}
