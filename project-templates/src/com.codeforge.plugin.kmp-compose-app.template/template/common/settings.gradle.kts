rootProject.name = "{{projectName}}"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Aufbau wie der KMP-Assistent von Android Studio (AGP 9): gemeinsamer Code in :shared,
// je Plattform eine eigene App (:androidApp, :desktopApp, :webApp; iosApp ist ein Xcode-Projekt).
include(":shared")
include(":androidApp")
include(":desktopApp")
include(":webApp")
