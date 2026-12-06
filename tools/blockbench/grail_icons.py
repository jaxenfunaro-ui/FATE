#!/usr/bin/env python3
"""HUD art for the Holy Grail War, drawn in the style of materials_icons.py.

    python tools/blockbench/grail_icons.py            # write the PNGs into the mod
    python tools/blockbench/grail_icons.py preview    # write grail_icons_preview.png only

Command Spells (TYPE-MOON wiki "Command Spell"): seals "on the back of the right hand", "looking like
tattoos", of "three parts ... strokes, that fade upon usage"; "the shape of the seals is different for
each Master" (Shirou's a sword, Rin's a circle). This is a generic three-stroke seal in their red
[gap-fill]; each stroke is its own layer so the HUD can fade it alone: 1 the upright centre (spent
last), 2 and 3 the two sweeping wings.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from art import Canvas, mix  # noqa: E402
from materials_icons import to_image  # noqa: E402

HERE = Path(__file__).parent
RED, RED_D, RED_L = "#D81E2E", "#7A0A14", "#FF6A6A"
S = 24


def _ink(c: Canvas, pixels):
    for (x, y) in pixels:
        c.set(x, y, mix(RED_L, RED_D, (y / S) * 0.7 + (abs(x - S / 2) / S) * 0.3))


def centre() -> Canvas:
    c = Canvas(S, S)
    _ink(c, c.poly([(12, 2), (14, 8), (13, 18), (12, 22), (11, 18), (10, 8)]))   # an upright spire
    _ink(c, c.poly([(8, 12), (16, 12), (12, 15)]))                               # its crossbar
    c.outline(RED_D, alpha=200)
    return c


def wing(side: int) -> Canvas:
    """A curve rising from the spire's foot, out and up, thinning to a point."""
    c = Canvas(S, S)
    p0, p1, p2 = (12, 18), (12 - side * 10, 19), (12 - side * 8, 4)
    px = set()
    for k in range(25):
        t = k / 24
        x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0]
        y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1]
        w = 2.0 * (1 - t) + 0.35
        px |= c.mask(lambda d, x=x, y=y, w=w: d.ellipse([x - w, y - w, x + w, y + w], fill=1))
    _ink(c, px)
    c.outline(RED_D, alpha=200)
    return c


ICONS = {"gui/command_spell_1": centre, "gui/command_spell_2": lambda: wing(-1), "gui/command_spell_3": lambda: wing(1)}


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
        sheet = Image.new("RGBA", (4 * 160, 160), (70, 74, 84, 255))
        layers = [to_image(fn(), 6) for fn in ICONS.values()]
        for i, im in enumerate(layers):
            sheet.alpha_composite(im, (i * 160 + 8, 8))
        for im in layers:   # all three together, as the HUD shows a full hand
            sheet.alpha_composite(im, (3 * 160 + 8, 8))
        sheet.save(HERE / "grail_icons_preview.png")
    else:
        sys.exit(write())
