plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.features.privatemode"
}

dependencies {
    implementation(project(":core:model"))
}
