#!/usr/bin/env python3
"""The Ritual Circle's drawn magic circle, one texture per Bounded Field mode.

    python tools/blockbench/ritual_circle.py      # writes textures/block/ritual_circle_<mode>.png and workshop_circle.png

Canon (TYPE-MOON wiki, FGO "Great Bounded Field Sealing Circle.png"): a thick outer ring with small
emblem circles at the four quarters, a square inscribed in it with its corners on the emblems, a band of script between two inner
rings, a pentagram inside, and a small inner circle, glowing. Drawn here in the mode's colour (as the
runestone's rune and the Jewel Barrier's jewel are) with a white-hot core; transparent elsewhere.
"""
from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/fatemagecraft/textures/block"
SIZE = 128   # 8 px per model unit over a 16-unit block
WORKSHOP = 0xE8506E   # the sealing circle's own red-pink glow
MODES = {"off": 0x8A8070, "alarm": 0xE7C15C, "repel": 0xE2364C, "conceal": 0x9A6CFF,
         "time_accel": 0xF2C45A, "time_stagnate": 0x8CC8E8}   # BoundedFieldMode colours (time: TimeField)


def rgb(c, a=255):
    return (c >> 16 & 255, c >> 8 & 255, c & 255, a)


def mix(c, w, t):
    return tuple(round(a + (b - a) * t) for a, b in zip(c, w))


def draw(color: int, dormant: bool, chalk: bool = False) -> Image.Image:
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    glow = rgb(color, 200 if dormant else 255)
    core = mix(rgb(color), (255, 246, 240, 255), 0.25 if dormant else 0.6)
    if chalk:   # bone-dust chalk, rust-red with the blood in it, glowing faintly in the mode's colour once raised
        glow = rgb(0x8A3A30, 255) if dormant else mix(rgb(color, 230), (138, 58, 48, 255), 0.45)
        core = (233, 225, 207, 255)
    c = SIZE / 2

    def ring(r, w):
        d.ellipse([c - r, c - r, c + r, c + r], outline=glow, width=w + 1)
        if w > 1:
            d.ellipse([c - r + 1, c - r + 1, c + r - 1, c + r - 1], outline=core, width=w - 1)

    def poly(pts, w):
        d.line(pts + [pts[0]], fill=glow, width=w + 1, joint="curve")
        d.line(pts + [pts[0]], fill=core, width=max(1, w - 1), joint="curve")

    ring(61, 3)
    ring(55, 1)
    sq = [(c + 58 * math.cos(a), c + 58 * math.sin(a)) for a in (i * math.pi / 2 for i in range(4))]   # corners on the emblems
    poly(sq, 2)
    for i in range(4):   # emblem circles on the quarters, each with a small swirl
        a = i * math.pi / 2
        x, y = c + 58 * math.cos(a), c + 58 * math.sin(a)
        d.ellipse([x - 6, y - 6, x + 6, y + 6], fill=(0, 0, 0, 0), outline=glow, width=2)
        d.arc([x - 3, y - 3, x + 3, y + 3], 30, 300, fill=core, width=1)
    ring(39, 1)
    ring(31, 1)
    rnd = random.Random(7)   # the script band: short strokes between the two inner rings
    n = 44
    for i in range(n):
        a = 2 * math.pi * i / n
        r0, r1 = 33 + rnd.random() * 1.5, 37 - rnd.random() * 1.5
        tilt = (rnd.random() - 0.5) * 0.06
        d.line([(c + r0 * math.cos(a), c + r0 * math.sin(a)), (c + r1 * math.cos(a + tilt), c + r1 * math.sin(a + tilt))],
               fill=core, width=1)
    star = [(c + 31 * math.cos(-math.pi / 2 + k * 4 * math.pi / 5), c + 31 * math.sin(-math.pi / 2 + k * 4 * math.pi / 5)) for k in range(5)]
    poly(star, 1)
    ring(12, 2)
    if chalk:   # the crystal ball at the centre
        d.ellipse([c - 7, c - 7, c + 7, c + 7], fill=(196, 214, 230, 235), outline=(90, 110, 130, 255))
        d.ellipse([c - 4, c - 5, c - 1, c - 2], fill=(255, 255, 255, 255))
    return img


def self_check():
    img = draw(0xE2364C, False)
    a = img.getchannel("A")
    assert a.getpixel((64, 64)) == 0, "the centre is empty ground"
    assert a.getpixel((64, 3)) == 255, "the outer ring is drawn"
    assert sum(1 for p in a.get_flattened_data() if p) < SIZE * SIZE * 0.45, "lines, not a filled disc"


if __name__ == "__main__":
    self_check()
    for mode, color in MODES.items():
        draw(color, mode == "off").save(OUT / f"ritual_circle_{mode}.png")
        print(f"textures/block/ritual_circle_{mode}.png")
    for mode, color in MODES.items():   # Sisigou's circle in bone chalk and blood [gap-fill: canon shows no picture of it]
        draw(color, mode == "off", chalk=True).save(OUT / f"bone_chalk_circle_{mode}.png")
        print(f"textures/block/bone_chalk_circle_{mode}.png")
    draw(WORKSHOP, False).save(OUT / "workshop_circle.png")   # the Workshop Core's dais
    print("textures/block/workshop_circle.png")
