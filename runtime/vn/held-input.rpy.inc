        # Android's shared ownership/combination executor emits a bounded journal.
        # Use the default Ren'Py semantic keys, with real KEYDOWN/KEYUP transitions.
        _forja_keys_path = _forja_os.path.join(_forja_bridge, "held-keys.json")
        def _forja_poll_held(_state={"last":0,"held":set(),"stamp":None}):
            try:
                st = _forja_os.stat(_forja_keys_path)
                stamp = (st.st_mtime, st.st_size, st.st_ino)
                if stamp == _state["stamp"]:
                    return
                import pygame_sdl2 as pygame
                with open(_forja_keys_path, "r") as stream:
                    data = _forja_json.loads(stream.read(16384))
                keys = {66:pygame.K_RETURN,111:pygame.K_PAGEUP,54:pygame.K_SPACE,52:pygame.K_ESCAPE,
                        19:pygame.K_UP,20:pygame.K_DOWN,21:pygame.K_LEFT,22:pygame.K_RIGHT}
                latest = int(data["sequence"])
                desired = set(int(x) for x in data["held"])
                if not desired.issubset(set(keys)) or latest < _state["last"]:
                    return
                events = data["events"]
                if len(events) > 128:
                    return
                pending = [e for e in events if int(e[0]) > _state["last"]]
                # Validate the whole suffix before posting anything.
                contiguous = bool(pending) and int(pending[0][0]) == _state["last"] + 1
                serial = _state["last"]
                for e in pending:
                    if len(e)!=3 or int(e[1]) not in keys or not isinstance(e[2],bool):
                        return
                    serial += 1
                    if int(e[0]) != serial:
                        contiguous = False
                contiguous = contiguous and serial == latest
                def emit(code, down, semantic=True):
                    if down:
                        if code in _state["held"]:
                            return
                        _state["held"].add(code)
                    else:
                        if code not in _state["held"]:
                            return
                        _state["held"].discard(code)
                    # A real rising edge toggles the Ren'Py native skip.
                    # A recovered held level must never replay a lost tap.
                    if code == 54:
                        if down and semantic:
                            if config.skipping:
                                _forja_stop_skip()
                            else:
                                Skip()()
                        return
                    mods = 0
                    pygame.event.post(pygame.event.Event(pygame.KEYDOWN if down else pygame.KEYUP,
                        key=keys[code], unicode=u"", mod=mods, repeat=False, scancode=0))
                if contiguous:
                    for e in pending:
                        emit(int(e[1]),e[2])
                # Resync on journal overflow or missed updates; never replay old taps.
                for code in sorted(_state["held"]-desired):
                    emit(code,False,False)
                for code in sorted(desired-_state["held"]):
                    emit(code,True,False)
                _state["last"] = latest
                _state["stamp"] = stamp
            except Exception:
                pass

        def _forja_stop_skip():
            # Both pinned Ren'Py versions gate Skip() on get_sensitive(),
            # including when stopping. A choice/unseen line or a temporary
            # config.allow_skipping=False must not prevent cancelling skip.
            if config.skipping:
                config.skipping = None
                renpy.restart_interaction()

        # Dedicated touch skip uses an explicit desired state rather than a
        # queued toggle. A later stop replaces an unprocessed start atomically.
        _forja_advance_path = _forja_os.path.join(_forja_bridge, "advance-request")
        def _forja_poll_advance(_state={"receipt":"","stamp":None}):
            try:
                st = _forja_os.stat(_forja_advance_path)
                stamp = (st.st_mtime, st.st_size, st.st_ino)
                if stamp == _state["stamp"]:
                    return _state["receipt"]
                with open(_forja_advance_path, "r") as stream:
                    raw = stream.read(36)
                if len(raw) != 34 or raw[32] != ":" or raw[33] not in "01":
                    return _state["receipt"]
                token = raw[:32]
                if any(c not in "0123456789abcdef" for c in token):
                    return _state["receipt"]
                if token != _state["receipt"]:
                    desired = raw[33] == "1"
                    if desired:
                        if not config.skipping:
                            Skip()()
                    else:
                        _forja_stop_skip()
                    # Don't acknowledge a stop that the engine has not applied.
                    if not desired and config.skipping:
                        return _state["receipt"]
                    _state["receipt"] = token
                _state["stamp"] = stamp
            except (IOError, OSError, ValueError):
                pass
            return _state["receipt"]

        def _forja_poll_priority():
            _forja_poll_held()
            _forja_poll_toggle_state()

        # PERIODIC normally fires every 50 ms. Native skip can repeatedly
        # restart interactions before it fires; also check before each new
        # interaction so a stop cannot depend on the slower screen timer.
        if _forja_bridge:
            config.periodic_callbacks.append(_forja_poll_priority)
            # Keep ordinary SDL key dispatch on PERIODIC; only the dedicated
            # skip intent/receipt needs the interaction-boundary fast path.
            config.interact_callbacks.append(_forja_poll_toggle_state)

