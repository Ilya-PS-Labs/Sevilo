plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.extensions.compatibility"
}

dependencies {
    implementation(project(":core:model"))
}
