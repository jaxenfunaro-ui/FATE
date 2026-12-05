#!/usr/bin/env python3
"""Textures for the Alchemy and puppetry section, drawn in the style of materials_icons.py.

    python tools/blockbench/alchemy_icons.py            # write the PNGs into the mod
    python tools/blockbench/alchemy_icons.py preview    # write alchemy_icons_preview.png only

Canon (TYPE-MOON wiki, "Einzbern", "Homunculus"): the Einzbern brew alcohol for their magecraft and
grow homunculi in cultivation tanks. The wiki shows no tank, so its look is a gap-fill: a glass
cylinder of pale fluid on a dark iron base with a gold band (Einzbern precious metal).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402
from art import Canvas, mix, shade  # noqa: E402
from materials_icons import _flask, to_image  # noqa: E402

HERE = Path(__file__).parent


def spirits(size=32) -> Canvas:
    """A corked flask of amber spirits."""
    def liquid(x, y, d):
        base = mix("#F2B44A", "#8A4A10", (y - 13) / 15)
        return shade(base, 1.0 - 0.2 * d)
    c = Canvas(size, size)
    _flask(c, liquid, fill_from=15)
    return c


def homunculus_tank_glass(size=32) -> Canvas:
    """The tank's side: pale nutrient fluid behind glass, a curled figure, rising bubbles."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            col = mix("#DCEFF0", "#7FB4BC", y / size)
            if x in (0, size - 1): col = "#B8D8DE"
            if x in (3, 4): col = mix(col, "#FFFFFF", 0.45)   # the glass's highlight
            c.set(x, y, col, 170)
    for y in range(9, 26):                                       # a homunculus asleep in the fluid
        for x in range(10, 22):
            if math.hypot((x - 16) / 5.5, (y - 17) / 8) <= 1 and not (y > 22 and abs(x - 16) < 1):
                c.set(x, y, mix("#F4E6E0", "#C8A8A8", (y - 9) / 17), 200)
    for x in range(12, 21):
        if math.hypot((x - 16) / 4.5, 0) <= 1: c.set(x, 8, "#F0F0F4", 220)   # white hair
    for bx, by in ((7, 5), (25, 11), (8, 20), (24, 26), (26, 3)):
        c.set(bx, by, "#FFFFFF", 230)
    return c


def homunculus_tank_metal(size=32) -> Canvas:
    """The base and cap: dark iron with a gold band."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            col = shade("#3A3C44", 1.0 + 0.15 * math.sin(x * 0.7))
            if 12 <= y <= 15: col = shade("#D8B04A", 1.0 - 0.1 * ((x // 4) % 2))
            if y in (0, size - 1): col = "#22242A"
            c.set(x, y, col)
    return c


ICONS = {
    "item/spirits": spirits,
    "block/homunculus_tank_glass": homunculus_tank_glass,
    "block/homunculus_tank_metal": homunculus_tank_metal,
}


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
        sheet.save(HERE / "alchemy_icons_preview.png")
    else:
        sys.exit(write())
