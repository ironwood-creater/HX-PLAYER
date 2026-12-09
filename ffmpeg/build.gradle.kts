// =============================================================================
// MC Player - "ffmpeg" module
// -----------------------------------------------------------------------------
// Lets the player decode audio that phones often can't: AC3 (Dolby Digital),
// E-AC3 (Dolby Digital Plus), DTS, TrueHD and more.
//
// What's inside:
//  - src/main/java:    Media3's FFmpeg renderer code (Apache 2.0), copied
//                      unchanged from androidx/media release 1.11.1.
//  - src/main/jniLibs: the compiled FFmpeg libraries (LGPL 2.1) for each phone
//                      CPU type. They are ready-made, so you DON'T need the
//                      Android NDK to build the app.
//  - native/:          the script and sources to rebuild those libraries.
//                      See native/README.md.
// =============================================================================

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.mcplayer.ffmpeg"

    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 24
        // Keeps the Java names that the native code calls (applied to the app's release build).
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(libs.androidx.media3.decoder)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.annotation)
    // Annotations the Media3 code uses; needed only to compile it.
    compileOnly(libs.checker.qual)
    compileOnly(libs.kotlin.annotations.jvm)
}
