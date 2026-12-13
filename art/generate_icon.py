"""Gera o ícone do Vortex em todos os formatos usados pelo projeto.

Uso: python art/generate_icon.py   (requer Pillow)

Saídas:
  art/vortex.png, art/vortex.ico, art/vortex-1024.png
  android/src/main/res/mipmap-*/ic_launcher*.png (legado + camadas adaptativas)
  android/src/main/res/drawable-*/ic_stat_vortex.png (ícone de notificação)
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art"
RES = ROOT / "android" / "src" / "main" / "res"

# Paleta da marca (mesma da interface).
VIOLET = (124, 58, 237)
INDIGO = (79, 70, 229)
CYAN = (6, 182, 212)
SS = 4  # supersampling para bordas suaves


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def gradient(size: int) -> Image.Image:
    """Gradiente diagonal violeta -> índigo -> ciano."""
    img = Image.new("RGB", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            t = (x + y) / (2 * (size - 1))
            c = lerp(VIOLET, INDIGO, t / 0.5) if t < 0.5 else lerp(INDIGO, CYAN, (t - 0.5) / 0.5)
            px[x, y] = c
    return img


def glow(size: int) -> Image.Image:
    """Brilho radial suave no topo para dar profundidade."""
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    steps = 60
    for i in range(steps):
        r = size * (0.75 - i * 0.75 / steps)
        a = int(70 * (i / steps) ** 2)
        cx, cy = size * 0.30, size * 0.22
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=a)
    return mask


def draw_mark(size: int, scale: float = 1.0, color=(255, 255, 255)) -> Image.Image:
    """Espiral de três arcos + seta de download, em branco com transparência."""
    big = size * SS
    layer = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    c = big / 2

    def u(v: float) -> float:  # unidade relativa ao ícone
        return v * big * scale

    arcs = [  # (raio, espessura, alpha, ângulo inicial, varredura)
        (0.345, 0.062, 255, -100, 235),
        (0.255, 0.056, 225, 20, 235),
        (0.165, 0.050, 190, 140, 235),
    ]
    for radius, width, alpha, start, sweep in arcs:
        arc_layer = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        d = ImageDraw.Draw(arc_layer)
        r = u(radius)
        w = u(width)
        d.arc([c - r, c - r, c + r, c + r], start, start + sweep, fill=color + (alpha,), width=int(w))
        # pontas arredondadas
        for ang in (start, start + sweep):
            rad = math.radians(ang)
            rm = r - w / 2
            x, y = c + rm * math.cos(rad), c + rm * math.sin(rad)
            d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=color + (alpha,))
        layer = Image.alpha_composite(layer, arc_layer)

    # seta central
    d = ImageDraw.Draw(layer)
    w = u(0.052)
    top, bottom = c - u(0.075), c + u(0.07)
    d.line([c, top, c, bottom], fill=color + (255,), width=int(w))
    head = u(0.062)
    d.line([c - head, bottom - head, c, bottom], fill=color + (255,), width=int(w))
    d.line([c + head, bottom - head, c, bottom], fill=color + (255,), width=int(w))
    for x, y in [(c, top), (c, bottom), (c - head, bottom - head), (c + head, bottom - head)]:
        d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=color + (255,))

    return layer.resize((size, size), Image.LANCZOS)


def background(size: int, rounded: float | None) -> Image.Image:
    bg = gradient(size).convert("RGBA")
    white = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    white.putalpha(glow(size))
    bg = Image.alpha_composite(bg, white)
    if rounded is not None:
        mask = Image.new("L", (size * SS, size * SS), 0)
        ImageDraw.Draw(mask).rounded_rectangle(
            [0, 0, size * SS - 1, size * SS - 1], radius=int(size * SS * rounded), fill=255
        )
        mask = mask.resize((size, size), Image.LANCZOS)
        bg.putalpha(ImageChops.multiply(bg.getchannel("A"), mask))
    return bg


def full_icon(size: int, rounded: float = 0.225) -> Image.Image:
    bg = background(size, rounded)
    shadow = draw_mark(size, color=(20, 10, 60))
    shadow = shadow.transform(shadow.size, Image.AFFINE, (1, 0, 0, 0, 1, -size * 0.012))
    a = shadow.getchannel("A").point(lambda v: v * 0.35)
    shadow.putalpha(ImageChops.multiply(a, bg.getchannel("A")))
    out = Image.alpha_composite(bg, shadow)
    return Image.alpha_composite(out, draw_mark(size))


def round_icon(size: int) -> Image.Image:
    bg = background(size, None)
    mask = Image.new("L", (size * SS, size * SS), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size * SS - 1, size * SS - 1], fill=255)
    bg.putalpha(mask.resize((size, size), Image.LANCZOS))
    return Image.alpha_composite(bg, draw_mark(size, scale=0.92))


def main() -> None:
    ART.mkdir(exist_ok=True)
    full_icon(1024).save(ART / "vortex-1024.png")
    full_icon(512).save(ART / "vortex.png")
    ico_sizes = [16, 24, 32, 48, 64, 128, 256]
    full_icon(256).save(ART / "vortex.ico", sizes=[(s, s) for s in ico_sizes])

    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, f in densities.items():
        d = RES / f"mipmap-{name}"
        d.mkdir(parents=True, exist_ok=True)
        legacy = int(48 * f)
        full_icon(legacy, rounded=0.2).save(d / "ic_launcher.png")
        round_icon(legacy).save(d / "ic_launcher_round.png")
        layer = int(108 * f)
        # Zona segura do ícone adaptativo: 66dp de 108dp.
        draw_mark(layer, scale=0.70).save(d / "ic_launcher_foreground.png")
        background(layer, None).save(d / "ic_launcher_background.png")

        s = RES / f"drawable-{name}"
        s.mkdir(parents=True, exist_ok=True)
        draw_mark(int(24 * f), scale=1.25).save(s / "ic_stat_vortex.png")

    print("Ícones gerados.")


if __name__ == "__main__":
    main()
