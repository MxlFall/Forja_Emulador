#!/usr/bin/env python3
"""Original, deterministic PSP test program; no external game or SDK assets."""
import hashlib
import pathlib
import struct
import sys

BASE, OFF = 0x08804000, 0x100
MOD, STUB, NAMES, NIDS, SYMS, DATA, CTRL, SIZE = 0x800, 0x840, 0x900, 0x980, 0xA00, 0xB00, 0xC00, 0xD00
marker = b"FORJA-PSP-141\n"
boot_marker = b"FORJA-BOOT-143\n"
seg = bytearray(SIZE)


def p32(*args):
    return struct.pack("<" + "I" * len(args), *args)


def put(offset, data):
    assert 0 <= offset <= SIZE-len(data)
    seg[offset:offset+len(data)] = data


groups = [
    ("sceDisplay", ["sceDisplaySetMode", "sceDisplaySetFrameBuf", "sceDisplayWaitVblankStart"]),
    ("sceCtrl", ["sceCtrlPeekBufferPositive"]),
    ("IoFileMgrForUser", ["sceIoOpen", "sceIoWrite", "sceIoClose"]),
]
stubs = {}
name, nid, sym, desc = NAMES, NIDS, SYMS, STUB
for lib, funcs in groups:
    n = lib.encode() + b"\0"
    put(name, n)
    put(desc, struct.pack("<IHHBBHII", BASE+name, 0, 0x4001, 5, 0, len(funcs), BASE+nid, BASE+sym))
    name += len(n)
    desc += 20
    for f in funcs:
        put(nid, hashlib.sha1(f.encode()).digest()[:4])
        stubs[f] = BASE+sym
        put(sym, p32(0x03e00008, 0))
        nid += 4
        sym += 8
assert name <= NIDS and nid <= SYMS and sym <= DATA
put(MOD, struct.pack("<HH28sIIIII", 0, 0x0100, b"ForjaProbe141", 0, BASE+STUB, BASE+STUB, BASE+STUB, BASE+desc))
put(DATA, b"ms0:/PSP/SAVEDATA/FORJA0141/probe.bin\0")
put(DATA+0x40, b"ms0:/PSP/SAVEDATA/FORJA0141/boot.bin\0")
put(DATA+0x80, marker)
put(DATA+0xA0, boot_marker)
words, labels, branches = [], {}, []


def emit(*args):
    words.extend(args)


def imm(op, rt, rs, value):
    emit(op << 26 | rs << 21 | rt << 16 | (value & 0xffff))


def li(r, value):
    imm(15, r, 0, value >> 16)
    imm(13, r, r, value)


def move(dst, src):
    emit(src << 21 | dst << 11 | 0x21)


def label(name):
    assert name not in labels
    labels[name] = len(words)


def branch(op, rs, rt, target):
    branches.append((len(words), target))
    imm(op, rt, rs, 0)
    emit(0)


def call(func):
    emit(0x0c000000 | ((stubs[func] >> 2) & 0x03ffffff), 0)


def fill(color, name, address):
    li(8, address | 0x40000000)
    li(9, 512*272)
    li(10, color)
    label(name)
    imm(43, 10, 8, 0)
    imm(9, 8, 8, 4)
    imm(9, 9, 9, -1)
    branch(5, 9, 0, name)


def display(address):
    li(4, address)
    li(5, 512)
    li(6, 3)
    li(7, 0)
    call("sceDisplaySetFrameBuf")


# Prove guest entry and normal filesystem calls independently of any video.
li(4, BASE+DATA+0x40)
li(5, 0x602)
li(6, 0o777)
call("sceIoOpen")
move(18, 2)
branch(1, 18, 0, "display_mode")
move(4, 18)
li(5, BASE+DATA+0xA0)
li(6, len(boot_marker))
call("sceIoWrite")
move(4, 18)
call("sceIoClose")
label("display_mode")
li(4, 0)
li(5, 480)
li(6, 272)
call("sceDisplaySetMode")
fill(0xff0000ff, "red", 0x04000000)
display(0x04000000)
li(17, 0)
label("loop")
call("sceDisplayWaitVblankStart")
li(4, BASE+CTRL)
li(5, 1)
call("sceCtrlPeekBufferPositive")
li(8, BASE+CTRL)
imm(35, 9, 8, 4)
imm(12, 9, 9, 0x4000)
branch(4, 9, 0, "loop")
branch(5, 17, 0, "loop")
fill(0xff00ff00, "green", 0x04090000)
display(0x04090000)
li(4, BASE+DATA)
li(5, 0x602)
li(6, 0o777)
call("sceIoOpen")
move(18, 2)
branch(1, 18, 0, "loop")
move(4, 18)
li(5, BASE+DATA+0x80)
li(6, len(marker))
call("sceIoWrite")
move(19, 2)
move(4, 18)
call("sceIoClose")
li(8, len(marker))
branch(5, 19, 8, "loop")
li(17, 1)
branch(4, 0, 0, "loop")
for i, target in branches:
    rel = labels[target] - (i+1)
    assert -32768 <= rel <= 32767
    words[i] |= rel & 0xffff
code = p32(*words)
assert len(code) <= MOD
put(0, code)

names = b"\0.text\0.rodata.sceModuleInfo\0.data\0.shstrtab\0"
shoff = (OFF+SIZE+len(names)+3)&~3
ident = b"\x7fELF\x01\x01\x01" + b"\0"*9
eh = struct.pack("<16sHHIIIIIHHHHHH", ident, 2, 8, 1, BASE, 52, shoff, 0x10000001, 52, 32, 1, 40, 5, 4)
ph = p32(1, OFF, BASE, OFF+MOD, SIZE, SIZE, 7, 0x100)


def section(name, kind, flags, addr, offset, size, align):
    return p32(names.index(name), kind, flags, addr, offset, size, 0, 0, align, 0)


elf = (eh+ph).ljust(OFF, b"\0")+seg+names
elf = elf.ljust(shoff, b"\0")+bytes(40)
elf += section(b".text", 1, 6, BASE, OFF, len(code), 4)
elf += section(b".rodata.sceModuleInfo", 1, 2, BASE+MOD, OFF+MOD, 52, 4)
elf += section(b".data", 1, 3, BASE+STUB, OFF+STUB, SIZE-STUB, 4)
elf += section(b".shstrtab", 3, 0, 0, OFF+SIZE, len(names), 1)

fields = {"APP_VER":"01.00", "CATEGORY":"MG", "DISC_ID":"FORJA0141", "PSP_SYSTEM_VER":"01.00", "TITLE":"Forja Probe 141"}
keys, vals, entries = bytearray(), bytearray(), bytearray()
for key, value in sorted(fields.items()):
    val = value.encode()+b"\0"
    pad = (len(val)+3)&~3
    entries.extend(struct.pack("<HHIII", len(keys), 0x0204, len(val), pad, len(vals)))
    keys.extend(key.encode()+b"\0")
    vals.extend(val.ljust(pad,b"\0"))
key_start = 20+len(entries)
keys.extend(bytes((-len(keys))%4))
sfo = b"\0PSF"+p32(0x101,key_start,key_start+len(keys),len(fields))+entries+keys+vals
exe = 40+len(sfo)
pbp = b"\0PBP"+p32(0x10000,40,*([exe]*6),exe+len(elf))+sfo+elf
if __name__ == "__main__":
    target = pathlib.Path(sys.argv[1])
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(pbp)
    print(f"Original fixture: {len(pbp)} bytes, SHA256 {hashlib.sha256(pbp).hexdigest()}")
