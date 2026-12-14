#!/usr/bin/env bash
# Download the only non-Git source archive before the upstream downloader.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
UPSTREAM=$(cd "${1:?upstream directory required}" && pwd)
JNI="$UPSTREAM/app/jni"
test -f "$JNI/get_deps.sh"
test ! -e "$JNI/libiconv"
mkdir -p "$JNI/.forja-source-archives"
ARCHIVES="$JNI/.forja-source-archives"
FILE=$(python3 -c 'import json,sys;print(json.load(open(sys.argv[1]))["archives"]["libiconv"]["file"])' "$ROOT/tools/rpgm-source-lock.json")
test "$FILE" = libiconv-1.18.tar.gz
TARGET="$ARCHIVES/$FILE"
test ! -e "$TARGET"
PART="$TARGET.part"
trap 'rm -f "$PART"' EXIT
mapfile -t URLS < <(python3 -c 'import json,sys;print("\n".join(json.load(open(sys.argv[1]))["archives"]["libiconv"]["urls"]))' "$ROOT/tools/rpgm-source-lock.json")
for URL in "${URLS[@]}"; do
    if curl --proto '=https' --proto-redir '=https' -fLsS --max-time 120 --retry 2 "$URL" -o "$PART"; then
        break
    fi
    rm -f "$PART"
done
PYTHONPATH="$ROOT/tools" python3 - "$PART" <<'PY'
import json, pathlib, sys
from rpgm_source_audit import LOCK, verify_archive
spec=json.loads(LOCK.read_text())["archives"]["libiconv"]
print(verify_archive(pathlib.Path(sys.argv[1]),spec))
PY
mv "$PART" "$TARGET"
# Archive has been verified against two pinned package recipes before extraction.
tar -xzf "$TARGET" -C "$JNI" --no-same-owner --no-same-permissions
mv "$JNI/libiconv-1.18" "$JNI/libiconv"
