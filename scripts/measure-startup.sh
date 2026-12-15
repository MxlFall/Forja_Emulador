#!/usr/bin/env bash
# Only for the disposable API 29 CI emulator, before instrumentation or game startup.
set -euo pipefail
adb="$ANDROID_HOME/platform-tools/adb"
pkg=com.mxlfall.forjaemulador
snapshot() {
  echo "$1 (KiB, private data only)"
  "$adb" shell run-as "$pkg" du -k . | tr -d '\r' | awk -F/ 'NF<=2' | sort -nr
}
snapshot installed
for launch in first second; do
  "$adb" shell am start -W -n "$pkg/.MainActivity"
  sleep 6
  "$adb" shell pidof "$pkg" >/dev/null
  snapshot "$launch"
  "$adb" shell am force-stop "$pkg"
done
