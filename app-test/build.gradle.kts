plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.test"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:security"))
    implementation(project(":core:browser-state"))
    implementation(project(":extensions:compatibility"))
    implementation(project(":extensions:installer"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
