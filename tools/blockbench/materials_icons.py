#!/usr/bin/env python3
"""Textures for the Mystic Codes section's materials: cinnabar (item and ores), the flask of
mercury, the vial of blood, bone chalk, the Ether Clump fragment, the animal eyeball and the
dragon bone block. Painted in Blockbench and exported into the mod, like phase12_icons.py.

    python tools/blockbench/materials_icons.py            # paint in Blockbench, verify, export
    python tools/blockbench/materials_icons.py preview    # write materials_icons_preview.png only
    python tools/blockbench/materials_icons.py direct     # write the PNGs without Blockbench

Canon looks (TYPE-MOON wiki): mercury with "a mirror-like metal sheen" (Volumen Hydrargyrum),
Sisigou's chalk of bone dust and magi's blood. Cinnabar, the vial, the fragment (the wiki gives the
Ether Clump no look), the eyeball and the dragon's bone are gap-fills in the same style.
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402
from art import Canvas, mix, shade  # noqa: E402

HERE = Path(__file__).parent
OUTLINE = "#1A1014"
CINNABAR = ("#5E0C08", "#B8261A", "#F06048", "#E0402E", "#300604")
art.GEMS.setdefault("cinnabar", CINNABAR)


def _disc(c: Canvas, cx, cy, r, col_fn, alpha=255):
    for y in range(int(cy - r) - 1, int(cy + r) + 2):
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= r:
                c.set(x, y, col_fn(x + 0.5 - cx, y + 0.5 - cy, d / r), alpha)


def cinnabar(size=32) -> Canvas:
    """A lump of blood-red crystals in rhombic habit, lit from the upper left."""
    c = Canvas(size, size)
    crystals = [((9, 24), (6, 12), (13, 7), (16, 20)), ((14, 26), (13, 9), (20, 4), (22, 22)),
                ((19, 27), (21, 14), (27, 11), (26, 25)), ((5, 27), (4, 20), (10, 17), (12, 27))]
    for pts in crystals:
        a, b, top, d = pts
        for poly, t in (([a, b, top], 0.85), ([a, top, d], 0.45)):
            c.fill(c.poly(poly), art.gem_tone("cinnabar", t))
        for p in c.line(a, top):
            c.set(*p, art.gem_tone("cinnabar", 0.65))
    c.outline(CINNABAR[4])
    c.sparkle(19, 6, "#FFD0C0")
    return c


def _flask(c: Canvas, liquid_fn, fill_from=13):
    """A round-bellied glass flask with a cork; liquid_fn(x, y, d) colours the contents."""
    glass, cork = "#CFE4EA", "#8A6236"
    for y in range(3, 7):
        for x in range(13, 19):
            c.set(x, y, shade(cork, 1.0 - 0.08 * (x - 13)))
    for y in range(7, 13):
        for x in range(13, 19):
            c.set(x, y, glass, 110)
    _disc(c, 16, 20, 9, lambda dx, dy, d: glass, 110)
    for (x, y), _ in list(c.px.items()):
        if y >= fill_from and math.hypot(x + 0.5 - 16, y + 0.5 - 20) <= 8.2:
            c.set(x, y, liquid_fn(x, y, math.hypot(x + 0.5 - 16, y + 0.5 - 20) / 8.2))
    c.outline(OUTLINE)
    for i in range(4):
        c.set(11 + i // 2, 15 + i, "#FFFFFF", 200)


def mercury(size=32) -> Canvas:
    def liquid(x, y, d):
        band = (y - 13) / 15
        base = mix("#F4F6F8", "#5C6470", band)
        if (x + y) % 9 == 0: base = mix(base, "#FFFFFF", 0.5)
        return shade(base, 1.0 - 0.25 * d)
    c = Canvas(size, size)
    _flask(c, liquid)
    return c


def blood_vial(size=32) -> Canvas:
    """A slim corked vial of dark blood."""
    c = Canvas(size, size)
    glass, cork = "#CFE4EA", "#8A6236"
    for y in range(3, 7):
        for x in range(13, 19):
            c.set(x, y, shade(cork, 1.0 - 0.08 * (x - 13)))
    for y in range(7, 28):
        for x in range(12, 20):
            if y > 25 and abs(x - 15.5) > 3.5 - (y - 25): continue
            if y >= 11:
                t = (x - 12) / 8
                c.set(x, y, mix("#C21F35", "#4A0610", t) if y > 11 else "#E04050")
            else:
                c.set(x, y, glass, 110)
    c.outline(OUTLINE)
    for y in range(12, 24):
        c.set(13, y, "#FF8A96", 170)
    return c


def bone_chalk(size=32) -> Canvas:
    """A stick of pale bone-dust chalk, rust-flecked with blood, ."""
    c = Canvas(size, size)
    a, b = (6, 26), (24, 8)
    body = c.line(a, b, width=6)
    rnd = random.Random(7)
    for (x, y) in body:
        u = ((x - a[0]) - (y - a[1])) / 36
        col = mix("#EDE4D2", "#C9BBA0", max(0, min(1, (x + y - 30) / 10 + 0.5)))
        if rnd.random() < 0.16: col = mix(col, "#8A2A24", 0.6)
        c.set(x, y, col)
    c.outline(OUTLINE)
    return c


def ether_clump_fragment(size=32) -> Canvas:
    """A shard of pale, shifting light: white at the core, violet and cyan at its edges."""
    c = Canvas(size, size)
    pts = [(16, 2), (24, 12), (21, 29), (10, 26), (7, 11)]
    poly = c.poly(pts)
    for (x, y) in poly:
        d = math.hypot(x - 16, y - 15) / 13
        hue = mix("#9C7CFF", "#6FE8F0", (x + y) / 60)
        c.set(x, y, mix("#FFFFFF", hue, min(1, d * 1.3)))
    for p in c.line((16, 2), (16, 22)) | c.line((7, 11), (16, 22)) | c.line((24, 12), (16, 22)):
        if p in poly: c.set(*p, "#E8E0FF")
    c.outline("#3A2A70")
    c.sparkle(25, 4, arm=2)
    c.sparkle(6, 24)
    return c


def animal_eyeball(size=32) -> Canvas:
    c = Canvas(size, size)

    def col(dx, dy, d):
        if math.hypot(dx - 2, dy + 1) < 2.2: return "#0C0808"
        if math.hypot(dx - 2, dy + 1) < 5: return mix("#C08A2A", "#5A3A10", math.hypot(dx - 2, dy + 1) / 5)
        return shade("#F2ECE2", 1.0 - 0.3 * d)
    _disc(c, 16, 17, 11, col)
    rnd = random.Random(3)
    for _ in range(5):
        ang = rnd.uniform(0, 2 * math.pi)
        x0, y0 = 16 + 10.5 * math.cos(ang), 17 + 10.5 * math.sin(ang)
        for p in c.line((x0, y0), (16 + 6 * math.cos(ang + 0.4), 17 + 6 * math.sin(ang + 0.4))):
            if c.get(*p) and c.get(*p)[0] not in ("#0C0808",): c.set(*p, "#B0303A")
    c.outline(OUTLINE)
    c.set(19, 14, "#FFFFFF")
    return c


def dragon_bone_side(size=32) -> Canvas:
    """Aged ivory with long grain, ochre stains and hairline cracks."""
    c = Canvas(size, size)
    rnd = random.Random(11)
    for y in range(size):
        for x in range(size):
            g = 0.5 + 0.5 * math.sin(x * 1.3 + math.sin(y * 0.4) * 1.5)
            col = mix("#D8CDB0", "#EFE7D0", g)
            stain = 0.5 + 0.5 * math.sin(x * 0.35 + y * 0.21) * math.cos(y * 0.17)
            col = mix(col, "#B8955A", max(0, stain - 0.55))
            if rnd.random() < 0.04: col = shade(col, 0.88)
            c.set(x, y, col)
    for x0 in (7, 22):
        x = x0
        for y in range(size):
            x += rnd.choice((-1, 0, 0, 1))
            if rnd.random() < 0.8: c.set(x % size, y, "#8E7A58")
    return c


def dragon_bone_top(size=32) -> Canvas:
    """The cut end: a dense ivory rim around porous marrow."""
    c = Canvas(size, size)
    rnd = random.Random(5)
    for y in range(size):
        for x in range(size):
            d = math.hypot(x + 0.5 - 16, y + 0.5 - 16)
            if d < 9:
                col = mix("#9E8458", "#C8B080", rnd.random())
                if rnd.random() < 0.25: col = "#6E5838"
            elif d < 11:
                col = "#C9BC98"
            else:
                col = mix("#E8DFC6", "#D4C8A8", 0.5 + 0.5 * math.sin(d * 1.7))
            c.set(x, y, col)
    return c


def dragon_bone_bricks(size=32) -> Canvas:
    """Dragon bone cut into ashlar: aged ivory blocks with dark mortar [gap-fill]."""
    c = dragon_bone_side(size)
    for y in range(size):
        for x in range(size):
            row = y // 8
            off = 8 if row % 2 else 0
            if y % 8 == 7 or (x + off) % 16 == 15:
                c.set(x, y, "#6E5E44")
            elif y % 8 == 0 or (x + off) % 16 == 0:
                col, _ = c.get(x, y)
                c.set(x, y, shade(col, 1.08))
    return c


def jewel_pendulum(size=32) -> Canvas:
    """The pendulum's atlas: dark wood, brass, the ruby bob and its inked string [gap-fill]."""
    c = Canvas(size, size)
    h = size // 2
    for y in range(h):
        for x in range(h):
            c.set(x, y, mix("#3A2418", "#5A3A26", 0.5 + 0.5 * math.sin(x * 1.9 + y * 0.3)))
            c.set(x + h, y, mix("#8A6A1E", "#F0D070", (h - y + x) / (2 * h)))
            c.set(x, y + h, art.gem_tone("ruby", 1 - (x + y) / (2 * h)))
            c.set(x + h, y + h, "#141018" if (x + y) % 5 else "#2A2440")
    c.sparkle(3, h + 3)
    return c

