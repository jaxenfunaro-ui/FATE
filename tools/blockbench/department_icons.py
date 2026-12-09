#!/usr/bin/env python3
"""Textures for the departments' crafts (Astromancy, Archaeology), in the style of materials_icons.py.

    python tools/blockbench/department_icons.py            # write the PNGs into the mod
    python tools/blockbench/department_icons.py preview    # write department_icons_preview.png only

Canon (TYPE-MOON wiki): Flueger's knives have "wooden grips ... well worn from constant use, but the blades
were polished to a frightening degree of brightness", the twelve signs of the zodiac engraved on them; Olga
engraves zodiac signs onto stones; Karmaglyph fills an emptied jewel with "the colorless Ether alignment".
The pictures are gap-fills from those words: three bright knives with worn grips fanned like cards, a grey
stone with a gold zodiac sign, a clear jewel with a pale lilac Ether glow. The effect icons: a star crossing
a blade's path (Turn of Fate), a treasure cracking with gold light (Phantasm Overload).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402,F401
from art import Canvas, mix, shade  # noqa: E402
from materials_icons import OUTLINE, to_image  # noqa: E402

HERE = Path(__file__).parent
GOLD = "#E8C060"
ETHER = "#C9B8FF"


def _knife(c: Canvas, angle: float, pivot=(16, 26)):
    """A polished blade and a worn wooden grip, rotated about the grip's end."""
    ca, sa = math.cos(angle), math.sin(angle)
    def put(u, v, col):   # u along the knife (up), v across it
        c.set(round(pivot[0] + v * ca + u * sa), round(pivot[1] - u * ca + v * sa), col)
    for u in range(0, 7):
        for v in (-1, 0, 1):
            put(u, v, shade("#7A5230", 1.0 + 0.15 * v - 0.03 * u))
    for v in (-2, -1, 0, 1, 2):
        put(7, v, "#B8B8C0")   # the guard
    for u in range(8, 22):
        half = 1 if u < 19 else 0
        for v in range(-half, half + 1):
            put(u, v, mix("#FFFFFF", "#9AA4B4", (v + 1) / 3))
    put(13, 0, GOLD)   # an engraved sign


def zodiac_knives(size=32) -> Canvas:
    c = Canvas(size, size)
    for a in (-0.45, 0.0, 0.45):
        _knife(c, a)
    c.outline(OUTLINE)
    return c


def zodiac_stone(size=32) -> Canvas:
    """A rounded grey stone with Aries' horns engraved in gold."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            d = math.hypot((x - 15.5) / 11, (y - 17) / 9)
            if d <= 1:
                c.set(x, y, shade(mix("#9A9AA2", "#5A5A64", d), 1.0 - 0.12 * (y - 8) / 18))
    for x in range(10, 22):   # ♈: two curled horns joined at the stem
        t = (x - 10) / 11
        y = round(13 + 3.2 * math.sin(t * math.pi * 2) * (1 if x < 16 else -1) * 0.5 + abs(x - 15.5) * -0.2)
        c.set(x, y, GOLD)
    for y in range(13, 22):
        c.set(15, y, GOLD); c.set(16, y, GOLD)
    for x, y in ((10, 12), (11, 11), (20, 11), (21, 12), (12, 11), (19, 11)):
        c.set(x, y, GOLD)
    c.outline(OUTLINE)
    return c


def ether_jewel(size=32) -> Canvas:
    """A clear faceted jewel with a colourless-lilac Ether glow at its heart."""
    c = Canvas(size, size)
    pts = [(16, 4), (26, 13), (16, 28), (6, 13)]
    body = c.poly(pts)
    for x, y in body:
        d = math.hypot(x - 16, y - 15) / 12
        col = mix("#FFFFFF", ETHER, min(1, d * 1.2))
        if y == 13 or abs(x - 16) == abs(y - 13) // 2: col = mix(col, "#8A7AC8", 0.3)   # facets
        c.set(x, y, col, 235)
    for x in range(6, 27):
        if (x, 13) in body: c.set(x, 13, mix("#FFFFFF", "#B8A8F0", 0.4))
    c.set(12, 9, "#FFFFFF"); c.set(13, 8, "#FFFFFF")
    c.outline(OUTLINE)
    c.sparkle(25, 5, "#FFFFFF", 2)
    return c


def effect_turn_of_fate(size=18) -> Canvas:
    """A star where a blade's path is turned aside."""
    c = Canvas(size, size)
    for p in c.line((2, 15), (8, 9)):
        c.set(*p, "#B8C0D0")
    for p in c.line((9, 9), (15, 13)):   # the path, bent away
        c.set(*p, "#6A7488")
    for i in range(5):
        a = -math.pi / 2 + i * 2 * math.pi / 5
        for r in range(0, 5):
            c.set(round(9 + r * math.cos(a)), round(8 + r * math.sin(a)), "#C8D8FF" if r < 4 else "#FFFFFF")
    c.set(9, 8, "#FFFFFF")
    c.outline(OUTLINE)
    return c


def effect_phantasm_overload(size=18) -> Canvas:
    """A dagger cracking with gold light."""
    c = Canvas(size, size)
    for p in c.line((3, 15), (13, 3), 2):
        c.set(*p, "#C8CCD8")
    for p in c.line((2, 16), (5, 13)):
        c.set(*p, "#6A4A2A")
    for p in ((8, 9), (9, 7), (10, 8), (7, 11), (11, 6)):
        c.set(*p, GOLD)
    c.outline(OUTLINE)
    for p in ((13, 2), (15, 5), (12, 0), (4, 6)):
        c.sparkle(*p, "#FFE8A0", 1)
    return c


ICONS = {"item/zodiac_knives": zodiac_knives, "item/zodiac_stone": zodiac_stone, "item/ether_jewel": ether_jewel,
         "mob_effect/turn_of_fate": effect_turn_of_fate, "mob_effect/phantasm_overload": effect_phantasm_overload}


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
            c = fn()
            sheet.alpha_composite(to_image(c, 6 if c.w == 32 else 10), (i * 200 + 4, 4))
        sheet.save(HERE / "department_icons_preview.png")
    else:
        sys.exit(write())
