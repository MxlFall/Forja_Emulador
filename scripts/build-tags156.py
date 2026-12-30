"""Optional offline data for exact matches in the existing ROM title catalogue."""
import argparse
from collections import defaultdict
from pathlib import Path
import hashlib
import re
import runpy
import urllib.parse
import urllib.request

catalog = runpy.run_path(str(Path(__file__).with_name("build-rom-catalog112.py")))
GENRE = {
    'Sports':'Esporte', 'Racing':'Corrida', 'Action':'Ação', 'Role-playing (RPG)':'RPG',
    'Adventure':'Aventura', 'Platform':'Plataforma', 'Strategy':'Estratégia',
    'Puzzle':'Quebra-cabeça', 'Simulation':'Simulação', 'Fighting':'Luta',
    'Shooter':'Tiro', 'Board':'Tabuleiro', 'Compilation':'Coletânea', 'Card':'Cartas',
    'Hunting and Fishing':'Caça e pesca', 'Educational':'Educativo', 'Music':'Música',
    'Music / Dancing':'Música e dança', 'Casual Game':'Casual', 'Gambling':'Jogos de azar',
    'Miscellaneous':'Diversos', 'Sports with Animals':'Esportes com animais'
}

def build(system, cache):
    name, extension, checksum = catalog["SOURCES"][system]

    def records(source):
        if cache:
            raw = (cache / (system + '-' + source)).read_bytes()
        else:
            url = catalog["BASE"].replace('/no-intro/', '/'+source+'/')
            with urllib.request.urlopen(url+urllib.parse.quote("Nintendo - "+name+".dat"), timeout=40) as f:
                raw = f.read(8*1024*1024)
        if source == 'no-intro' and hashlib.sha256(raw).hexdigest() != checksum:
            raise ValueError("Source checksum mismatch for "+system)
        return raw.decode("utf-8").split('\ngame (')[1:]

    # Join the DATs offline. Drop collisions and conflicting fields. At runtime
    # the key is still the canonical SHA-1 of a known title, never just a CRC.
    keys = defaultdict(set)
    for row in records('no-intro'):
        for crc, key in re.findall(r'\bcrc (\w{8}) .*?sha1 (\w{40})\b', row):
            keys[crc.upper()].add(key.lower())
    known = {line.split('\t')[1][5:] for line in catalog["OUT"].read_text().splitlines()
             if line.startswith(system+'\tsha1:')}
    fields = defaultdict(lambda: [set() for i in range(4)])
    for index, source in enumerate(['releaseyear','maxusers','developer','genre']):
        pattern = r'\busers (\d+)' if source == 'maxusers' else source+r' "([^"\n]+)"'
        for row in records(source):
            value = re.search(pattern, row)
            if not value:
                continue
            text = value[1].strip()
            if not text.isprintable() or not 0 < len(text) <= 64 or text in ('Unknown','N/A','?'):
                continue
            if index == 0 and not re.fullmatch(r'(19[5-9]|20[0-2])\d', text):
                continue
            if index == 1 and not 1 <= int(text) <= (8 if system == 'snes' else 4):
                continue
            for crc in re.findall(r'\bcrc (\w{8})\b',row):
                candidates = keys.get(crc.upper(), ())
                if len(candidates) == 1:
                    key = next(iter(candidates))
                    if key in known:
                        fields[key][index].add(GENRE.get(text,text) if index == 3 else text)
    lines = ['# Libretro Database / No-Intro, adapted by Forja. CC BY-SA 4.0',
             '# https://github.com/libretro/libretro-database/tree/'+catalog['REF']+'/metadat',
             '# SHA-1, year, players, developer, genre. - indicates missing or ambiguous data.']
    for key, row in sorted(fields.items()):
        values = [next(iter(s)) if len(s)==1 else '-' for s in row]
        if any(v!='-' for v in values):
            lines.append('\t'.join([key]+values))
    if len(lines)<100:
        raise ValueError('Unexpected number of records for '+system)
    print(system,len(lines)-3)
    return ('\n'.join(lines)+'\n').encode("utf-8")

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--cache', type=Path)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    for system in catalog['SOURCES']:
        target = catalog['OUT'].with_name('tags-'+system+'.tsv')
        data = build(system,args.cache)
        if args.check:
            if target.read_bytes()!=data:
                raise SystemExit('Unexpected tags: '+system)
        else:
            target.write_bytes(data)
