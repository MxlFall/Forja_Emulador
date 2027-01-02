#!/usr/bin/env bash
# This standalone debug package has no signing secrets, ROMs or firmware.
set -euo pipefail
tmp=$(mktemp -d)
sdk=$ANDROID_HOME
tools="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-35/android.jar"
adb="$sdk/platform-tools/adb"
dx="$tmp/dx.jar"
curl -fsSL --retry 3 https://repo.maven.apache.org/maven2/com/jakewharton/android/repackaged/dalvik-dx/14.0.0_r21/dalvik-dx-14.0.0_r21.jar -o "$dx"
echo "9b13bc80bf86f193f8de9c959f52a8ff83fc85a1cc552f5126f1140da9b85a36  $dx" | sha256sum -c -
mkdir -p "$tmp/classes" "$tmp/assets" "$tmp/dex"
javac --release 8 -encoding UTF-8 -d "$tmp/classes" -cp "$dx:$api" -sourcepath app/src/main/java:runtime/j2me/android $(find runtime/j2me/android -name '*.java') runtime/j2me/tests/ProbeRunner162.java
javac --release 8 -cp "$tmp/classes" -d "$tmp/unit" scripts/Rms161Test.java runtime/j2me/tests/Layout166Test.java
java -cp "$tmp/classes:$tmp/unit" Rms161Test
java -cp "$tmp/classes:$tmp/unit" com.mxlfall.forjaemulador.Layout166Test
python3 scripts/build-midp161.py "$tmp/classes" "$tmp/assets/Probe.bin"
python3 -B - "$tmp" <<'ART'
from pathlib import Path
import runpy,sys,zipfile
# Only the standalone runner sends OK to leave the initial black screen.
with zipfile.ZipFile(Path(sys.argv[1])/'assets/Probe.bin','a') as suite:
    suite.writestr('wait.bin',b'OK')
runpy.run_path('runtime/vn/port_controls.py')['stage_art'](Path(sys.argv[1]))
ART
cd "$tmp"
jar cf source.jar -C classes .
"$tools/d8" --lib "$api" --min-api 29 --output dex source.jar dx.jar
cat >AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.mxlfall.forjaemulador">
    <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="34"/>
    <uses-permission android:name="android.permission.VIBRATE"/>
    <application android:debuggable="true" android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MidletActivity161" android:exported="false" android:configChanges="orientation|screenSize|keyboardHidden|uiMode"/>
        <service android:name=".Midp161" android:isolatedProcess="true" android:process=":midp" android:exported="false"/>
    </application>
    <instrumentation android:name=".ProbeRunner162" android:targetPackage="com.mxlfall.forjaemulador"/>
</manifest>
XML
"$tools/aapt2" link -I "$api" -A assets --manifest AndroidManifest.xml -o tiny.apk
(cd dex && zip -q ../tiny.apk classes*.dex)
"$tools/zipalign" 4 tiny.apk aligned.apk
keytool -genkeypair -keystore test.jks -storepass android -keypass android -alias test -keyalg RSA -validity 1 -dname CN=Debug
"$tools/apksigner" sign --ks test.jks --ks-pass pass:android aligned.apk
"$adb" wait-for-device
until [[ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" == 1 ]];do sleep 2;done
"$adb" shell input keyevent 82
"$adb" install -t aligned.apk
"$adb" logcat -c
trap '"$adb" logcat -d | grep -Ei "avc:|midp|midlet|Binder:|AndroidRuntime|isolated|forjaemulador" | tail -70 || true' EXIT
"$adb" shell am instrument -w -r com.mxlfall.forjaemulador/.ProbeRunner162 |tr -d '\r'|tee result
grep -Fx 'INSTRUMENTATION_RESULT: forja_midp=PASS' result
grep -Fx 'INSTRUMENTATION_CODE: -1' result
for side in portrait landscape; do
    "$adb" exec-out run-as com.mxlfall.forjaemulador cat "files/midp-$side.png" > "${RUNNER_TEMP:-$tmp}/midp-$side.png"
done
