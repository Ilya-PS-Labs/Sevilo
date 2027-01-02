plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.features.customization"
}

dependencies {
    implementation(project(":core:model"))
}
