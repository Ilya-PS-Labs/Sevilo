plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.features.readingmode"
}

dependencies {
    implementation(project(":core:model"))
}
