#!/usr/bin/env python3
"""Compile official Ren'Py 7 independently, without publishing a second app."""
import hashlib
import json
import os
import pathlib
import re
import shutil
import subprocess
import tarfile
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
WORK = pathlib.Path(os.environ["RUNNER_TEMP"]) / "forja-renpy7-build"
WORK.mkdir(exist_ok=True)
VERSION = "7.8.7"
BASE = "https://www.renpy.org/dl/" + VERSION + "/"
HASHES = {
    "sdk.tar.bz2": "65466068af7c181a143f13d84b0ddf7a6aa58dd8d26e7ccd97cdcadecabcae5a",
    "rapt.zip": "b212bba59594d976afaee4f30eb9ee2d0170bf030d240b0e165d8b422b722a3a",
}

def run(*args, **kwargs):
    return subprocess.run([str(x) for x in args], check=True, **kwargs)

def download(kind):
    name = "renpy-" + VERSION + "-" + kind
    path = WORK / name
    run("curl", "--fail", "--location", "--retry", "3", "--retry-all-errors", "--connect-timeout", "30", "--output", path, BASE + name)
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    if digest.hexdigest() != HASHES[kind]:
        raise RuntimeError("Official Ren'Py 7 archive hash mismatch: " + kind)
    return path

sdk_archive = download("sdk.tar.bz2")
rapt_archive = download("rapt.zip")
run("tar", "-xjf", sdk_archive, "-C", WORK)
sdk = WORK / ("renpy-" + VERSION + "-sdk")
stage = WORK / "rapt-extracted"
stage.mkdir(exist_ok=True)
with zipfile.ZipFile(rapt_archive) as archive:
    archive.extractall(stage)
candidates = list(stage.rglob("buildlib/rapt/build.py"))
if len(candidates) != 1:
    raise RuntimeError("Unexpected official RAPT 7 directory structure")
rapt = sdk / "rapt"
if rapt.exists():
    shutil.rmtree(rapt)
shutil.move(str(candidates[0].parents[2]), rapt)
(rapt / "sdk.txt").write_text(os.environ["ANDROID_HOME"] + "\n")
for wrapper in rapt.rglob("gradlew"):
    wrapper.chmod(wrapper.stat().st_mode | 0o111)

