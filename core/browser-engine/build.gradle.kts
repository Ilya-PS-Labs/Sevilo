plugins {
    id("wuvilo.android.library")
}

android {
    namespace = "com.wuvilo.core.browser.engine"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:security"))
    implementation(project(":core:browser-state"))

    // Official unmodified Mozilla GeckoView & Android Components
    api(libs.geckoview)
    implementation(libs.mozilla.browser.engine.gecko)
    implementation(libs.mozilla.concept.engine)
    implementation(libs.mozilla.browser.errorpages)

    // Pin Guava to mitigate CVE-2026-102554
    constraints {
        implementation(libs.guava.android) {
            because("Fixes CVE-2026-102554 in transitive Guava dependency")
        }
    }

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
}
