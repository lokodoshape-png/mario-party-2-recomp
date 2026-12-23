#!/usr/bin/env bash
# Builds the Android app (docs/android.md) from roms/marioparty2.us.z64, on Linux: the game's code and the patches
# recompiled on this machine, then the APK with Gradle, which cross-compiles the rest. Arguments go to Gradle, after
# assembleDebug.
#
# Needs: clang with a MIPS backend, ld.lld, cmake 3.22 or newer, ninja, make, git, JDK 17 or newer, gradle 8.9 or newer,
# and ANDROID_HOME with platforms;android-35, build-tools;35.0.0 and ndk;27.1.12297006.
#
# Usage: tools/build_android.sh [gradle arguments]
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?set it to the Android SDK}"

rom=roms/marioparty2.us.z64
sha=166eda1c05670d337e2c3f15a5db528ae1e5d6e3
[[ -f "$rom" ]] || { echo "Put Mario Party 2 (USA) at $rom"; exit 1; }
[[ "$(sha1sum "$rom" | cut -d' ' -f1)" == "$sha" ]] || { echo "$rom isn't Mario Party 2 (USA), big-endian (.z64)"; exit 1; }

fetch() { # <tag> <repository> <folder>
    [[ -d "$3" ]] || git -c advice.detachedHead=false clone -q --depth 1 -b "$1" "$2" "$3"
}
mkdir -p android/deps build/host
fetch release-2.32.8 https://github.com/libsdl-org/SDL android/deps/SDL
fetch VER-2-13-3 https://github.com/freetype/freetype android/deps/freetype

bash tools/recompile.sh -DCMAKE_C_COMPILER=clang -DCMAKE_CXX_COMPILER=clang++
clang++ -std=c++17 -O2 lib/rt64/src/tools/file_to_c/file_to_c.cpp -o build/host/file_to_c
make -C patches CC=clang LD=ld.lld > build/patches.log 2>&1 || { tail -20 build/patches.log; exit 1; }
mkdir -p RecompiledPatches
build/n64recomp/N64Recomp patches.toml > build/patches.log 2>&1 || { tail -20 build/patches.log; exit 1; }
build/host/file_to_c patches/patches.bin marioparty2_patches_bin RecompiledPatches/patches_bin.c RecompiledPatches/patches_bin.h

cmake="$(dirname "$(dirname "$(readlink -f "$(command -v cmake)")")")"
printf 'sdk.dir=%s\ncmake.dir=%s\n' "$ANDROID_HOME" "$cmake" > android/local.properties
gradle -p android assembleDebug "$@"
mkdir -p out
cp android/app/build/outputs/apk/debug/app-debug.apk out/MarioParty2Recompiled.apk
echo "out/MarioParty2Recompiled.apk"
