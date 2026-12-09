// Top-level build file. Plugins are declared here with "apply false" so every
// module uses the same versions; each module then applies what it needs.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // Kotlin is built into the Android Gradle Plugin 9+. Declaring the Kotlin
    // plugin here only pins the Kotlin compiler version to the one in libs.versions.toml.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
}
