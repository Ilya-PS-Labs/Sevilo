pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://maven.mozilla.org/maven2/")
            content {
                includeGroupByRegex("org\\.mozilla.*")
            }
        }
    }
}

rootProject.name = "Wuvilo"

// Application
include(":app")

// Core
include(":core:common")
include(":core:model")
include(":core:database")
include(":core:datastore")
include(":core:security")
include(":core:browser-state")
include(":core:browser-engine")

// Browser domain modules
include(":browser:tabs")
include(":browser:toolbar")
include(":browser:navigation")
include(":browser:search")
include(":browser:history")
include(":browser:bookmarks")
include(":browser:downloads")

// Extensions subsystem (Maximum Compatibility)
include(":extensions:manager")
include(":extensions:installer")
include(":extensions:permissions")
include(":extensions:compatibility")
include(":extensions:repository")

// Features
include(":features:home")
include(":features:settings")
include(":features:private-mode")
include(":features:reading-mode")
include(":features:customization")

// Design system
include(":design-system:theme")
include(":design-system:components")
include(":design-system:icons")

// Test suite
include(":app-test")
