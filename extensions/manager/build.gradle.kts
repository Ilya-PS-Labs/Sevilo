plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.extensions.manager"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:browser-engine"))
    implementation(project(":extensions:compatibility"))
    implementation(project(":extensions:installer"))
    implementation(project(":extensions:permissions"))
    implementation(project(":extensions:repository"))
    implementation(libs.geckoview)
    implementation(libs.kotlinx.coroutines.core)
}
