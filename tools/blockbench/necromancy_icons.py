#!/usr/bin/env python3
"""Textures for the Necromancy section, drawn in the style of materials_icons.py.

    python tools/blockbench/necromancy_icons.py            # write the PNGs into the mod
    python tools/blockbench/necromancy_icons.py preview    # write necromancy_icons_preview.png only

Canon (TYPE-MOON wiki, "Necromancy", Singapore): "Shrunken heads are produced by removing the skull from a
human head and shrinking it down"; a blindfolded one lets out spirits through the mouth. The wiki shows
no picture, so the look is a gap-fill after the shrunken heads of tradition: a small dark-brown shrivelled
head, eyes and lips sewn shut with pale cord, long black hair; the second wears a black blindfold.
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
CORD = "#D8C8A0"


def _head(size=32) -> Canvas:
    c = Canvas(size, size)
    for y in range(size):   # long black hair hanging behind and below
        for x in range(size):
            if 7 <= x <= 24 and 6 <= y <= 30 and abs(x - 15.5) <= 8.5 - max(0, y - 22) * 0.6:
                c.set(x, y, shade("#1A1414", 1.0 + 0.25 * math.sin(x * 1.7)))
    for y in range(size):   # the shrivelled face, darker toward the edges
        for x in range(size):
            d = math.hypot((x - 15.5) / 6.2, (y - 15) / 8.2)
            if d <= 1:
                c.set(x, y, shade(mix("#8A5A36", "#4A2C18", d), 1.0 - 0.08 * math.sin(y * 1.9)))
    for x in range(11, 21):   # a heavy brow
        c.set(x, 11, "#3A2214")
    for ex in (12, 18):       # eyes sewn shut
        for x in range(ex, ex + 3): c.set(x, 13, "#2A180C")
        c.set(ex + 1, 12, CORD); c.set(ex + 1, 14, CORD)
    c.set(15, 16, "#5A3420"); c.set(16, 16, "#5A3420")   # the nose
    for x in range(13, 19):   # lips sewn shut, cords hanging
        c.set(x, 19, "#2A1408")
    for x in (13, 15, 17):
        for y in range(19, 25): c.set(x, y, CORD)
        c.set(x, 25, "#B89A70")
    c.outline(OUTLINE)
    return c


def shrunken_head(size=32) -> Canvas:
    return _head(size)


def blindfolded_head(size=32) -> Canvas:
    """The same head with a black cloth tied over its eyes, its knot trailing at the side."""
    c = _head(size)
    for y in range(11, 16):
        for x in range(9, 23):
            c.set(x, y, shade("#141418", 1.0 + 0.2 * math.sin(x * 0.9 + y)))
    for x, y in ((23, 12), (24, 13), (25, 14), (23, 14), (24, 15)):
        c.set(x, y, "#141418")
    c.outline(OUTLINE)
    return c


ICONS = {"item/shrunken_head": shrunken_head, "item/blindfolded_head": blindfolded_head}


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
        sheet.save(HERE / "necromancy_icons_preview.png")
    else:
        sys.exit(write())
