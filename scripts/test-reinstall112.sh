#!/usr/bin/env bash
set -Eeuo pipefail
trap 'echo "::error::Reinstall failed at line $LINENO (phase ${phase:-installation})"' ERR
# Only the throwaway AVD created by the validation workflow.
[[ "${GITHUB_ACTIONS:-}" == true && "${ANDROID_SERIAL:-}" == emulator-5554 ]]
adb="$ANDROID_HOME/platform-tools/adb"
[[ "$("$adb" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
pkg=com.mxlfall.forjaemulador
verify_reinstall(){
    local phase="$1"
    local log="$RUNNER_TEMP/forja-reinstall-$1.txt"
    timeout 90 "$adb" shell am instrument -w -r -e reinstall112 "$1" "$pkg.test/$pkg.Block7Instrumentation" | tr -d '\r' | tee "$log"
    if grep -q 'forja_block7=FAIL' "$log"; then
        reason=$(grep -m1 'INSTRUMENTATION_RESULT: stack=' "$log" | cut -c1-240 || true)
        echo "::error::Reinstall $phase $reason"
    fi
    grep -Fxq 'INSTRUMENTATION_RESULT: forja_reinstall=PASS' "$log"
    grep -Fxq 'INSTRUMENTATION_CODE: -1' "$log"
}
verify_reinstall seed
"$adb" uninstall "$pkg.test"
"$adb" uninstall "$pkg"
current_apk="${FORJA_DEBUG_APK:-app/build/outputs/apk/debug/app-debug.apk}"
"$adb" install -t "$current_apk"
"$adb" install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
"$adb" shell pm grant "$pkg" android.permission.READ_EXTERNAL_STORAGE
"$adb" shell pm grant "$pkg" android.permission.WRITE_EXTERNAL_STORAGE
verify_reinstall verify
