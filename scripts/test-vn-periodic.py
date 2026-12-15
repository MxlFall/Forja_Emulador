"""Test the integrated control callback without Android or a game."""
import json
import os
from pathlib import Path
import runpy
import sys
import tempfile
import textwrap
from types import SimpleNamespace

vn = Path(__file__).resolve().parents[1] / "runtime/vn"
controls = runpy.run_path(str(vn / "port_controls.py"))["controls"]
events = []
sys.modules["pygame_sdl2"] = SimpleNamespace(
    K_RETURN=66, K_PAGEUP=111, K_LCTRL=54, K_ESCAPE=52,
    K_UP=19, K_DOWN=20, K_LEFT=21, K_RIGHT=22, KMOD_LCTRL=64,
    KEYDOWN=1, KEYUP=0,
    event=SimpleNamespace(post=events.append, Event=lambda kind, **kw: (kind, kw["key"], kw["mod"])),
)

for engine in ("7", "8"):
    src = controls(engine)
    assert "Function(_forja_poll_held" not in src
    with tempfile.TemporaryDirectory() as folder:
        config = SimpleNamespace(periodic_callbacks=[])
        ns = dict(_forja_bridge=folder, _forja_os=os, _forja_json=json, config=config)
        start = src.index("        _forja_keys_path = ")
        end = src.index("        def _forja_poll_bridge", start)
        exec(textwrap.dedent(src[start:end]), ns)
        poll, = config.periodic_callbacks
        journal = Path(folder, "held-keys.json")

        def send(sequence, held, changes):
            tmp = journal.with_suffix(".tmp")
            tmp.write_text(json.dumps(dict(sequence=sequence, held=held, events=changes)))
            tmp.replace(journal)
            poll()
            poll()  # unchanged journal must not repeat events

        events.clear()
        poll()
        send(2, [54, 66], [[1, 54, True], [2, 66, True]])
        send(4, [], [[3, 66, False], [4, 54, False]])
        assert events == [(1, 54, 64), (1, 66, 64), (0, 66, 64), (0, 54, 0)]
        events.clear()
        send(300, [19], [[299, 52, True], [300, 52, False]])
        send(301, [], [[301, 19, False]])
        assert events == [(1, 19, 0), (0, 19, 0)]

    start = src.index('        if _forja_cfg.get("limitedRam"')
    end = src.index('        if _forja_fps in', start)
    for auto, cache, predict, screens, expected in [
        (True, 400, 32, None, (160, 8)), (True, 64, 2, None, (64, 2)),
        (True, None, 0, 4, (None, 0)), (False, 400, 32, None, (400, 32))
    ]:
        config = SimpleNamespace(image_cache_size_mb=cache, predict_statements=predict, image_cache_size=screens)
        exec(textwrap.dedent(src[start:end]), dict(_forja_cfg={"limitedRam": auto}, config=config))
        assert (config.image_cache_size_mb, config.predict_statements) == expected
        assert config.image_cache_size == screens
    print("PASS RenPy", engine, "periodic key transitions, missed journal recovery and RAM policy")
