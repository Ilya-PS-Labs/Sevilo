plugins {
    id("wuvilo.android.library")
    id("wuvilo.android.compose")
}

android {
    namespace = "com.wuvilo.features.home"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:browser-state"))
    implementation(project(":design-system:theme"))
    implementation(project(":design-system:components"))
    implementation(project(":design-system:icons"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.animation)
}