# ---- Tohsaka Mystic Codes (step 3). The wiki gives no jewel colours; red follows the anime [gap-fill]. ----

def _jewel(c: Canvas, cx, cy, r, name="ruby", dull=False):
    def col(dx, dy, d):
        t = max(0.0, 1 - d) * 0.6 + (0.4 if dx + dy < 0 else 0.1)
        tone = art.gem_tone(name, min(1, t))
        return shade(tone, 0.6) if dull else tone
    _disc(c, cx, cy, r, col)
    if not dull:
        c.set(int(cx - r / 2), int(cy - r / 2), "#FFFFFF")


def tokiomi_staff(size=32) -> Canvas:
    """A dark walking staff with gold fittings and a large jewel set at its head."""
    c = Canvas(size, size)
    for p in c.line((5, 28), (21, 12), width=3):
        c.set(*p, mix("#2A1A12", "#5A3A26", ((p[0] - p[1]) % 5) / 5))
    for p in c.line((4, 29), (6, 27), width=3) | c.line((20, 13), (23, 10), width=4):
        c.set(*p, "#D8A838")
    _jewel(c, 24.5, 7.5, 5)
    c.outline(OUTLINE)
    c.sparkle(28, 3)
    return c


def kirei_azoth_sword(size=32) -> Canvas:
    """A short ceremonial blade with a jewel in its hilt, after the Azoth Dagger."""
    c = Canvas(size, size)
    blade = c.poly([(13, 19), (27, 3), (29, 5), (15, 21)])
    for (x, y) in blade:
        c.set(x, y, mix("#F4F6F8", "#8A92A0", ((x + y) % 7) / 7))
    for p in c.line((9, 15), (19, 25), width=2):
        c.set(*p, "#D8A838")
    for p in c.line((5, 27), (12, 20), width=3):
        c.set(*p, "#3A2418")
    _jewel(c, 14, 20, 2.6)
    _jewel(c, 4.5, 27.5, 2.2)
    c.outline(OUTLINE)
    return c


