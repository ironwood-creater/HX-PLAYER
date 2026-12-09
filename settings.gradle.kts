// Tells Gradle where to download plugins and libraries from.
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

rootProject.name = "MC Player"
include(":app")
// FFmpeg audio decoder (AC3, E-AC3, DTS...). See ffmpeg/native/README.md.
include(":ffmpeg")
