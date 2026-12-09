#!/usr/bin/env python3
"""Inventory icons for the True Magics, drawn in the style of materials_icons.py; the Kaleidosticks'
3D held models come from magic_meshes.py.

    python tools/blockbench/magic_icons.py            # write the PNGs into the mod
    python tools/blockbench/magic_icons.py preview    # write magic_icons_preview.png only

Canon looks (TYPE-MOON wiki images): Magical Ruby (Silver Link's Prisma Illya sheet): a gold star in a
white ring rimmed gold, pale pink-white feather wings, two red beads, a red handle with a gold cross at
its foot. Magical Sapphire (the same sheet): the same ring and star, blue butterfly wings spotted white
over small black ones, a blue handle ending in a white brush. Zelretch's Treasure Chest ("ZelTreaBox",
Fate/hollow ataraxia): a domed chest of dark red-brown planks, grey iron bands, a brass lock plate.
Ether Clump (wiki "Ether"): "a clay-like substance", Ether being black-purple after Paracelsus.
Gap-fills (no canon picture): the Aozaki Testament (a blue-bound book) and the Jeweled Sword Blueprints
(a rolled sheet with the sword drawn on it).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from art import Canvas, disc, mix, regular, shade  # noqa: E402
from materials_icons import OUTLINE, to_image  # noqa: E402

HERE = Path(__file__).parent
GOLD, GOLD_D = "#F6D36A", "#B8862C"


def _star_head(c: Canvas, cx, cy):
    """The ring and its five-pointed gold star."""
    disc(c, (cx, cy), 5.6, lambda dx, dy, r: mix(GOLD, GOLD_D, (dy + r) / (2 * r)))
    disc(c, (cx, cy), 4.6, lambda dx, dy, r: mix("#FFFFFF", "#D8D4E4", (dy + r) / (2 * r)))
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        rr = 4.2 if i % 2 == 0 else 1.8
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    for (x, y) in c.poly(pts):
        c.set(x, y, mix("#FFF0A0", GOLD_D, (y - cy + 4) / 8 * 0.8 + (x - cx + 4) / 8 * 0.2))


def _handle(c: Canvas, x0, y0, x1, y1, col, col_d):
    for (x, y) in c.line((x0, y0), (x1, y1), width=2):
        t = (y - y0) / max(1, y1 - y0)
        c.set(x, y, mix(col, col_d, 0.3 + 0.4 * ((x + y) % 2)))
    for (x, y) in c.line((x0 + 0.5, y0 - 0.5), (x0 - 0.5, y0 + 0.5), width=3):   # the gold collar
        c.set(x, y, GOLD)


def magical_ruby(size=32) -> Canvas:
    c = Canvas(size, size)
    hx, hy = 20, 11
    _handle(c, hx - 4, hy + 5, 6, 27, "#D23A5A", "#8E1E38")
    for (x, y) in c.poly([(4, 29), (8, 29), (6, 27), (6, 31)]) | c.line((4, 29), (8, 29)) | c.line((6, 27), (6, 31)):
        c.set(x, y, GOLD)   # the gold cross at the foot
    for side in (-1, 1):   # three feathered wings a side, pale pink-white, the largest on top
        for k, (dy, ln) in enumerate(((-3, 7), (0, 6), (3, 5))):
            base = (hx + side * 4, hy + dy)
            tip = (hx + side * (4 + ln), hy + dy - 3 + k)
            for (x, y) in c.poly([base, tip, (tip[0] - side * 2, tip[1] + 2), (base[0], base[1] + 2)]):
                c.set(x, y, mix("#FFFFFF", "#E8C4DA", abs(x - hx) / 11))
    _star_head(c, hx, hy)
    for bx in (hx - 4, hx + 4):
        c.set(bx, hy - 4, "#D0203A")   # the two red beads on the ring
    c.outline(OUTLINE)
    return c


def magical_sapphire(size=32) -> Canvas:
    c = Canvas(size, size)
    hx, hy = 20, 11
    _handle(c, hx - 4, hy + 5, 7, 26, "#3A4AB0", "#1E2670")
    for (x, y) in c.poly([(7, 26), (4, 30), (6, 31), (9, 27)]):
        c.set(x, y, mix("#FFFFFF", "#C8D0E0", (x + y) % 3 / 3))   # the white brush
    for side in (-1, 1):
        for (x, y) in c.poly([(hx + side * 3, hy - 2), (hx + side * 7, hy - 9), (hx + side * 12, hy - 9), (hx + side * 12, hy - 2), (hx + side * 5, hy + 2)]):
            c.set(x, y, mix("#7AA0E8", "#2A3A9A", (y - hy + 8) / 10))   # the blue butterfly wing
        for (x, y) in c.poly([(hx + side * 3, hy + 2), (hx + side * 7, hy + 6), (hx + side * 2, hy + 6)]):
            c.set(x, y, "#2A3030")   # the small black wing below
        c.set(hx + side * 10, hy - 7, "#FFFFFF")
        c.set(hx + side * 11, hy - 4, "#FFFFFF")
    _star_head(c, hx, hy)
    c.outline(OUTLINE)
    return c


def treasure_chest(size=32) -> Canvas:
    c = Canvas(size, size)
    body = c.poly([(4, 15), (27, 15), (27, 27), (4, 27)])
    lid = c.mask(lambda d: d.chord([4, 7, 27, 23], 180, 360, fill=1))
    for (x, y) in body | lid:
        plank = (y - 7) // 3
        col = mix("#7A3A30", "#4A1E1A", (y - 7) / 20)
        c.set(x, y, shade(col, 0.82) if (y - 7) % 3 == 0 else shade(col, 1.0 + 0.04 * (plank % 2)))
    for x0 in (4, 26):   # grey iron bands at the ends and across the seam
        for (x, y) in body | lid:
            if x0 <= x <= x0 + 1:
                c.set(x, y, mix("#A8A8A8", "#5A5A5A", (y - 7) / 20))
    for x in range(4, 28):
        for y in (15, 16):
            c.set(x, y, mix("#9A9A9A", "#5A5A5A", (y - 15)))
    for (x, y) in c.poly([(13, 14), (18, 14), (19, 17), (16, 20), (12, 17)]):
        c.set(x, y, mix("#E8C060", "#8A6420", (y - 14) / 6))   # the brass lock plate
    c.set(15, 18, "#2A1A08")
    c.outline(OUTLINE)
    return c


def ether_clump(size=32) -> Canvas:
    c = Canvas(size, size)
    blob = c.mask(lambda d: d.ellipse([7, 10, 25, 25], fill=1)) | c.mask(lambda d: d.ellipse([10, 7, 21, 17], fill=1))
    for (x, y) in blob:
        t = (x - 7) / 18 * 0.4 + (y - 7) / 18 * 0.6
        col = mix("#7A5A9A", "#241430", t)
        if (x * 7 + y * 13) % 11 == 0:
            col = shade(col, 1.25)   # finger-pressed clay
        c.set(x, y, col)
    c.sparkle(12, 11, "#C8A8F0", arm=1)
    c.outline(OUTLINE)
    return c


def aozaki_testament(size=32) -> Canvas:
    c = Canvas(size, size)
    for (x, y) in c.poly([(6, 6), (24, 4), (27, 25), (9, 28)]):
        c.set(x, y, mix("#3A5ED8", "#142A6A", (x + y - 10) / 40))   # the blue binding
    for (x, y) in c.line((9, 28), (27, 25), width=2):
        c.set(x, y, "#ECE4D0")   # page edges
    for (x, y) in c.line((6, 6), (9, 28), width=2):
        c.set(x, y, "#0E1E4E")   # the spine
    disc(c, (17, 15), 3.2, lambda dx, dy, r: GOLD if abs(math.hypot(dx, dy) - 2.6) < 0.8 else mix("#3A5ED8", "#142A6A", 0.4))
    c.outline(OUTLINE)
    return c


def jeweled_sword_blueprints(size=32) -> Canvas:
    c = Canvas(size, size)
    for (x, y) in c.poly([(5, 9), (26, 6), (27, 24), (6, 27)]):
        c.set(x, y, mix("#EEE6D0", "#C8BC9A", (y - 6) / 21))
    for (x, y) in c.line((8, 24), (23, 9)):
        c.set(x, y, "#2E4A8A")   # the sword, drawn in ink
    for (x, y) in c.line((9, 19), (13, 23)):
        c.set(x, y, "#2E4A8A")
    for (x, y) in c.line((17, 13), (21, 11)) | c.line((19, 16), (22, 13)):
        c.set(x, y, "#8A6AC8")   # its crystal facets
    for k in range(3):
        c.set(10 + k * 4, 11 + k, "#8A8070")   # notes in the margin
    for (x, y) in c.line((5, 9), (6, 27), width=2):
        c.set(x, y, "#B0A280")   # the rolled edge
    c.outline(OUTLINE)
    return c


ICONS = {"item/magical_ruby": magical_ruby, "item/magical_sapphire": magical_sapphire, "item/treasure_chest": treasure_chest,
         "item/ether_clump": ether_clump, "item/aozaki_testament": aozaki_testament,
         "item/jeweled_sword_blueprints": jeweled_sword_blueprints}


def write() -> int:
    import build_assets as ba
    for path, fn in ICONS.items():
        out = ba.ASSETS / "textures" / f"{path}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        to_image(fn()).save(out)
        print("  wrote", path)
    return 0


if __name__ == "__main__":
    if sys.argv[1:] == ["preview"]:
        from PIL import Image
        sheet = Image.new("RGBA", (len(ICONS) * 200, 200), (70, 74, 84, 255))
        for i, fn in enumerate(ICONS.values()):
            sheet.alpha_composite(to_image(fn(), 6), (i * 200 + 4, 4))
        sheet.save(HERE / "magic_icons_preview.png")
    else:
        sys.exit(write())
