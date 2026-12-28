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
    K_RETURN=66, K_PAGEUP=111, K_SPACE=32, K_ESCAPE=52,
    K_UP=19, K_DOWN=20, K_LEFT=21, K_RIGHT=22, KMOD_LCTRL=64,
    KEYDOWN=1, KEYUP=0,
    event=SimpleNamespace(post=events.append, Event=lambda kind, **kw: (kind, kw["key"], kw["mod"])),
)

for engine in ("7", "8"):
    src = controls(engine)
    assert "Function(_forja_poll_held" not in src
    with tempfile.TemporaryDirectory() as folder:
        config = SimpleNamespace(periodic_callbacks=[], interact_callbacks=[], start_callbacks=[], skipping=None, allow_skipping=True)
        ns = dict(_forja_bridge=folder, _forja_os=os, _forja_json=json, config=config)
        start = src.index("        _forja_keys_path = ")
        end = src.index("        def _forja_poll_bridge", start)
        toggle_start = src.index("        def _forja_poll_toggle_state")
        toggle_end = src.index("\n        ", src.index("                pass", toggle_start) + len("                pass"))
        exec(textwrap.dedent(src[toggle_start:toggle_end]), ns)
        exec(textwrap.dedent(src[start:end]), ns)
        restarts = []
        class Skip:
            def get_selected(self):
                return config.skipping and config.skipping != "fast"
            def __call__(self):
                if config.allow_skipping:
                    config.skipping = None if config.skipping else "slow"
        ns["Skip"] = Skip
        ns["renpy"] = SimpleNamespace(restart_interaction=lambda: restarts.append(True))
        toggle = Path(folder, "toggle-state.json")
        ns["_forja_poll_toggle_state"]()
        assert json.loads(toggle.read_text()) == {"skipping": False, "receipt": ""}
        modified = toggle.stat().st_mtime_ns
        ns["_forja_poll_toggle_state"]()
        assert toggle.stat().st_mtime_ns == modified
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
        assert events == [(1, 66, 0)] and bool(config.skipping)
        send(4, [], [[3, 66, False], [4, 54, False]])
        assert events == [(1, 66, 0), (0, 66, 0)] and bool(config.skipping)
        send(6, [], [[5, 54, True], [6, 54, False]])
        assert not bool(config.skipping) and len(events) == 2
        # Two taps before the same poll cancel each other.
        send(10, [], [[7,54,True],[8,54,False],[9,54,True],[10,54,False]])
        assert not bool(config.skipping)
        events.clear()
        send(300, [19,54], [[299, 52, True], [300, 52, False]])
        assert not bool(config.skipping)  # never replay a lost advance tap
        send(302, [], [[301, 19, False],[302,54,False]])
        assert events == [(1, 19, 0), (0, 19, 0)] and not bool(config.skipping)

        # The dedicated button's latest intent is independent of the journal
        # and the slower slot command queue. Run interaction callbacks alone
        # (native skipping may restart the interaction before PERIODIC fires).
        interaction, = config.interact_callbacks
        request = Path(folder, "advance-request")
        def intent(n, desired):
            token = "%032x" % n
            tmp = request.with_suffix(".tmp")
            tmp.write_text(token + ":" + str(int(desired)))
            tmp.replace(request)
            return token
        def receipt(token, expected):
            assert bool(config.skipping) == expected
            assert json.loads(toggle.read_text()) == {"skipping": expected, "receipt": token}
        token = intent(1, True)
        interaction()
        receipt(token, True)
        # A busy generic command queue must not delay the stop.
        queued = [Path(folder, "%02d.cmd" % n) for n in range(24)]
        for item in queued:
            item.write_text("slots")
        token = intent(2, False)
        interaction()
        receipt(token, False)
        assert all(item.exists() for item in queued)
        for item in queued:
            item.unlink()
        # Rapid start/stop before the engine polls: no start should be replayed.
        intent(3, True)
        token = intent(4, False)
        interaction()
        receipt(token, False)
        interaction()
        receipt(token, False)
        # Restart immediately after a stop and use both callback paths.
        token = intent(5, True)
        poll()
        receipt(token, True)
        config.skipping = None  # native choice/unread-line stop
        interaction()
        receipt(token, False)
        poll()
        receipt(token, False)  # old start intent must not be replayed
        token = intent(6, True)
        interaction()
        receipt(token, True)
        config.allow_skipping = False  # upstream Skip() now refuses even a stop
        restart_count = len(restarts)
        token = intent(7, False)
        interaction()
        receipt(token, False)
        assert len(restarts) == restart_count + 1
        interaction()
        assert len(restarts) == restart_count + 1  # no repeated restart
        config.skipping = "fast"
        token = intent(8, False)
        interaction()
        receipt(token, False)
        assert config.skipping is None and len(restarts) == restart_count + 2
        token = intent(9, True)
        interaction()
        receipt(token, False)  # a refused start must respect the game policy
        config.allow_skipping = True
        # Keep the final receipt for subsequent legacy command compatibility.
        last_receipt = token

        # Both pinned engines transfer control instead of returning from FileLoad.
        class RestartContext(Exception):
            pass

        class Load:
            def __init__(self, name, slot, confirm):
                assert name == "forja-1" and slot and not confirm

            def get_sensitive(self):
                return True

            def __call__(self):
                raise RestartContext()

        notifications = []
        ns.update(FileLoad=Load, _forja_slot_name=lambda n: "forja-"+n,
                  _forja_poll_input=lambda: None, _forja_write_state=lambda *args: None,
                  _forja_slot_revision=lambda name: "current", _forja_slot_occupied=lambda name: True,
                  renpy=SimpleNamespace(game=SimpleNamespace(interface=SimpleNamespace(),CONTROL_EXCEPTIONS=(RestartContext,)),
                                        notify=notifications.append, restart_interaction=lambda: restarts.append(True)))
        exec(textwrap.dedent(src[end:src.index("init python:", end)]), ns)
        command = Path(folder, "slot.cmd")
        for expected in (True, False, True):
            command.write_text("advance")
            ns["_forja_poll_bridge"]()
            ns["_forja_poll_toggle_state"]()
            assert json.loads(toggle.read_text()) == {"skipping": expected, "receipt": last_receipt}
        for _ in range(2):
            command.write_text("stop_advance")
            ns["_forja_poll_bridge"]()
            ns["_forja_poll_toggle_state"]()
            assert json.loads(toggle.read_text()) == {"skipping": False, "receipt": last_receipt}
        command.write_text("advance")
        ns["_forja_poll_bridge"]()
        ns["_forja_poll_toggle_state"]()
        assert json.loads(toggle.read_text()) == {"skipping": True, "receipt": last_receipt}
        config.skipping = None  # Ren'Py itself may stop on an unread line/choice.
        ns["_forja_poll_toggle_state"]()
        assert json.loads(toggle.read_text()) == {"skipping": False, "receipt": last_receipt}
        print("PASS RenPy", engine, "priority stop, rapid taps, busy queue, native stop and legacy toggle")
        command.write_text("load:1:stale")
        ns["_forja_poll_bridge"]()
        assert len(notifications) == 1 and "slot mudou" in notifications[0]
        command.write_text("load:1:current")
        try:
            ns["_forja_poll_bridge"]()
        except RestartContext:
            assert not command.exists() and len(notifications) == 1
        else:
            raise AssertionError("Forja swallowed the Ren'Py load transition")
        print("PASS RenPy", engine, "slot revision and load transition")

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
