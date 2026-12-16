        # Session guards belong to the live interface, outside rollback/save data.
        def _forja_checkpoint(force=False):
            import time
            import zipfile
            interface = renpy.game.interface
            ident = _forja_os.environ.get("FORJA_CONTENT", "")
            if not ident or _forja_os.environ.get("FORJA_EXTRACT_ONLY"):
                return
            slot = "forja-continue"
            path = _forja_slot_path(slot)
            label = "forja-v1/" + ident + "/" + str(renpy.version_tuple)
            try:
                if not getattr(interface, "forja_checked", False):
                    interface.forja_checked = True
                    if _forja_os.path.isfile(path):
                        with zipfile.ZipFile(path) as z:
                            if _forja_json.loads(z.read("json").decode("utf-8")).get("_save_name") != label or z.testzip():
                                raise ValueError("incompatible checkpoint")
                        renpy.load(slot)
                        raise ValueError("load refused")
                now = time.time()
                if now - getattr(interface, "forja_written", 0) < 2:
                    return
                if getattr(interface, "forja_abandoned", False) or (not force and now < getattr(interface, "forja_next", 0)):
                    return
                if getattr(renpy.game.context(), "_main_menu", False) or not FileSave(slot, slot=True, confirm=False).get_sensitive():
                    return
                interface.forja_next = now + 120
                pending = slot + "-pending"
                renpy.save(pending, extra_info=label, include_screenshot=False)
                temp = _forja_slot_path(pending)
                with zipfile.ZipFile(temp) as z:
                    if z.testzip() or "log" not in z.namelist():
                        raise ValueError("incomplete checkpoint")
                _forja_os.rename(temp, path)
                interface.forja_written = now
            except renpy.game.CONTROL_EXCEPTIONS:
                raise
            except Exception:
                interface.forja_next = time.time() + 120
                if not getattr(interface, "forja_warned", False):
                    interface.forja_warned = True
                    renpy.notify("Continuidade indisponível. Use o início normal ou um save.")

        def _forja_restart():
            path = _forja_slot_path("forja-continue")
            if _forja_os.path.isfile(path):
                _forja_os.rename(path, path + ".previous")
            renpy.game.interface.forja_abandoned = True
            renpy.full_restart()

        def _forja_resume_after_restart():
            if renpy.game.interface:
                renpy.game.interface.forja_abandoned = False

        config.start_callbacks.append(_forja_resume_after_restart)
