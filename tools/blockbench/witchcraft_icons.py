#!/usr/bin/env python3
"""Textures for witchcraft (herbs, medicines, the ointment, the broom, the cauldron, the curse effects).

    python tools/blockbench/witchcraft_icons.py            # write the PNGs into the mod
    python tools/blockbench/witchcraft_icons.py preview    # write witchcraft_icons_preview.png only

Canon (TYPE-MOON wiki, "Black Magic"): witchcraft covers herbalism, medicines and curses; "the broom is an item
that enables hovering"; an "ointment of witches" lowers gravity to about a sixth. Canon draws none of these, so
every picture is a gap-fill: a forked mandrake root, a belladonna sprig with black berries, corked flasks for the
medicines (green for healing, pale gold for anti-aging), a clay jar of green salve, a twig broom bound with
cord, a soot-black iron cauldron streaked with verdigris and ringed with bone-white marks. The effect icons: a
red jagged burst (Amplified Pain), a violet arrow turning back on itself (Curse Return), a falling feather
(Witch's Ointment).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402,F401
from art import Canvas, mix, shade  # noqa: E402
from materials_icons import OUTLINE, _flask, to_image  # noqa: E402

HERE = Path(__file__).parent
LEAF = "#4E8A3A"
ROOT = "#C8A878"
IRON = "#2A2A30"
VERDIGRIS = "#4F8A72"


def mandrake_root(size=32) -> Canvas:
    """A pale forked root shaped like a little man, a leaf tuft on its head."""
    c = Canvas(size, size)
    for y in range(11, 21):   # the body, tapering
        hw = 4 - abs(y - 15) * 0.25
        for x in range(round(16 - hw), round(16 + hw)):
            c.set(x, y, shade(ROOT, 1.05 - 0.05 * (x - 12)))
    for leg in ((14, 20, 10, 29), (18, 20, 22, 29), (13, 13, 7, 18), (19, 13, 25, 17)):   # legs, arms
        for p in c.line(leg[:2], leg[2:], 2):
            c.set(*p, shade(ROOT, 0.9))
    for y in range(7, 11):   # the head
        for x in range(14, 19):
            c.set(x, y, shade(ROOT, 1.1))
    for a in (-0.7, -0.25, 0.25, 0.7):   # the leaves
        tip = (round(16 + 7 * math.sin(a)), round(7 - 6 * math.cos(a)))
        for p in c.line((16, 7), tip, 2):
            c.set(*p, mix(LEAF, "#7CC060", 0.5 + 0.4 * math.sin(a)))
    for p in ((15, 9), (17, 9)):
        c.set(*p, "#5A4028")   # the little face
    c.outline(OUTLINE)
    return c


def belladonna(size=32) -> Canvas:
    """A green sprig with a purple bell flower and glossy black berries."""
    c = Canvas(size, size)
    for p in c.line((8, 28), (20, 8), 2):
        c.set(*p, "#3E6A2E")
    for (cx, cy, a) in ((11, 22, -0.9), (15, 16, 0.9), (17, 12, -0.8)):   # leaves
        for t in range(7):
            w = 2 - abs(t - 3) * 0.5
            x, y = cx + t * math.cos(a), cy - t * abs(math.sin(a)) * 0.6
            for d in range(-round(w), round(w) + 1):
                c.set(round(x), round(y + d), mix(LEAF, "#78B85C", t / 7))
    for y in range(4, 9):   # the bell flower
        for x in range(20 - (y - 4) // 2, 24 + (y - 4) // 2):
            c.set(x, y, mix("#8A4AA8", "#4A2060", (y - 4) / 5))
    for (bx, by) in ((22, 18), (25, 21), (21, 23)):   # the berries
        for y in range(by - 2, by + 2):
            for x in range(bx - 2, bx + 2):
                if math.hypot(x + 0.5 - bx, y + 0.5 - by) <= 2:
                    c.set(x, y, "#16101A")
        c.set(bx - 1, by - 1, "#9A8AB0")
        for p in c.line((bx, by - 2), (18, 15)):
            if p not in c.px: c.set(*p, "#3E6A2E")
    c.outline(OUTLINE)
    return c


def healing_medicine(size=32) -> Canvas:
    c = Canvas(size, size)
    _flask(c, lambda x, y, d: shade(mix("#9AE07A", "#2E7A3A", (y - 13) / 15), 1.0 - 0.2 * d))
    return c


def anti_aging_medicine(size=32) -> Canvas:
    c = Canvas(size, size)
    _flask(c, lambda x, y, d: shade(mix("#FFF0C8", "#E0A0A8", (y - 13) / 15), 1.0 - 0.15 * d))
    c.sparkle(24, 9, "#FFF4D0", 2)
    return c


def witch_ointment(size=32) -> Canvas:
    """A squat clay jar, lid off, full of dark green salve."""
    c = Canvas(size, size)
    for y in range(14, 28):
        hw = 9 - max(0, y - 24)
        for x in range(16 - hw, 16 + hw):
            c.set(x, y, shade("#A86A44", 1.1 - 0.04 * (x - 7) - 0.01 * (y - 14)))
    for x in range(6, 26):
        for y in (12, 13):
            c.set(x, y, shade("#C08058", 1.05 if y == 12 else 0.85))
    for x in range(8, 24):   # the salve, heaped
        top = 11 - round(2.5 * math.sin((x - 8) / 16 * math.pi))
        for y in range(top, 13):
            c.set(x, y, mix("#7AB070", "#2E5A32", (y - top) / 4 + (x - 8) / 40))
    for x in range(7, 25, 3):
        c.set(x, 20, "#6A3A20")   # a scratched band
    c.outline(OUTLINE)
    c.set(13, 9, "#C8F0B8")
    return c


def broom(size=32) -> Canvas:
    """A twig broom: a long handle, cord bindings, a fan of straw."""
    c = Canvas(size, size)
    for p in c.line((12, 20), (29, 3), 2):
        c.set(*p, shade("#7A5230", 1.0 + 0.1 * ((p[0] + p[1]) % 3 - 1)))
    for i in range(-5, 6):   # the bristles fan out down-left
        end = (round(3 + (i + 5) * 0.2 - max(0, i) * 0.6), round(29 - (5 - i) * 0.2 - max(0, -i) * 0.6))
        start = (12 + round(i * 0.4), 20 + round(i * 0.4))
        for p in c.line(start, (end[0] + i, end[1] + i)):
            c.set(*p, mix("#E0C070", "#A07830", ((i + 5) % 3) / 3))
    for p in c.line((11, 18), (14, 21), 2):   # the cord
        c.set(*p, "#6A2A20")
    c.outline(OUTLINE)
    return c


def _iron(x, y, seed=0):
    n = ((x * 73 + y * 151 + seed) * 2654435761) & 0xFF
    col = shade(IRON, 0.9 + n / 255 * 0.25)
    if (x * 7 + y * 3 + seed) % 23 == 0: col = mix(col, VERDIGRIS, 0.6)
    return col


def cauldron_side(size=32) -> Canvas:
    """Soot-black iron, verdigris dripping from the rim, a band of bone-white marks."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            col = _iron(x, y)
            if y < 4: col = shade("#3A3A42", 1.1 if y == 0 else 1.0)
            elif (x * 5) % 11 == 0 and y < 4 + (x * 13) % 9: col = mix(col, VERDIGRIS, 0.7)   # drips
            c.set(x, y, col)
    for i, x in enumerate(range(3, size - 2, 7)):   # the marks
        for p in c.line((x, 13), (x + 3, 19)) | c.line((x + 3, 13), (x, 19)) if i % 2 else c.line((x + 1, 12), (x + 1, 20)) | c.line((x - 1, 16), (x + 3, 16)):
            c.set(*p, "#D8D0B8")
    return c


