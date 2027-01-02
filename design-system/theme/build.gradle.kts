plugins {
    id("wuvilo.android.library")
    id("wuvilo.android.compose")
}

android {
    namespace = "com.wuvilo.design.theme"
}

dependencies {
    implementation(project(":core:model"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
}
