"""Exercise the runtime metadata hook without launching a game or loading its scripts."""
from pathlib import Path
from types import SimpleNamespace
import json
import os
import runpy
import tempfile
import textwrap
from unittest.mock import patch

port = runpy.run_path(str(Path(__file__).resolve().parents[1] / "runtime/vn/port_controls.py"))
for generation in ("7", "8"):
    source = port["controls"](generation)
    start = source.index("        def _forja_first_interaction(")
    end = source.index("        config.interact_callbacks.append(_forja_first_interaction)", start)
    hook = textwrap.dedent(source[start:end])
    with tempfile.TemporaryDirectory() as directory:
        identity = "a" * 64
        config = SimpleNamespace(name="Título da VN", version="2.4")
        namespace = {"config": config, "_forja_os": os, "_forja_json": json}
        with patch.dict(os.environ, {"FORJA_TRANSLATION_DIR": directory, "FORJA_CONTENT": identity, "FORJA_LOG_DIR": ""}):
            exec(compile(hook, "generated-metadata-hook", "exec"), namespace)
            namespace["_forja_first_interaction"]()
            path = Path(directory) / "metadata109.json"
            assert json.loads(path.read_text()) == {"sha": identity, "name": "Título da VN", "version": "2.4"}
            config.name = "Alteração durante a partida"
            namespace["_forja_first_interaction"]()
            assert json.loads(path.read_text())["name"] == "Título da VN"
            assert not (Path(directory) / "metadata109.json.tmp").exists()
    print("RenPy", generation, "captura de metadados no primeiro menu OK")
