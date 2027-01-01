#!/usr/bin/env bash
# Each archived baseline gets a fresh, disposable API 33 emulator.
set -Eeuo pipefail
[[ "$GITHUB_ACTIONS" == true ]]
baseline="${1:-119}"
case "$baseline" in
  119) previous_version=1.1.9; port=5556 ;;
  1119) previous_version=1.1.19; port=5560 ;;
  1112) previous_version=1.1.12; port=5558 ;;
  *) echo "Baseline de atualização inválida"; exit 1 ;;
esac
old="$RUNNER_TEMP/forja-upgrade-$baseline/app/build/outputs/apk/debug/Forja-v${previous_version}-debug-UNIVERSAL.apk"
test -s "$old"
sdk="$ANDROID_HOME"
manager="$sdk/cmdline-tools/latest/bin/avdmanager"
if [[ ! -x "$manager" ]]; then manager="$(find "$sdk/cmdline-tools" -type f -path '*/bin/avdmanager' | sort -V | tail -n 1)"; fi
export ANDROID_USER_HOME="$RUNNER_TEMP/forja-android-user-$baseline"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
unset ANDROID_SDK_HOME
printf 'no\n' | "$manager" create avd --force --name forja33 --package "system-images;android-33;google_apis;x86_64" --path "$ANDROID_AVD_HOME/forja33.avd"
adb="$sdk/platform-tools/adb"
"$adb" start-server
export ANDROID_SERIAL="emulator-$port"
"$sdk/emulator/emulator" -avd forja33 -port "$port" -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -no-metrics -memory 3072 >"$RUNNER_TEMP/forja-emulator33.log" 2>&1 &
pid=$!
trap 'code=$?; if ((code)); then "$adb" logcat -b crash -d -v threadtime || true; "$adb" logcat -d -v threadtime | tail -n 450 || true; fi; kill "$pid" 2>/dev/null || true; tail -n 80 "$RUNNER_TEMP/forja-emulator33.log"' EXIT
deadline=$((SECONDS+360))
until [[ "$(timeout 8 "$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; do
  kill -0 "$pid"
  (( SECONDS < deadline ))
  sleep 3
done
[[ "$("$adb" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
"$adb" shell input keyevent 82
pkg=com.mxlfall.forjaemulador
"$adb" install -t "$old"
verify_version(){
  "$adb" shell dumpsys package "$pkg" | tr -d '\r' | sed 's/^[[:space:]]*//' | grep -Fx "versionName=$1"
}
verify_version "$previous_version"
"$adb" shell appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow
"$adb" shell run-as "$pkg" mkdir -p shared_prefs files
printf '%s' '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><string name="forjaTree">content://com.android.externalstorage.documents/tree/primary%3ADocuments</string><string name="forjaRootId">primary:Documents/.Forja</string></map>' | "$adb" shell -T run-as "$pkg" tee shared_prefs/MainActivity.xml >/dev/null
printf 'before-update' | "$adb" shell -T run-as "$pkg" tee files/forja-storage149-marker >/dev/null
if [[ "$baseline" == 1119 ]]; then
    # The original 1.1.19 instrumentation seeds Documents/.Forja. Do not
    # create another library or make the selection stale until verification.
    "$adb" shell 'test ! -e /sdcard/.Forja && test ! -e /sdcard/Documents/.Forja'
    "$adb" install -t "$RUNNER_TEMP/forja-upgrade-1119/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
    timeout 120 "$adb" shell am instrument -w -r -e reinstall112 seed "$pkg.test/$pkg.Block7Instrumentation" | tee "$RUNNER_TEMP/1119-seed.txt"
    python3 scripts/check-instrumentation141.py "$RUNNER_TEMP/1119-seed.txt" forja_reinstall 1119-seed
    "$adb" shell 'printf external-original > /sdcard/Documents/.Forja/storage149-original'
else
    "$adb" shell mkdir -p /sdcard/.Forja
    "$adb" shell 'printf external-original > /sdcard/.Forja/storage149-original'
fi
"$adb" install -r -t "$FORJA_DEBUG_APK"
current=$(awk -F"'" '$1 ~ /^[[:space:]]*versionName[[:space:]]*$/ {print $2}' app/build.gradle)
[[ "$current" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
verify_version "$current"
"$adb" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
"$adb" shell appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow
if [[ "$baseline" == 1119 ]]; then
    timeout 120 "$adb" shell am instrument -w -r -e reinstall112 upgrade1119 "$pkg.test/$pkg.Block7Instrumentation" | tee "$RUNNER_TEMP/1119-upgrade.txt"
    python3 scripts/check-instrumentation141.py "$RUNNER_TEMP/1119-upgrade.txt" forja_reinstall 1119-upgrade
    "$adb" shell -T sh -s < scripts/relocate-fixture163.sh
fi
"$adb" shell 'test -d /sdcard/.Forja && test ! -e /sdcard/Documents/.Forja'
"$adb" logcat -c
timeout 420 "$adb" shell am instrument -w -r -e storageRoute149 true "$pkg.test/$pkg.Block7Instrumentation" | tee "$RUNNER_TEMP/forja-storage149.txt"
python3 scripts/check-instrumentation141.py "$RUNNER_TEMP/forja-storage149.txt" forja_block7 storage-route-149
"$adb" shell am force-stop "$pkg"
"$adb" shell input keyevent 82
"$adb" shell settings put system user_rotation 0
"$adb" shell settings put system accelerometer_rotation 0
smoke_run="$GITHUB_RUN_ID-$GITHUB_RUN_ATTEMPT-$ANDROID_SERIAL"
"$adb" logcat -b events -c
"$adb" shell am start -W --activity-clear-task -n "$pkg/.RuntimeSmokeActivity" --es forjaSmokeRun "$smoke_run"
deadline=$((SECONDS+600))
result=""
while (( SECONDS < deadline )); do
  result="$("$adb" shell run-as "$pkg" cat files/runtime-smoke-result.txt 2>/dev/null | tr -d '\r' || true)"
  if [[ "$result" == PASS* || "$result" == FAIL* ]]; then break; fi
  sleep 1
done
printf '%s\n' "$result" | tee "$RUNNER_TEMP/forja-runtime-smoke33.txt"
events="$RUNNER_TEMP/forja-smoke-$smoke_run.events"
"$adb" logcat -b events -d -v brief > "$events"
grep -E 'am_(proc_start|proc_died|kill|crash|anr).*com[.]mxlfall[.]forjaemulador' "$events" | tail -n 60 || true
if grep -Eq 'am_(crash|anr).*com[.]mxlfall[.]forjaemulador' "$events"; then
  echo "::error::Falha ou ANR do Forja durante o teste de motores"
  exit 1
fi
[[ "$result" == PASS*" run=$smoke_run" ]]
echo "PASS Android 13: $previous_version -> $current"
