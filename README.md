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
| 2 | Basic player (ExoPlayer + FFmpeg audio decoder), full-screen ad after a video, About and licences screen | ✅ Done |
| 3 | Gestures and player controls | ⏳ Next |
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
│   ├── player/               The video player (see below)
│   ├── about/                About screen and open-source licences
│   └── McApp.kt              Navigation between screens
└── util/Formatters.kt        "1:02:03", "1080p", "4032 × 3024" labels

ffmpeg/                       Extra audio decoders (AC3, E-AC3, DTS, TrueHD…), see ffmpeg/native/README.md
```

## The video player

The player lives in `app/src/main/java/com/mcplayer/app/ui/player/`:

| File | What it does |
|---|---|
| `PlayerActivity.kt` | The full-screen player window. Also opens videos from other apps ("Open with MC Player"). |
| `PlayerScreen.kt` | What you see: play/pause, ±10 s, seek bar, title, error and notice messages. |
| `PlayerViewModel.kt` | Holds the player while the phone rotates, and turns its state into what the screen shows. |
| `PlayerSetup.kt` | Builds ExoPlayer: hardware decoders first, software decoders if they fail, FFmpeg for extra audio formats. |
| `PlaybackProblems.kt` | Turns player errors into plain messages ("This file was moved or deleted", …). |
| `PlaybackMath.kt` | Picks landscape/portrait from the video's shape; counts how long you watched. |

The full-screen ad after a video is in `ads/InterstitialAds.kt`. It only shows when you leave a video
you opened from the library, after watching it for at least 30 seconds, and at most once every 3 minutes.

### FFmpeg and its licence

The `ffmpeg/` module adds audio formats that many phones can't play by themselves
(AC3, E-AC3, DTS, TrueHD, ALAC, FLAC, MP3, AAC, Vorbis, Opus, AMR and phone-call PCM).
It contains ready-built FFmpeg 7.1.6 libraries for all four phone processor types, so you don't need to build them.

FFmpeg is used under the **LGPL 2.1** licence: it's built without any GPL or "nonfree" parts and
kept as separate `.so` files. The app's **About → Open-source licences** screen shows the licence texts.
When you publish the app, also publish the FFmpeg source code you used (see `ffmpeg/native/README.md`
for the exact steps and how to rebuild the libraries).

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

Unit tests (sorting, search, filters, ad rules, formatting, player, playing sample videos) and screenshot checks:

```bash
./gradlew testDebugUnitTest
```

The six FFmpeg audio tests are skipped unless you first build FFmpeg for your computer
(Linux or macOS only, about 5 minutes): `ffmpeg/native/build_host_test_libs.sh`.

Re-draw the screenshots in `app/src/test/screenshots/` after changing a screen:

```bash
./gradlew recordRoborazziDebug
```

Check code for common Android mistakes:

```bash
./gradlew lintDebug
```

Build an installable debug app (`app/build/outputs/apk/debug/app-debug.apk`; it contains all four processor types, so it's about 38 MB):

```bash
./gradlew assembleDebug
```
