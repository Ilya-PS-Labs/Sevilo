plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.core.security"
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.security.crypto)
}
