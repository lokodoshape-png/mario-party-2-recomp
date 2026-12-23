#!/usr/bin/env bash
# Writes android/patches/<name>.patch from what lib/'s checkouts have over N64Recomp-browser's patches: run it after
# changing one of them for Android. The base is a copy of each at its commit with those patches applied.
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
for path in rt64 rt64/src/contrib/plume N64ModernRuntime RecompFrontend; do
    name="$(basename "$path")"
    dir="lib/$path"
    git -C "$dir" worktree add -q --detach "$tmp/$name" HEAD
    git -C "$tmp/$name" apply --whitespace=nowarn "$PWD/lib/N64Recomp-browser/patches/$name.patch"
    git -C "$tmp/$name" add -A
    base="$(git -C "$tmp/$name" write-tree)"
    index="$tmp/$name.index"
    cp "$(git -C "$dir" rev-parse --path-format=absolute --git-path index)" "$index"
    GIT_INDEX_FILE="$index" git -C "$dir" add -A
    tree="$(GIT_INDEX_FILE="$index" git -C "$dir" write-tree)"
    git -C "$dir" diff --binary --ignore-submodules=all "$base" "$tree" > "android/patches/$name.patch"
    git -C "$dir" worktree remove --force "$tmp/$name"
done
