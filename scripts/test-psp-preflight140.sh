#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
if command -v javac >/dev/null 2>&1; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
src=app/src/main/java/com/mxlfall/forjaemulador
"${compiler[@]}" -encoding UTF-8 -d "$work" "$src"/Psp{Image,Storage,Launch}140.java scripts/Psp{Image,Storage,Launch}140Test.java
for suite in Image Storage Launch; do java -cp "$work" "com.mxlfall.forjaemulador.Psp${suite}140Test"; done
python3 scripts/test-retro-control-contract133.py
