plugins {
    id("wuvilo.android.library")
    id("wuvilo.android.compose")
}

android {
    namespace = "com.wuvilo.design.components"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":design-system:theme"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.animation)
}
