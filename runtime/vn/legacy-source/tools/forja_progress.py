"""Code appended to the upstream presplash module in both runtimes.
Python 2/3 compatible, throttled progress and bounded startup timing.
"""
PROGRESS = r'''

_forja_last_progress = 0.0
_forja_last_kind = None
_forja_phase_start = 0.0
_forja_phase_count = 0
_forja_clock = getattr(time, "monotonic", time.time)

def forja_progress(kind, done=-1, total=0):
    global _forja_last_progress, _forja_last_kind, _forja_phase_start, _forja_phase_count
    folder = os.environ.get("FORJA_LOG_DIR")
    if not folder:
        return
    now = _forja_clock()
    changed = kind != _forja_last_kind
    if not changed and not (total > 0 and done >= total) and now - _forja_last_progress < 0.75:
        return
    if changed:
        try:
            if _forja_last_kind is not None and _forja_phase_count < 120:
                with open(os.path.join(folder, "startup.txt"), "a") as out:
                    out.write("Phase: %s = %d ms\n" % (_forja_last_kind, max(0, int((now - _forja_phase_start) * 1000))))
                _forja_phase_count += 1
        except (IOError, OSError, UnicodeError):
            pass
        _forja_phase_start = now
        _forja_last_kind = kind
    _forja_last_progress = now
    percent = min(100, max(0, int(done * 100.0 / total))) if total > 0 else -1
    labels = {"Loading script...": "Carregando scripts", "Analyzing screens...": "Analisando telas", "Loading script": "Scripts carregados", "Early init": "Preparando scripts", "Loading error handling": "Carregando scripts", "Running init code": "Inicializando recursos", "Creating interface object": "Preparando interface", "Loading save slot metadata": "Lendo salvamentos", "Loading persistent": "Lendo progresso", "Loading analysis data": "Lendo cache", "Analyze and compile ATL": "Preparando animacoes", "Analyze screens": "Analisando telas", "Save screen analysis": "Salvando cache de telas", "Save pyanalysis": "Salvando cache de scripts", "Save bytecode": "Salvando scripts compilados", "Initial gc": "Organizando memoria", "Init translation": "Preparando traducoes", "Cleaning cache": "Organizando cache", "First interaction": "Jogo iniciado"}
    try:
        temp = os.path.join(folder, "progress.tmp")
        with open(temp, "w") as out:
            out.write(str(percent) + "\n" + labels.get(kind, "Inicializando jogo...") + "\n")
        os.rename(temp, os.path.join(folder, "progress.txt"))
    except (IOError, OSError):
        pass
'''
