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
                def emit(code, down):
                    if down:
                        if code in _state["held"]:
                            return
                        _state["held"].add(code)
                    else:
                        if code not in _state["held"]:
                            return
                        _state["held"].discard(code)
                    # Advance is one complete dismiss, even if physical UP is delayed.
                    if code == 54:
                        if down:
                            for kind in (pygame.KEYDOWN, pygame.KEYUP):
                                pygame.event.post(pygame.event.Event(kind, key=keys[code], unicode=u"", mod=0, repeat=False, scancode=0))
                        return
                    mods = 0
                    pygame.event.post(pygame.event.Event(pygame.KEYDOWN if down else pygame.KEYUP,
                        key=keys[code], unicode=u"", mod=mods, repeat=False, scancode=0))
                if contiguous:
                    for e in pending:
                        emit(int(e[1]),e[2])
                # Resync on journal overflow or missed updates; never replay old taps.
                for code in sorted(_state["held"]-desired):
                    emit(code,False)
                for code in sorted(desired-_state["held"]):
                    emit(code,True)
                _state["last"] = latest
                _state["stamp"] = stamp
            except Exception:
                pass

        # Both pinned engines already dispatch PERIODIC every 50 ms. Reading
        # the journal there avoids a second screen timer and its widget events.
        if _forja_bridge:
            config.periodic_callbacks.append(_forja_poll_held)