def _pendant(c: Canvas, dull: bool):
    gold = "#C8A040" if not dull else "#8A7440"
    for t in range(0, 40):   # the chain: an arc over the top, closing down to the bail
        a = math.pi * t / 39
        c.set(16 - 9 * math.cos(a), 7 - 5 * math.sin(a), gold)
    for p in c.line((7, 7), (16, 16)) | c.line((25, 7), (16, 16)):
        c.set(*p, gold)
    pts = [(16, 16), (21, 22), (16, 30), (11, 22)]
    for (x, y) in c.poly(pts):
        t = 1 - ((x - 11) + (y - 16)) / 24
        tone = art.gem_tone("ruby", max(0, min(1, t + 0.2)))
        c.set(x, y, shade(tone, 0.55) if dull else tone)
    c.outline(OUTLINE)
    if not dull:
        c.set(14, 20, "#FFFFFF")
        c.sparkle(24, 18)


def rins_pendant(size=32) -> Canvas:
    c = Canvas(size, size)
    _pendant(c, False)
    return c


def spent_pendant(size=32) -> Canvas:
    c = Canvas(size, size)
    _pendant(c, True)
    return c

# ---- Kiritsugu's Thompson Contender (step 4): wiki, a break-open single-shot pistol, long barrel,
# walnut grip and forearm "reminiscent of a dagger in its scabbard". ----

