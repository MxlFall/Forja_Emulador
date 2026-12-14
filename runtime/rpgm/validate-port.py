#!/usr/bin/env python3
"""Verify byte-exact ported sources and run existing original Forja host tests."""
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile

here=Path(__file__).resolve().parent
source=here/"legacy-source"
manifest=json.loads((here/"source-manifest.json").read_text())
expected=set()
for item in manifest["files"]:
    path=source/item["path"]
    expected.add(path.relative_to(source).as_posix())
    data=path.read_bytes()
    digest=hashlib.sha1(b"blob "+str(len(data)).encode()+b"\0"+data).hexdigest()
    if len(data)!=item["bytes"] or digest!=item["git_blob"]:
        raise SystemExit("Source differs from pinned original: "+item["path"])
observed={p.relative_to(source).as_posix() for p in source.rglob("*") if p.is_file()}
if observed!=expected:
    raise SystemExit("Unexpected or missing RPGM legacy source")
print("Verified original RPG Maker files:",len(expected),flush=True)
def run(*args):
    subprocess.run(args,cwd=source,check=True)
with tempfile.TemporaryDirectory(prefix="forja-rpgm-tests-") as classes:
    base="app/src/main/java/com/mxlfall/forja/"
    java=["PcGameValidator","RpgWebFiles","RpgWebSaves","RpgMvCompat","RpgDesktopFiles","RpgPluginData","RpgCoreOverrides"]
    run("javac","-encoding","UTF-8","-d",classes,*[base+n+".java" for n in java],"tests/PcGameValidatorTest.java","tests/RpgWebRuntimeTest.java")
    for name in ("PcGameValidatorTest","RpgWebRuntimeTest"):
        run("java","-cp",classes,"com.mxlfall.forja."+name)
for name in ("rpgm_modern_save_test","rpgm_modern_slots_test","rpgm_modern_media_test","rpgm_modern_performance_test","rpgm_desktop_test"):
    run("node","tests/"+name+".js")
for name in ("rpgm_saves_test","rgss_dialogue_mask_test"):
    run("ruby","tests/"+name+".rb")
run("python3","-B","tests/rpgm_source_audit_test.py")
print("Original RPG Maker source and host tests passed; not an Android execution test.",flush=True)