# Optional export of a patched legacy runtime for the dual-engine laboratory.
legacy_dir = os.environ.get("FORJA_LEGACY_DIR")
if legacy_dir:
    from renpy_build import prepend_function, replace_once
    payload = pathlib.Path(legacy_dir)
    payload.mkdir(parents=True, exist_ok=True)
    entry = sdk / "renpy.py"
    for function, variable in (("path_to_gamedir","FORJA_GAME_DIR"),("path_to_common","FORJA_COMMON_DIR"),("path_to_saves","FORJA_SAVE_DIR")):
        prepend_function(entry, function, 'selected = os.environ.get("%s")\nif selected and os.path.isdir(selected):\n    return selected' % variable)
    prepend_function(entry, "main", 'folder = os.environ.get("FORJA_LOG_DIR")\nif folder:\n    with open(os.path.join(folder, "startup.txt"), "a") as out:\n        out.write("Python 2: main started\\n")')
    loader = sdk / "renpy/loader.py"
    replace_once(loader, "if renpy.android:\n    import android.apk", 'if renpy.android and not os.environ.get("FORJA_COMMON_DIR"):\n    import android.apk')
    presplash = sdk / "renpy/display/presplash.py"
    prepend_function(presplash, "sleep", 'if os.environ.get("FORJA_GAME_DIR"):\n    return')
    from forja_progress import PROGRESS
    with presplash.open("a", encoding="utf-8") as out:
        out.write(PROGRESS)
    prepend_function(presplash, "progress", "forja_progress(kind, done, total)")
    prepend_function(sdk/"renpy/main.py", "log_clock", "import renpy.display.presplash\nrenpy.display.presplash.forja_progress(s)")
    location = sdk / "renpy/savelocation.py"
    replace_once(location, 'return os.path.join(self.directory, renpy.exports.fsencode(slotname + renpy.savegame_suffix))', '''directory = self.directory
        slotdir = os.environ.get("FORJA_SLOT_DIR")
        if slotdir and self.directory == os.environ.get("FORJA_SAVE_DIR") and slotname.startswith("forja-"):
            directory = slotdir
        return os.path.join(directory, renpy.exports.fsencode(slotname + renpy.savegame_suffix))''')
    replace_once(location, 'for fn in os.listdir(self.directory):', '''filenames = os.listdir(self.directory)
            slotdir = os.environ.get("FORJA_SLOT_DIR")
            if slotdir and self.directory == os.environ.get("FORJA_SAVE_DIR"):
                filenames = [fn for fn in filenames if not fn.startswith("forja-")]
                filenames += [fn for fn in os.listdir(slotdir) if fn.startswith("forja-")]
            for fn in filenames:''')
    replace_once(location, 'os.path.getmtime(os.path.join(self.directory, fn))', 'os.path.getmtime(self.filename(slotname))')
    replace_once(location, "    # 1. User savedir.\n    location.add(FileLocation(renpy.config.savedir))\n\n    # 2. Game-local savedir.\n    if (not renpy.mobile) and (not renpy.macapp):\n        path = os.path.join(renpy.config.gamedir, \"saves\")\n        location.add(FileLocation(path))\n\n    # 3. Extra savedirs.\n    for i in renpy.config.extra_savedirs:\n        location.add(FileLocation(i))", '''    selected = os.environ.get("FORJA_SAVE_DIR")
    if selected:
        renpy.config.savedir = selected
        location.add(FileLocation(selected))
    else:
        location.add(FileLocation(renpy.config.savedir))
        if (not renpy.mobile) and (not renpy.macapp):
            location.add(FileLocation(os.path.join(renpy.config.gamedir, "saves")))
        for i in renpy.config.extra_savedirs:
            location.add(FileLocation(i))''')
    replace_once(sdk/"renpy/loadsave.py", '    roots, log = loads(log_data)\n    log.unfreeze(roots, label="_after_load")', '''    try:
        roots, log = loads(log_data)
    except (AttributeError, ImportError, EOFError, ValueError):
        if not __import__("os").environ.get("FORJA_SAVE_DIR"):
            raise
        renpy.exports.notify("Save incompativel com este jogo ou versao. Arquivo preservado.")
        return

    log.unfreeze(roots, label="_after_load")''')
    common = sdk / "renpy/common"
    with zipfile.ZipFile(payload / "common.zip", "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for item in sorted(common.rglob("*")):
            if item.is_file() and "__pycache__" not in item.parts and item.suffix not in (".pyc",".pyo"):
                archive.write(item, item.relative_to(common).as_posix())
    java = rapt / "prototype/renpyandroid/src/main/java"
    shutil.copytree(java, payload / "java", dirs_exist_ok=True)

# Use the actual Forja screens and PNGs in a synthetic game, not a real user's VN.
# These compatibility changes are confined to the lab. Python 2's built-in
# open lacks encoding=; io.open handles text consistently in both versions.
controls = (ROOT / "runtime/forja_controls.rpy").read_text(encoding="utf-8")
controls = controls.replace("import os as _forja_os", "import os as _forja_os\n    import io as _forja_io")
controls = controls.replace('with open(path, "r", encoding="utf-8")', 'with _forja_io.open(path, "r", encoding="utf-8")')
controls = controls.replace('with open(temp, "w", encoding="utf-8")', 'with _forja_io.open(temp, "w", encoding="utf-8")')
controls = controls.replace('_forja_json.dump(dict(draft), stream, ensure_ascii=False)', 'stream.write(_forja_json.dumps(dict(draft), ensure_ascii=False).decode("utf-8") if isinstance(_forja_json.dumps(dict(draft), ensure_ascii=False), bytes) else _forja_json.dumps(dict(draft), ensure_ascii=False))')
controls = controls.replace('_forja_os.replace(temp, path)', '_forja_os.rename(temp, path)')
if legacy_dir:
    (payload / "controls.rpy").write_text(controls, encoding="utf-8")
# Android uses a POSIX filesystem; rename replaces a destination atomically.
project = WORK / "Forja7Lab"
game = project / "game"
game.mkdir(parents=True, exist_ok=True)
(game / "zz_forja_controls.rpy").write_text(controls, encoding="utf-8")
(game / "script.rpy").write_text('''define config.name = "Forja RenPy 7 Lab"
define config.version = "1"
init -999 python:
    import os
    os.environ["FORJA_GAME_DIR"] = config.gamedir
    os.environ["FORJA_CONFIG"] = '{"gamepad":true}'
    os.environ["FORJA_BUTTON_DIR"] = os.path.join(config.gamedir, "forja-buttons")
label start:
    "Teste de diálogo e controles."
    menu:
        "Continuar":
            "Teste de escolha."
    return
''', encoding="utf-8")
# Copy exactly the user's button images from the repository's verified bundle.
from forja_runtime_art import VN_BUTTONS, read_buttons
for name, data in read_buttons(VN_BUTTONS).items():
    dst = game / "forja-buttons" / name
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_bytes(data)
(project / "android.json").write_text(json.dumps(dict(
    package="com.mxlfall.forja.lab7", name="Forja RenPy 7 Lab",
    icon_name="Forja 7 Lab", version="1.0", numeric_version=1,
    orientation="sensorLandscape", permissions=["VIBRATE"],
    store="none", update_always=True, update_icons=True, update_keystores=True,
)), encoding="utf-8")

env = dict(os.environ, SDL_AUDIODRIVER="dummy", SDL_VIDEODRIVER="dummy")
report = {"engine": VERSION, "isolated": True, "release": False}
# Compile/lint actual screens using the candidate SDK, before invoking RAPT.
try:
    with (ROOT / "renpy7-lint.txt").open("w", encoding="utf-8") as out:
        run("bash", sdk / "renpy.sh", project, "lint", env=env, stdout=out, stderr=subprocess.STDOUT)
    lint_text = (ROOT / "renpy7-lint.txt").read_text(encoding="utf-8", errors="replace")
    print(lint_text)
    report["lint"] = "completed"
    if re.search(r"(?im)^(?:.*(?:has no property|is not a known|is not a keyword argument|is not defined|not a valid|could not parse|is not a screen|traceback \(most recent call last\)|exception:).*)$",lint_text):
        raise RuntimeError("Ren'Py 7 controls lint reported compatibility issues; see log")
    # Temporary disposable key, never the permanent Forja signing key.
    run("keytool", "-genkeypair", "-storetype", "PKCS12", "-keystore",
        project / "android.keystore", "-alias", "android", "-storepass", "android",
        "-keypass", "android", "-keyalg", "RSA", "-keysize", "2048",
        "-validity", "2", "-dname", "CN=Forja internal laboratory")
    shutil.copy2(project / "android.keystore", project / "bundle.keystore")
    output = WORK / "output"
    output.mkdir(exist_ok=True)
    run("bash", sdk / "renpy.sh", sdk / "launcher", "android_build", project,
        "--destination", output, env=env)
    apks = list(output.glob("*.apk"))
    if len(apks) != 1:
        raise RuntimeError("Expected exactly one internal candidate APK")
    with zipfile.ZipFile(apks[0]) as apk:
        names = set(apk.namelist())
        if apk.testzip() is not None:
            raise RuntimeError("Corrupt candidate APK")
        required = {"lib/arm64-v8a/librenpython.so","lib/armeabi-v7a/librenpython.so","assets/private.mp3"}
        if not required.issubset(names):
            raise RuntimeError("Required ARM runtime or private data missing: "+str(required-names))
        if legacy_dir:
            with (payload / "private.mp3").open("wb") as out:
                out.write(apk.read("assets/private.mp3"))
            for name in names:
                if re.fullmatch(r"lib/(arm64-v8a|armeabi-v7a|x86_64)/librenpython\.so",name):
                    dst = payload / name
                    dst.parent.mkdir(parents=True,exist_ok=True)
                    dst.write_bytes(apk.read(name))
            with tarfile.open(payload / "private.mp3", "r:*") as private:
                main = next(x for x in private.getmembers() if x.isfile() and x.name.lstrip("./")=="main.py")
                data = private.extractfile(main).read()
                if b"FORJA_GAME_DIR" not in data or b"FORJA_SAVE_DIR" not in data:
                    raise RuntimeError("Legacy bootstrap patch absent")
        report["apk_size"] = apks[0].stat().st_size
        report["native"] = {}
        for abi in ("arm64-v8a", "armeabi-v7a"):
            path = WORK / (abi + "-librenpython.so")
            path.write_bytes(apk.read("lib/" + abi + "/librenpython.so"))
            exports = run("readelf", "-Ws", path, capture_output=True, text=True).stdout
            dynamic = run("readelf", "-d", path, capture_output=True, text=True).stdout
            report["native"][abi] = {
                "jni": sorted(set(re.findall(r"\b(?:Java_[A-Za-z0-9_]+|JNI_OnLoad)\b", exports))),
                "needed": re.findall(r"Shared library: \[([^]]+)\]", dynamic),
                "soname": re.findall(r"Library soname: \[([^]]+)\]", dynamic),
                "python2_symbols": bool(re.search(r"\bPyString_FromString\b", exports)),
            }
        report["private_assets"] = sorted(n for n in names if n.startswith("assets/private") or n.startswith("assets/x-renpy"))
    report["status"] = "candidate compiled, not installed or integrated"
finally:
    (ROOT / "renpy7-build-report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))
