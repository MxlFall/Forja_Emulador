#!/usr/bin/env python3
"""Recreate the two approved PNGs byte-for-byte from Max's approved vector."""
from pathlib import Path
import hashlib, io, json
ROOT=Path(__file__).resolve().parents[1]
DEST=ROOT/"app/src/main/assets"
REF=json.loads((ROOT/"scripts/hatchable-v50-reference.json").read_text())
def digest(b):return hashlib.sha256(b).hexdigest()
svg= (DEST/"assets/logos/forja-logo.svg").read_bytes()
if digest(svg)!=REF["approvedBrandAssets"]["assets/logos/forja-logo.svg"]:
    raise SystemExit("Símbolo aprovado diferente")
for size,w,h in ((192,119,124),(512,317,331)):
    name=f"assets/app-icon-{size}.png"
    target=DEST/name
    expected=REF["approvedBrandAssets"][name]
    if target.is_file() and digest(target.read_bytes())==expected:
        print(name, "já corresponde ao ZIP aprovado")
        continue
    if target.is_file() and digest(target.read_bytes())!=REF["pendingOriginalAssets"][name]:
        raise SystemExit("Ícone existente não identificado: "+name)
    import cairosvg
    from PIL import Image
    fg=Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.replace(b"currentColor",b"#d6b25a"),output_width=w,output_height=h))).convert("RGBA")
    bg=Image.new("RGB",(size,size),(20,20,20))
    bg.paste(fg,((size-w)//2,(size-h)//2),fg)
    out=io.BytesIO();bg.save(out,format="PNG",compress_level=6)
    data=out.getvalue()
    if digest(data)!=expected:
        raise SystemExit("Renderizador diferente: "+name+" não corresponde ao ZIP aprovado. Instale o PNG exato do ZIP no caminho indicado.")
    target.write_bytes(data)
    print(name, "SHA-256 igual ao ZIP aprovado")
