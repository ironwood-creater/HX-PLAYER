// =============================================================================
// MC Player - app module build file
// -----------------------------------------------------------------------------
// This file says HOW to build the app: its ID, which Android versions it
// supports, and which libraries it uses.
// =============================================================================

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)        // Jetpack Compose compiler
    alias(libs.plugins.kotlin.serialization)  // Used for type-safe navigation routes
    alias(libs.plugins.roborazzi)             // Screenshot tests (see app/src/test/.../ScreenshotTest.kt)
}

// -----------------------------------------------------------------------------
// AdMob ad IDs
// -----------------------------------------------------------------------------
// Debug builds ALWAYS use Google's official test ads, so you can never get
// your AdMob account in trouble by tapping your own ads while testing.
//
// For the Play Store build, put your real IDs in the file
//   ~/.gradle/gradle.properties   (on your computer, NOT in this project)
// like this:
//   mc.admob.appId=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
//   mc.admob.bannerId=ca-app-pub-XXXXXXXXXXXXXXXX/1111111111
//   mc.admob.nativeId=ca-app-pub-XXXXXXXXXXXXXXXX/2222222222
//   mc.admob.interstitialId=ca-app-pub-XXXXXXXXXXXXXXXX/3333333333
// If they are missing, the release build falls back to test ads (and warns you).
// -----------------------------------------------------------------------------
object TestAds {
    const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val BANNER = "ca-app-pub-3940256099942544/9214589741"
    const val NATIVE = "ca-app-pub-3940256099942544/2247696110"
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
}

/** Reads one real ad ID from gradle.properties, or returns null if it's not set. */
fun realAdmobId(key: String): String? =
    providers.gradleProperty("mc.admob.$key").orNull?.takeIf { it.isNotBlank() }

val missingAdmobIds = listOf("appId", "bannerId", "nativeId", "interstitialId").filter { realAdmobId(it) == null }
val buildingRelease = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
if (buildingRelease && missingAdmobIds.isNotEmpty()) {
    logger.warn("MC Player: ${missingAdmobIds.joinToString()} not set, so this release build shows Google TEST ads.")
}

fun admobId(key: String, testId: String): String = realAdmobId(key) ?: testId

android {
    // The Kotlin package where the code lives.
    namespace = "com.mcplayer.app"

    // Which Android SDK we compile against (the newest one available: Android 17, QPR2).
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // The app's permanent ID on Google Play. NEVER change this after publishing.
        applicationId = "com.mcplayer.app"

        // Android 7.0 (API 24): the oldest version MC Player runs on.
        minSdk = 24

        // Android 16 (API 36): the level Google Play currently requires.
        // (Lint suggests 37; we follow Play's requirement and move up when Play does.)
        targetSdk = 36

        // versionCode must go up by 1 for every upload to Google Play.
        versionCode = 1
        // versionName is what users see ("Version 0.1.0").
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // Real ad IDs (see the top of this file).
            manifestPlaceholders["admobAppId"] = admobId("appId", TestAds.APP_ID)
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${admobId("bannerId", TestAds.BANNER)}\"")
            buildConfigField("String", "ADMOB_NATIVE_ID", "\"${admobId("nativeId", TestAds.NATIVE)}\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${admobId("interstitialId", TestAds.INTERSTITIAL)}\"")

            // Shrinks and optimizes the code for the Play Store build.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            // Lets a debug build sit next to the Play Store version on one phone.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"

            // Google's test ads only.
            manifestPlaceholders["admobAppId"] = TestAds.APP_ID
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${TestAds.BANNER}\"")
            buildConfigField("String", "ADMOB_NATIVE_ID", "\"${TestAds.NATIVE}\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${TestAds.INTERSTITIAL}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true // creates BuildConfig.ADMOB_... (the ad IDs above)
    }

    testOptions {
        // Lets the screenshot tests use the app's real strings, colors and icons.
        unitTests.isIncludeAndroidResources = true
        // Optional: FFmpeg built for this computer, so FfmpegAudioDecodingTest can
        // really decode AC3 / DTS. Without it that test is skipped.
        // (Made by ffmpeg/native/build_host_test_libs.sh.)
        val ffmpegHostLibs = rootProject.file("ffmpeg/build/host-test-libs").absolutePath
        unitTests.all { it.systemProperty("java.library.path", ffmpegHostLibs) }
    }

    lint {
        // We target the API level Google Play requires, not the very newest one (see targetSdk).
        disable += "OldTargetApi"
    }

    androidResources {
        // Creates the language list Android 13+ shows under
        // Settings > Apps > MC Player > Language, once more translations are added.
        generateLocaleConfig = true
    }
}

dependencies {
    // Core Android + Compose
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Screens, ViewModels and navigation
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.core)

    // Saved user choices (sort order, list/grid view...)
    implementation(libs.androidx.datastore.preferences)

    // Thumbnails and photos
    implementation(libs.coil.compose)

    // Video player: ExoPlayer, its video surface (PlayerView), and the FFmpeg
    // audio decoder for AC3 / E-AC3 / DTS (the "ffmpeg" module in this project)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(project(":ffmpeg"))

    // Ads (AdMob) and the privacy/consent form required in Europe and the UK
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)

    // Unit tests and screenshot tests (run on your computer, no phone needed)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.media3.test.utils)
    testImplementation(libs.androidx.media3.test.utils.robolectric)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
