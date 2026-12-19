import os
import runpy
import tempfile
import textwrap
from pathlib import Path
from types import SimpleNamespace
controls=runpy.run_path(str(Path(__file__).resolve().parents[1]/"runtime/vn/port_controls.py"))["controls"]
for generation,suffix in (("7","-LT1.save"),("8",".save")):
    source=controls(generation)
    start=source.index("        def _forja_slot_name(number):")
    end=source.index("        def _forja_slot_revision(name):",start)
    code=textwrap.dedent(source[start:end])
    with tempfile.TemporaryDirectory() as directory:
        root=Path(directory)
        callbacks=[]
        fake=SimpleNamespace(savegame_suffix=suffix,game=SimpleNamespace(post_init=callbacks))
        env=dict(os.environ,FORJA_SLOT_DIR=directory,FORJA_SAVE_DIR=directory)
        env.pop("FORJA_EXTRACT_ONLY",None)
        fs=SimpleNamespace(environ=env,path=os.path,link=os.link,unlink=os.unlink)
        exec(code,{"_forja_os":fs,"renpy":fake})
        assert len(callbacks)==1
        (root/"forja-import-1.pending").write_bytes(b"import")
        (root/"forja-import-2.pending").write_bytes(b"new")
        (root/("forja-2"+suffix)).write_bytes(b"old")
        (root/"forja-import-3.pending").symlink_to(root/"forja-import-2.pending")
        env["FORJA_EXTRACT_ONLY"]="1"
        callbacks[0]()
        assert (root/"forja-import-1.pending").exists()
        del env["FORJA_EXTRACT_ONLY"]
        callbacks[0]()
        assert (root/("forja-1"+suffix)).read_bytes()==b"import"
        assert not (root/"forja-import-1.pending").exists()
        assert (root/("forja-2"+suffix)).read_bytes()==b"old"
        assert (root/"forja-import-2.pending").read_bytes()==b"new"
        assert not (root/("forja-3"+suffix)).exists()
        callbacks[0]()
        assert (root/("forja-1"+suffix)).read_bytes()==b"import"
print("RenPy slot import: runtime suffix, occupied slot, symlink, extraction-only and repeated launch OK")
