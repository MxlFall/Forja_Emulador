#!/usr/bin/env python3
"""Deterministic stored RAR4/RAR5 and ZIP64 fixtures, no proprietary compressor."""
import pathlib, struct, sys, zlib, zipfile, hashlib, subprocess
root=pathlib.Path(sys.argv[1]); root.mkdir(parents=True,exist_ok=True)
name=b'Game/game.bin'; data=b'Forja archive test\n'*8
(root/'payload.bin').write_bytes(data)
crc=lambda x:zlib.crc32(x)&0xffffffff
le=lambda x:struct.pack('<I',x)
def r4head(typ,flags,body):
    header=struct.pack('<BHH',typ,flags,len(body)+7)+body
    return struct.pack('<H',crc(header)&0xffff)+header
r4=b'Rar!\x1a\x07\x00'+r4head(0x73,0,b'\0'*6)+r4head(0x74,0x8000,struct.pack('<IIBIIBBHI',len(data),len(data),2,crc(data),0x58210000,20,0x30,len(name),0x20)+name)+data+r4head(0x7b,0x4000,b'')
(root/'rar4.rar').write_bytes(r4)
def v(n):
    out=bytearray()
    while n>=128:out.append((n&127)|128);n>>=7
    out.append(n);return bytes(out)
def r5head(typ,flags,body):
    h=v(typ)+v(flags)+body;h=v(len(h))+h
    return le(crc(h))+h
r5=b'Rar!\x1a\x07\x01\x00'+r5head(1,0,v(0))+r5head(2,2,v(len(data))+v(4)+v(len(data))+v(0x20)+le(crc(data))+v(0)+v(0)+v(len(name))+name)+data+r5head(5,0,v(0))
(root/'rar5.rar').write_bytes(r5)
# RAR4 header corruption, separate from payload corruption.
bad_r4=bytearray(r4);bad_r4[7]^=1
(root/'rar4-header.rar').write_bytes(bad_r4)
# A syntactically valid RAR4 main header declaring encrypted headers.
(root/'rar4-encrypted-header.rar').write_bytes(b'Rar!\x1a\x07\x00'+r4head(0x73,0x80,b'\0'*6)+r4head(0x7b,0x4000,b''))
# Independent classic RAR3/4 AES test vectors; OpenSSL encrypts synthetic stored payloads.
def rar4_key(password,salt):
    raw=password.encode('utf-16le')+salt
    sha=hashlib.sha1()
    iv=bytearray()
    for i in range(0x40000):
        sha.update(raw);sha.update(i.to_bytes(3,'little'))
        if i%0x4000==0:iv.append(sha.copy().digest()[19])
    digest=sha.digest()
    return b''.join(digest[i:i+4][::-1] for i in range(0,16,4)),bytes(iv)
def rar4_encrypt(payload,salt):
    key,iv=rar4_key('forja-fixture-88',salt)
    payload=payload+b'\0'*((-len(payload))%16)
    return subprocess.run(['openssl','enc','-aes-128-cbc','-K',key.hex(),'-iv',iv.hex(),'-nopad'],input=payload,stdout=subprocess.PIPE,check=True).stdout
salt=b'12345678'
key,iv=rar4_key('forja-fixture-88',salt)
(root/'rar4-key.bin').write_bytes(key+iv)
packed=rar4_encrypt(data,salt)
file_header=r4head(0x74,0x8404,struct.pack('<IIBIIBBHI',len(packed),len(data),2,crc(data),0x58210000,29,0x30,len(name),0x20)+name+salt)
end_header=r4head(0x7b,0x4000,b'')
magic=b'Rar!\x1a\x07\x00'
(root/'rar4-secret-data.rar').write_bytes(magic+r4head(0x73,0,b'\0'*6)+file_header+packed+end_header)
hs=b'ABCDEFGH';es=b'abcdefgh'
secret=magic+r4head(0x73,0x80,b'\0'*6)+hs+rar4_encrypt(file_header,hs)+packed+es+rar4_encrypt(end_header,es)
(root/'rar4-secret-headers.rar').write_bytes(secret)
(root/'rar4-secret-truncated.rar').write_bytes(secret[:-5])
# Metadata corruption must also be detected independently.
bad_header=bytearray(r5);bad_header[8]^=1
(root/'rar5-header.rar').write_bytes(bad_header)
# Nonempty file with no independent CRC32 is intentionally unsupported.
no_crc=b'Rar!\x1a\x07\x01\x00'+r5head(1,0,v(0))+r5head(2,2,v(len(data))+v(0)+v(len(data))+v(0x20)+v(0)+v(0)+v(len(name))+name)+data+r5head(5,0,v(0))
(root/'rar5-no-crc.rar').write_bytes(no_crc)
# Deliberately unsupported/invalid extra records, not actual encrypted payloads.
def r5_extra_archive(extra):
    body=v(len(extra))+v(len(data))+v(4)+v(len(data))+v(0x20)+le(crc(data))+v(0)+v(0)+v(len(name))+name+extra
    return b'Rar!\x1a\x07\x01\x00'+r5head(1,0,v(0))+r5head(2,3,body)+data+r5head(5,0,v(0))
