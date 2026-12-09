#!/usr/bin/env bash
#
# Rebuilds the native (C) libraries that let MC Player play AC3, E-AC3, DTS and
# other audio formats that many phones can't decode by themselves.
#
# For each phone CPU type ("ABI") it builds:
#   libavutil.so, libswresample.so, libavcodec.so  <- FFmpeg itself (LGPL 2.1, unmodified source)
#   libffmpegJNI.so                                 <- Media3's small Java <-> FFmpeg bridge (Apache 2.0)
# and copies them into ffmpeg/src/main/jniLibs/<abi>/, where Gradle picks them up.
#
# The finished .so files are already committed, so you only need this script if
# you want to change the FFmpeg version or the list of decoders. FFmpeg is kept
# as separate shared libraries (not baked into one file) so that, as the LGPL
# asks, anyone can rebuild FFmpeg from source with this script and swap them.
#
# Usage (Linux or macOS):
#   ANDROID_NDK_HOME=/path/to/android-ndk ffmpeg/native/build.sh
#
# Needs: Android NDK r28 or newer, bash, make, cmake 3.21+, git (to download
# FFmpeg), and about 2 GB of free disk space.
# Optional: FFMPEG_SRC=/path/to/ffmpeg-source to use a source folder you already have.

set -euo pipefail

# ---- Settings -----------------------------------------------------------------

# FFmpeg release tag. If you change it, also update README.md in this folder and
# the version shown on the app's About screen (strings.xml: ffmpeg_version).
FFMPEG_VERSION="n7.1.6"

# Must match minSdk in app/build.gradle.kts.
MIN_SDK=24

ABIS=(arm64-v8a armeabi-v7a x86_64 x86)

# Audio decoders to include. Names are FFmpeg decoder names; Media3's
# FfmpegLibrary.getCodecName() lists which names it asks for.
DECODERS=(
  ac3 eac3            # Dolby Digital, Dolby Digital Plus
  dca                 # DTS, DTS-HD
  truehd mlp          # Dolby TrueHD, Meridian Lossless Packing
  alac flac           # Apple Lossless, FLAC
  mp3 aac             # MP3 (also MP1/MP2), AAC
  vorbis opus         # Ogg Vorbis, Opus
  amrnb amrwb         # AMR (old phone recordings)
  pcm_mulaw pcm_alaw  # G.711 telephone audio
)

# ---- Paths and checks ---------------------------------------------------------

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODULE="$(dirname "$HERE")"
OUT="$MODULE/src/main/jniLibs"
WORK="${WORK_DIR:-$MODULE/build/ffmpeg-native}"
JOBS="$(nproc 2>/dev/null || sysctl -n hw.ncpu 2>/dev/null || echo 4)"

NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -z "$NDK" || ! -d "$NDK/toolchains/llvm" ]]; then
  echo "Please set ANDROID_NDK_HOME to your Android NDK folder (r28 or newer)." >&2
  exit 1
fi
case "$(uname -s)" in
  Linux) HOST_TAG=linux-x86_64 ;;
  Darwin) HOST_TAG=darwin-x86_64 ;;
  *) echo "Unsupported build computer: $(uname -s). Use Linux or macOS." >&2; exit 1 ;;
esac
TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/$HOST_TAG/bin"

SRC="${FFMPEG_SRC:-$WORK/ffmpeg-$FFMPEG_VERSION}"
if [[ ! -f "$SRC/configure" ]]; then
  echo "Downloading FFmpeg $FFMPEG_VERSION ..."
  mkdir -p "$WORK"
  git clone --depth 1 --branch "$FFMPEG_VERSION" https://github.com/FFmpeg/FFmpeg "$SRC"
fi

# ---- Options shared by every ABI -------------------------------------------------

