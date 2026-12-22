#!/usr/bin/env python3
"""Genera el icono circular de VibraLibre desde imagenes/iconoReproductor.png."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps, ImageChops

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "imagenes" / "iconoReproductor.png"
SIZE = 1024

if not SOURCE.is_file():
    raise SystemExit(f"No se encontró la imagen original: {SOURCE}")

with Image.open(SOURCE) as source:
    original = source.convert("RGBA")
    # Deja 300 px de margen total para alejar un poco más la ilustración
    # y mantener completa la esfera neón dentro del área segura del icono.
    image = ImageOps.contain(original, (SIZE - 300, SIZE - 300), method=Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    canvas.alpha_composite(image, ((SIZE - image.width) // 2, (SIZE - image.height) // 2))

mask = Image.new("L", (SIZE, SIZE), 0)
draw = ImageDraw.Draw(mask)
draw.ellipse((12, 12, SIZE - 13, SIZE - 13), fill=255)
canvas.putalpha(ImageChops.multiply(canvas.getchannel("A"), mask))
image = canvas

outputs = [
    ROOT / "app/src/main/res/drawable-nodpi/vibralibre_icon.png",
    ROOT / "app/src/main/res/mipmap-nodpi/ic_launcher.png",
    ROOT / "app/src/main/res/mipmap-nodpi/ic_launcher_round.png",
]
for output in outputs:
    output.parent.mkdir(parents=True, exist_ok=True)
    image.save(output, format="PNG", optimize=True)
    print(f"Icono generado: {output.relative_to(ROOT)}")
