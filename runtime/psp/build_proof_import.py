import importlib.util
from pathlib import Path
def load_build():
    spec=importlib.util.spec_from_file_location("psp_build_proof",Path(__file__).with_name("build-proof140.py"))
    module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module);return module
