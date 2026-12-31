#!/bin/bash
set -eu
cd "$(dirname "$0")/../.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
t=runtime/retro
if [[ -z "${FORJA_HOST_LIBS:-}" ]]; then
    python3 "$t/build.py" "$out" --sources "$out/sources" --host
    FORJA_HOST_LIBS="$out/jni/host"
fi
javac --release 17 -d "$out" "$t"/java/com/mxlfall/forja/{RetroNative,GbaBattery111}.java "$t"/tests/{CoreTest,Cartridges,CartridgeTest,Formats,N64Probe,HandheldTest}.java app/src/main/java/com/mxlfall/forjaemulador/{Cartridge105,RomCatalog108}.java app/src/main/java/com/mxlfall/forjaemulador/Classic158.java
java -cp "$out" com.mxlfall.forjaemulador.CartridgeTest
LD_LIBRARY_PATH="$FORJA_HOST_LIBS" java -cp "$out" com.mxlfall.forja.CoreTest "$out"
LD_LIBRARY_PATH="$FORJA_HOST_LIBS" java -cp "$out" com.mxlfall.forja.Formats "$out"
LD_LIBRARY_PATH="$FORJA_HOST_LIBS" java -cp "$out" com.mxlfall.forja.HandheldTest "$out"
EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=1 LD_LIBRARY_PATH="$FORJA_HOST_LIBS" java -cp "$out" com.mxlfall.forja.N64Probe "$out"
