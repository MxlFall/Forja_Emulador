"""Inventory static MIDlet class dependencies, without loading application code."""
import argparse
import io
from pathlib import Path
import re
import zipfile


def constants(data):
    stream = io.BytesIO(data)
    def take(n):
        value = stream.read(n)
        if len(value) != n:
            raise ValueError("truncated class file")
        return value
    def u2():
        return int.from_bytes(take(2), 'big')
    if take(4) != b'\xca\xfe\xba\xbe':
        raise ValueError("bad class magic")
    take(4)
    count = u2()
    strings, refs = {}, set()
    index = 1
    lengths = {3:4, 4:4, 5:8, 6:8, 8:2, 9:4, 10:4, 11:4, 12:4, 15:3, 16:2, 17:4, 18:4, 19:2, 20:2}
    while index < count:
        tag = take(1)[0]
        if tag == 1:
            strings[index] = take(u2()).decode('utf-8', 'replace')
        elif tag == 7:
            refs.add(u2())
        elif tag in lengths:
            take(lengths[tag])
            if tag in (5, 6):
                index += 1
        else:
            raise ValueError("unknown class constant")
        index += 1
    names = {strings[i] for i in refs if not strings[i].startswith('[')}
    for value in strings.values():
        names.update(re.findall(r'L([\w$]+(?:/[\w$]+)+);', value))
    return names


def audit(jar, src):
    with zipfile.ZipFile(jar) as archive:
        classes = [item for item in archive.infolist() if item.filename.endswith('.class')]
        if not classes or sum(item.file_size for item in classes) > 32*1024*1024:
            raise ValueError("missing classes or class size limit exceeded")
        bundled = {item.filename[:-6] for item in classes}
        refs = set()
        for item in classes:
            refs.update(constants(archive.read(item)))
    required = sorted(c for c in refs - bundled if not c.startswith("java/"))
    missing = [c for c in required if not (src / (c.split('$')[0]+'.java')).is_file()]
    print(jar.name, 'classes', len(classes), 'external excluding java/', len(required))
    print('packages', ', '.join(sorted({c.rpartition('/')[0] for c in required})))
    print('no matching source path', ', '.join(missing) or 'none')


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('src', type=Path, help='FreeJ2ME-Plus src directory')
    parser.add_argument('jars', type=Path, nargs='+')
    args = parser.parse_args()
    if not (args.src/'javax/microedition/midlet/MIDlet.java').is_file():
        parser.error('missing MIDlet.java')
    for jar in args.jars:
        audit(jar, args.src)
