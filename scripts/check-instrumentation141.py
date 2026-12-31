#!/usr/bin/env python3
"""Check Android instrumentation output and expose a bounded CI annotation.

Android's `am instrument` may return shell status 0 when assertions fail.
This gate requires both the expected result and the success result code.
Only synthetic fixture exception/assertion messages are reported, not logs,
paths or arbitrary environment details.
"""
import argparse
import re
from pathlib import Path


def classify(lines, key):
    expected = f"INSTRUMENTATION_RESULT: {key}="
    results = [line[len(expected):] for line in lines if line.startswith(expected)]
    codes = [line[len("INSTRUMENTATION_CODE: "):] for line in lines
             if line.startswith("INSTRUMENTATION_CODE: ")]
    if results == ["PASS"] and codes == ["-1"]:
        return None
    for line in lines:
        match = re.search(r"(?:^INSTRUMENTATION_RESULT: stack=|^\s*(?:Caused by: )?)([\w.$]+(?:Exception|Error))(?::\s*(.*))?$", line)
        if match:
            name, reason = match.groups()
            reason = (reason or "").strip()
            # Fixture assertions intentionally use bounded, plain labels. Do
            # not copy untrusted URLs, filesystem paths, or arbitrary values.
            if re.fullmatch(r"[A-Za-z0-9 ._()\-]{1,130}", reason):
                return f"{name}: {reason}"
            return name
    if any(line.startswith("INSTRUMENTATION_FAILED:") for line in lines):
        return "Android recusou iniciar a instrumentação"
    def state(values, expected):
        if not values:
            return "ausente"
        return "válido" if values == [expected] else "inválido"
    return f"resultado {state(results, 'PASS')}; código {state(codes, '-1')}"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('log', type=Path)
    parser.add_argument('key', choices=['forja_block7', 'forja_reinstall', 'forja_classic', 'forja_midp'])
    parser.add_argument('phase', choices=[
        'block7', 'classic-159', 'midp-161', 'psp-only', 'storage-route-149',
        '112-seed', '112-upgrade', '119-seed', '119-upgrade119', '1119-seed', '1119-upgrade',
    ])
    args = parser.parse_args()
    error = classify(args.log.read_text(encoding='utf-8', errors='replace').splitlines(), args.key)
    if error is not None:
        safe = error.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
        print(f'::error title=Android {args.phase}::{safe}')
        return 1
    print(f'PASS instrumentação Android: {args.phase}')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
