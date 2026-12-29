#!/usr/bin/env python3
"""Package the original MIPS probe as both an ISO9660 UMD and a CSO v1."""
from pathlib import Path
import struct
import sys
import zlib

from fixture141 import elf, sfo

SECTOR = 2048
COUNT = 1024


def both(n, size=4):
    return n.to_bytes(size, "little") + n.to_bytes(size, "big")


def record(name, sector, size=SECTOR, directory=True):
    length = (34 + len(name)) & ~1
    entry = (bytes([length, 0]) + both(sector) + both(size) +
             bytes([126, 1, 1, 0, 0, 0, 0, 2 if directory else 0, 0, 0]) +
             both(1, 2) + bytes([len(name)]) + name)
    return entry.ljust(length, b"\0")


def image():
    data = bytearray(SECTOR * COUNT)

    def put(block, content):
        start = block * SECTOR
        data[start:start+len(content)] = content

    def directory(here, parent, *entries):
        contents = record(b"\0", here) + record(b"\1", parent) + b"".join(entries)
        assert len(contents) <= SECTOR
        put(here, contents)

    def path_table(endian):
        result = bytearray()
        for name, block, parent in [(b"\0", 20, 1), (b"PSP_GAME", 21, 1),
                                    (b"SYSDIR", 22, 2), (b"USRDIR", 23, 2)]:
            result += struct.pack(endian+"BBIH", len(name), 0, block, parent)
            result += name + bytes(len(name) % 2)
        return result

    descriptor = bytearray(SECTOR)
    descriptor[:8] = b"\1CD001\1\0"
    descriptor[8:40] = b"PSP GAME".ljust(32)
    descriptor[40:72] = b"FORJA0141".ljust(32)
    descriptor[80:88] = both(COUNT)
    descriptor[120:140] = both(1, 2)*2 + both(SECTOR, 2) + both(len(path_table("<")))
    descriptor[140:144] = struct.pack("<I", 18)
    descriptor[148:152] = struct.pack(">I", 19)
    descriptor[156:190] = record(b"\0", 20)
    descriptor[881] = 1
    put(16, descriptor)
    put(17, b"\xffCD001\1")
    put(18, path_table("<"))
    put(19, path_table(">"))
    assert sfo.count(b"MG\0") == 1
    metadata = sfo.replace(b"MG\0", b"UG\0")
    umd = b"FORJA-0141|0000000000000000|0001|G"
    directory(20, 20, record(b"PSP_GAME", 21), record(b"UMD_DATA.BIN", 24, len(umd), False))
    directory(21, 20, record(b"PARAM.SFO", 25, len(metadata), False),
              record(b"SYSDIR", 22), record(b"USRDIR", 23))
    directory(22, 21, record(b"BOOT.BIN", 26, len(elf), False),
              record(b"EBOOT.BIN", 30, len(elf), False))
    directory(23, 21)
    assert len(metadata) < SECTOR and len(elf) < SECTOR * 4
    put(24, umd)
    put(25, metadata)
    put(26, elf)
    put(30, elf)
    assert len(data) == COUNT * SECTOR
    return data


def compress(data):
    header = struct.pack("<4sIQIBBH", b"CISO", 24, len(data), SECTOR, 1, 0, 0)
    result = bytearray(header) + bytes((COUNT + 1) * 4)
    for i in range(COUNT):
        block = data[i * SECTOR:(i + 1) * SECTOR]
        encoder = zlib.compressobj(9, zlib.DEFLATED, -15)
        encoded = encoder.compress(block) + encoder.flush()
        assert len(encoded) < SECTOR and zlib.decompress(encoded, -15) == block
        struct.pack_into("<I", result, 24 + i * 4, len(result))
        result.extend(encoded)
    struct.pack_into("<I", result, 24 + COUNT * 4, len(result))
    return result


if __name__ == "__main__":
    target = Path(sys.argv[1])
    target.mkdir(parents=True, exist_ok=True)
    iso = image()
    (target / "Forja.iso").write_bytes(iso)
    (target / "Forja.cso").write_bytes(compress(iso))
