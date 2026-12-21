"""Regenerate the offline title lookup from pinned metadata only, never from ROMs."""
import argparse
import collections
import hashlib
from pathlib import Path
import re
import urllib.parse
import urllib.request

REF = "2e90a30e1d9c97d254d4a8cf1a73c0c92a33c6d8"
BASE = "https://raw.githubusercontent.com/libretro/libretro-database/" + REF + "/metadat/no-intro/"
SOURCES = {
    "gb": ("Game Boy", "gb", "521bba4ab57c5beeb0f4d836c95235163d0651b1483dfd9e1814f19e2ea44118"),
    "gbc": ("Game Boy Color", "gbc", "b035e7daa626e392f6147b3765ca748c48ce8b5f32873768a8fdd3d331073b36"),
    "gba": ("Game Boy Advance", "gba", "6b54ff4f66f3ffdca0dd0dd4fc2bb855e016faf2dd58a5017db20c7b30171b06"),
    "nes": ("Nintendo Entertainment System", "nes", "acfd36bc7805cd453a50ebcf92c9b19c8090fc2180bcbc0f414c11df26fce25e"),
    "snes": ("Super Nintendo Entertainment System", "sfc", "c46a41df05343c66c0a4d40cb13570ea9806a8539318667656fcbc835ae1c568"),
    "n64": ("Nintendo 64", "z64", "706972550f41d62547d742c0155dbda3528536f54ad1c94fd6bdd58a1a908fcc"),
}
OUT = Path(__file__).resolve().parents[1] / "app/src/main/assets/metadata/rom-catalog-v1.tsv"

def build(cache):
    lines = ["forja-rom-catalog-v1", "# Libretro Database / No-Intro, CC BY-SA 4.0",
             "# https://github.com/libretro/libretro-database/tree/" + REF + "/metadat/no-intro",
             "# Adapted by Forja. Selected platform, title, revision and SHA-1 for display only."]
    for system, (name, extension, expected) in SOURCES.items():
        if cache:
            raw = (cache / (system + ".dat")).read_bytes()
        else:
            with urllib.request.urlopen(BASE + urllib.parse.quote("Nintendo - "+name+".dat"), timeout=40) as f:
                raw = f.read(8*1024*1024)
        if hashlib.sha256(raw).hexdigest() != expected:
            raise ValueError("Source checksum mismatch for " + name)
        found = collections.defaultdict(set)
        for game in raw.decode("utf-8").split("\ngame (")[1:]:
            info = re.search(r'^\s*name "([^"\n]+)"', game)
            rom = re.search(r'rom \( name "[^"\n]+\.(\w+)" .*?sha1 ([0-9A-Fa-f]{40})\b', game)
            if not info or not rom or rom[1].lower() != extension:
                continue
            title = info[1].split(" (",1)[0].strip()
            revision = re.search(r'\((Rev [a-zA-Z0-9.]+|v[0-9.]+)\)', info[1])
            if 0 < len(title) <= 200 and title.isprintable():
                found[rom[2].lower()].add((title, revision[1] if revision else ""))
        before = len(lines)
        for digest, candidates in sorted(found.items()):
            if len(candidates) == 1:
                title, version = next(iter(candidates))
                lines.append("\t".join([system, "sha1:"+digest, title]+([version] if version else [])))
        print(system, len(lines)-before)
        if len(lines)-before < 500:
            raise ValueError("Unexpected number of records")
    if len(lines)>60000:
        raise ValueError("Record limit")
    return ("\n".join(lines)+"\n").encode("utf-8")

if __name__=="__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--cache",type=Path)
    p.add_argument("--check",action="store_true")
    args=p.parse_args()
    data=build(args.cache)
    if args.check:
        if OUT.read_bytes()!=data:
            raise SystemExit("Catalog differs")
    else:
        OUT.write_bytes(data)
