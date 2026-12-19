"""Apply the Forja 1.0.9 control toggle integration to pristine imported source.

The imported files are provenance-locked. Apply this patch only to in-memory
copies during staging. Every hunk must match exactly; never fuzz or skip a hunk.
"""
from pathlib import Path
import re
import sys

PATCH = Path(__file__).with_name("control-toggle109.patch")

def apply(name, source):
    original = source.splitlines(keepends=True)
    output = []
    cursor = 0
    active = False
    matched = False
    lines = PATCH.read_text(encoding="utf-8").splitlines(keepends=True)
    i = 0
    while i < len(lines):
        line = lines[i]
        i += 1
        if line.startswith("--- "):
            active = Path(line[4:].strip()).name == name
            if active:
                if matched:
                    raise RuntimeError("Duplicate toggle source " + name)
                matched = True
            continue
        if not active or not line.startswith("@@ "):
            continue
        header = re.match(r"@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@", line)
        if not header:
            raise RuntimeError("Invalid toggle patch header: " + line)
        count = int(header.group(2) or 1)
        expected_count = int(header.group(4) or 1)
        pos = int(header.group(1)) - (1 if count else 0)
        if pos < cursor or pos > len(original):
            raise RuntimeError("Invalid toggle patch position: " + name)
        output.extend(original[cursor:pos])
        cursor = pos
        read = wrote = 0
        while read < count or wrote < expected_count:
            if i >= len(lines):
                raise RuntimeError("Incomplete toggle patch: " + name)
            row = lines[i]
            i += 1
            prefix, value = row[0], row[1:]
            if prefix in (" ", "-"):
                if cursor >= len(original) or original[cursor] != value:
                    raise RuntimeError("Toggle source mismatch: %s:%d" % (name,cursor+1))
                cursor += 1
                read += 1
            if prefix in (" ", "+"):
                output.append(value)
                wrote += 1
            if prefix not in (" ", "-", "+") or read > count or wrote > expected_count:
                raise RuntimeError("Invalid toggle patch hunk: " + name)
    if not matched:
        return source
    output.extend(original[cursor:])
    return "".join(output)

if __name__ == "__main__":
    src, dest = map(Path, sys.argv[1:])
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(apply(src.name, src.read_text(encoding="utf-8")), encoding="utf-8")