COMMON_OPTIONS=(
  --target-os=android
  --enable-shared --disable-static  # separate .so files (see top of file)
  --enable-pic
  --disable-doc --disable-programs
  --disable-everything              # start from nothing, then enable only what we need
  --disable-avdevice --disable-avformat --disable-swscale --disable-avfilter
  --enable-swresample               # converts decoded audio to the format Android wants
  --disable-v4l2-m2m --disable-vulkan --disable-mediacodec --disable-jni
  --disable-debug
  --nm="$TOOLCHAIN/llvm-nm"
  --ar="$TOOLCHAIN/llvm-ar"
  --ranlib="$TOOLCHAIN/llvm-ranlib"
  --strip="$TOOLCHAIN/llvm-strip"
)
# Note: no --enable-gpl and no --enable-nonfree, so the result stays LGPL.
for decoder in "${DECODERS[@]}"; do
  COMMON_OPTIONS+=("--enable-decoder=$decoder")
done

# Google Play requires 64-bit native code to support 16 KB memory pages.
PAGE_SIZE_FLAG="-Wl,-z,max-page-size=16384"

# ---- Build -----------------------------------------------------------------------

build_abi() {
  local abi="$1"
  local build="$WORK/$abi/build"
  local prefix="$WORK/$abi/install"
  local -a abi_options

  case "$abi" in
    armeabi-v7a)
      abi_options=(--arch=arm --cpu=armv7-a
        --cross-prefix="$TOOLCHAIN/armv7a-linux-androideabi$MIN_SDK-"
        --extra-cflags="-march=armv7-a -mfloat-abi=softfp"
        --extra-ldflags="-Wl,--fix-cortex-a8 $PAGE_SIZE_FLAG") ;;
    arm64-v8a)
      abi_options=(--arch=aarch64 --cpu=armv8-a
        --cross-prefix="$TOOLCHAIN/aarch64-linux-android$MIN_SDK-"
        --extra-ldflags="$PAGE_SIZE_FLAG") ;;
    x86)
      abi_options=(--arch=x86 --cpu=i686 --disable-asm
        --cross-prefix="$TOOLCHAIN/i686-linux-android$MIN_SDK-"
        --extra-ldflags="$PAGE_SIZE_FLAG") ;;
    x86_64)
      abi_options=(--arch=x86_64 --cpu=x86-64 --disable-asm
        --cross-prefix="$TOOLCHAIN/x86_64-linux-android$MIN_SDK-"
        --extra-ldflags="$PAGE_SIZE_FLAG") ;;
    *) echo "Unknown ABI $abi" >&2; exit 1 ;;
  esac

  echo "==== FFmpeg for $abi ===="
  rm -rf "$build" "$prefix"
  mkdir -p "$build"
  # FFmpeg supports building outside its source folder, so each ABI gets a
  # clean folder of its own and the source stays untouched.
  (cd "$build" && "$SRC/configure" --prefix="$prefix" "${abi_options[@]}" "${COMMON_OPTIONS[@]}" \
      > configure.log)
  grep -q "^License: LGPL version 2.1 or later" "$build/configure.log" || {
    echo "FFmpeg configure did not report an LGPL license; stopping." >&2; exit 1; }
  make -C "$build" -j"$JOBS" > "$build/make.log"
  make -C "$build" install-libs install-headers > /dev/null

  echo "==== libffmpegJNI for $abi ===="
  cmake -S "$HERE" -B "$WORK/$abi/jni" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" \
    -DANDROID_PLATFORM="android-$MIN_SDK" \
    -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON \
    -DCMAKE_BUILD_TYPE=Release \
    -DFFMPEG_PREFIX="$prefix" > "$WORK/$abi/cmake.log"
  cmake --build "$WORK/$abi/jni" -j"$JOBS" > "$WORK/$abi/cmake-build.log"

  mkdir -p "$OUT/$abi"
  rm -f "$OUT/$abi"/*.so
  cp "$prefix/lib/libavutil.so" "$prefix/lib/libswresample.so" "$prefix/lib/libavcodec.so" \
     "$WORK/$abi/jni/libffmpegJNI.so" "$OUT/$abi/"
  "$TOOLCHAIN/llvm-strip" --strip-unneeded "$OUT/$abi"/*.so
  echo "Done: $OUT/$abi"
}

for abi in "${ABIS[@]}"; do
  build_abi "$abi"
done

echo
echo "All done. FFmpeg $FFMPEG_VERSION libraries are in $OUT"
ls -l "$OUT"/*/
