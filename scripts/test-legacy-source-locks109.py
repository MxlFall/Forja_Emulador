"""Guard the pinned original inputs while testing the staged Forja code."""
from pathlib import Path
import hashlib
import json
import runpy
root = Path(__file__).resolve().parents[1]
vn = root / "runtime/vn"
rpg = root / "runtime/rpgm"
for folder, manifest, key in (
    (vn, "source-lock.json", "gitBlobSha"),
    (rpg, "source-manifest.json", "git_blob"),
):
    entries = json.loads((folder / manifest).read_text(encoding="utf-8"))["files"]
    for item in entries:
        file = folder / "legacy-source" / item["path"]
        data = file.read_bytes()
        sha = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
        assert sha == item[key], "Original source changed: " + str(file)
    print("Pinned", folder.name, "sources:", len(entries))
apply = runpy.run_path(str(vn / "control_toggle109.py"))["apply"]
rules = (vn / "legacy-source/app/src/main/java/com/mxlfall/forja/ForjaProfileRules.java").read_text(encoding="utf-8")
assert "collapseControlToggle" not in rules
assert "collapseControlToggle" in apply("ForjaProfileRules.java", rules)
try:
    apply("ForjaProfileRules.java", rules.replace("this.settings=immutable(settings);", "changed original"))
except RuntimeError:
    pass
else:
    raise AssertionError("Patch accepted a changed original hunk")
print("Control toggle integration preserves originals and rejects changed anchors")
