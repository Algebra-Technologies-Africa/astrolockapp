pluginManagement {
    repositories {
        gradlePluginPortal() // For Kotlin & other Gradle plugins
        google()             // For Android Gradle Plugin
        mavenCentral()       // For any dependencies
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "PrepaidLockApp"
include(":app")
