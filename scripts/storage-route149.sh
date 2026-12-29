#!/usr/bin/env bash
# Real API 33 update from the archived 1.1.9 build, not a freshly
# manufactured working tree. All files below are disposable CI fixtures.
set -Eeuo pipefail
[[ "$GITHUB_ACTIONS" == true ]]
sdk="$ANDROID_HOME"
manager="$sdk/cmdline-tools/latest/bin/avdmanager"
if [[ ! -x "$manager" ]]; then manager="$(find "$sdk/cmdline-tools" -type f -path '*/bin/avdmanager' | sort -V | tail -n 1)"; fi
export ANDROID_USER_HOME="$RUNNER_TEMP/forja-android-user"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
unset ANDROID_SDK_HOME
printf 'no\n' | "$manager" create avd --force --name forja33 --package "system-images;android-33;google_apis;x86_64" --path "$ANDROID_AVD_HOME/forja33.avd"
adb="$sdk/platform-tools/adb"
"$adb" start-server
export ANDROID_SERIAL=emulator-5556
"$sdk/emulator/emulator" -avd forja33 -port 5556 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -no-metrics -memory 3072 >"$RUNNER_TEMP/forja-emulator33.log" 2>&1 &
pid=$!
trap 'code=$?; if ((code)); then "$adb" logcat -b crash -d -v threadtime || true; "$adb" logcat -d -v threadtime | tail -n 450 || true; fi; kill "$pid" 2>/dev/null || true; tail -n 80 "$RUNNER_TEMP/forja-emulator33.log"' EXIT
deadline=$((SECONDS+360))
until [[ "$(timeout 8 "$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; do
  kill -0 "$pid"
  (( SECONDS < deadline ))
  sleep 3
done
"$adb" shell input keyevent 82
pkg=com.mxlfall.forjaemulador
old="$RUNNER_TEMP/forja-upgrade-119/app/build/outputs/apk/debug/Forja-v1.1.9-debug-UNIVERSAL.apk"
test -s "$old"
"$adb" install -t "$old"
"$adb" shell dumpsys package "$pkg" | tr -d '\r' > "$RUNNER_TEMP/forja-version33-old.txt"
grep -F 'versionName=1.1.9' "$RUNNER_TEMP/forja-version33-old.txt"
"$adb" shell appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow
"$adb" shell run-as "$pkg" mkdir -p shared_prefs files
printf '%s' '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><string name="forjaTree">content://com.android.externalstorage.documents/tree/primary%3ADocuments</string><string name="forjaRootId">primary:Documents/.Forja</string></map>' | "$adb" shell -T run-as "$pkg" tee shared_prefs/MainActivity.xml >/dev/null
printf 'before-update' | "$adb" shell -T run-as "$pkg" tee files/forja-storage149-marker >/dev/null
"$adb" shell mkdir -p /sdcard/.Forja
"$adb" shell 'printf external-original > /sdcard/.Forja/storage149-original'
"$adb" install -r -t "$FORJA_DEBUG_APK"
"$adb" install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
"$adb" shell appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow
"$adb" logcat -c
timeout 420 "$adb" shell am instrument -w -r -e storageRoute149 true "$pkg.test/$pkg.Block7Instrumentation" | tee "$RUNNER_TEMP/forja-storage149.txt"
python3 scripts/check-instrumentation141.py "$RUNNER_TEMP/forja-storage149.txt" forja_block7 storage-route-149
"$adb" shell am force-stop "$pkg"
"$adb" shell input keyevent 82
"$adb" shell settings put system user_rotation 0
"$adb" shell settings put system accelerometer_rotation 0
"$adb" shell am start -W -n "$pkg/.RuntimeSmokeActivity"
deadline=$((SECONDS+320))
result=""
while (( SECONDS < deadline )); do
  result="$("$adb" shell run-as "$pkg" cat files/runtime-smoke-result.txt 2>/dev/null | tr -d '\r' || true)"
  if [[ "$result" == PASS* || "$result" == FAIL* ]]; then break; fi
  sleep 1
done
printf '%s\n' "$result" | tee "$RUNNER_TEMP/forja-runtime-smoke33.txt"
[[ "$result" == PASS* ]]
