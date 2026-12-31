#!/usr/bin/env bash
# Exercise the actual archived application sources against the same
# verified native engines as the current build. No signing secrets in CI.
set -euo pipefail
[[ "$GITHUB_ACTIONS" == true ]]
baseline="${2:-112}"
case "$baseline" in
  112) previous=276c2d0593da5f76bee6728dd396ac7989dd38e8; previous_version=1.1.2 ;;
  119) previous=6aed192e7005b1f346dc1c9699e4c3cc7cac781e; previous_version=1.1.9 ;;
  1119)
    [[ "$1" == build ]]
    previous=469951bb31eecb3ddc3a1b91826bc6657774a19b
    previous_version=1.1.19 ;;
  1112) # API 33 installation and data checks live in storage-route149.sh.
    [[ "$1" == build ]]
    previous=aa06f47050cb51c1aea0636e8f2ac793522e9f1e
    previous_version=1.1.12 ;;
  *) echo "Baseline de atualização inválida"; exit 1 ;;
esac
old="$RUNNER_TEMP/forja-upgrade-$baseline"
pkg=com.mxlfall.forjaemulador
if [[ "$1" == build ]]; then
    mkdir "$old"
    git fetch --no-tags --depth=1 origin "$previous"
    git archive "$previous" | tar -xf - -C "$old"
    if [[ "$baseline" == 119 ]]; then
        # Use a distinct synthetic data identity. Only the archived TEST
        # source is edited, never the previous application's production code.
        python3 - "$old/app/src/androidTest/java/com/mxlfall/forjaemulador/Reinstall112.java" <<'PYFIXTURE'
from pathlib import Path
import sys
p=Path(sys.argv[1])
src=p.read_text()
old='String generation=upgrade?"112":"113",uri="content://test/reinstall"+generation;'
assert src.count(old)==1, "Unexpected pinned 1.1.9 fixture"
p.write_text(src.replace(old, 'String generation="119",uri="content://test/reinstall"+generation;'))
PYFIXTURE
    fi
    mkdir -p "$old/app/build/generated"
    cp -a app/build/generated/rar5Jni "$old/app/build/generated/"
    export FORJA_VN_GENERATED_OLD="$RUNNER_TEMP/generated-$baseline"
    mkdir "$FORJA_VN_GENERATED_OLD"
    for part in "$FORJA_VN_GENERATED"/*; do
        [[ "$(basename "$part")" == webview74 ]] || cp -al "$part" "$FORJA_VN_GENERATED_OLD/"
    done
    cd "$old"
    export FORJA_VN_GENERATED="$FORJA_VN_GENERATED_OLD"
    "$RUNNER_TEMP/forja-brand-venv/bin/python" scripts/render-approved-icons.py
    python3 scripts/webview74.py "$FORJA_VN_GENERATED"
    gradle --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
    exit
fi
[[ "$1" == install && "$ANDROID_SERIAL" == emulator-5554 ]]
adb="$ANDROID_HOME/platform-tools/adb"
[[ "$("$adb" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
verify_version(){
    "$adb" shell dumpsys package "$pkg" | tr -d '\r' > "$RUNNER_TEMP/version-$1.txt"
    grep -F "versionName=$1" "$RUNNER_TEMP/version-$1.txt"
}
verify_data(){
    local log="$RUNNER_TEMP/forja-upgrade-$baseline-$1.txt"
    timeout 90 "$adb" shell am instrument -w -r -e reinstall112 "$1" "$pkg.test/$pkg.Block7Instrumentation" | tr -d '\r' | tee "$log"
    python3 "$(dirname "$0")/check-instrumentation141.py" "$log" forja_reinstall "$baseline-$1"
}
current_apk="${FORJA_DEBUG_APK:-app/build/outputs/apk/debug/app-debug.apk}"
current=$(awk -F"'" '$1 ~ /^[[:space:]]*versionName[[:space:]]*$/ {print $2}' app/build.gradle)
[[ "$current" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
if [[ "$baseline" == 119 ]]; then
    # The historical 1.1.2 test ran first and must have passed. Reset only
    # these two packages in the CI emulator, not the shared data library.
    verify_version "$current"
    "$adb" uninstall "$pkg.test"
    "$adb" uninstall "$pkg"
    old_apk="$old/app/build/outputs/apk/debug/Forja-v1.1.9-debug-UNIVERSAL.apk"
else
    old_apk="$old/app/build/outputs/apk/debug/app-debug.apk"
fi
"$adb" install -t "$old_apk"
"$adb" install -t "$old/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
verify_version "$previous_version"
"$adb" shell pm grant "$pkg" android.permission.READ_EXTERNAL_STORAGE
"$adb" shell pm grant "$pkg" android.permission.WRITE_EXTERNAL_STORAGE
verify_data seed
if [[ "$baseline" == 119 ]]; then
    # Historical visible folder must be preserved when .Forja is selected.
    # Marker is created only in the disposable emulator, after old seeding.
    "$adb" shell 'mkdir -p /sdcard/Documents/Forja && test ! -e /sdcard/Documents/Forja/forja-upgrade-119-marker.txt && printf forja-legacy-119 > /sdcard/Documents/Forja/forja-upgrade-119-marker.txt'
fi
"$adb" install -r -t "$current_apk"
"$adb" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
verify_version "$current"
if [[ "$baseline" == 119 ]]; then
    verify_data upgrade119
    [[ "$("$adb" shell cat /sdcard/Documents/Forja/forja-upgrade-119-marker.txt | tr -d '\r')" == forja-legacy-119 ]]
    echo "PASS legacy Forja marker preserved"
else
    verify_data upgrade
fi
echo "PASS $previous_version to $current Android upgrade with private and external data intact"
