#!/usr/bin/env python3
"""Verify a built APK, its package, minimum SDK, signature, assets, and native libraries."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
def require(condition, message):
    if not condition:
        raise SystemExit(message)
def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    signing = parser.add_mutually_exclusive_group()
    signing.add_argument("--release", action="store_true")
    signing.add_argument("--personal", action="store_true")
    parser.add_argument("--require-runtimes", action="store_true")
    parser.add_argument("--arm-only", action="store_true", help="Require both ARM ABIs and reject other native code")
    args = parser.parse_args()
    required_abis = ("arm64-v8a", "armeabi-v7a") if args.arm_only else ("arm64-v8a", "armeabi-v7a", "x86_64")
    ref = json.loads((ROOT / "scripts/hatchable-v50-reference.json").read_text())
    lock = json.loads((ROOT / "docs/dependency-lock.json").read_text())
    sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    require(args.apk.is_file(), "APK ausente")
    badging = subprocess.check_output([str(sdk / "aapt"), "dump", "badging", str(args.apk)], text=True)
    require("package: name='com.mxlfall.forjaemulador'" in badging, "Pacote inesperado")
    require("sdkVersion:'29'" in badging, "Android mínimo diferente de 10")
    certs = subprocess.check_output([str(sdk / "apksigner"), "verify", "--min-sdk-version", "29", "--print-certs", str(args.apk)], text=True)
    fingerprints = re.findall(r"Signer #[0-9]+ certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", certs)
    require(len(fingerprints) == 1, "Certificado único não confirmado")
    if args.release or args.personal:
        expected = os.environ.get("FORJA_CERT_SHA256", "").lower()
        require(re.fullmatch(r"[0-9a-f]{64}", expected) and fingerprints[0].lower() == expected, "Certificado diferente da chave permanente aprovada")
        require("application-debuggable" not in badging, "APK release depurável")
    with zipfile.ZipFile(args.apk) as apk:
        sizes = {}
        for item in apk.infolist():
            parts = item.filename.split("/")
            group = "/".join(parts[:2]) if parts[0] == "lib" else parts[0] if len(parts)>1 else "other"
            sizes[group] = sizes.get(group, 0) + item.compress_size
        total = args.apk.stat().st_size
        sizes["packaging"] = total - sum(sizes.values())
        print("APK bytes:", total)
        for group, size in sorted(sizes.items(), key=lambda row: -row[1]):
            print(f"{group}: {size} bytes ({size / 1048576:.2f} MiB)")
        if args.arm_only:
            included = {n.split("/")[1] for n in apk.namelist() if n.startswith("lib/") and not n.endswith("/")}
            require(included == set(required_abis), "Arquiteturas inesperadas no APK ARM")
        for abi in required_abis:
            require(apk.getinfo(f"lib/{abi}/libforja_rar5.so").file_size > 0, "Biblioteca nativa ausente")
        if args.personal or args.require_runtimes or os.environ.get("FORJA_VN_GENERATED"):
            require(not args.release, "Payload integrado não aprovado para distribuição pública")
            for abi in required_abis:
                for name in ("librenpython.so","librenpython7.so"):
                    require(apk.getinfo(f"lib/{abi}/{name}").file_size > 0,"Motor VN ausente: "+abi+"/"+name)
            for name in ("private.mp3","forja7/private.mp3","forja7/common.zip","forja8/common.zip","licenses/renpy/RenPy-7.8.7-license.rst","licenses/renpy/RenPy-8.5.0-license.rst"):
                require(apk.getinfo("assets/"+name).file_size > 0,"Recurso VN ausente: "+name)
            report=json.loads(apk.read("assets/forja-vn-runtime.json"))
            require(report["shared_jni"]["compatible"],"JNI VN não validado")
            require(hashlib.sha256(apk.read("assets/android-presplash.png")).hexdigest()==report["presplash_sha256"],
                    "Tela de carregamento VN divergente")
            resources = subprocess.check_output([str(sdk/"aapt2"), "dump", "resources", str(args.apk)], text=True)
            for generation, path, key in (("7","forja7/private.mp3","forja7_private"), ("8","private.mp3","private")):
                with apk.open("assets/"+path) as private:
                    version = hashlib.file_digest(private, "sha256").hexdigest()
                require(version == report["engines"][generation]["assets"]["private.mp3"], f"Bootstrap Ren'Py {generation} alterado")
                require(re.search(r'string/' + key + r'_version\s+\(\) "' + version + '"', resources),
                        f"Versão do bootstrap Ren'Py {generation} ausente ou divergente no APK")
            import io
            for generation in ("7","8"):
                common=apk.read("assets/forja"+generation+"/common.zip")
                require(hashlib.sha256(common).hexdigest()==report["controls"][generation]["common_sha256"],"Common VN alterado")
                with zipfile.ZipFile(io.BytesIO(common)) as archive:
                    require(hashlib.sha256(archive.read("zz_forja_controls.rpy")).hexdigest()==report["controls"][generation]["source_sha256"] and report["controls"][generation]["lint"],"Controles VN não validados")
            require(hashlib.sha256(apk.read("assets/forja-art/Forja_Botoes.zip")).hexdigest()==report["control_art_sha256"],"Arte VN alterada")
            manifest=subprocess.check_output([str(sdk/"aapt"),"dump","xmltree",str(args.apk),"AndroidManifest.xml"],text=True)
            require("com.mxlfall.forja.RetroActivity" in manifest,"Activity NES/SNES ausente")
            gradle=(ROOT/"app/build.gradle").read_text()
            version=re.search(r"(?m)^\s*versionName\s+'([0-9]+\.[0-9]+\.[0-9]+)'\s*$",gradle)
            code=re.search(r"(?m)^\s*versionCode\s+([0-9]+)\s*$",gradle)
            require(version and code,"Versão ausente no Gradle")
            require(f"versionName='{version[1]}'" in badging and f"versionCode='{code[1]}'" in badging,"Versão incorreta")
            for name in ("metadata/rom-catalog-v1.tsv", "licenses/libretro-database-CC-BY-SA-4.0.txt"):
                require(apk.read("assets/"+name)==(ROOT/"app/src/main/assets"/name).read_bytes(), "Catálogo incompleto")
            assets=ROOT/"app/src/main/assets"
            legacy=sorted((assets/"dark-legacy").glob("*.webp"))
            tags=sorted((assets/"metadata").glob("tags-*.tsv"))
            require(len(legacy)==13 and len(tags)==6,"Recursos da biblioteca incompletos")
            for asset in [*legacy,*tags,assets/"library156.css"]:
                name="assets/"+asset.relative_to(assets).as_posix()
                require(apk.read(name)==asset.read_bytes(),"Recurso da biblioteca divergente: "+name)
            launcher=ROOT/"app/src/main/assets/forja-start.js"
            if os.environ.get("FORJA_VN_GENERATED"):
                launcher=Path(os.environ["FORJA_VN_GENERATED"])/"webview74"/launcher.name
                require(apk.read("assets/forja-start.js")==launcher.read_bytes(),"Script WebView 74 divergente")
            for name,digest in {
                "openbios.bin":"2898807d94c40386625943ac5d125b33c1420f9248cb232479cd3418c6dd8833",
                "LICENSE.txt":"b721b99dd738b2d05dd05512468684b092d6c7a9835c6c65172610d6bb60e396",
            }.items():
                require(hashlib.sha256(apk.read("assets/ps1/"+name)).hexdigest()==digest,"OpenBIOS divergente: "+name)
            retro="assets/licenses/retro/"
            require(apk.read(retro+"sources.json")== (ROOT/"runtime/retro/sources.json").read_bytes(),"Lock de consoles divergente")
            require(b"LLVM" in apk.read(retro+"llvm.txt"),"Aviso do runtime C++ ausente")
            for key,row in json.loads(apk.read(retro+"sources.json")).items():
                require(b"Permission is hereby granted" in apk.read(retro+key+"-libretro.txt"),"Licença da API ausente")
                for name in row["notices"]:
                    require(apk.getinfo(retro+key+"-"+(name.replace("/","-") if key=="n64" else Path(name).name)+".txt").file_size>0,"Aviso de console ausente")
            classic_lock=(ROOT/"runtime/retro/classics158.json").read_bytes()
            require(apk.read(retro+"classics158.json")==classic_lock,"Lock dos novos núcleos divergente")
            classics=json.loads(classic_lock)
            for key,row in classics.items():
                for notice in row["notices"]:
                    require(apk.getinfo(retro+key+"-"+notice.replace("/","-")+".txt").file_size>0,"Aviso de licença ausente: "+key)
            for abi in required_abis:
                added=0
                for core in ("nes","snes","retro","n64","gb","gba","ps1",*classics):
                    entry=f"lib/{abi}/libforja_{core}.so"
                    data=apk.read(entry)
                    require(data[:4]==b"\x7fELF" and (b"retro_run" if core!="retro" else b"Java_com_mxlfall_forja_RetroNative_run") in data,"Símbolos ausentes: "+entry)
                    added+=apk.getinfo(entry).compress_size
                print("Libretro e ponte JNI",abi,added,"bytes")
            require(not any(x.lower().endswith((".sfc",".smc",".nes",".fds",".unf",".unif",".z64",".v64",".n64")) for x in apk.namelist()),"ROM inesperada")
            require("com.mxlfall.forja.RpgModernActivity" in manifest,"Activity RPG Maker MV/MZ ausente")
            require("com.hatkid.mkxpz.MainActivity" in manifest,"Activity RGSS ausente")
            require("ForjaSmokeActivity" not in manifest and "ForjaDirectSmokeActivity" not in manifest,"Activity de teste RGSS não permitida")
            require(not any(n.startswith("assets/forja-smoke/") for n in apk.namelist()),"Fixture RGSS não permitida")
            rgss=json.loads(apk.read("assets/licenses/rgss/payload-manifest.json"))
            require(rgss["abis"]==["arm64-v8a","armeabi-v7a","x86_64"],"ABIs RGSS não verificadas")
            for abi in required_abis:
                for name in ("libmkxp-z.so","libSDL2.so","libruby.so","libSDL2_image.so","libSDL2_ttf.so","libSDL2_sound.so","libopenal.so"):
                    with apk.open("lib/"+abi+"/"+name) as f:require(f.read(4)==b"\x7fELF","RGSS não ELF: "+abi+"/"+name)
            require(apk.read("assets/forja-rpg-buttons/forja-oval.png")==apk.read("assets/forja-oval.png"),"Arte RGSS divergente")
            require(any(n.startswith("assets/licenses/rgss/notices/") for n in apk.namelist()),"Avisos RGSS ausentes")
            require(apk.read("assets/licenses/rgss/source-lock.json")== (ROOT/"runtime/rpgm/legacy-source/tools/rpgm-source-lock.json").read_bytes(),"Lock RGSS divergente")
            require(apk.read("assets/forja-continue.js")== (ROOT/"runtime/rpgm/continue.js").read_bytes(),"Continuidade MV/MZ divergente")
            require((ROOT/"runtime/rpgm/continue.rb").read_bytes() in apk.read("assets/forja-rpg-save-router.rb"),"Continuidade RGSS ausente")
            require(apk.read("assets/forja-game-audio.js")== (ROOT/"runtime/rpgm/forja-game-audio.js").read_bytes(),"Controle de áudio MV/MZ divergente")
            for asset in ("forja-modern-save.js","forja-modern-media.js","forja-modern-performance.js","forja-desktop.js"):
                original=Path("runtime/rpgm/legacy-source/app/src/main/assets")/asset
                require(apk.read("assets/"+asset)==original.read_bytes(),"Asset RPG Maker diferente: "+asset)
            for activity in ("org.renpy.android.PythonSDLActivity","org.renpy.android.ForjaLegacyActivity"):
                require(activity in manifest,"Activity VN ausente: "+activity)
        require(apk.getinfo("assets/licenses/libarchive-COPYING.txt").file_size > 0, "Licença nativa ausente")
        require(apk.getinfo("assets/licenses/translation-provider.txt").file_size > 0, "Aviso ML Kit ausente")
        dex_files=[n for n in apk.namelist() if re.fullmatch(r'classes(?:[0-9]+)?\.dex',n)]
        require(any(b'Lcom/mxlfall/forjaemulador/ForjaTranslationCenter;' in apk.read(n) for n in dex_files),"Tradutor offline não empacotado")
        require(any(b'Lcom/google/mlkit/nl/translate/Translation;' in apk.read(n) for n in dex_files),"SDK de tradução não empacotado")
        inventory = json.loads(apk.read("assets/licenses/dependencies/inventory.json"))
        require(isinstance(inventory,list) and len(inventory)==len(lock["maven"]), "Inventário de dependências ausente ou incompleto")
        require({item["module"]:item["sha256"] for item in inventory}==lock["maven"], "Inventário do APK diferente do lock")
        for name,digest in lock["reviewedNoticeHashes"].items():
            require(hashlib.sha256(apk.read("assets/licenses/"+name)).hexdigest()==digest,"Licença revisada diferente no APK: "+name)
        for name, digest in ref["exactAssets"].items():
            require(hashlib.sha256(apk.read("assets/"+name)).hexdigest() == ref["approvedBrandAssets"].get(name,digest), "Recurso diferente: "+name)
        require(hashlib.sha256(apk.read("assets/assets/logos/forja-wordmark.svg")).hexdigest() == ref["originalDesignWordmarkHash"], "Marca própria diferente")
        mark = apk.read("assets/assets/logos/forja-wordmark.svg").decode("utf-8").strip()
        require(mark.replace("<svg ",'<svg style="display:block;width:4.5em;height:1.125em;max-width:100%" ',1) in apk.read("assets/forja-start.js").decode("utf-8"), "Marca própria não integrada ao cabeçalho")
        for name,digest in ref["approvedBrandAssets"].items():
            require(hashlib.sha256(apk.read("assets/"+name)).hexdigest()==digest,"Arte aprovada diferente: "+name)
        if args.release:
            for name, digest in ref["pendingOriginalAssets"].items():
                require(hashlib.sha256(apk.read("assets/"+name)).hexdigest() == ref["approvedBrandAssets"].get(name,digest), "Recurso original diferente: "+name)
    sha = hashlib.sha256()
    with args.apk.open("rb") as stream:
        for block in iter(lambda: stream.read(65536), b""):
            sha.update(block)
    print("APK verificado:", args.apk.name, "SHA-256:", sha.hexdigest())
    print("Certificado SHA-256:", fingerprints[0])
if __name__ == "__main__":
    main()