def thompson_contender(size=32) -> Canvas:
    c = Canvas(size, size)
    for x in range(4, 29):          # the 14-inch barrel, blued steel
        for y in range(9, 12):
            c.set(x, y, mix("#2A2E36", "#6A7080", (11 - y) / 3))
    for x in range(10, 22):         # walnut forearm under the barrel
        for y in range(12, 14):
            c.set(x, y, mix("#4A2A16", "#7A4A28", (x % 4) / 4))
    for x in range(3, 9):           # the frame
        for y in range(9, 15):
            c.set(x, y, "#3A3E46")
    grip = c.poly([(3, 14), (8, 14), (6, 27), (1, 27)])
    for (x, y) in grip:
        c.set(x, y, mix("#5A3218", "#8A5230", ((x + y) % 5) / 5))
    for p in c.line((7, 15), (9, 18)) | c.line((9, 18), (7, 18)):
        c.set(*p, "#2A2E36")       # trigger guard
    c.set(4, 8, "#2A2E36")          # hammer
    c.outline(OUTLINE)
    c.set(26, 9, "#A8B0C0")
    return c


def _cartridge(c: Canvas, x0, case="#C89A40", tip="#B07040", dark=False):
    for y in range(8, 28):
        for x in range(x0, x0 + 5):
            if y < 13:
                w = (y - 7) / 6
                if abs(x - (x0 + 2)) > 2.4 * w: continue
                col = tip
            else:
                col = case
            c.set(x, y, shade(col, 0.6 + 0.5 * (1 - abs(x - x0 - 1) / 4)) if not dark else shade(col, 0.5 + 0.3 * (1 - abs(x - x0 - 1) / 4)))
    for x in range(x0, x0 + 5):
        c.set(x, 26, shade(case, 0.7))


def contender_round(size=32) -> Canvas:
    c = Canvas(size, size)
    _cartridge(c, 9)
    _cartridge(c, 17)
    c.outline(OUTLINE)
    return c


def origin_bullet(size=32) -> Canvas:
    """A cartridge whose bullet is pale bone, a hairline of red where it was sealed."""
    c = Canvas(size, size)
    _cartridge(c, 13, case="#B8A070", tip="#E8E0CC")
    c.set(15, 13, "#C21F35"); c.set(14, 13, "#C21F35"); c.set(16, 13, "#C21F35")
    c.outline(OUTLINE)
    c.sparkle(22, 7, "#E8E0CC")
    return c

# ---- Church and Association codes (step 5) ----

def _cloth(c: Canvas, base, dark, light):
    """A folded length of cloth, draped in a loose S [shroud looks: red, from the wiki's images]."""
    rnd = random.Random(9)
    for y in range(4, 29):
        sway = 3 * math.sin(y / 5)
        x0, x1 = int(9 + sway), int(23 + sway * 0.6)
        for x in range(x0, x1):
            fold = 0.5 + 0.5 * math.sin((x - x0) * 0.9 + y * 0.15)
            c.set(x, y, mix(dark, light, fold))
    for x in range(8, 25):
        if rnd.random() < 0.5: c.set(x, 29, dark)
    c.outline(OUTLINE)


def shroud_of_magdalene(size=32) -> Canvas:
    c = Canvas(size, size)
    _cloth(c, "#B0142A", "#6A0816", "#E2364C")
    return c


def shroud_of_martin(size=32) -> Canvas:
    """Martin's red wrapping, here rolled as a bandage."""
    c = Canvas(size, size)
    _cloth(c, "#9A1C24", "#5A0C12", "#C8404A")
    for y in range(6, 28, 4):
        for x in range(9, 25):
            if c.get(x, y) and c.get(x, y)[0] != OUTLINE: c.set(x, y, "#4A0A10")
    return c