def cauldron_top(size=32) -> Canvas:
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            edge = min(x, y, size - 1 - x, size - 1 - y)
            c.set(x, y, shade("#3A3A42", 1.15 - 0.05 * edge) if edge < 4 else _iron(x, y, 7))
    return c


def cauldron_inner(size=32) -> Canvas:
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            c.set(x, y, mix(_iron(x, y, 3), "#101012", 0.4))
    return c


def cauldron_bottom(size=32) -> Canvas:
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            c.set(x, y, shade(_iron(x, y, 11), 0.8))
    return c


def effect_amplified_pain(size=18) -> Canvas:
    """A red jagged burst."""
    c = Canvas(size, size)
    pts = [(9 + (8 if i % 2 == 0 else 3.5) * math.cos(i * math.pi / 6), 9 + (8 if i % 2 == 0 else 3.5) * math.sin(i * math.pi / 6)) for i in range(12)]
    c.fill(c.poly(pts), "#D02030")
    c.fill(c.poly([(9 + 3 * math.cos(i * math.pi / 3), 9 + 3 * math.sin(i * math.pi / 3)) for i in range(6)]), "#FF8A70")
    c.outline(OUTLINE)
    return c


def effect_curse_return(size=18) -> Canvas:
    """A violet arrow that turns back on the one who sent it."""
    c = Canvas(size, size)
    for a in range(0, 181, 6):
        r = math.radians(a)
        c.fill(c.line((9 + 5 * math.cos(r), 8 - 5 * math.sin(r)), (9 + 5 * math.cos(r), 8 - 5 * math.sin(r)), 2), "#9A5AD0")
    for p in c.line((14, 8), (14, 14), 2): c.set(*p, "#9A5AD0")
    c.fill(c.poly([(3, 10), (7, 10), (5, 15)]), "#D0A0FF")   # the head, pointing back down
    c.outline(OUTLINE)
    return c


def effect_witch_ointment(size=18) -> Canvas:
    """A pale feather drifting down."""
    c = Canvas(size, size)
    for t in range(13):
        x, y = 4 + t * 0.75, 15 - t
        w = 2.5 * math.sin(t / 12 * math.pi)
        for d in range(-round(w), round(w) + 1):
            c.set(round(x + d), round(y + d * 0.3), mix("#F0F8F0", "#9AD0A0", abs(d) / 3))
    for p in c.line((3, 16), (13, 3)):
        c.set(*p, "#7A9A80")
    c.outline(OUTLINE)
    return c


ICONS = {"item/mandrake_root": mandrake_root, "item/belladonna": belladonna,
         "item/healing_medicine": healing_medicine, "item/anti_aging_medicine": anti_aging_medicine,
         "item/witch_ointment": witch_ointment, "item/broom": broom,
         "block/witch_cauldron_side": cauldron_side, "block/witch_cauldron_top": cauldron_top,
         "block/witch_cauldron_inner": cauldron_inner, "block/witch_cauldron_bottom": cauldron_bottom,
         "mob_effect/amplified_pain": effect_amplified_pain, "mob_effect/curse_return": effect_curse_return,
         "mob_effect/witch_ointment": effect_witch_ointment}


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
        sheet.save(HERE / "witchcraft_icons_preview.png")
    else:
        sys.exit(write())
