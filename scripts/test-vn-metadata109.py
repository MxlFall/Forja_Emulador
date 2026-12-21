"""Exercise the runtime metadata hook without launching a game or loading its scripts."""
from pathlib import Path
from types import SimpleNamespace
import base64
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
    with tempfile.TemporaryDirectory() as directory:
        start = source.index("        def _forja_capture():")
        end = source.index("        # Same supported values as RenPyConfig.", start)
        stem = "Ação - captura"
        runtime = SimpleNamespace(notify=lambda msg: None, screenshot=lambda path: Path(path).write_bytes(b"image"))
        namespace = {"renpy": runtime, "_forja_os": os}
        exec(textwrap.dedent(source[start:end]), namespace)
        with patch.dict(os.environ, {"FORJA_CAPTURE_DIR": directory, "FORJA_CAPTURE_STEM": base64.b64encode(stem.encode()).decode()}):
            capture = namespace["_forja_capture"]
            capture()
            first = Path(directory, stem + "001.png")
            assert first.read_bytes() == b"image"
            first.write_bytes(b"keep")
            capture()
            assert first.read_bytes() == b"keep" and Path(directory, stem + "002.png").is_file()
            runtime.screenshot = lambda path: False
            capture()
            assert not Path(directory, stem + "003.png").exists()
            os.environ["FORJA_CAPTURE_STEM"] = base64.b64encode(b"../bad - captura").decode()
            runtime.screenshot = lambda path: Path(path).write_bytes(b"bad")
            capture()
            assert len(list(Path(directory).iterdir())) == 2
    print("RenPy", generation, "capturas numeradas OK")
    print("RenPy", generation, "captura de metadados no primeiro menu OK")
