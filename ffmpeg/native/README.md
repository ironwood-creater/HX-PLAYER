# FFmpeg audio decoder (native libraries)

MC Player uses [FFmpeg](https://ffmpeg.org) to play audio formats that many
phones can't decode by themselves: **AC3 (Dolby Digital), E-AC3 (Dolby Digital
Plus), DTS / DTS-HD, Dolby TrueHD**, plus fallbacks for MP3, AAC, FLAC, ALAC,
Vorbis, Opus, AMR and G.711.

The phone's own decoders are always tried first. FFmpeg is only used when the
phone can't play a sound track itself.

## What's here

| File | What it is | License |
|---|---|---|
| `../src/main/jniLibs/<abi>/libavcodec.so`, `libavutil.so`, `libswresample.so` | FFmpeg **7.1.6**, built from the unmodified source | LGPL 2.1 or later |
| `../src/main/jniLibs/<abi>/libffmpegJNI.so` | Media3's bridge between Java and FFmpeg (`ffmpeg_jni.cc`) | Apache 2.0 |
| `../src/main/java/androidx/media3/decoder/ffmpeg/` | Media3's `FfmpegAudioRenderer` (from androidx/media 1.11.1, unchanged) | Apache 2.0 |
| `build.sh` | Rebuilds all the `.so` files above | |
| `CMakeLists.txt`, `ffmpeg_jni.cc` | Sources for `libffmpegJNI.so` | Apache 2.0 |
| `COPYING.LGPLv2.1` | The FFmpeg license | |
| `LICENSE-media3-Apache-2.0.txt` | The Media3 license | |

`<abi>` is the phone CPU type: `arm64-v8a` (almost all phones today),
`armeabi-v7a` (older phones), `x86_64` and `x86` (emulators, Chromebooks).

## FFmpeg build details (for the LGPL)

- **Version:** FFmpeg `n7.1.6`, source: <https://github.com/FFmpeg/FFmpeg/tree/n7.1.6>
  (also <https://ffmpeg.org/releases/ffmpeg-7.1.6.tar.xz>). No changes were made to it.
- **License check:** FFmpeg's own `configure` reports *"License: LGPL version 2.1 or later"*.
  `--enable-gpl` and `--enable-nonfree` are **not** used.
- **Linking:** FFmpeg is built as separate shared libraries, so it can be
  replaced without touching the rest of the app.
- **Configure options:** see `COMMON_OPTIONS` and the per-ABI options in
  `build.sh`. The enabled decoders are:
  `ac3 eac3 dca truehd mlp alac flac mp3 aac vorbis opus amrnb amrwb pcm_mulaw pcm_alaw`.
- **Toolchain:** Android NDK r28c (28.2.13676358), minSdk 24, 16 KB page
  alignment (`-Wl,-z,max-page-size=16384`), as Google Play requires.

The app shows the FFmpeg notice and the full LGPL text under
**⋮ menu > About MC Player > Open-source licenses**.

> **When you publish the app**, also make the FFmpeg source available from the
> same place you distribute the app (for example, attach
> `ffmpeg-7.1.6.tar.xz` to a GitHub release of this project). That's the
> simplest way to meet the LGPL's "give people the source" rule.

## Rebuilding

You don't need to. The finished libraries are already in
`../src/main/jniLibs`, so the app builds without the Android NDK.

Rebuild only to change the FFmpeg version or the decoder list:

1. Install the NDK: Android Studio > **Tools > SDK Manager > SDK Tools** tab >
   tick **NDK (Side by side)** > **OK**.
2. In a terminal (Linux or macOS), from the project folder, run:

   ```bash
   ANDROID_NDK_HOME="$HOME/Android/Sdk/ndk/28.2.13676358" ffmpeg/native/build.sh
   ```

   (Your NDK path may differ: SDK Manager shows it at the top.)
3. The script downloads FFmpeg, builds it for all 4 CPU types (a few minutes),
   and replaces the files in `ffmpeg/src/main/jniLibs`.

## About patents

Dolby (AC3, E-AC3, TrueHD) and DTS formats may be covered by patents in some
countries. Many video players ship FFmpeg decoders for them, but if you plan a
large commercial release, it is worth checking the rules for your country.
