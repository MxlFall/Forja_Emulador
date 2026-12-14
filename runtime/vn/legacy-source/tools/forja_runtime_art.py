"""Resolve legacy runtime button filenames against the verified current art pack."""
import hashlib
import json
import pathlib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
PACK = ROOT / "app/src/main/assets/forja-art/Forja_Botoes.zip"
SHA256 = "cf2ecfb423e3b22bb47fe25f5f6919ef591d1d3730bbaf779770ff5e99709180"
RGSS_BUTTONS = {
    "up.png": "cursores_1/cima.png", "down.png": "cursores_1/baixo.png",
    "left.png": "cursores_1/esquerda.png", "right.png": "cursores_1/direita.png",
    "ok.png": "03_acao/ok.png", "back.png": "02_funcoes/voltar.png",
    "advance.png": "02_funcoes/avancar.png", "menu.png": "02_funcoes/menu.png",
    "hide.png": "02_funcoes/ocultar.png", "capture.png": "02_funcoes/captura_de_tela.png",
}
VN_BUTTONS = (
    "cursores_1/cima.png", "cursores_1/baixo.png", "cursores_1/esquerda.png",
    "cursores_1/direita.png", "03_acao/ok.png", "02_funcoes/captura_de_tela.png",
    "02_funcoes/avancar.png", "02_funcoes/voltar.png", "02_funcoes/menu.png",
    "02_funcoes/ocultar.png", "02_funcoes/mostrar.png", "11_forja/forja.png",
)

def read_buttons(names):
    if hashlib.sha256(PACK.read_bytes()).hexdigest() != SHA256:
        raise RuntimeError("Current Forja button pack does not match the approved SHA-256")
    with zipfile.ZipFile(PACK) as archive:
        catalog = json.loads(archive.read("catalogo.json"))["arquivos"]
        aliases = json.loads(archive.read("migracao_v4.json"))
        result = {}
        for name in names:
            entry = name if name in catalog else aliases.get(name)
            if entry not in catalog:
                raise RuntimeError("Required runtime button missing: " + name)
            data = archive.read(entry)
            if data[:8] != bytes.fromhex("89504e470d0a1a0a"):
                raise RuntimeError("Invalid PNG: " + entry)
            result[name] = data
        return result

if __name__ == "__main__":
    buttons = read_buttons(set(RGSS_BUTTONS.values()) | set(VN_BUTTONS))
    print("Verified legacy runtime button aliases:", len(buttons))
