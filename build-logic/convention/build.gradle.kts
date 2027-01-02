plugins {
    `kotlin-dsl`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    compileOnly("com.android.tools.build:gradle:${libs.versions.agp.get()}")
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
}

gradlePlugin {
    plugins {
        register("wuviloAndroidLibrary") {
            id = "wuvilo.android.library"
            implementationClass = "WuviloAndroidLibraryConventionPlugin"
        }
        register("wuviloAndroidCompose") {
            id = "wuvilo.android.compose"
            implementationClass = "WuviloAndroidComposeConventionPlugin"
        }
    }
}
