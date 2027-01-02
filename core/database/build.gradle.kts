plugins {
    id("wuvilo.android.library")
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.wuvilo.core.database"
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.core)
}