for label,extra in [('encrypted-data',v(1)+v(1)),('redirect',v(1)+v(5)),('invalid-extra',v(9)+v(2)),('empty-extra-record',v(0)),('unknown-extra',v(1)+v(127))]:
    (root/('rar5-'+label+'.rar')).write_bytes(r5_extra_archive(extra))
(root/'rar5-encrypted-header.rar').write_bytes(b'Rar!\x1a\x07\x01\x00'+r5head(4,0,v(0)))
# Independent reference implementation from Python's hashlib tree parameters.
def blake2sp(data):
    leaves=[hashlib.blake2s(digest_size=32,fanout=8,depth=2,node_offset=i,node_depth=0,inner_size=32,last_node=i==7) for i in range(8)]
    for at in range(0,len(data),64):
        leaves[(at//64)%8].update(data[at:at+64])
    root=hashlib.blake2s(digest_size=32,fanout=8,depth=2,node_offset=0,node_depth=1,inner_size=32,last_node=True)
    for leaf in leaves:root.update(leaf.digest())
    return root.digest()
for size in (0,1,63,64,65,511,512,513,4097,65537):
    vec=bytes(i%251 for i in range(size))
    (root/('blake-'+str(size)+'.bin')).write_bytes(blake2sp(vec))
def rar5_blake(hash_value):
    extra=v(34)+v(2)+v(0)+hash_value
    body=v(len(extra))+v(len(data))+v(0)+v(len(data))+v(0x20)+v(0)+v(0)+v(len(name))+name+extra
    return b'Rar!\x1a\x07\x01\x00'+r5head(1,0,v(0))+r5head(2,3,body)+data+r5head(5,0,v(0))
(root/'rar5-blake.rar').write_bytes(rar5_blake(blake2sp(data)))
bad=bytearray(blake2sp(data));bad[0]^=1
(root/'rar5-blake-bad.rar').write_bytes(rar5_blake(bad))
# Deliberately corrupt payloads without recomputing archive CRCs.
for label, raw in [('rar4', r4), ('rar5', r5)]:
    damaged=bytearray(raw)
    pos=raw.index(data)
    damaged[pos]^=0xff
    (root/(label+'-crc.rar')).write_bytes(damaged)
# Small normal ZIP with independent central/local metadata corruption cases.
with zipfile.ZipFile(root/'plain.zip','w') as archive:
    archive.writestr(name.decode(),data)
plain=(root/'plain.zip').read_bytes()
cd=plain.index(b'PK\x01\x02')
for label,position,replacement in [
    ('disk',cd+34,struct.pack('<H',1)),
    ('local-offset',cd+42,le(cd)),
    ('packed-size',cd+20,le(len(plain)*2)),
    ('method',cd+10,struct.pack('<H',99)),
    ('flags',cd+8,struct.pack('<H',1)),
    ('name',30,b'X'),
    ('local-signature',0,b'XX'),
    ('empty-name',cd+28,struct.pack('<H',0)),
]:
    bad=bytearray(plain);bad[position:position+len(replacement)]=replacement
    (root/('zip-'+label+'.zip')).write_bytes(bad)
zipfile.ZIP64_LIMIT=100
with zipfile.ZipFile(root/'zip64.zip','w',allowZip64=True) as z:
    z.writestr(name.decode(),data)
if '--large' in sys.argv:
    zipfile.ZIP64_LIMIT=(1<<31)-1
    with zipfile.ZipFile(root/'large.zip','w',compression=zipfile.ZIP_DEFLATED,allowZip64=True) as z:
        with z.open(name.decode(),'w',force_zip64=True) as out:
            block=b'\0'*(1024*1024)
            for _ in range(3072):out.write(block)