def _lead_ball(c: Canvas, cx, cy, r, glow=False):
    def col(dx, dy, d):
        t = max(0.0, 1 - math.hypot(dx + r * 0.35, dy + r * 0.35) / (r * 1.6))
        return mix("#4A4C52", "#C8CAD0", t)
    _disc(c, cx, cy, r, col)


def fragarach(size=32) -> Canvas:
    """The grey lead ball, a spark of the blade it becomes at its rim [wiki: shot-put sized, grey]."""
    c = Canvas(size, size)
    _lead_ball(c, 16, 17, 10)
    c.outline(OUTLINE)
    c.sparkle(24, 7, "#F4E9A0", arm=2)
    return c


def unworked_fragarach(size=32) -> Canvas:
    c = Canvas(size, size)
    _lead_ball(c, 16, 17, 10)
    rnd = random.Random(4)
    for _ in range(14):
        x, y = 16 + rnd.randint(-7, 5), 17 + rnd.randint(-2, 8)
        if c.get(x, y): c.set(x, y, "#7A1420")
    c.outline(OUTLINE)
    return c


def gemini(size=32) -> Canvas:
    """A battered suitcase, opened on old machinery and two glass tubes of blood [wiki: old machinery in a suitcase]."""
    c = Canvas(size, size)
    for y in range(8, 28):
        for x in range(3, 29):
            c.set(x, y, mix("#3A2416", "#6A4426", (y - 8) / 20 * 0.6 + 0.2))
    for y in range(11, 25):
        for x in range(6, 26):
            c.set(x, y, mix("#5A5C62", "#9A9CA6", ((x * 3 + y) % 7) / 7))
    for tx in (10, 20):
        for y in range(12, 24):
            c.set(tx, y, "#C8E4EA"); c.set(tx + 1, y, "#C8E4EA")
            if y > 16: c.set(tx, y, "#B0142A"); c.set(tx + 1, y, "#8A0E1E")
    for p in c.line((14, 14), (17, 21), width=2):
        c.set(*p, "#C8A040")
    for x in range(12, 20):
        c.set(x, 6, "#2A1A10"); c.set(x, 7, "#2A1A10")
    c.outline(OUTLINE)
    return c


def energy_reactor(size=32) -> Canvas:
    """The reactor's atlas: brass, glass, the Ether Clump's light, dark iron [gap-fill: canon gives no look]."""
    c = Canvas(size, size)
    h = size // 2
    for y in range(h):
        for x in range(h):
            c.set(x, y, mix("#8A6A1E", "#E8C860", (h - y + x) / (2 * h)))
            c.set(x + h, y, "#D8F0FF", 90 if (x + y) % 6 else 170)
            d = math.hypot(x - 7.5, y - 7.5) / 8
            c.set(x, y + h, mix("#FFFFFF", mix("#9C7CFF", "#6FE8F0", (x + y) / 30), min(1, d * 1.4)))
            c.set(x + h, y + h, mix("#22242A", "#3A3E46", (x % 3) / 3))
    return c

# ---- Case Files and Apocrypha codes (step 6) ----

def add_cage(size=32) -> Canvas:
    """Add: a cube in a bird cage [wiki: a cube kept in a bird cage]."""
    c = Canvas(size, size)
    for y in range(12, 22):
        for x in range(12, 21):
            c.set(x, y, mix("#3A4A6A", "#8AA0C8", ((x - 12) + (21 - y)) / 18))
    c.set(15, 15, "#E8F0FF"); c.set(16, 16, "#E8F0FF")
    for x in range(7, 26, 3):
        for y in range(9, 27):
            c.set(x, y, "#C8A040")
    for t in range(0, 30):
        a = math.pi * t / 29
        c.set(16 - 9 * math.cos(a), 9 - 5 * math.sin(a), "#C8A040")
    for x in range(6, 27):
        c.set(x, 27, "#8A6A20"); c.set(x, 9, "#C8A040")
    c.set(16, 2, "#C8A040"); c.set(16, 3, "#C8A040")
    c.outline(OUTLINE)
    return c


