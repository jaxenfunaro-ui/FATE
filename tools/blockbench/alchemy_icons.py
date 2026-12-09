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


def _puppet(c: Canvas, eye: str | None) -> None:
    """A jointed wooden doll: ball joints, a blank face; an eye automaton has one glowing eye."""
    wood, dark, joint = "#C8A882", "#8A6A48", "#6A4E34"
    def blob(cx, cy, rx, ry, col):
        for y in range(32):
            for x in range(32):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1:
                    c.set(x, y, shade(col, 1.08 - 0.25 * (x - cx + rx) / (2 * rx)))
    blob(16, 6, 4, 4.5, wood)                   # head
    blob(16, 15, 4.5, 5, wood)                  # chest
    blob(16, 22, 3.5, 2.5, dark)                # hips
    for sx in (-1, 1):
        for i in range(8):                      # arms
            c.set(16 + sx * (6 + i // 4), 12 + i, wood); c.set(16 + sx * (7 + i // 4), 12 + i, dark)
        for i in range(7):                      # legs
            c.set(16 + sx * 2, 25 + i, wood); c.set(16 + sx * 3, 25 + i, dark)
        c.set(16 + sx * 6, 12, joint); c.set(16 + sx * 2, 25, joint)
    c.set(16, 11, joint)
    if eye:
        c.set(14, 6, eye); c.set(15, 6, mix(eye, "#FFFFFF", 0.5))
    else:
        c.set(14, 6, dark); c.set(18, 6, dark)


def combat_puppet(size=32) -> Canvas:
    c = Canvas(size, size)
    _puppet(c, None)
    return c


def eye_automaton(size=32) -> Canvas:
    c = Canvas(size, size)
    _puppet(c, "#3A8CE8")
    return c


def brass_bird(size=32) -> Canvas:
    """Touko's mechanical bird: brass plates, rivets, ruby eyes."""
    c = Canvas(size, size)
    brass, dark = "#C8A040", "#7A5A20"
    for y in range(32):
        for x in range(32):
            body = ((x - 15) / 8) ** 2 + ((y - 17) / 5.5) ** 2 <= 1
            head = ((x - 23) / 3.6) ** 2 + ((y - 11) / 3.6) ** 2 <= 1
            wing = 8 <= x <= 18 and 9 + (x - 8) // 3 <= y <= 15 and y >= 20 - x
            tail = 3 <= x <= 8 and abs(y - 17 + (8 - x) // 2) <= 1
            if body or head or tail: c.set(x, y, shade(brass, 1.15 - 0.3 * y / 32))
            if wing: c.set(x, y, shade(dark if (x + y) % 3 == 0 else brass, 0.95))
    for x in (26, 27): c.set(x, 11, "#9A7A30")           # beak
    c.set(28, 11, "#5A4018")
    c.set(23, 10, "#E0304A"); c.set(24, 10, "#FF8090")   # ruby eye
    for rx, ry in ((12, 18), (16, 19), (20, 17)): c.set(rx, ry, "#F0D890")
    for lx in (14, 17):
        for ly in range(22, 27): c.set(lx, ly, dark)
    return c


def doll_bench_top(size=32) -> Canvas:
    """Oak top with a jointed limb, a carving knife and spools of string laid out."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            c.set(x, y, shade("#A07850", 1.0 - 0.08 * ((y // 4) % 2) + 0.04 * math.sin(x * 0.9 + y)))
            if x in (0, size - 1) or y in (0, size - 1): c.set(x, y, "#5A3E22")
    for i in range(12):                          # a wooden arm, jointed
        c.set(5 + i, 8 + i // 3, "#E0C8A0"); c.set(5 + i, 9 + i // 3, "#B89870")
    c.set(11, 10, "#6A4E34")
    for i in range(9): c.set(20 + i // 3, 20 + i, "#C0C4CC")   # knife
    for sx, sy in ((7, 22), (12, 24)):          # spools
        for dx in range(-1, 2):
            for dy in range(-1, 2): c.set(sx + dx, sy + dy, "#E8E4DA")
    return c


def doll_bench_side(size=32) -> Canvas:
    """Plank sides with a drawer of doll parts."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            col = shade("#8A6440", 1.0 - 0.1 * ((y // 8) % 2))
            if y % 8 == 0: col = "#5A3E22"
            if 8 <= x <= 23 and 9 <= y <= 18: col = "#6A4A2C"
            c.set(x, y, col)
    for x in range(14, 18): c.set(x, 13, "#D8B04A")
    return c


def projection_machine(size=32) -> Canvas:
    """Touko's Orange Bag: an orange suitcase with a projector's lens in its side."""
    c = Canvas(size, size)
    for y in range(9, 28):
        for x in range(3, 29):
            col = shade("#E8782A", 1.1 - 0.35 * (y - 9) / 19)
            if x in (3, 28) or y in (9, 27): col = "#8A3E12"
            if y == 17: col = "#B85A1E"
            c.set(x, y, col)
    for x in range(12, 20):                     # handle
        c.set(x, 5, "#5A3A20"); c.set(x, 6, "#7A5030")
    for y in (6, 7, 8): c.set(12, y, "#5A3A20"); c.set(19, y, "#5A3A20")
    for x, y in ((6, 9), (25, 9), (6, 27), (25, 27)): c.set(x, y, "#D8B04A")   # brass corners
    for dy in range(-3, 4):                     # the projector's lens
        for dx in range(-3, 4):
            r = math.hypot(dx, dy)
            if r <= 3.2: c.set(21 + dx, 22 + dy, "#2A2A34" if r > 2.2 else mix("#9CE8FF", "#FFFFFF", 0.4 if (dx, dy) == (-1, -1) else 0))
    c.set(16, 13, "#D8B04A"); c.set(16, 14, "#D8B04A")   # clasp
    return c


def puppet_body(size=32) -> Canvas:
    """A puppet body's pale skin, faint seams at the joints."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            col = shade("#F0DCCC", 1.0 - 0.06 * math.sin(x * 0.5) - 0.05 * (y / size))
            if y in (10, 22) or x in (8, 24): col = mix(col, "#B89880", 0.5)
            c.set(x, y, col)
    return c


def puppet_body_hair(size=32) -> Canvas:
    """Dark red-brown hair, as Touko's."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            c.set(x, y, shade("#5A2A1E", 1.0 + 0.15 * math.sin(x * 1.3 + y * 0.2)))
    return c


ICONS = {
    "item/spirits": spirits,
    "block/homunculus_tank_glass": homunculus_tank_glass,
    "block/homunculus_tank_metal": homunculus_tank_metal,
    "item/combat_puppet": combat_puppet,
    "item/eye_automaton": eye_automaton,
    "item/brass_bird": brass_bird,
    "block/doll_bench_top": doll_bench_top,
    "block/doll_bench_side": doll_bench_side,
    "item/projection_machine": projection_machine,
    "block/puppet_body": puppet_body,
    "block/puppet_body_hair": puppet_body_hair,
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
