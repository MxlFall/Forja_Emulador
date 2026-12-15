#!/usr/bin/env python3
"""Build reproducible-layout Ren'Py payload candidates for the new Forja.
No old launcher, signing secrets, RPG Maker, or public APK output."""
import argparse
import ast
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tarfile
import tempfile
import zipfile

VERSIONS = {"7": "7.8.7", "8": "8.5.0"}
PINNED = {
    "8.5.0": {
        "sdk.tar.bz2": "c7c3c04499749d9842ba666559cf8e2947264301a016fe6e937031d3b22b9db2",
        "rapt.zip": "e56d1ab5b9c80a926750c2152b9b0a3e8430b54414c116439bbb6e6cb38554e9",
    },
    "7.8.7": {
        "sdk.tar.bz2": "65466068af7c181a143f13d84b0ddf7a6aa58dd8d26e7ccd97cdcadecabcae5a",
        "rapt.zip": "b212bba59594d976afaee4f30eb9ee2d0170bf030d240b0e165d8b422b722a3a",
    }
}
ABIS = ("armeabi-v7a", "arm64-v8a", "x86_64")

def run(*args, **kwargs):
    return subprocess.run([str(a) for a in args], check=True, **kwargs)

def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for b in iter(lambda: f.read(1024 * 1024), b""):
            h.update(b)
    return h.hexdigest()

def prepend(path, name, body):
    source = path.read_text(encoding="utf-8")
    matches = [n for n in ast.parse(source).body if isinstance(n, ast.FunctionDef) and n.name == name]
    if len(matches) != 1:
        raise RuntimeError("Unexpected upstream function: " + name)
    node = matches[0]
    statements = node.body[1:] if ast.get_docstring(node, clean=False) is not None else node.body
    if not statements:
        raise RuntimeError("Empty upstream function: " + name)
    lines = source.splitlines(keepends=True)
    lines[statements[0].lineno - 1:statements[0].lineno - 1] = ["    " + x + "\n" for x in body.splitlines()]
    updated = "".join(lines)
    compile(updated, str(path), "exec")
    path.write_text(updated, encoding="utf-8")

def replace(path, old, new):
    s = path.read_text(encoding="utf-8")
    if s.count(old) != 1:
        raise RuntimeError("Unexpected upstream layout: " + str(path) + " / " + repr(old[:240]))
    path.write_text(s.replace(old, new, 1), encoding="utf-8")

def download(work, version, kind, hashes):
    dest = work / ("renpy-" + version + "-" + kind)
    run("curl", "--fail", "--location", "--retry", "3", "--retry-all-errors",
        "--connect-timeout", "30", "--proto", "=https", "--output", dest,
        "https://www.renpy.org/dl/" + version + "/" + dest.name)
    actual = digest(dest)
    expected = PINNED.get(version, {}).get(kind)
    if expected and actual != expected:
        raise RuntimeError("Official archive SHA-256 mismatch: " + dest.name)
    hashes[kind] = {"sha256": actual, "pinned": bool(expected)}
    return dest

def declarations(root):
    result = {}
    for path in root.rglob("*.java"):
        src = path.read_text(encoding="utf-8")
        pkg = re.search(r"(?m)^\s*package\s+([\w.]+);", src)
        if not pkg or not pkg.group(1).startswith(("org.libsdl.", "org.renpy.android")):
            continue
        for m in re.finditer(r"(?m)^[ \t]*(?:(?:public|private|protected|static|final|synchronized)\s+)*native\s+([\w.\[\]<>]+)\s+(\w+)\s*\(([^)]*)\)\s*;", src):
            params = []
            for raw in m.group(3).split(","):
                raw = re.sub(r"\bfinal\s+", "", raw.strip())
                if raw:
                    parts = raw.rsplit(None, 1)
                    params.append(re.sub(r"\s+", "", parts[0] + ("[]" if len(parts) > 1 and parts[1].endswith("[]") else "")))
            key = pkg.group(1) + "." + path.stem + "#" + m.group(2)
            signature = [m.group(1), params, "static" in m.group(0).split("native", 1)[0].split()]
            if key in result and result[key] != signature:
                raise RuntimeError("Ambiguous JNI method: " + key)
            result[key] = signature
    if not result:
        raise RuntimeError("No JNI declarations found")
    return result