def primeval_battery(size=32) -> Canvas:
    """A clay jar with a copper sleeve and an iron rod, after the Baghdad Battery."""
    c = Canvas(size, size)
    for y in range(9, 29):
        w = 7 - abs(y - 20) * 0.25
        for x in range(int(16 - w), int(16 + w)):
            c.set(x, y, mix("#8A5A3A", "#C88A5A", (x - 16 + w) / (2 * w)))
    for y in range(13, 24):
        for x in (10, 11, 20, 21):
            c.set(x, y, "#D8884A")
    for y in range(3, 10):
        c.set(16, y, "#8A92A0"); c.set(15, y, "#5A6270")
    c.outline(OUTLINE)
    for p in c.line((20, 3), (24, 7)) | c.line((24, 7), (22, 8)) | c.line((22, 8), (27, 12)):
        c.set(*p, "#EAF4FF")
    return c


def _cigar(band):
    c = Canvas(32, 32)
    for p in c.line((5, 25), (25, 7), width=4):
        c.set(*p, mix("#5A3418", "#8A5A30", ((p[0] + p[1]) % 4) / 4))
    for p in c.line((13, 18), (16, 15), width=4):
        c.set(*p, band)
    for p in c.line((24, 8), (26, 6), width=4):
        c.set(*p, "#C8C4BC")
    c.outline(OUTLINE)
    c.set(27, 4, "#C8C4BC", 160); c.set(28, 2, "#C8C4BC", 110)
    return c


def cigar_defence(size=32) -> Canvas: return _cigar("#8A92A0")
def cigar_field(size=32) -> Canvas: return _cigar("#9C7CFF")
def cigar_calm(size=32) -> Canvas: return _cigar("#4A9A6A")
def cigar_circuits(size=32) -> Canvas: return _cigar("#E8C040")


def tuning_set(size=32) -> Canvas:
    """A tuning fork beside a little bottle of medicine [wiki: the fork and the medicine]."""
    c = Canvas(size, size)
    for p in c.line((8, 27), (8, 16), width=2) | c.line((5, 16), (5, 5), width=2) | c.line((11, 16), (11, 5), width=2) | c.line((5, 16), (11, 16), width=2):
        c.set(*p, "#C8CCD4")
    for y in range(14, 28):
        for x in range(17, 26):
            c.set(x, y, "#CFE4EA", 120 if y < 18 else 255)
            if y >= 18: c.set(x, y, mix("#3A8A6A", "#1A5A3A", (x - 17) / 9))
    for y in range(11, 14):
        for x in range(19, 24): c.set(x, y, "#8A6236")
    c.outline(OUTLINE)
    return c


def _arms(c: Canvas, bright: bool):
    """Four jointed arms fanning out from a back plate [wiki: four spider-like arms]."""
    metal = ("#B08A4A", "#E8C878") if bright else ("#7A6A4A", "#A8987A")
    for y in range(12, 21):
        for x in range(12, 21): c.set(x, y, mix(metal[0], metal[1], (x - 12) / 9))
    for (a, b, d) in [((13, 13), (6, 6), (3, 12)), ((19, 13), (26, 6), (29, 12)), ((13, 19), (6, 24), (4, 29)), ((19, 19), (26, 24), (28, 29))]:
        for p in c.line(a, b, width=2) | c.line(b, d, width=2):
            c.set(*p, metal[1])
    c.outline(OUTLINE)


def bronze_link(size=32) -> Canvas:
    c = Canvas(size, size)
    _arms(c, True)
    c.set(16, 16, "#9CE8FF"); c.sparkle(16, 16, "#9CE8FF")
    return c


def unbound_bronze_link(size=32) -> Canvas:
    c = Canvas(size, size)
    _arms(c, False)
    return c


def sisigou_shotgun(size=32) -> Canvas:
    """A sawed-off side-by-side: two short barrels and a cut-down stock."""
    c = Canvas(size, size)
    for x in range(12, 29):
        for y in range(10, 12): c.set(x, y, mix("#2A2E36", "#6A7080", (11 - y)))
        for y in range(12, 14): c.set(x, y, mix("#3A3E46", "#7A808A", (13 - y)))
    stock = c.poly([(4, 11), (13, 10), (13, 15), (8, 18), (3, 20)])
    for (x, y) in stock: c.set(x, y, mix("#4A2A16", "#7A4A28", ((x + y) % 5) / 5))
    for p in c.line((12, 15), (14, 17)): c.set(*p, "#2A2E36")
    c.outline(OUTLINE)
    return c


