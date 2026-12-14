#!/usr/bin/env python3
"""Check the known-good RGSS source revisions and inventory candidate notices.
This is not a license compliance determination or distribution authorization.
"""
import hashlib
import json
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
LOCK = ROOT / "tools/rpgm-source-lock.json"

def git(path, *args):
    return subprocess.check_output(["git", "-C", str(path), *args], text=True).strip()

def compare(expected, actual):
    if expected != actual:
        raise ValueError("Source revision mismatch: " + json.dumps(
            {"expected": expected, "actual": actual}, sort_keys=True))

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def verify_archive(path, spec):
    if not path.is_file() or path.is_symlink():
        raise ValueError("Missing source archive: " + str(path))
    if path.stat().st_size != spec["bytes"] or sha(path) != spec["sha256"]:
        raise ValueError("Source archive checksum or size mismatch: " + str(path))
    return {"version":spec["version"],"file":spec["file"],"sha256":spec["sha256"],"bytes":spec["bytes"]}

def notices(path):
    # Root notices and first-level docs, plus notices under common license directories.
    # These are leads for review, not a complete list of embedded obligations.
    result = {}
    for f in path.rglob("*"):
        rel = f.relative_to(path)
        if any(p in (".git", "build", "cmakebuild") or p.startswith("build-") for p in rel.parts):
            continue
        if len(rel.parts) > 3 or not f.is_file() or f.is_symlink():
            continue
        if re.match(r"(?i)^(license|licence|copying|copyright|notice|legal|bsd-license|gpl|lgpl)([._-].*|$)", f.name):
            if f.stat().st_size <= 2 * 1024 * 1024:
                result[rel.as_posix()] = sha(f)
    return dict(sorted(result.items()))

def submodule_inventory(name, status, lock):
    """Accept only explicitly documented, unused gitlinks when uninitialized."""
    optional = lock.get("optional_uninitialized_submodules", {}).get(name, {})
    required = lock.get("required_submodules", {}).get(name, {})
    seen = {}
    for row in status.splitlines():
        if not row.strip():
            continue
        # git status prefixes a space for an initialized matching checkout.
        # Never strip it before interpreting the state.
        match = re.fullmatch(r"([ +U-])([0-9a-f]{40}) (.+?)(?: \([^()]*\))?", row)
        if not match:
            raise ValueError("Malformed submodule status: " + name + ": " + row)
        state, revision, path = match.groups()
        if path in seen:
            raise ValueError("Duplicate submodule: " + name + ": " + path)
        if path not in required and path not in optional:
            raise ValueError("Unknown gitlink: " + name + ": " + path)
        if state in ("+", "U"):
            raise ValueError("Mismatched submodule: " + name + ": " + path)
        if state == "-" and optional.get(path) != revision:
            raise ValueError("Unresolved required or unknown submodule: " + name + ": " + path)
        if path in required and required[path] != revision:
            raise ValueError("Required gitlink changed: " + name + ": " + path)
        if path in optional and optional[path] != revision:
            raise ValueError("Optional gitlink changed: " + name + ": " + path)
        seen[path] = {"revision": revision, "state": "optional_not_checked_out" if state == "-" else "initialized"}
    for path in required:
        if seen.get(path, {}).get("state") != "initialized":
            raise ValueError("Required submodule missing: " + name + ": " + path)
    for path in optional:
        if path not in seen:
            raise ValueError("Optional gitlink not inventoried: " + name + ": " + path)
    return seen

def inspect(upstream, audit):
    lock = json.loads(LOCK.read_text())
    declared = json.loads((upstream / "deps.json").read_text())["native"]
    compare(lock["upstream"], git(upstream, "rev-parse", "HEAD"))
    expected_names = sorted(lock["git_dependencies"])
    actual_names = sorted(k for k,v in declared.items() if "repo" in v)
    compare(expected_names, actual_names)
    compare({k:v["version"] for k,v in lock["archives"].items()}, {k:v["version"] for k,v in declared.items() if "repo" not in v})
    jni = upstream / "app/jni"
    archive_report = {name:verify_archive(jni / ".forja-source-archives" / spec["file"], spec)
                      for name,spec in lock["archives"].items()}
    actual = {}
    for name in expected_names:
        folder = jni / name
        if not (folder / ".git").exists():
            raise ValueError("Missing dependency checkout: " + name)
        actual[name] = git(folder, "rev-parse", "HEAD")
    compare(lock["git_dependencies"], actual)
    report = {"reference_run":lock["reference_run"], "upstream":lock["upstream"],
              "verified_git_dependencies":actual, "verified_archives":archive_report,
              "distribution_approved":False}
    report["submodules"] = {}
    errors = []
    for name in expected_names:
        status = subprocess.check_output(["git", "-C", str(jni / name), "submodule", "status", "--recursive"], text=True)
        try:
            found = submodule_inventory(name, status, lock)
            if found:
                report["submodules"][name] = found
        except ValueError as error:
            errors.append(str(error) + "\nRaw status:\n" + status)
    if errors:
        raise ValueError("Submodule inventory failed:\n" + "\n".join(errors))
    if audit:
        report["notices"] = {"upstream":notices(upstream)}
        report["missing_notice_candidates"] = []
        for name in sorted(declared):
            folder = jni / name
            if not folder.is_dir():
                raise ValueError("Missing dependency source: " + name)
            found = notices(folder)
            report["notices"][name] = found
            if not found:
                report["missing_notice_candidates"].append(name)
        report["pending"] = [
            "Review actual linked/embedded code and complete notice inventory.",
            "Determine GPL/LGPL obligations and compatible licensing for combined application.",
            "Provide exact corresponding source and reproducible build scripts before distribution.",
            "Run ARM device tests and Ren'Py regression."
        ]
    print(json.dumps(report, indent=2, sort_keys=True))
    print("Verified 13 Git source revisions and libiconv archive; release remains blocked.", flush=True)

if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] not in ("verify", "audit"):
        raise SystemExit("Usage: rpgm_source_audit.py verify|audit UPSTREAM")
    inspect(pathlib.Path(sys.argv[2]), sys.argv[1] == "audit")
