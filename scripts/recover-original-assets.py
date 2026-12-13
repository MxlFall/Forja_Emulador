#!/usr/bin/env python3
"""Check exact approved originals, or import from a user-supplied Hatchable export."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import tempfile

ROOT = Path(__file__).resolve().parents[1]

def verify(path, expected):
    return path.is_file() and not path.is_symlink() and hashlib.sha256(path.read_bytes()).hexdigest() == expected

def check(dest, expected):
    missing = []
    for name, digest in expected.items():
        file = dest / name
        if not file.exists():
            missing.append(name)
        elif not verify(file, digest):
            raise ValueError("Recurso diferente da referência: " + name)
    return missing

def recover(source, dest, expected):
    # Validate every source before changing any destination; never replace a different file.
    check(dest, expected)
    for name, digest in expected.items():
        if not verify(source / name, digest):
            raise ValueError("Exportação original ausente ou diferente: " + name)
    for name, digest in expected.items():
        target = dest / name
        if target.exists():
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("xb") as out, (source / name).open("rb") as inp:
            shutil.copyfileobj(inp, out)
        if not verify(target, digest):
            target.unlink()
            raise ValueError("Cópia não verificada: " + name)

def self_test():
    with tempfile.TemporaryDirectory() as temp:
        root = Path(temp); source = root / "public"; dest = root / "apk"
        source.mkdir()
        expected = {"a": hashlib.sha256(b"exact").hexdigest(), "b": hashlib.sha256(b"second").hexdigest()}
        (source / "a").write_bytes(b"exact")
        try:
            recover(source, dest, expected)
        except ValueError:
            assert not dest.exists()
        else:
            raise AssertionError("Missing source accepted")
        (source / "b").write_bytes(b"second")
        recover(source, dest, expected)
        assert check(dest, expected) == []
        recover(source, dest, expected)
        (dest / "a").write_bytes(b"wrong")
        try:
            recover(source, dest, expected)
        except ValueError:
            assert (dest / "a").read_bytes() == b"wrong"
        else:
            raise AssertionError("Different existing asset replaced")
    print("Recuperação: ausência, cópia exata e proteção contra substituição verificadas.")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--check", action="store_true")
    action.add_argument("--source", type=Path, help="Diretório public da exportação original")
    action.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return
    reference = json.loads((ROOT / "scripts/hatchable-v50-reference.json").read_text())
    expected = {k:v for k,v in reference["pendingOriginalAssets"].items() if k not in reference["approvedBrandAssets"]}
    dest = ROOT / "app/src/main/assets"
    if args.source:
        recover(args.source, dest, expected)
    missing = check(dest, expected)
    print("Recursos binários originais faltantes: " + (", ".join(missing) or "nenhum"))
    for name, digest in reference["approvedBrandAssets"].items():
        if not verify(dest / name, digest):
            raise ValueError("Arte aprovada ausente ou diferente: " + name)
    print("Marca própria: SHA-256 confirmado; sem fonte incorporada.")

if __name__ == "__main__":
    main()
