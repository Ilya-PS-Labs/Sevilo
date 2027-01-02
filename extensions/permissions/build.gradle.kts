plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.extensions.permissions"
}

dependencies {
    implementation(project(":core:model"))
}
