#!/usr/bin/env bash
# Linux, with libforja_retro.so and the cores built from classics158.json.
set -euo pipefail
export LD_LIBRARY_PATH="$(realpath "${1:?directory with libforja_*.so}"):${LD_LIBRARY_PATH:-}"
p="$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
javac --release 17 -d "$work" "$p/java/com/mxlfall/forja/RetroNative.java" "$p/tests/ClassicProbe158.java"
for id in 6 7 8 9 11 12 13 14 16 20; do
    timeout 25 java -cp "$work" com.mxlfall.forja.ClassicProbe158 "$id" "$work/game$id"
done