def patch_sdk(sdk, generation):
    entry = sdk / "renpy.py"
    for name, var in (("path_to_gamedir", "FORJA_GAME_DIR"), ("path_to_common", "FORJA_COMMON_DIR"), ("path_to_saves", "FORJA_SAVE_DIR")):
        prepend(entry, name, 'selected = os.environ.get("' + var + '")\nif selected:\n    if not os.path.isdir(selected):\n        raise RuntimeError("Forja directory unavailable: ' + var + '")\n    return selected')
    # Gate the final channel gain, leaving mixer preferences, fades and
    # stop_on_mute alone. The interface is local to this running game.
    replace(sdk / "renpy/audio/audio.py", "vol = self.chan_volume * mixer_volume * main_volume",
            'vol = 0.0 if getattr(renpy.game.interface, "forja_muted", False) else self.chan_volume * mixer_volume * main_volume')
    loader = sdk / "renpy/loader.py"
    if generation == "8":
        prepend(loader, "find_apks", 'if os.environ.get("FORJA_COMMON_DIR"):\n    return')
    else:
        replace(loader, "if renpy.android:\n    import android.apk", 'if renpy.android and not os.environ.get("FORJA_COMMON_DIR"):\n    import android.apk')
    presplash=sdk / "renpy/display/presplash.py"
    prepend(presplash, "sleep", 'if __import__("os").environ.get("FORJA_GAME_DIR"):\n    return')
    # Original tested phase reporting, shared by both supported generations.
    import runpy
    progress=runpy.run_path(str(Path(__file__).resolve().parent/"legacy-source/tools/forja_progress.py"))["PROGRESS"]
    with presplash.open("a",encoding="utf-8") as out:
        out.write(progress)
    prepend(presplash,"progress","forja_progress(kind, done, total)")
    prepend(sdk/"renpy/main.py","log_clock","import renpy.display.presplash\nrenpy.display.presplash.forja_progress(s)")
    prepend(entry,"main",'''folder = os.environ.get("FORJA_LOG_DIR")
if folder:
    try:
        with open(os.path.join(folder, "startup.txt"), "a") as out:
            out.write("Python: main started\\n")
    except (IOError, OSError):
        pass''')
    # Preserve Python traceback for early startup errors; do not swallow errors.
    entry_source=entry.read_text(encoding="utf-8")
    pattern=r'(?m)^if __name__ == "__main__":\s*\n[ \t]+main\(\)'
    replacement='''if __name__ == "__main__":
    try:
        main()
    except Exception:
        folder = os.environ.get("FORJA_LOG_DIR")
        if folder:
            try:
                import traceback
                with open(os.path.join(folder, "traceback.txt"), "a") as out:
                    traceback.print_exc(file=out)
            except (IOError, OSError):
                pass
        raise'''
    # Older SDK may have a different entrypoint; its normal traceback.txt is
    # still collected. Only replace a known exact layout.
    if len(re.findall(pattern,entry_source))==1:
        entry_source=re.sub(pattern,lambda m:replacement,entry_source,count=1)
        compile(entry_source,str(entry),"exec")
        entry.write_text(entry_source,encoding="utf-8")

    # Reuse the tested legacy save routing, never mix game-local and external saves.
    location = sdk / "renpy/savelocation.py"
    replace(location, 'return os.path.join(self.directory, renpy.exports.fsencode(slotname + renpy.savegame_suffix))', '''directory = self.directory
        slotdir = os.environ.get("FORJA_SLOT_DIR")
        if slotdir and self.directory == os.environ.get("FORJA_SAVE_DIR") and slotname.startswith("forja-"):
            directory = slotdir
        return os.path.join(directory, renpy.exports.fsencode(slotname + renpy.savegame_suffix))''')
    replace(location, 'for fn in os.listdir(self.directory):', '''filenames = os.listdir(self.directory)
            slotdir = os.environ.get("FORJA_SLOT_DIR")
            if slotdir and self.directory == os.environ.get("FORJA_SAVE_DIR"):
                filenames = [fn for fn in filenames if not fn.startswith("forja-")]
                filenames += [fn for fn in os.listdir(slotdir) if fn.startswith("forja-")]
            for fn in filenames:''')
    replace(location, 'os.path.getmtime(os.path.join(self.directory, fn))', 'os.path.getmtime(self.filename(slotname))')
    if generation == "8":
        old = "    # 1. User savedir.\n    location_add(renpy.config.savedir)\n\n    # 2. Game-local savedir.\n    if (not renpy.mobile) and (not renpy.macapp):\n        path = os.path.join(renpy.config.gamedir, \"saves\")\n        location_add(path)\n\n    # 3. Extra savedirs.\n    for i in renpy.config.extra_savedirs:\n        location_add(i)"
        new = '''    selected = os.environ.get("FORJA_SAVE_DIR")
    if selected:
        renpy.config.savedir = selected
        location_add(selected)
    else:
        location_add(renpy.config.savedir)
        if (not renpy.mobile) and (not renpy.macapp):
            location_add(os.path.join(renpy.config.gamedir, "saves"))
        for i in renpy.config.extra_savedirs:
            location_add(i)'''
    else:
        old = "    # 1. User savedir.\n    location.add(FileLocation(renpy.config.savedir))\n\n    # 2. Game-local savedir.\n    if (not renpy.mobile) and (not renpy.macapp):\n        path = os.path.join(renpy.config.gamedir, \"saves\")\n        location.add(FileLocation(path))\n\n    # 3. Extra savedirs.\n    for i in renpy.config.extra_savedirs:\n        location.add(FileLocation(i))"
        new = '''    selected = os.environ.get("FORJA_SAVE_DIR")
    if selected:
        renpy.config.savedir = selected
        location.add(FileLocation(selected))
    else:
        location.add(FileLocation(renpy.config.savedir))
        if (not renpy.mobile) and (not renpy.macapp):
            location.add(FileLocation(os.path.join(renpy.config.gamedir, "saves")))
        for i in renpy.config.extra_savedirs:
            location.add(FileLocation(i))'''
    replace(location, old, new)

