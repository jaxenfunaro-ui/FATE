#!/usr/bin/env python3
"""The Servant summoning circle, drawn on the ground three blocks across.

    python tools/blockbench/summoning_circle.py      # writes textures/block/summoning_circle.png and the item icon

Canon (TYPE-MOON wiki "Servant", "Summoning Ritual"): "a ring of purification carved around a ring of four
purging circles, surrounding a ward of summoning". Drawn here as a double outer ring with a band of script
(purification), four small circles at the quarters joined by a ring (purging), and at the centre a ring
holding a hexagram (the ward). Mercury-silver lines with a faint glow; transparent elsewhere. The script
and the hexagram are gap-fills.
"""
from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/fatemagecraft/textures"
SIZE = 256
LINE = (226, 232, 242, 255)
GLOW = (170, 200, 255, 120)


def draw(size=SIZE) -> Image.Image:
    s = size / 256
    lines = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(lines)
    c = size / 2

    def ring(r, w):
        d.ellipse([c - r, c - r, c + r, c + r], outline=LINE, width=max(1, round(w * s)))

    # the ring of purification: two rings and a band of script between them
    ring(124 * s, 3)
    ring(110 * s, 2)
    rnd = random.Random(7)
    for k in range(72):
        a = 2 * math.pi * k / 72
        r0, r1 = 113 * s, 121 * s
        if rnd.random() < 0.8:
            x0, y0 = c + r0 * math.cos(a), c + r0 * math.sin(a)
            x1, y1 = c + r1 * math.cos(a + 0.03 * rnd.choice((-1, 1))), c + r1 * math.sin(a + 0.03 * rnd.choice((-1, 1)))
            d.line([x0, y0, x1, y1], fill=LINE, width=max(1, round(1.5 * s)))
    # the ring of four purging circles
    ring(80 * s, 2)
    for k in range(4):
        a = math.pi / 4 + k * math.pi / 2
        x, y = c + 80 * s * math.cos(a), c + 80 * s * math.sin(a)
        r = 20 * s
        d.ellipse([x - r, y - r, x + r, y + r], fill=(0, 0, 0, 0), outline=LINE, width=max(1, round(2 * s)))
        d.ellipse([x - r * 0.55, y - r * 0.55, x + r * 0.55, y + r * 0.55], outline=LINE, width=max(1, round(1 * s)))
    # the ward of summoning: a ring holding a hexagram
    ring(46 * s, 2)
    for rot in (0, math.pi):
        pts = [(c + 44 * s * math.cos(rot - math.pi / 2 + 2 * math.pi * i / 3), c + 44 * s * math.sin(rot - math.pi / 2 + 2 * math.pi * i / 3)) for i in range(3)]
        d.polygon(pts, outline=LINE, width=max(1, round(2 * s)))
    ring(10 * s, 2)
    glow = lines.filter(ImageFilter.GaussianBlur(3 * s))
    glow = Image.eval(glow, lambda v: v)   # keep its alpha
    tint = Image.new("RGBA", (size, size), GLOW)
    halo = Image.composite(tint, Image.new("RGBA", (size, size), (0, 0, 0, 0)), glow.split()[3])
    out = Image.alpha_composite(halo, lines)
    return out


if __name__ == "__main__":
    draw().save(ROOT / "block/summoning_circle.png")
    icon = draw(64).resize((32, 32), Image.LANCZOS)
    icon.save(ROOT / "item/summoning_circle.png")
    draw().resize((512, 512), Image.NEAREST).save(Path(__file__).parent / "summoning_circle_preview.png")
    print("wrote summoning_circle")
