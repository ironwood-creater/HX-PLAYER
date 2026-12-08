# HX Player

A fast, offline video player for Android phones and tablets.
Built with Kotlin, Jetpack Compose (Material 3) and Media3 ExoPlayer.

| | |
|---|---|
| Package name | `com.hxplayer.app` |
| Minimum Android | 7.0 (API 24) |
| Target Android | 16 (API 36), the level Google Play requires |
| Brand color | Electric Violet `#7C5CFF` → pink `#FF4FD8` |

## Build phases

| Phase | What it adds | Status |
|---|---|---|
| 1 | Project setup, logo, permission screen, video library (folders, list/grid, sort, search) | ✅ Done |
| 2 | Basic player (ExoPlayer + FFmpeg audio decoder) | ⏳ Next |
| 3 | Gestures and player controls | |
| 4 | Subtitles and audio tracks | |
| 5 | Resume playback, picture-in-picture, background play | |
| 6 | Network streams and settings | |
| 7 | Polish, testing, privacy policy, signed release | |

## How the code is organised

```
app/src/main/java/com/hxplayer/app/
├── HxApplication.kt          Starts once when the app opens
├── MainActivity.kt           The screen behind the launcher icon
├── di/AppContainer.kt        Builds shared objects (repositories, settings)
├── data/
│   ├── model/Video.kt        What a "video" and a "folder" are
│   ├── media/                Reads videos from Android's MediaStore
│   ├── library/              Sorting, grouping into folders, search
│   ├── prefs/                Saved user choices (DataStore)
│   └── thumbnail/            Makes video thumbnails for the image loader (Coil)
├── ui/
│   ├── theme/                Colors, text styles, shapes
│   ├── permission/           "Allow access" explanation screen
│   ├── library/              Home, folder and search screens + their ViewModel
│   └── HxApp.kt              Navigation between screens
└── util/Formatters.kt        "1:02:03", "1080p" labels
```

Text shown to users is in `app/src/main/res/values/strings.xml`, ready for translation.
The logo master file is `branding/hx-logo.svg`; the Play Store icon is `branding/play-store-icon-512.png`.

## Useful commands

Run these in Android Studio's **Terminal** tab (bottom of the window), inside the project folder.
On Windows, type `gradlew` instead of `./gradlew`.

Unit tests (sorting, search, formatting):

```bash
./gradlew testDebugUnitTest
```

Check code for common Android mistakes:

```bash
./gradlew lintDebug
```

Build an installable debug app (`app/build/outputs/apk/debug/app-debug.apk`):

```bash
./gradlew assembleDebug
```
