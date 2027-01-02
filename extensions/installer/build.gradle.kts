plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.extensions.installer"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:security"))
}
