        def _forja_capture():
            import base64, errno
            folder = _forja_os.environ.get("FORJA_CAPTURE_DIR")
            if not folder:
                renpy.notify("Autorize o armazenamento para capturar a tela.")
                return
            path = None
            try:
                stem = base64.b64decode(_forja_os.environ.get("FORJA_CAPTURE_STEM", "")).decode("utf-8") or u"Jogo - captura"
                if not isinstance(folder, type(u"")):
                    folder = folder.decode("utf-8")
                if not stem.endswith(u" - captura") or "/" in stem or "\\" in stem or _forja_os.path.realpath(folder) != folder:
                    raise ValueError("Invalid capture path")
                number = 1
                for entry in _forja_os.listdir(folder):
                    if entry.startswith(stem) and entry.endswith(".png"):
                        digits = entry[len(stem):-4]
                        if 3 <= len(digits) <= 8 and digits.isdigit():
                            number = max(number, int(digits) + 1)
                while number <= 99999999:
                    target = _forja_os.path.join(folder, stem + ("%03d.png" % number))
                    try:
                        fd = _forja_os.open(target, _forja_os.O_CREAT | _forja_os.O_EXCL | _forja_os.O_WRONLY, 0o600)
                        _forja_os.close(fd)
                        path = target
                        break
                    except OSError as error:
                        if error.errno != errno.EEXIST:
                            raise
                        number += 1
                if path and renpy.screenshot(path) and _forja_os.path.getsize(path) > 0:
                    path = None
                    renpy.notify("Captura salva em - Capturas de Tela")
                else:
                    renpy.notify("Não foi possível salvar a captura.")
            except Exception:
                renpy.notify("Falha ao salvar a captura.")
            finally:
                if path:
                    try:
                        _forja_os.unlink(path)
                    except OSError:
                        pass
