#!/usr/bin/env python3
"""Repair relative NDK module paths in the pinned mkxp-z laboratory checkout."""
import hashlib
import json
import pathlib
import subprocess
import sys

root = pathlib.Path(sys.argv[1]).resolve()
abi = sys.argv[2]
assert abi in ("arm64-v8a", "armeabi-v7a", "x86_64")
commit = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
assert commit == "88d16d3fbce67e74a0d219e2ab9e81588184b1a2", "Unexpected upstream revision"
jni = root / "app/jni"
build = jni / ("build-" + abi)
required = ("lib/libopenal.so", "lib/libruby.so", "lib/libpixman-1.a", "lib/libiconv.a", "lib/libcrypto.a", "lib/libssl.a")
missing = [x for x in required if not (build / x).is_file()]
if missing:
    raise RuntimeError("Dependencies not installed at expected prefix: " + str(missing))
# ndk-build invoked from app previously expanded LOCAL_SRC_FILES into
# jni/openal/jni/build-ABI/... . Anchor all top-level custom modules to one
# absolute directory; leave vendor SDL makefiles untouched.
main = jni / "Android.mk"
source = main.read_text()
anchor = "L_PATH := $(call my-dir)"
if source.count(anchor) != 1:
    raise RuntimeError("Unexpected Android.mk")
main.write_text(source.replace(anchor, "FORJA_JNI_ROOT := $(abspath $(call my-dir))\nL_PATH := $(FORJA_JNI_ROOT)", 1))
changed = ["Android.mk"]
for path in sorted(jni.glob("*.mk")):
    if path.name in ("Android.mk", "Application.mk"):
        continue
    source = path.read_text()
    fixed = source.replace("$(call my-dir)", "$(FORJA_JNI_ROOT)")
    if fixed != source:
        path.write_text(fixed)
        changed.append(path.name)
report = {"abi":abi,"source_revision":commit,"patched_makefiles":changed,
          "dependencies":{name:hashlib.sha256((build/name).read_bytes()).hexdigest() for name in required}}
pathlib.Path("rpgm-paths-"+abi+".json").write_text(json.dumps(report,indent=2),encoding="utf-8")
print(json.dumps(report,indent=2))
