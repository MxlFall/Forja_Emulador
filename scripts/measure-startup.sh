#!/usr/bin/env bash
# Only for the disposable API 29 CI emulator, before instrumentation or game startup.
set -euo pipefail
adb="$ANDROID_HOME/platform-tools/adb"
pkg=com.mxlfall.forjaemulador
snapshot() {
  echo "$1 (KiB, private data only)"
  "$adb" shell run-as "$pkg" du -k . | tr -d '\r' | awk -F/ 'NF<=2' | sort -nr
  # Use the Android accounting API as well. App bytes include compiled code
  # outside the private data directory. No usage access permission needed.
  timeout 45 "$adb" shell am instrument -w -r -e storageOnly true \
    "$pkg.test/$pkg.Block7Instrumentation" | tr -d '\r' | grep '^INSTRUMENTATION_RESULT: storage_bytes='
  "$adb" shell am force-stop "$pkg"
}
snapshot installed
for launch in first second; do
  "$adb" shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
  "$adb" shell am start -W -n "$pkg/.MainActivity"
  sleep 6
  "$adb" shell pidof "$pkg" >/dev/null
  "$adb" shell dumpsys activity activities | grep -E 'mResumedActivity.*com.mxlfall.forjaemulador/.*MainActivity'
  snapshot "$launch"
done
