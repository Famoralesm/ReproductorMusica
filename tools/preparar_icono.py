#!/usr/bin/env python3
"""Genera el icono circular de VibraLibre desde imagenes/iconoReproductor.png."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "imagenes" / "iconoReproductor.png"
SIZE = 1024

if not SOURCE.is_file():
    raise SystemExit(f"No se encontró la imagen original: {SOURCE}")

with Image.open(SOURCE) as source:
    image = ImageOps.fit(
        source.convert("RGBA"),
        (SIZE, SIZE),
        method=Image.Resampling.LANCZOS,
        centering=(0.5, 0.5),
    )

mask = Image.new("L", (SIZE, SIZE), 0)
draw = ImageDraw.Draw(mask)
draw.ellipse((8, 8, SIZE - 9, SIZE - 9), fill=255)
image.putalpha(mask)

outputs = [
    ROOT / "app/src/main/res/drawable-nodpi/vibralibre_icon.png",
    ROOT / "app/src/main/res/mipmap-nodpi/ic_launcher.png",
    ROOT / "app/src/main/res/mipmap-nodpi/ic_launcher_round.png",
]
for output in outputs:
    output.parent.mkdir(parents=True, exist_ok=True)
    image.save(output, format="PNG", optimize=True)
    print(f"Icono generado: {output.relative_to(ROOT)}")
