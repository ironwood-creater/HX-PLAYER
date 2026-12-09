#!/usr/bin/env bash
#
# OPTIONAL, for developers: builds the same FFmpeg decoders for your computer
# (Linux or macOS) so the unit tests can really decode AC3, E-AC3, DTS and
# TrueHD without a phone (see app/src/test/.../FfmpegAudioDecodingTest.kt).
#
# Without these libraries those tests are simply skipped. The app itself never
# uses them: phones use the libraries made by build.sh.
#
# Usage:  ffmpeg/native/build_host_test_libs.sh
# Needs: a C/C++ compiler, make, a JDK (JAVA_HOME), git. Output: ffmpeg/build/host-test-libs/

set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODULE="$(dirname "$HERE")"
WORK="${WORK_DIR:-$MODULE/build/ffmpeg-native}"
OUT="$MODULE/build/host-test-libs"
JOBS="$(nproc 2>/dev/null || sysctl -n hw.ncpu 2>/dev/null || echo 4)"

# Same version and decoders as build.sh.
FFMPEG_VERSION="$(sed -n 's/^FFMPEG_VERSION="\(.*\)".*/\1/p' "$HERE/build.sh")"
DECODERS=(ac3 eac3 dca truehd mlp alac flac mp3 aac vorbis opus amrnb amrwb pcm_mulaw pcm_alaw)

SRC="${FFMPEG_SRC:-$WORK/ffmpeg-$FFMPEG_VERSION}"
if [[ ! -f "$SRC/configure" ]]; then
  mkdir -p "$WORK"
  git clone --depth 1 --branch "$FFMPEG_VERSION" https://github.com/FFmpeg/FFmpeg "$SRC"
fi
JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
case "$(uname -s)" in
  Linux) JNI_OS=linux; RPATH='-Wl,-rpath,$ORIGIN'; EXT=so ;;
  Darwin) JNI_OS=darwin; RPATH='-Wl,-rpath,@loader_path'; EXT=dylib ;;
  *) echo "Use Linux or macOS." >&2; exit 1 ;;
esac

options=(--enable-shared --disable-static --enable-pic --disable-doc --disable-programs
  --disable-everything --disable-avdevice --disable-avformat --disable-swscale
  --disable-avfilter --enable-swresample --disable-autodetect --enable-pthreads)
for decoder in "${DECODERS[@]}"; do options+=("--enable-decoder=$decoder"); done

build="$WORK/host/build"
prefix="$WORK/host/install"
rm -rf "$build" "$prefix" "$OUT"
mkdir -p "$build" "$OUT/stub/android"
echo "==== FFmpeg $FFMPEG_VERSION for this computer ===="
(cd "$build" && "$SRC/configure" --prefix="$prefix" "${options[@]}" > configure.log)
make -C "$build" -j"$JOBS" > "$build/make.log"
make -C "$build" install-libs install-headers > /dev/null

# ffmpeg_jni.cc logs through Android's <android/log.h>; on a computer we print to stderr instead.
cat > "$OUT/stub/android/log.h" <<'EOF'
#pragma once
#include <stdarg.h>
#include <stdio.h>
#define ANDROID_LOG_DEBUG 3
#define ANDROID_LOG_ERROR 6
static inline int __android_log_print(int, const char* tag, const char* fmt, ...) {
  va_list args;
  va_start(args, fmt);
  fprintf(stderr, "%s: ", tag);
  vfprintf(stderr, fmt, args);
  fputc('\n', stderr);
  va_end(args);
  return 0;
}
EOF

echo "==== libffmpegJNI for this computer ===="
c++ -std=c++11 -O2 -fPIC -shared -o "$OUT/libffmpegJNI.$EXT" "$HERE/ffmpeg_jni.cc" \
  -I"$OUT/stub" -I"$prefix/include" -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/$JNI_OS" \
  -L"$prefix/lib" -lavcodec -lswresample -lavutil "$RPATH"
cp -P "$prefix"/lib/libavcodec.*"$EXT"* "$prefix"/lib/libavutil.*"$EXT"* "$prefix"/lib/libswresample.*"$EXT"* "$OUT/" 2>/dev/null \
  || cp -P "$prefix"/lib/lib{avcodec,avutil,swresample}*."$EXT"* "$OUT/"
rm -rf "$OUT/stub"
echo "Done: $OUT"
ls -l "$OUT"
