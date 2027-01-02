plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.core.common"
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
}
