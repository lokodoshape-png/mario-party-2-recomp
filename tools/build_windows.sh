#!/usr/bin/env bash
# Builds the Windows program on Linux from roms/marioparty2.us.z64, and packs it: out/PartyRecomp-Windows.zip. The
# releases are tools/release.sh's, built with Microsoft's compiler; this one needs no Windows.
#
# Needs: LLVM's MinGW (github.com/mstorsjo/llvm-mingw) at LLVM_MINGW, clang with a MIPS backend, ld.lld, cmake, ninja,
# make, git and python3.
#
# What roms/ has of game_text.bin, hd.rtz, hd_pt.rtz, hd_buttons.rtz and button_icons.txt (docs/android.md, Language) goes
# in the zip's assets: made from the game, so a zip with them is for its builder's own use. The ROM never does.
#
# Usage: tools/build_windows.sh
set -euo pipefail
cd "$(dirname "$0")/.."
: "${LLVM_MINGW:=/opt/mingw}"

mkdir -p android/deps build/host out
[[ -d android/deps/freetype ]] || git -c advice.detachedHead=false clone -q --depth 1 -b VER-2-13-3 \
    https://github.com/freetype/freetype android/deps/freetype
bash tools/recompile.sh -DCMAKE_C_COMPILER=clang -DCMAKE_CXX_COMPILER=clang++
clang++ -std=c++17 -O2 lib/rt64/src/tools/file_to_c/file_to_c.cpp -o build/host/file_to_c

build=build/win
cmake -S . -B $build -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE=tools/mingw/toolchain.cmake \
    -DLLVM_MINGW="$LLVM_MINGW" -DPATCHES_C_COMPILER=clang -DPATCHES_LD=ld.lld -DRT64_FILE_TO_C="$PWD/build/host/file_to_c"
cmake --build $build

stage=out/PartyRecomp-Windows
rm -rf "$stage" "$stage.zip"
mkdir -p "$stage"
cp $build/{SDL2.dll,dxil.dll,dxcompiler.dll} recompcontrollerdb.txt recomplauncher.json LICENSE "$stage"/
"$LLVM_MINGW"/bin/llvm-strip -o "$stage/MarioParty2Recompiled.exe" $build/MarioParty2Recompiled.exe
cp -rL assets "$stage"/
for file in game_text.bin hd.rtz hd_pt.rtz hd_buttons.rtz button_icons.txt; do
    [[ ! -f roms/$file ]] || cp roms/$file "$stage/assets/$file"
done
(cd out && cmake -E tar cf PartyRecomp-Windows.zip --format=zip PartyRecomp-Windows)
echo "$stage.zip"
