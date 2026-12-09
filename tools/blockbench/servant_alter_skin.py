#!/usr/bin/env python3
"""Saber Alter's skin as a recolour of Artoria's (Grail War step 14).

    python tools/blockbench/servant_alter_skin.py            # write textures/entity/servant/artoria_alter.png
    python tools/blockbench/servant_alter_skin.py preview    # write servant_alter_skin_preview.png only

Wiki "Artoria Pendragon Alter": "The color of her skin becomes pale, and the pupil of her eyes ... becomes golden
from her original green"; "the armor she wears was dyed jet black". Gap-fills: her blue dress and silver armour
both turned black, the brightest folds of the dress as red veins (Heaven's Feel's black-and-red), her hair
paled. Same body as Artoria's (servant_artoria), so only the colours change.
"""
from __future__ import annotations

import colorsys
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "src/main/resources/assets/fatemagecraft/textures/entity/servant/artoria.png"
OUT = SRC.with_name("artoria_alter.png")


def alter(r: int, g: int, b: int, face: bool) -> tuple[int, int, int]:
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    deg = h * 360
    if 80 <= deg <= 170 and s > 0.25:                       # green eyes -> gold
        return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(45 / 360, 0.85, min(1, v * 1.4)))
    if 190 <= deg <= 270 and s > 0.25:                      # the blue dress -> black, its light folds red
        if v > 0.7:
            return (round(150 * v), 20, 30)
        return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(330 / 360, 0.35, v * 0.28))
    if s < 0.16 and 0.3 < v < 0.97 and not face:            # silver armour -> jet black steel
        return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(300 / 360, 0.12, 0.08 + v * 0.22))
    if 5 <= deg <= 35 and 0.1 < s < 0.5 and v > 0.55:       # skin -> pale
        return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s * 0.4, min(1, v * 1.04)))
    if 35 < deg <= 60 and s >= 0.4:                          # gold hair and trim -> paled
        return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s * 0.5, min(1, v * 1.06)))
    return r, g, b


def build() -> Image.Image:
    im = Image.open(SRC).convert("RGBA")
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (*alter(r, g, b, x < 64 and y < 32), a)
    return im


if __name__ == "__main__":
    im = build()
    if sys.argv[1:] == ["preview"]:
        base = Image.open(SRC).convert("RGBA")
        sheet = Image.new("RGBA", (base.width * 4 + 8, base.height * 2), (70, 74, 84, 255))
        sheet.alpha_composite(base.resize((base.width * 2, base.height * 2), Image.NEAREST), (0, 0))
        sheet.alpha_composite(im.resize((im.width * 2, im.height * 2), Image.NEAREST), (base.width * 2 + 8, 0))
        sheet.save(Path(__file__).parent / "servant_alter_skin_preview.png")
    else:
        im.save(OUT)
        print("wrote", OUT)
