#
# Builds libffmpegJNI.so: the small bridge between Media3's Java code and FFmpeg.
#
# Based on Media3's libraries/decoder_ffmpeg/src/main/jni/CMakeLists.txt
# (Copyright 2021 The Android Open Source Project, Apache License 2.0).
# Changed for MC Player: FFmpeg is linked as separate SHARED libraries
# (libavcodec.so, libavutil.so, libswresample.so) instead of static ones, so the
# LGPL-licensed FFmpeg code stays in its own replaceable files.
#
# You normally don't run this directly: build.sh in this folder calls it.
#
cmake_minimum_required(VERSION 3.21.0 FATAL_ERROR)

set(CMAKE_CXX_STANDARD 11)

project(libffmpegJNI C CXX)

# Where build.sh installed FFmpeg for this ABI (has include/ and lib/ folders).
if(NOT FFMPEG_PREFIX)
    message(FATAL_ERROR "Pass -DFFMPEG_PREFIX=<folder with FFmpeg include/ and lib/>")
endif()

foreach(ffmpeg_lib avutil swresample avcodec)
    add_library(${ffmpeg_lib} SHARED IMPORTED)
    set_target_properties(${ffmpeg_lib} PROPERTIES
                          IMPORTED_LOCATION ${FFMPEG_PREFIX}/lib/lib${ffmpeg_lib}.so)
endforeach()

add_library(ffmpegJNI SHARED ffmpeg_jni.cc)
target_include_directories(ffmpegJNI PRIVATE ${FFMPEG_PREFIX}/include)

# Only the JNI entry points need to be visible.
set_target_properties(ffmpegJNI PROPERTIES
                      CXX_VISIBILITY_PRESET hidden
                      VISIBILITY_INLINES_HIDDEN ON)

find_library(android_log_lib log)
target_link_libraries(ffmpegJNI
                      PRIVATE swresample
                      PRIVATE avcodec
                      PRIVATE avutil
                      PRIVATE ${android_log_lib})

# Google Play requires 64-bit native code to support 16 KB memory pages.
target_link_options(ffmpegJNI PRIVATE "-Wl,-z,max-page-size=16384")
