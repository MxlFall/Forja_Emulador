#!/usr/bin/env bash
# Exercise the actual 1.1.6 launcher, app and test sources against the same
# verified native engines as the current build. No signing secrets in the validation job.
set -euo pipefail
[[ "$GITHUB_ACTIONS" == true ]]
previous=9c9b4ded4349bd2c1a09ff40991d80d7866e8441
old="$RUNNER_TEMP/forja-upgrade-112"
pkg=com.mxlfall.forjaemulador
if [[ "$1" == build ]]; then
    mkdir "$old"
    git fetch --no-tags --depth=1 origin "$previous"
    git archive "$previous" | tar -xf - -C "$old"
    mkdir -p "$old/app/build/generated"
    cp -a app/build/generated/rar5Jni "$old/app/build/generated/"
    export FORJA_VN_GENERATED_OLD="$RUNNER_TEMP/generated-112"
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
    local log="$RUNNER_TEMP/forja-upgrade-$1.txt"
    timeout 90 "$adb" shell am instrument -w -r -e reinstall112 "$1" "$pkg.test/$pkg.Block7Instrumentation" | tr -d '\r' | tee "$log"
    grep -Fxq 'INSTRUMENTATION_RESULT: forja_reinstall=PASS' "$log"
    grep -Fxq 'INSTRUMENTATION_CODE: -1' "$log"
}
"$adb" install -t "$old/app/build/outputs/apk/debug/app-debug.apk"
"$adb" install -t "$old/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
verify_version 1.1.6
"$adb" shell pm grant "$pkg" android.permission.READ_EXTERNAL_STORAGE
"$adb" shell pm grant "$pkg" android.permission.WRITE_EXTERNAL_STORAGE
# The 1.1.6 seed test uses identity 113. The 1.1.7 upgrade verifier
# must inspect that same identity, not the fixture reserved for a clean reinstall.
verify_data seed
"$adb" install -r -t app/build/outputs/apk/debug/app-debug.apk
"$adb" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
current=$(awk -F"'" '$1 ~ /^[[:space:]]*versionName[[:space:]]*$/ {print $2}' app/build.gradle)
[[ "$current" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
verify_version "$current"
verify_data upgrade
echo "PASS 1.1.6 to $current Android upgrade with private and external data intact"
