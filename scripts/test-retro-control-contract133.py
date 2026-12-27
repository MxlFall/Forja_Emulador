"""Compile the actual pinned-and-staged profile rules with the native input maps."""
from pathlib import Path
import runpy
import shutil
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
source = root / 'runtime/vn/legacy-source/app/src/main/java/com/mxlfall/forja/ForjaProfileRules.java'
apply = runpy.run_path(str(root / 'runtime/vn/control_toggle109.py'))['apply']
patch = runpy.run_path(str(root / 'runtime/retro/controls.py'))['patch']

def replace(text, old, new):
    assert text.count(old) == 1, old
    return text.replace(old, new, 1)

with tempfile.TemporaryDirectory(prefix='forja-control-contract-133-') as tmp:
    path = Path(tmp) / source.name
    path.write_text(patch('ForjaProfileRules', apply(source.name, source.read_text(encoding='utf-8')), replace), encoding='utf-8')
    javac = [shutil.which('javac')] if shutil.which('javac') else ['java', '-m', 'jdk.compiler/com.sun.tools.javac.Main']
    subprocess.run(javac + ['-source', '17', '-target', '17', '-encoding', 'UTF-8', '-d', tmp, str(path), str(root/'runtime/retro/java/com/mxlfall/forja/RetroInputMap133.java'), str(root/'scripts/RetroInputMap133Test.java'), str(root/'runtime/retro/java/com/mxlfall/forja/RetroPadRouter132.java'), str(root/'scripts/RetroPadRouter132Test.java')], check=True)
    subprocess.run(['java', '-cp', tmp, 'com.mxlfall.forja.RetroInputMap133Test'], check=True)
    subprocess.run(['java', '-cp', tmp, 'com.mxlfall.forja.RetroPadRouter132Test'], check=True)
