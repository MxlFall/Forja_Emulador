#!/usr/bin/env python3
"""The CI gate still rejects failures even when am instrument returns zero."""
from pathlib import Path
import re
import runpy
import subprocess
import sys
from tempfile import TemporaryDirectory

checker = Path(__file__).resolve().with_name('check-instrumentation141.py')
classify = runpy.run_path(str(checker))['classify']
assert classify(['INSTRUMENTATION_RESULT: forja_block7=PASS', 'INSTRUMENTATION_CODE: -1'], 'forja_block7') is None
assert classify(['INSTRUMENTATION_RESULT: forja_block7=FAIL', 'INSTRUMENTATION_RESULT: stack=java.lang.AssertionError: Native save', 'INSTRUMENTATION_CODE: 0'], 'forja_block7') == 'java.lang.AssertionError: Native save'
assert classify(['INSTRUMENTATION_RESULT: forja_block7=PASS', 'INSTRUMENTATION_CODE: 0'], 'forja_block7') is not None
assert classify(['INSTRUMENTATION_RESULT: forja_reinstall=PASS', 'INSTRUMENTATION_RESULT: forja_reinstall=FAIL', 'INSTRUMENTATION_CODE: -1'], 'forja_reinstall') is not None
assert classify(['INSTRUMENTATION_RESULT: stack=java.io.IOException: /data/user/0/private'], 'forja_block7') == 'java.io.IOException'
assert classify(['INSTRUMENTATION_FAILED: component missing'], 'forja_block7') == 'Android recusou iniciar a instrumentação'

# Exercise argparse too. Check literal phases from the shell/workflow callers
# before building the APK. The upgrade runners expand their phases at runtime.
root = checker.parents[1]
calls = set()
for source in [*checker.parent.glob('*.sh'), *(root / '.github/workflows').glob('*.yml')]:
    calls.update(re.findall(r'check-instrumentation141\.py"?\s+\S+\s+(forja_\w+)\s+"?([\w-]+)"?(?=[;\s]|$)',
                            source.read_text(encoding='utf-8')))
assert {('forja_block7', phase) for phase in ('block7', 'psp-only', 'storage-route-149')} <= calls
calls.update(('forja_reinstall', phase) for phase in ('112-seed', '112-upgrade', '119-seed', '119-upgrade119'))

with TemporaryDirectory() as tmp:
    log = Path(tmp) / 'am.txt'
    def check_cli(key, phase, result, code, status):
        log.write_text(f'INSTRUMENTATION_RESULT: {key}={result}\r\nINSTRUMENTATION_CODE: {code}\r\n')
        proc = subprocess.run([sys.executable, checker, log, key, phase], text=True, capture_output=True)
        assert proc.returncode == status, (key, phase, proc.stdout, proc.stderr)

    for key, phase in sorted(calls):
        check_cli(key, phase, 'PASS', -1, 0)
        check_cli(key, phase, 'FAIL', -1, 1)
        check_cli(key, phase, 'PASS', 0, 1)
    check_cli('forja_block7', 'unknown-phase', 'PASS', -1, 2)
print('PASS bounded Android CI annotation and failure gate')
