#!/usr/bin/env python3
"""Textures for the Runes section, drawn in the style of materials_icons.py.

    python tools/blockbench/rune_icons.py            # write the PNGs into the mod
    python tools/blockbench/rune_icons.py preview    # write rune_icons_preview.png only

Canon (TYPE-MOON wiki, "Runes"): "By using thin crystalline lenses, Touko is able to amplify the power of
her carved runes". The wiki shows no lens, so its look is a gap-fill: a thin clear crystal disc in a brass
rim with a rune etched faintly in it. The effect icons draw each rune's Futhark letter (Sowilo, Eihwaz);
the look-away and heel-ward runes are unnamed, so a half-closed eye and a heel's mark stand in for them.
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
RUNE = "#FF9A3C"


def rune_lens(size=32) -> Canvas:
    """A thin crystal lens in a brass rim, a rune etched in it, catching the light."""
    c = Canvas(size, size)
    cx = cy = 15.5
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - cx, y - cy)
            if d <= 10.5:
                glass = mix("#EAF6FF", "#8CB8DC", (x + y) / (2 * size))
                c.set(x, y, shade(glass, 1.0 - 0.15 * d / 10.5), 190)
            elif d <= 12.5:
                c.set(x, y, shade(mix("#E8C070", "#8A6228", (y - 4) / 24), 1.0 + 0.1 * math.cos(math.atan2(y - cy, x - cx) + 2.3)))
    for a, b in (((15, 8), (15, 23)), ((15, 9), (20, 13)), ((15, 13), (20, 17))):   # Ansuz, etched
        for p in c.line(a, b):
            c.set(*p, RUNE, 200)
    for p in c.line((9, 11), (12, 8)):   # the glint
        c.set(*p, "#FFFFFF", 230)
    c.set(10, 13, "#FFFFFF", 200)
    c.outline(OUTLINE)
    return c


def _stone(c: Canvas, glyph, color=RUNE) -> Canvas:
    """A round rune-stone with a letter carved in it."""
    for y in range(18):
        for x in range(18):
            d = math.hypot(x - 8.5, y - 8.5)
            if d <= 8: c.set(x, y, mix("#6A6A72", "#34343C", d / 8 * 0.7 + y / 36))
    for a, b in glyph:
        for p in c.line(a, b):
            c.set(*p, color)
    c.outline(OUTLINE)
    return c


def effect_sowilo(size=18) -> Canvas:
    """Sowilo, the Sun, in flame colours."""
    return _stone(Canvas(size, size), [((11, 3), (6, 8)), ((6, 8), (12, 10)), ((12, 10), (7, 15))], "#FFB03A")


def effect_eihwaz(size=18) -> Canvas:
    """Eihwaz, hardening Bazett's gloves."""
    return _stone(Canvas(size, size), [((9, 3), (9, 15)), ((9, 3), (12, 6)), ((9, 15), (6, 12))])


def effect_look_away(size=18) -> Canvas:
    """A half-closed eye crossed by a rune stroke: eyes slide off the bearer."""
    c = _stone(Canvas(size, size), [])
    for x in range(3, 15):
        h = 3.6 * math.sin((x - 2.5) / 12 * math.pi)
        for y in range(4, 15):
            if abs(y - 9.5) <= h:
                c.set(x, y, "#E8DCC0" if y >= 9 else "#8A6A4A")   # the lid drawn half down
        c.set(x, 9, RUNE)   # the lid's edge, rune-gold
    for x, y in ((8, 10), (9, 10), (8, 11), (9, 11)):
        c.set(x, y, "#2A2018")   # the pupil, looking down and away
    return c


def effect_heel_ward(size=18) -> Canvas:
    """A heel's mark with a ward rune scratched before it."""
    c = _stone(Canvas(size, size), [((9, 3), (9, 9)), ((9, 6), (6, 3)), ((9, 6), (12, 3))])
    for y in range(11, 16):
        for x in range(6, 13):
            if math.hypot((x - 9) / 3.2, (y - 13) / 2.3) <= 1: c.set(x, y, "#2A2420")
    return c


ICONS = {
    "item/rune_lens": rune_lens,
    "mob_effect/sowilo": effect_sowilo,
    "mob_effect/eihwaz": effect_eihwaz,
    "mob_effect/look_away": effect_look_away,
    "mob_effect/heel_ward": effect_heel_ward,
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
            img = to_image(fn(), 6 if fn().w == 32 else 10)
            sheet.alpha_composite(img, (i * 200 + 4, 4))
        sheet.save(HERE / "rune_icons_preview.png")
    else:
        sys.exit(write())
