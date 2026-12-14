"""Move shared control classes into the real Ren'Py library exactly once.
The app already depends on renpyandroid; never introduce the reverse dependency.
"""
from pathlib import Path
import shutil

SHARED = (
    "ForjaEngineOverlay", "ForjaInputState", "ForjaControlLayout", "ForjaVisual",
    "ForjaProfileMenu", "ForjaProfileStore", "ForjaProfileRules",
    "ForjaButtonArt", "ForjaVirtualStick", "ForjaGamepad", "ForjaButtonFiles", "ForjaEditorDrag", "ForjaControlPreviews",
)

def stage_controls(app_java, library_java):
    source = Path(app_java) / "com/mxlfall/forja"
    target = Path(library_java) / "com/mxlfall/forja"
    if source.resolve() == target.resolve():
        raise RuntimeError("Control module roots must be distinct")
    for name in SHARED:
        src, dst = source / (name + ".java"), target / (name + ".java")
        if not src.is_file() or dst.exists():
            raise RuntimeError("Missing or duplicate shared control class: " + name)
    target.mkdir(parents=True, exist_ok=True)
    for name in SHARED:
        src, dst = source / (name + ".java"), target / (name + ".java")
        shutil.move(str(src), str(dst))
