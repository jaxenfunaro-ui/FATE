#!/usr/bin/env python3
"""Inventory icons for Time Alteration, drawn in the style of materials_icons.py; the 3D held
models come from emiya_meshes.py.

    python tools/blockbench/emiya_icons.py            # write the PNGs into the mod
    python tools/blockbench/emiya_icons.py preview    # write emiya_icons_preview.png only

Avalon: the Fate/stay night scabbard, pale gold with blue bands interlaced down it, a gold throat.
Norikata's remains: a brain, two eyes and trailing nerves in a glass jar of fluid under a brass lid
(canon describes the contents, not the jar).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from art import Canvas, mix, shade  # noqa: E402
from materials_icons import OUTLINE, to_image  # noqa: E402

HERE = Path(__file__).parent


def avalon(size=32) -> Canvas:
    """On the diagonal, mouth at the lower left, the point at the upper right."""
    c = Canvas(size, size)
    for t in range(0, 101):
        u = t / 100
        cx, cy = 6 + 21 * u, 26 - 21 * u
        hw = 3.2 - 2.4 * u
        for k in range(-4, 5):
            d = k / 4 * hw
            x, y = round(cx + d * 0.7071), round(cy + d * 0.7071)
            band = (round(u * 40) + k) % 8 in (0, 1) or (round(u * 40) - k) % 8 in (0, 1)
            col = mix("#2A4A9A", "#16285E", abs(d) / 4) if band and u < 0.88 else shade(mix("#F4E2A6", "#B89A52", (d + 4) / 8), 1.0)
            c.set(x, y, col)
    for k in range(-5, 6):   # the gold throat
        for s in range(0, 3):
            c.set(round(5 + s * 0.7 + k * 0.7071), round(27 - s * 0.7 + k * 0.7071), mix("#FFF0B8", "#C8A050", (k + 5) / 10))
    c.outline(OUTLINE)
    c.set(27, 5, "#FFFFFF")
    return c


def norikata_remains(size=32) -> Canvas:
    c = Canvas(size, size)
    for y in range(9, 29):   # glass and fluid
        for x in range(7, 25):
            c.set(x, y, mix("#D8D8A8", "#A8A878", (y - 9) / 20), 210)
    for dx, dy in [(dx, dy) for dx in range(-6, 7) for dy in range(-5, 5)]:   # the brain
        if (dx / 6.5) ** 2 + (dy / 5) ** 2 <= 1:
            col = "#7A3040" if (dx * 3 + dy * 5) % 7 == 0 else mix("#E09AA4", "#9A4A58", (dy + 5) / 10)
            c.set(16 + dx, 15 + dy, col)
    for ex in (12, 20):   # the eyes
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                if dx * dx + dy * dy <= 5:
                    c.set(ex + dx, 23 + dy, "#F2EEE6")
        c.set(ex, 23, "#141414"); c.set(ex + 1, 23, "#5A6A3A")
    for p in c.line((16, 20), (14, 27)) | c.line((16, 20), (17, 27)) | c.line((16, 20), (19, 26)):
        c.set(*p, "#E8D8C0")
    for y in range(5, 9):   # brass lid
        for x in range(6, 26):
            c.set(x, y, shade(mix("#C8A060", "#6A4A20", (y - 5) / 4), 1.0 - 0.01 * x))
    c.outline(OUTLINE)
    for y in range(11, 26, 2):
        c.set(9, y, "#FFFFFF", 200)
    return c


def _clock(c: Canvas, face: str, rim: str, hands_at) -> Canvas:
    """A clock face for the Time Alter effects: the field in the body, its hands at a degree."""
    for y in range(18):
        for x in range(18):
            d = math.hypot(x - 8.5, y - 8.5)
            if d <= 8: c.set(x, y, rim if d > 6.6 else mix(face, shade(face, 0.8), d / 7))
    for a, length in hands_at:
        for t in range(1, length + 1):
            c.set(round(8.5 + t * math.cos(a)), round(8.5 + t * math.sin(a)), "#1A1014")
    c.outline(OUTLINE)
    return c


def effect_time_accel(size=18) -> Canvas:
    """Gold: the hands swept forward, a second ghost hand behind them (the afterimage)."""
    c = _clock(Canvas(size, size), "#FFF2C8", "#C89A30", [(-math.pi / 2, 5), (-0.3, 4)])
    for t in range(1, 5):
        c.set(round(8.5 + t * math.cos(0.4)), round(8.5 + t * math.sin(0.4)), "#C89A30")
    return c


def effect_time_stagnate(size=18) -> Canvas:
    """Pale blue: the hands all but stopped."""
    return _clock(Canvas(size, size), "#DCEAF4", "#5A82A8", [(-math.pi / 2, 5), (-math.pi / 2 + 0.25, 3)])


ICONS = {"item/avalon": avalon, "item/norikata_remains": norikata_remains,
         "mob_effect/time_accel": effect_time_accel, "mob_effect/time_stagnate": effect_time_stagnate}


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
        sheet.save(HERE / "emiya_icons_preview.png")
    else:
        sys.exit(write())