def finger_shell(size=32) -> Canvas:
    """A red shotgun shell, its brass head, a finger's pale tip showing at the crimp."""
    c = Canvas(size, size)
    for y in range(6, 27):
        for x in range(12, 20):
            c.set(x, y, "#C8A040" if y > 21 else mix("#8A1A1A", "#C83A3A", (x - 12) / 8))
    for x in range(13, 19): c.set(x, 5, "#E8D0B8"); c.set(x, 6, "#D8B8A0")
    c.outline(OUTLINE)
    return c


def magus_finger(size=32) -> Canvas:
    c = Canvas(size, size)
    for p in c.line((8, 24), (22, 10), width=5):
        c.set(*p, mix("#C8A890", "#E8D0B8", ((p[0] - p[1]) % 6) / 6))
    for p in c.line((20, 12), (23, 9), width=3):
        c.set(*p, "#F0E0D0")
    for p in c.line((14, 18), (16, 16), width=5):
        c.set(*p, "#A88870")
    for p in c.line((7, 25), (8, 24), width=5):
        c.set(*p, "#8A1A1A")
    c.outline(OUTLINE)
    return c


def magus_heart(size=32) -> Canvas:
    """A dark-red, shrivelled heart [wiki: a dark-red shrivelled mass]."""
    c = Canvas(size, size)
    _disc(c, 12, 14, 7, lambda dx, dy, d: mix("#5A0A12", "#9A1A24", 1 - d))
    _disc(c, 20, 14, 7, lambda dx, dy, d: mix("#5A0A12", "#9A1A24", 1 - d))
    for (x, y) in c.poly([(5, 16), (27, 16), (16, 29)]):
        c.set(x, y, mix("#4A0810", "#8A1620", 1 - (y - 16) / 13))
    for x in range(14, 19): c.set(x, 6, "#7A3A3A"); c.set(x, 7, "#7A3A3A")
    for p in c.line((10, 13), (14, 20)) | c.line((20, 11), (18, 19)):
        c.set(*p, "#3A060C")
    c.outline(OUTLINE)
    return c


def teeth_and_nails(size=32) -> Canvas:
    c = Canvas(size, size)
    rnd = random.Random(12)
    for i in range(7):
        x, y = 6 + rnd.randint(0, 18), 8 + rnd.randint(0, 16)
        if i % 2:
            for dy in range(4):
                for dx in range(3): c.set(x + dx, y + dy, "#F0EADC" if dy < 3 else "#C8B8A0")
        else:
            for dx in range(4): c.set(x + dx, y, "#E8C8B8"); c.set(x + dx, y + 1, "#D0A898")
    c.outline(OUTLINE)
    return c


def heart_grenade(size=32) -> Canvas:
    c = magus_heart(size)
    for x in range(14, 19):
        for y in range(2, 6): c.set(x, y, "#5A5C62")
    c.set(16, 1, "#C83A3A")
    return c


def eyeball_grenade(size=32) -> Canvas:
    c = animal_eyeball(size)
    for x in range(14, 19):
        for y in range(3, 6): c.set(x, y, "#5A5C62")
    c.set(16, 2, "#C83A3A")
    return c


def istari_dog(size=32) -> Canvas:
    """A metal dog seen side-on [wiki: a metallic, dog-shaped robot; no more is said]."""
    c = Canvas(size, size)
    steel = lambda x, y: mix("#5A6270", "#B8C0CC", ((x * 2 + y) % 9) / 9)
    for (x, y) in c.poly([(6, 12), (22, 12), (22, 19), (6, 19)]): c.set(x, y, steel(x, y))
    for (x, y) in c.poly([(20, 7), (28, 8), (29, 12), (22, 14)]): c.set(x, y, steel(x, y))
    for lx in (7, 10, 18, 21):
        for y in range(19, 27): c.set(lx, y, "#6A7280"); c.set(lx + 1, y, "#8A92A0")
    for p in c.line((6, 13), (2, 8), width=2): c.set(*p, "#8A92A0")
    c.set(21, 6, "#6A7280"); c.set(22, 5, "#6A7280")
    c.set(26, 9, "#9CE8FF")
    c.outline(OUTLINE)
    return c