def build(work, output, generation, report):
    version = VERSIONS[generation]
    work.mkdir()
    output.mkdir()
    report.update(version=version, archives={}, status="preparing")
    sdk_archive = download(work, version, "sdk.tar.bz2", report["archives"])
    rapt_archive = download(work, version, "rapt.zip", report["archives"])
    run("tar", "-xjf", sdk_archive, "-C", work)
    sdk = work / ("renpy-" + version + "-sdk")
    extracted = work / "rapt-extracted"
    extracted.mkdir()
    with zipfile.ZipFile(rapt_archive) as z:
        z.extractall(extracted)
    candidates = list(extracted.rglob("buildlib/rapt/build.py"))
    if len(candidates) != 1 or not (sdk / "renpy.sh").is_file():
        raise RuntimeError("Unexpected SDK/RAPT archive layout")
    rapt = sdk / "rapt"
    if rapt.exists():
        shutil.rmtree(rapt)
    shutil.move(str(candidates[0].parents[2]), rapt)
    (rapt / "sdk.txt").write_text(os.environ["ANDROID_HOME"] + "\n")
    for wrapper in rapt.rglob("gradlew"):
        wrapper.chmod(wrapper.stat().st_mode | 0o111)
    patch_sdk(sdk, generation)
    common = sdk / "renpy/common"
    if not any((common / n).is_file() for n in ("_errorhandling.rpym", "_errorhandling.rpymc")):
        raise RuntimeError("Missing common error handler")
    with zipfile.ZipFile(output / "common.zip", "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for p in sorted(common.rglob("*")):
            if p.is_file() and "__pycache__" not in p.parts and p.suffix not in (".pyc", ".pyo"):
                archive.write(p, p.relative_to(common).as_posix())
    module = rapt / "prototype/renpyandroid/src/main/java"
    report["jni_declarations"] = declarations(module)
    shutil.copytree(module, output / "java")
    # A synthetic project only; no game or old Forja launcher is bundled.
    project = work / "ForjaVnProbe"
    game = project / "game"
    game.mkdir(parents=True)
    (game / "script.rpy").write_text('define config.name = "Forja VN probe"\nlabel start:\n    "Forja runtime probe."\n    return\n', encoding="utf-8")
    (project / "android.json").write_text(json.dumps(dict(
        package="com.mxlfall.forjaemulador.vnprobe" + generation, name="Forja VN internal probe",
        icon_name="Forja VN probe", version="1.0", numeric_version=1,
        orientation="sensorLandscape", permissions=["VIBRATE"], store="none",
        update_always=True, update_icons=True, update_keystores=True)))
    run("keytool", "-genkeypair", "-storetype", "PKCS12", "-keystore", project / "android.keystore",
        "-alias", "android", "-storepass", "android", "-keypass", "android",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "2", "-dname", "CN=Forja internal probe")
    shutil.copy2(project / "android.keystore", project / "bundle.keystore")
    env = dict(os.environ, SDL_AUDIODRIVER="dummy", SDL_VIDEODRIVER="dummy")
    apkdir = work / "apk"
    apkdir.mkdir()
    run("bash", sdk / "renpy.sh", sdk / "launcher", "android_build", project, "--destination", apkdir, env=env)
    apks = list(apkdir.glob("*.apk"))
    if len(apks) != 1:
        raise RuntimeError("Expected one internal APK")
    report["native"] = {}
    with zipfile.ZipFile(apks[0]) as apk:
        if apk.testzip() is not None:
            raise RuntimeError("Corrupt runtime probe APK")
        (output / "private.mp3").write_bytes(apk.read("assets/private.mp3"))
        report["apk_assets"] = sorted(n for n in apk.namelist() if n.startswith("assets/"))
        for abi in ABIS:
            path = output / "lib" / abi / "librenpython.so"
            path.parent.mkdir(parents=True)
            path.write_bytes(apk.read("lib/" + abi + "/librenpython.so"))
            symbols = run("readelf", "-Ws", path, capture_output=True, text=True).stdout
            dynamic = run("readelf", "-d", path, capture_output=True, text=True).stdout
            report["native"][abi] = {
                "sha256": digest(path), "bytes": path.stat().st_size,
                "jni": sorted(set(re.findall(r"\bJava_[A-Za-z0-9_]+\b", symbols))),
                "needed": re.findall(r"Shared library: \[([^]]+)\]", dynamic),
                "soname": re.findall(r"Library soname: \[([^]]+)\]", dynamic),
            }
    with tarfile.open(output / "private.mp3", "r:*") as archive:
        main = [x for x in archive.getmembers() if x.isfile() and x.name.lstrip("./") == "main.py"]
        if len(main) != 1:
            raise RuntimeError("Missing private bootstrap source")
        # Check the actual packaged module, including Python 2 optimized bytecode.
        audio = [x for x in archive.getmembers() if x.isfile() and
                 x.name.lstrip("./") in ("renpy/audio/audio.py","renpy/audio/audio.pyc","renpy/audio/audio.pyo")]
        if not audio or not all(b"forja_muted" in archive.extractfile(x).read() for x in audio):
            raise RuntimeError("Missing game audio control in RenPy " + generation)
        data = archive.extractfile(main[0]).read()
        for marker in (b"FORJA_GAME_DIR", b"FORJA_COMMON_DIR", b"FORJA_SAVE_DIR"):
            if marker not in data:
                raise RuntimeError("Missing patched bootstrap: " + str(marker))
    report["assets"] = {p: digest(output / p) for p in ("private.mp3", "common.zip")}
    report["status"] = "candidate compiled; not installed or integrated"
    apks[0].unlink()

def compare(legacy, modern):
    old, new = legacy["jni_declarations"], modern["jni_declarations"]
    mismatch = {k: [v, old.get(k)] for k, v in new.items() if old.get(k) != v}
    missing = {}
    for abi in ABIS:
        missing[abi] = sorted(set(modern["native"][abi]["jni"]) - set(legacy["native"][abi]["jni"]))
        if not modern["native"][abi]["jni"]:
            raise RuntimeError("Empty modern JNI exports: " + abi)
    return {"declaration_mismatch": mismatch, "missing_legacy_symbols": missing,
            "compatible": not mismatch and not any(missing.values())}

def self_test():
    with tempfile.TemporaryDirectory() as d:
        root = Path(d)
        p = root / "entry.py"
        p.write_text("def start():\n    '''doc'''\n    return 1\n")
        prepend(p, "start", "return 2")
        scope = {}
        exec(p.read_text(), scope)
        assert scope["start"]() == 2
        j = root / "Test.java"
        j.write_text("package org.renpy.android;\npublic class Test {\n public static native int demo(final int code);\n}\n")
        dec = declarations(root)
        assert dec == {"org.renpy.android.Test#demo": ["int", ["int"], True]}
        report = {"jni_declarations": dec, "native": {abi: {"jni": ["Java_demo"]} for abi in ABIS}}
        assert compare(report, report)["compatible"]
        bad = {"jni_declarations": {}, "native": report["native"]}
        assert not compare(bad, report)["compatible"]
    print("VN payload preparation self-test passed")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--work", type=Path)
    parser.add_argument("--report", type=Path)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return
    if not args.work or not args.report:
        parser.error("--work and --report required")
    args.work.mkdir(parents=True, exist_ok=False)
    report = {"status": "preparing", "engines": {}, "distribution": False}
    try:
        for generation in ("7", "8"):
            row = {}
            report["engines"][generation] = row
            build(args.work / ("work" + generation), args.work / ("payload" + generation), generation, row)
        report["shared_jni"] = compare(report["engines"]["7"], report["engines"]["8"])
        if not report["shared_jni"]["compatible"]:
            raise RuntimeError("Shared Java/JNI bridge incompatible")
        report["status"] = "both candidates built; shared JNI preflight passed"
    finally:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(report, indent=2, sort_keys=True) + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
