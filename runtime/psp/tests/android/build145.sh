#!/usr/bin/env bash
set -euo pipefail
sdk="$1"; ndk="$2"; work="$3"; fixture="$4"; target="$5"
build="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-35/android.jar"
tools="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
headers="$work/upstream/libretro/libretro-common/include"
test -s "$headers/libretro.h"
mkdir -p "$target"/{classes,dex,assets,lib/x86_64}
cp "$fixture" "$target/assets/EBOOT.PBP"
cp "$work/upstream/assets/compat.ini" "$target/assets/compat.ini"
core="$(find "$work/core-build" -type f -name ppsspp_libretro_android.so)"
test -s "$core"
cp "$core" "$target/lib/x86_64/libforja_psp.so"
"$tools/x86_64-linux-android29-clang++" -std=c++17 -Wall -Wextra -Werror -O2 -shared -fPIC -static-libstdc++ -Wl,-z,max-page-size=16384 -Wl,--no-undefined -I"$headers" runtime/psp/jni145.cpp -o "$target/lib/x86_64/libforja_psp_bridge.so" -lEGL -lGLESv3 -landroid -ldl
javac -encoding UTF-8 --release 8 -classpath "$android" -d "$target/classes" app/src/main/java/com/mxlfall/forjaemulador/{PspNative145,PspSlot142}.java runtime/psp/tests/android/PspJni145Test.java
"$build/d8" --min-api 29 --lib "$android" --output "$target/dex" $(find "$target/classes" -type f -name '*.class')
"$build/aapt2" link -I "$android" --manifest runtime/psp/tests/android/AndroidManifest.xml -A "$target/assets" --min-sdk-version 29 --target-sdk-version 29 -o "$target/unsigned.apk"
(cd "$target/dex" && zip -q -0 "$target/unsigned.apk" classes.dex)
(cd "$target" && zip -q -0 unsigned.apk lib/x86_64/*.so)
"$build/zipalign" -f -p 4 "$target/unsigned.apk" "$target/aligned.apk"
# Ephemeral, isolated instrumentation package, never the Forja release key.
keytool -genkeypair -keystore "$target/proof.jks" -storepass android -keypass android -alias proof -keyalg RSA -keysize 2048 -validity 2 -dname 'CN=Forja disposable proof' >/dev/null 2>&1
"$build/apksigner" sign --ks "$target/proof.jks" --ks-pass pass:android --key-pass pass:android --out "$target/proof.apk" "$target/aligned.apk"
"$build/apksigner" verify "$target/proof.apk"
