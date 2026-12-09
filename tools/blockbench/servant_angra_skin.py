#!/usr/bin/env python3
"""Angra Mainyu's skin, painted onto the box UV of servant_angra_mainyu.bbmodel (Grail War step 14).

    python tools/blockbench/servant_angra_skin.py            # write textures/entity/servant/angra_mainyu.png
    python tools/blockbench/servant_angra_skin.py preview    # write servant_angra_skin_preview.png only

Wiki "Angra Mainyu (Avenger)": in Fate/hollow ataraxia "his overall appearance is based on Shirou but with darker
skin, black hair, and glyphs tattooed all over his body. His clothing consists of a tattered red waist cloth, a
bandana of same color, and black bandages on his forearms and shins"; "a red fundoshi under his waist cloth".
Zarich and Tawrich, "a mix between a beast's fangs and claws". Gap-fills: the glyphs' pattern, his eye colour,
the blades' bone-and-iron colours. 256 x 512 over the model's 128 x 256 UV (two pixels a unit).
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).parent
ROOT = HERE.parents[1]
MODEL = HERE / "servant_angra_mainyu.bbmodel"
OUT = ROOT / "src/main/resources/assets/fatemagecraft/textures/entity/servant/angra_mainyu.png"
K = 2   # pixels per UV unit

SKIN, SKIN_D, INK = (122, 80, 52), (92, 58, 38), (14, 8, 10)
HAIR, HAIR_L = (22, 18, 22), (54, 46, 56)
RED, RED_D = (156, 26, 30), (96, 14, 20)
BANDAGE, BANDAGE_L = (26, 22, 24), (60, 54, 56)
BONE, BONE_D, IRON, LEATHER = (214, 202, 172), (140, 128, 104), (70, 64, 66), (74, 46, 30)


def shade(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c)


def faces(cube):
    w, h, d = (math.ceil(cube["to"][i] - cube["from"][i] - 1e-6) for i in range(3))
    u, v = cube["uv_offset"]
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def fill(dr, rect, col, light=1.0):
    x, y, w, h = rect
    if w <= 0 or h <= 0:
        return
    dr.rectangle([x * K, y * K, (x + w) * K - 1, (y + h) * K - 1], fill=shade(col, light))


def glyphs(dr, rect, seed):
    """The curses carved into him: thin flowing black lines with hooked marks [gap-fill: the pattern]."""
    x, y, w, h = (n * K for n in rect)
    for j in range(2 + seed % 3, h - 1, 6):
        pts = [(x + i, y + j + round(1.2 * math.sin((i + seed) * 0.7))) for i in range(w)]
        for a, b in zip(pts, pts[1:]):
            if (a[0] * 5 + j + seed) % 11 > 2:   # broken here and there
                dr.line([a, b], fill=INK)
        for i in range((seed * 3) % 5, w, 5):
            if (i + j + seed) % 3 == 0 and j + 3 < h:
                dr.line([(x + i, y + j + 1), (x + i, y + j + 3)], fill=INK)   # a hooked stroke below the line


def paint(cubes):
    im = Image.new("RGBA", (128 * K, 256 * K), (0, 0, 0, 0))
    dr = ImageDraw.Draw(im)
    for n, c in enumerate(cubes):
        name = c["name"]
        for face, rect in faces(c).items():
            light = 1.12 if face == "up" else 0.78 if face == "down" else 0.92 if face in ("east", "west") else 1.0
            if name.endswith("_layer"):
                fill(dr, rect, SKIN, light)
                if not (name == "head_layer" and face == "north"):
                    glyphs(dr, rect, n * 6 + len(face))
            elif name.startswith("hair"):
                fill(dr, rect, HAIR, light)
                x, y, w, h = rect
                for i in range(0, w * K, 3):
                    dr.line([(x * K + i, y * K), (x * K + i, y * K + h * K - 1)], fill=HAIR_L if i % 6 == 0 else HAIR)
            elif name.startswith(("bandana", "waist_cloth", "loincloth", "briefs")):
                fill(dr, rect, RED, light)
                x, y, w, h = rect
                if "tatter" in name or face in ("north", "south"):
                    dr.line([(x * K, (y + h) * K - 1), ((x + w) * K - 1, (y + h) * K - 1)], fill=RED_D)   # the frayed hem
                for i in range(0, w * K, 4):
                    dr.point((x * K + i, y * K + (i * 3) % max(1, h * K)), fill=RED_D)
            elif name.startswith("bandage"):
                fill(dr, rect, BANDAGE, light)
                x, y, w, h = rect
                for i in range(0, w * K, 3):
                    dr.point((x * K + i, y * K + (i // 3) % max(1, h * K)), fill=BANDAGE_L)
            elif "grip" in name:
                fill(dr, rect, LEATHER, light)
            elif "guard" in name:
                fill(dr, rect, IRON, light)
            else:   # the blades and their teeth: fang-bone, darkened at the edge
                fill(dr, rect, BONE, light)
                x, y, w, h = rect
                dr.line([(x * K, (y + h) * K - 1), ((x + w) * K - 1, (y + h) * K - 1)], fill=BONE_D)
    face_paint(dr, next(c for c in cubes if c["name"] == "head_layer"))
    return im


def face_paint(dr, head):
    """Shirou's face, darkened: amber eyes, black brows, a crooked grin; glyphs on the cheeks."""
    x, y, w, h = faces(head)["north"]
    ox, oy = x * K, y * K   # 16 x 16 pixels
    for ex in (3, 10):
        dr.rectangle([ox + ex, oy + 8, ox + ex + 2, oy + 9], fill=(240, 236, 226))
        dr.rectangle([ox + ex + 1, oy + 8, ox + ex + 2, oy + 9], fill=(214, 150, 40))
        dr.point((ox + ex + 2, oy + 8), fill=(40, 20, 10))
        dr.line([(ox + ex - 1, oy + 6), (ox + ex + 3, oy + 7)] if ex == 3 else [(ox + ex - 1, oy + 7), (ox + ex + 3, oy + 6)], fill=INK)
    dr.line([(ox + 6, oy + 12), (ox + 10, oy + 12)], fill=(60, 24, 20))
    dr.point((ox + 10, oy + 11), fill=(60, 24, 20))
    for gx, gy in ((2, 11), (13, 11), (2, 13), (13, 13), (7, 3), (8, 3)):
        dr.point((ox + gx, oy + gy), fill=INK)


def cubes_of(model):
    d = json.loads(model.read_text(encoding="utf-8"))
    return [{"name": e["name"], "from": e["from"], "to": e["to"], "uv_offset": e.get("uv_offset", [0, 0])} for e in d["elements"]]


if __name__ == "__main__":
    im = paint(cubes_of(MODEL))
    if sys.argv[1:] == ["preview"]:
        im.resize((im.width * 2, im.height * 2), Image.NEAREST).save(HERE / "servant_angra_skin_preview.png")
    else:
        im.save(OUT)
        print("wrote", OUT)
