# MC Player

A fast video player and photo viewer for Android phones and tablets.
Built with Kotlin, Jetpack Compose (Material 3) and Media3 ExoPlayer.
Free, with ads (Google AdMob).

| | |
|---|---|
| Package name | `com.mcplayer.app` |
| Minimum Android | 7.0 (API 24) |
| Target Android | 16 (API 36), the level Google Play requires |
| Brand color | Electric Violet `#7C5CFF` → pink `#FF4FD8` |

## Build phases

| Phase | What it adds | Status |
|---|---|---|
| 1 | Project setup, logo, launch screen, permission screen, library of videos **and photos** (folders, list/grid, sort, search, filters), photo viewer, ads (banner, ad cards, consent form) | ✅ Done |
| 2 | Basic player (ExoPlayer + FFmpeg audio decoder), full-screen ad after a video | ⏳ Next |
| 3 | Gestures and player controls | |
| 4 | Subtitles and audio tracks | |
| 5 | Resume playback, picture-in-picture, background play | |
| 6 | Network streams and settings | |
| 7 | Polish, testing, privacy policy, signed release | |

## How the code is organised

```
app/src/main/java/com/mcplayer/app/
├── McApplication.kt          Starts once when the app opens
├── MainActivity.kt           The screen behind the launcher icon (launch logo, consent check)
├── di/AppContainer.kt        Builds shared objects (media, settings, ads)
├── ads/                      AdMob: consent form, bottom banner, ad cards between folders
├── data/
│   ├── model/MediaItem.kt    What a video/photo ("media item") and a folder are
│   ├── media/                Reads videos and photos from Android's MediaStore
│   ├── library/              Sorting, grouping into folders, filters, search, ad positions
│   ├── prefs/                Saved user choices (DataStore)
│   └── thumbnail/            Makes thumbnails for the image loader (Coil)
├── ui/
│   ├── theme/                Colors, text styles, shapes
│   ├── permission/           "Allow access" explanation screen
│   ├── library/              Home, folder and search screens + their ViewModel
│   ├── photo/                Full-screen photo viewer (swipe, pinch/double-tap zoom)
│   └── McApp.kt              Navigation between screens
└── util/Formatters.kt        "1:02:03", "1080p", "4032 × 3024" labels
```

Text shown to users is in `app/src/main/res/values/strings.xml`, ready for translation.
Branding (in `branding/`):
- `mc-logo.svg`: the logo master file (a play button, no letters)
- `play-store-icon-512.png`: the Play Store app icon
- `play-feature-graphic-1024x500.png`: the Play Store banner ("feature graphic")
- `banner-2048x1000.png`: a large banner for websites and social media

## Ads (AdMob)

Debug builds always show Google's **test ads**, so tapping them is safe.
For the Play Store build, add your real AdMob IDs to `~/.gradle/gradle.properties`
on your computer (not inside this project), as explained at the top of `app/build.gradle.kts`.

## Useful commands

Run these in Android Studio's **Terminal** tab (bottom of the window), inside the project folder.
On Windows, type `gradlew` instead of `./gradlew`.

Unit tests (sorting, search, filters, ad positions, formatting) and screenshot checks:

```bash
./gradlew testDebugUnitTest
```

Re-draw the screenshots in `app/src/test/screenshots/` after changing a screen:

```bash
./gradlew recordRoborazziDebug
```

Check code for common Android mistakes:

```bash
./gradlew lintDebug
```

Build an installable debug app (`app/build/outputs/apk/debug/app-debug.apk`):

```bash
./gradlew assembleDebug
```
