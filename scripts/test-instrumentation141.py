#!/usr/bin/env python3
"""The CI gate still rejects failures even when am instrument returns zero."""
from pathlib import Path
import runpy

classify = runpy.run_path(str(Path(__file__).with_name('check-instrumentation141.py')))['classify']
assert classify(['INSTRUMENTATION_RESULT: forja_block7=PASS', 'INSTRUMENTATION_CODE: -1'], 'forja_block7') is None
assert classify(['INSTRUMENTATION_RESULT: forja_block7=FAIL', 'INSTRUMENTATION_RESULT: stack=java.lang.AssertionError: Native save', 'INSTRUMENTATION_CODE: 0'], 'forja_block7') == 'java.lang.AssertionError: Native save'
assert classify(['INSTRUMENTATION_RESULT: forja_block7=PASS', 'INSTRUMENTATION_CODE: 0'], 'forja_block7') is not None
assert classify(['INSTRUMENTATION_RESULT: forja_reinstall=PASS', 'INSTRUMENTATION_RESULT: forja_reinstall=FAIL', 'INSTRUMENTATION_CODE: -1'], 'forja_reinstall') is not None
assert classify(['INSTRUMENTATION_RESULT: stack=java.io.IOException: /data/user/0/private'], 'forja_block7') == 'java.io.IOException'
assert classify(['INSTRUMENTATION_FAILED: component missing'], 'forja_block7') == 'Android recusou iniciar a instrumentação'
print('PASS bounded Android CI annotation and failure gate')