def cinnabar_ore(deepslate=False) -> Canvas:
    from bb_client import vanilla_texture
    import io
    base = Image.open(io.BytesIO(vanilla_texture("deepslate" if deepslate else "stone")))
    return art.ore(base, "cinnabar", 2 if deepslate else 1)


ICONS = {
    "item/cinnabar": cinnabar,
    "item/mercury": mercury,
    "item/blood_vial": blood_vial,
    "item/bone_chalk": bone_chalk,
    "item/ether_clump_fragment": ether_clump_fragment,
    "item/animal_eyeball": animal_eyeball,
    "item/tokiomi_staff": tokiomi_staff,
    "item/kirei_azoth_sword": kirei_azoth_sword,
    "item/rins_pendant": rins_pendant,
    "item/spent_pendant": spent_pendant,
    "item/thompson_contender": thompson_contender,
    "item/contender_round": contender_round,
    "item/origin_bullet": origin_bullet,
    "item/shroud_of_magdalene": shroud_of_magdalene,
    "item/shroud_of_martin": shroud_of_martin,
    "item/fragarach": fragarach,
    "item/unworked_fragarach": unworked_fragarach,
    "item/gemini": gemini,
    "block/energy_reactor": energy_reactor,
    "item/add": add_cage,
    "item/primeval_battery": primeval_battery,
    "item/cigar_defence": cigar_defence,
    "item/cigar_field": cigar_field,
    "item/cigar_calm": cigar_calm,
    "item/cigar_circuits": cigar_circuits,
    "item/tuning_set": tuning_set,
    "item/bronze_link": bronze_link,
    "item/unbound_bronze_link": unbound_bronze_link,
    "item/sisigou_shotgun": sisigou_shotgun,
    "item/finger_shell": finger_shell,
    "item/magus_finger": magus_finger,
    "item/magus_heart": magus_heart,
    "item/teeth_and_nails": teeth_and_nails,
    "item/heart_grenade": heart_grenade,
    "item/eyeball_grenade": eyeball_grenade,
    "item/istari_dog": istari_dog,
    "block/dragon_bone_side": dragon_bone_side,
    "block/dragon_bone_top": dragon_bone_top,
    "block/dragon_bone_bricks": dragon_bone_bricks,
    "block/jewel_pendulum": jewel_pendulum,
    "block/cinnabar_ore": lambda: cinnabar_ore(False),
    "block/deepslate_cinnabar_ore": lambda: cinnabar_ore(True),
}


def to_image(c: Canvas, scale=1) -> Image.Image:
    im = Image.new("RGBA", (c.w, c.h), (0, 0, 0, 0))
    for (x, y), (col, a) in c.px.items():
        im.putpixel((x, y), (*art.rgb(col), a))
    return im.resize((c.w * scale, c.h * scale), Image.NEAREST) if scale > 1 else im


def preview(path: Path):
    sheet = Image.new("RGBA", (len(ICONS) * 200, 200), (70, 74, 84, 255))
    for i, fn in enumerate(ICONS.values()):
        c = fn()
        im = to_image(c, max(1, 192 // max(c.w, c.h)))
        sheet.alpha_composite(im, (i * 200 + (200 - im.width) // 2, (200 - im.height) // 2))
    sheet.save(path)
    print("wrote", path)


def direct() -> int:
    import build_assets as ba
    for path, fn in ICONS.items():
        out = ba.ASSETS / "textures" / f"{path}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        to_image(fn()).save(out)
        print("  wrote", path)
    return 0


def build() -> int:
    import build_assets as ba
    from bb_client import Blockbench, export_png
    bb = Blockbench()
    failures = 0
    project = bb.call("create_project", name="textures_materials", format="java_block")
    uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
    for path, fn in ICONS.items():
        c = fn()
        name = path.replace("/", "__")
        ba.paint_canvas(bb, name, c)
        png = export_png(bb, name)
        bad = ba.verify(png, c)
        out = ba.ASSETS / "textures" / f"{path}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(png)
        failures += bad > 0
        print(f"  {path:32s} {c.w}x{c.h} {'ok' if not bad else f'{bad} px differ'}")
    (HERE / "textures_materials.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    return failures


if __name__ == "__main__":
    if sys.argv[1:] == ["preview"]:
        preview(HERE / "materials_icons_preview.png")
    elif sys.argv[1:] == ["direct"]:
        sys.exit(direct())
    else:
        sys.exit(1 if build() else 0)
