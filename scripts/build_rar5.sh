#!/usr/bin/env bash
set -euo pipefail
# Usage: bash scripts/build_rar5.sh SOURCE BUILD_ROOT OUTPUT [host|android]
# A pinned libarchive checkout is supplied by CI, never fetched implicitly.
src="$(realpath "$1")"
work="$(realpath -m "$2")"
out="$(realpath -m "$3")"
mode="$4"
test "$(git -C "$src" rev-parse HEAD)" = d114ceee6de08a7a60ff1209492ba38bf9436f79
mkdir -p "$work" "$out"
repo="$(cd "$(dirname "$0")/.." && pwd)"
opts=(-DCMAKE_BUILD_TYPE=Release -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DBUILD_SHARED_LIBS=OFF
      -DENABLE_TEST=OFF -DENABLE_INSTALL=OFF -DENABLE_TAR=OFF -DENABLE_CPIO=OFF -DENABLE_CAT=OFF -DENABLE_UNZIP=OFF
      -DENABLE_OPENSSL=OFF -DENABLE_LIBB2=OFF -DENABLE_LZ4=OFF -DENABLE_LZMA=OFF -DENABLE_ZSTD=OFF
      -DENABLE_ZLIB=OFF -DENABLE_BZip2=OFF -DENABLE_LIBXML2=OFF -DENABLE_EXPAT=OFF -DENABLE_PCREPOSIX=OFF
      -DENABLE_PCRE2POSIX=OFF -DENABLE_XATTR=OFF -DENABLE_ACL=OFF -DENABLE_ICONV=OFF -DENABLE_WERROR=OFF
      -DDONT_FAIL_ON_CRC_ERROR=OFF)
if [[ "$mode" == host ]]; then
    cmake -S "$src" -B "$work/host" "${opts[@]}"
    cmake --build "$work/host" --target archive_static --parallel 4
    cc -shared -fPIC -O2 -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -I"$src/libarchive" \
        "$repo/runtime/rar5/forja_rar5.c" "$work/host/libarchive/libarchive.a" -pthread -ldl -lm -o "$out/libforja_rar5.so"
elif [[ "$mode" == android ]]; then
    ndk="${ANDROID_NDK_HOME:?NDK required}"
    bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
    for abi in arm64-v8a armeabi-v7a x86_64; do
        case "$abi" in
            arm64-v8a) target=aarch64-linux-android29 ;;
            armeabi-v7a) target=armv7a-linux-androideabi23 ;;
            x86_64) target=x86_64-linux-android29 ;;
        esac
        cmake -S "$src" -B "$work/$abi" "${opts[@]}" -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-29
        cmake --build "$work/$abi" --target archive_static --parallel 4
        mkdir -p "$out/$abi"
        "$bin/$target-clang" -shared -fPIC -O2 -I"$src/libarchive" "$repo/runtime/rar5/forja_rar5.c" \
            "$work/$abi/libarchive/libarchive.a" -Wl,--no-undefined -Wl,--exclude-libs,ALL -lm -o "$out/$abi/libforja_rar5.so"
        "$bin/llvm-strip" --strip-unneeded "$out/$abi/libforja_rar5.so"
        "$bin/llvm-readelf" -h "$out/$abi/libforja_rar5.so"
        "$bin/llvm-readelf" -Ws "$out/$abi/libforja_rar5.so" | grep 'Java_com_mxlfall_forjaemulador_ForjaRar5Import_00024Native_open'
    done
else
    echo "Unknown build mode: $mode" >&2; exit 2
fi
cp "$src/COPYING" "$out/libarchive-COPYING.txt"
