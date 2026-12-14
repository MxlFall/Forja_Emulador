"""Build the Forja splash from the existing official launcher logo."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parents[1]

def make_splash(destination):
    width, height = 960, 540
    canvas = Image.new("RGB", (width, height), "#181818")
    draw = ImageDraw.Draw(canvas)
    logo = Image.open(ROOT / "app/src/main/res/drawable-nodpi/forja_logo.png").convert("RGBA")
    bounds = logo.getbbox()
    if bounds:
        logo = logo.crop(bounds)
    logo = ImageOps.contain(logo, (132, 132), Image.Resampling.LANCZOS)
    # Keep the original black symbol readable on the same cream as the launcher.
    draw.rounded_rectangle((398, 95, 562, 259), radius=28, fill="#F2E9D8")
    canvas.paste(logo, ((width-logo.width)//2, 177-logo.height//2), logo)
    font_dir = Path("/usr/share/fonts/truetype/dejavu")
    def font(name, size):
        return ImageFont.truetype(str(font_dir / name), size)
    draw.text((480, 303), "F O R J A", font=font("DejaVuSans-Bold.ttf", 44),
              fill="#D7B66D", anchor="mm")
    draw.text((480, 368), "Iniciando o jogo...", font=font("DejaVuSans.ttf", 22),
              fill="#E8E3D8", anchor="mm")
    canvas.save(destination, format="PNG", optimize=True)
