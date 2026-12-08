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


def cu_earring() -> Canvas:
    """A jewel crafted into an earring, engraved with Cu Chulainn's rune (wiki "Servant": catalysts). The
    jewel's shape and the rune drawn are gap-fills: an oval red jewel under a gold loop, Ansuz cut in it."""
    c = Canvas(32, 32)
    for (x, y) in c.mask(lambda d: d.ellipse([12, 3, 19, 10], outline=1, width=2)):
        c.set(x, y, mix("#FFE28A", "#B8862C", y / 10))   # the gold loop
    for (x, y) in c.poly([(15, 10), (17, 10), (17, 13), (15, 13)]):
        c.set(x, y, "#C89A3A")
    for (x, y) in c.mask(lambda d: d.ellipse([9, 12, 23, 29], fill=1)):
        c.set(x, y, mix("#FF5A6A", "#7A0A1A", ((x - 9) + (y - 12)) / 30))   # the jewel
    for (x, y) in c.line((15, 15), (15, 26)) | c.line((15, 17), (19, 20)) | c.line((15, 21), (19, 24)):
        c.set(x, y, "#F2E6B0")   # Ansuz
    c.sparkle(12, 15, "#FFFFFF")
    c.outline("#1A1014")
    return c


def heracles_slab() -> Canvas:
    """The axe-sword: "a slab of rock from a temple of Heracles". Its shape is a gap-fill: a rough
    broken stone, broad at the head like an axe, tapering to a grip."""
    c = Canvas(32, 32)
    pts = [(6, 4), (20, 3), (27, 9), (25, 15), (18, 17), (14, 28), (10, 28), (11, 16), (5, 12)]
    rnd = __import__("random").Random(3)
    for (x, y) in c.poly(pts):
        t = (x + y) / 50
        col = mix("#C8B898", "#6A5E4A", t)
        if rnd.random() < 0.18:
            col = mix(col, "#4A4234", 0.4)
        c.set(x, y, col)
    for (x, y) in c.line((9, 7), (22, 12)) | c.line((13, 18), (12, 26)):
        c.set(x, y, "#5A4E3C")   # cracks
    c.outline("#1A1014")
    return c


def _blade(c: Canvas, col_fn):
    """A sword on the sprite diagonal, point at the upper right, hilt at the lower left."""
    for t in range(0, 101):
        u = t / 100
        x, y = 9 + 18 * u, 23 - 18 * u
        hw = 1.6 * (1 - u) + 0.4
        for k in range(-3, 4):
            d = k / 3 * hw
            c.set(round(x + d * 0.7071), round(y + d * 0.7071), col_fn(u, d / max(hw, 0.01)))


def borrowed_excalibur() -> Canvas:
    """Excalibur: the holy sword, its blade gold-white with light, the hilt blue and gold (canon art)."""
    c = Canvas(32, 32)
    _blade(c, lambda u, v: mix("#FFFFFF", "#F2D675", abs(v)) if u < 0.97 else "#FFF6C8")
    for (x, y) in c.line((5, 21), (11, 27), width=2):
        c.set(x, y, mix("#F6D36A", "#B8862C", (x - 5) / 6))   # the guard
    for (x, y) in c.line((4, 28), (8, 24), width=2):
        c.set(x, y, "#2A4AA8")   # the grip, bound in blue
    c.set(3, 29, "#F6D36A")
    c.outline("#1A1014")
    for (x, y) in ((24, 5), (18, 10), (13, 16)):
        c.sparkle(x, y, "#FFFFFF")
    return c


def borrowed_invisible_air() -> Canvas:
    """Invisible Air: the blade unseen, only the wind's swirl round where it is; the hilt shows."""
    c = Canvas(32, 32)
    for t in range(0, 101, 4):
        u = t / 100
        x, y = 9 + 18 * u, 23 - 18 * u
        for side in (-1, 1):
            a = u * 18 + side
            d = side * (2.2 + 0.6 * math.sin(a))
            c.set(round(x + d * 0.7071), round(y + d * 0.7071), "#D8F0FF", 150 if t % 8 else 210)
    for (x, y) in c.line((5, 21), (11, 27), width=2):
        c.set(x, y, "#C8D8E8", 140)   # the guard, half lost in the wind
    for (x, y) in c.line((4, 28), (8, 24), width=2):
        c.set(x, y, "#2A4AA8")
    return c


def borrowed_unlimited_blade_works() -> Canvas:
    """Unlimited Blade Works: swords standing in a hill under a great gear of the burning sky (canon art)."""
    c = Canvas(32, 32)
    for y in range(32):   # the gear in the sky behind
        for x in range(32):
            dx, dy = x - 16, y - 12
            r = math.hypot(dx, dy)
            tooth = 1.4 if math.cos(math.atan2(dy, dx) * 10) > 0.3 else 0
            if 8 <= r <= 9.6 + tooth or 3 <= r <= 4.2:
                c.set(x, y, mix("#E8A24A", "#8A4A1A", dy / 24 + 0.4), 200)
    for x in range(32):   # the hill, a mound
        top = round(21 + 0.035 * (x - 16) ** 2)
        for y in range(top, 31):
            c.set(x, y, mix("#8A4226", "#3A1A12", (y - top) / 7))
    for (bx, by, tx, ty) in ((5, 26, 8, 12), (12, 24, 11, 5), (19, 24, 22, 7), (26, 26, 24, 14), (16, 25, 16, 15)):
        pts = c.line((bx, by), (tx, ty), width=1)   # each sword, point buried in the hill
        n = max(len(pts) - 1, 1)
        for i, (x, y) in enumerate(sorted(pts, key=lambda q: -q[1])):
            u = i / n
            if u > 0.8:
                c.set(x, y, "#4A3A2A")   # the grip
            else:
                c.set(x, y, mix("#9AA0AC", "#F4F4F8", u))
                c.set(x + 1, y, mix("#5A606C", "#B8BCC8", u))
        gx, gy = round(bx + (tx - bx) * 0.8), round(by + (ty - by) * 0.8)
        for d in (-2, -1, 0, 1, 2, 3):
            c.set(gx + d, gy, "#6A5038")   # the crossguard
    c.outline("#1A1014")
    c.sparkle(12, 18, "#FFFFFF")
    return c


def borrowed_gae_bolg() -> Canvas:
    """Gae Bolg: the cursed crimson spear, its long red shaft and barbed head (canon art), held point up."""
    c = Canvas(32, 32)
    pts = sorted(c.line((4, 29), (25, 8), width=1), key=lambda q: q[1])   # the shaft, butt to the lower left
    n = max(len(pts) - 1, 1)
    for i, (x, y) in enumerate(pts):
        u = i / n
        c.set(x, y, mix("#FF5A5A", "#7A0A14", u))
        c.set(x + 1, y, mix("#B01828", "#4A0610", u))
    head = c.poly([(29, 3), (26, 11), (24, 9), (21, 6)])   # the blade, broad and leaf-pointed
    for (x, y) in head:
        c.set(x, y, mix("#FFB0B0", "#C8102E", (x - y) / 30 + 0.3))
    for (bx, by, tx, ty) in ((23, 11, 20, 13), (20, 8, 18, 11), (19, 14, 17, 16), (16, 12, 14, 14)):
        for (x, y) in c.line((bx, by), (tx, ty), width=1):
            c.set(x, y, "#D81E2E")   # the barbs turned back along the shaft
    for (x, y) in c.line((22, 10), (28, 4), width=1):
        c.set(x, y, "#FFE0E0")   # the blade's bright edge
    c.outline("#1A0608")
    c.sparkle(27, 5, "#FFFFFF")
    return c


def etrurian_mirror() -> Canvas:
    """The mirror dug up from a temple in Etruria (Medusa's catalyst, wiki "Medusa (Rider)"). Its look is a
    gap-fill after real Etruscan mirrors: a round hand mirror of bronze on a short tang, green with age at
    the rim, the polished face still bright."""
    c = Canvas(32, 32)
    for (x, y) in c.poly([(14, 21), (18, 21), (17, 30), (15, 30)]):
        c.set(x, y, mix("#C89A5A", "#6A4A22", (y - 21) / 9))   # the tang
    for (x, y) in c.mask(lambda d: d.ellipse([5, 2, 27, 23], fill=1)):
        r = math.hypot(x - 16, y - 12.5) / 11
        col = mix("#F4E2B0", "#B07A3A", min(1, ((x - 5) + (y - 2)) / 36))   # the polished bronze
        c.set(x, y, mix(col, "#4A8A6A", 0.7) if r > 0.86 else col)          # verdigris at the rim
    for (x, y) in c.line((10, 7), (14, 5)) | c.line((11, 10), (17, 6)):
        c.set(x, y, "#FFF6DA")   # light across the face
    c.outline("#2A1A0A")
    c.sparkle(11, 7, "#FFFFFF")
    return c


def borrowed_bellerophon() -> Canvas:
    """Bellerophon: "a shining golden bridle and whip" (wiki), its rein trailing into the white comet of the
    charge. The bridle's shape is a gap-fill: a gold headstall loop with its bit rings."""
    c = Canvas(32, 32)
    for k in range(14):   # the white comet's tail, fading to the lower left
        x, y = 4 + k, 28 - k
        for (px, py) in c.mask(lambda d, x=x, y=y, w=0.6 + k * 0.12: d.ellipse([x - w, y - w, x + w, y + w], fill=1)):
            c.set(px, py, mix("#7AA8FF", "#FFFFFF", k / 13))
    for (x, y) in c.poly([(25, 6), (31, 1), (30, 5), (31, 7), (27, 9)]):
        c.set(x, y, mix("#FFFFFF", "#B8C8E8", (y - 1) / 9))   # a wing feather: Pegasus answering the bridle
    straps = (c.line((15, 4), (24, 4), width=1) | c.line((15, 4), (12, 16), width=1) | c.line((24, 4), (26, 13), width=1)
              | c.line((14, 8), (25, 8), width=1) | c.line((12, 13), (26, 12), width=1))
    for (x, y) in straps:
        c.set(x, y, mix("#FFF0A0", "#B8862C", y / 16))   # crown, cheeks, browband and noseband
    for (x, y) in c.mask(lambda d: d.ellipse([10, 15, 15, 20], outline=1, width=1)):
        c.set(x, y, "#FFE28A")   # the bit ring
    for (x, y) in c.line((11, 20), (6, 27), width=1):
        c.set(x, y, "#D8A83A")   # the rein
    c.outline("#2A1A06")
    c.sparkle(18, 4, "#FFFFFF")
    return c


def colchian_text() -> Canvas:
    """Literature from Colchis with ties to her (Medea's catalyst, wiki "Medea"). Its look is a gap-fill: an
    unrolled papyrus between two rods, lines of old Greek script, tied with her purple."""
    c = Canvas(32, 32)
    for (x, y) in c.poly([(7, 6), (25, 6), (25, 26), (7, 26)]):
        c.set(x, y, mix("#EEDCA8", "#B89458", ((x - 7) + (y - 6)) / 38))      # the sheet, browned with age
    for row in range(9, 25, 3):                                                # lines of script
        for x in range(9, 24):
            if (x * 7 + row * 3) % 5 not in (0, 3):
                c.set(x, row, "#4A3418")
    for y0 in (4, 26):                                                         # the two rods
        for (x, y) in c.line((5, y0), (27, y0), width=2):
            c.set(x, y, mix("#8A5A2A", "#4A2A10", (y - y0 + 1) / 3))
    for (x, y) in c.line((15, 3), (13, 29), width=1) | c.line((17, 3), (19, 29), width=1):
        c.set(x, y, "#7A3AB8")                                                 # her purple cord
    c.outline("#2A1A0A")
    return c


def borrowed_rule_breaker() -> Canvas:
    """Rule Breaker: "an iridescent and jagged dagger that is thin, brittle, and blunt" (wiki), its blade a
    zigzag of shifting colours from a dark hilt."""
    c = Canvas(32, 32)
    blade = [(13, 19), (17, 13), (14, 12), (20, 6), (18, 5), (27, 2), (22, 9), (24, 10), (19, 15), (21, 16), (15, 21)]
    for (x, y) in c.poly(blade):
        t = (x - 13 + 19 - y) / 31
        c.set(x, y, mix(mix("#E8A0FF", "#8AE0FF", min(1, t * 2)), "#B8FFB0", max(0, t * 2 - 1)))   # iridescence
    for (x, y) in c.line((14, 18), (25, 3), width=1):
        c.set(x, y, "#FFFFFF", 180)                                            # the brittle edge's sheen
    for (x, y) in c.line((10, 17), (17, 24), width=2):
        c.set(x, y, "#C8A040")                                                 # the guard
    for (x, y) in c.line((13, 21), (6, 28), width=2):
        c.set(x, y, mix("#3A2A5A", "#1A102A", (x - 6) / 7))                    # the grip
    c.set(5, 29, "#C8A040"); c.set(6, 29, "#C8A040"); c.set(5, 28, "#C8A040")  # the pommel
    c.outline("#1A0A2A")
    c.sparkle(22, 6, "#FFFFFF")
    return c


def mountain_gate_stone() -> Canvas:
    """A stone of Ryuudou Temple's mountain gate, the catalyst Medea used for Kojirou (wiki "Sasaki Kojirou":
    summoning catalyst). The fragment is a gap-fill: a weathered grey block, moss on it, a scrap of the gate's
    vermilion lacquer on one face."""
    c = Canvas(32, 32)
    for (x, y) in c.poly([(6, 12), (14, 7), (26, 10), (27, 22), (18, 27), (5, 23)]):
        c.set(x, y, mix("#A8A49A", "#5E5A52", ((x - 5) * 0.4 + (y - 7)) / 26))      # the stone, lit from above
    for (x, y) in c.poly([(6, 12), (14, 7), (26, 10), (17, 14)]):
        c.set(x, y, mix("#C4C0B4", "#8E8A80", (y - 7) / 7))                        # its top face
    for (x, y) in c.poly([(18, 15), (25, 12), (26, 20), (19, 23)]):
        c.set(x, y, mix("#C8402A", "#7A2014", (y - 12) / 11))                      # the gate's vermilion
    for (x, y) in [(8, 12), (9, 11), (10, 12), (12, 10), (13, 9), (15, 9), (16, 10), (11, 11), (20, 10), (22, 11)]:
        c.set(x, y, "#5A7A3A")                                                     # moss
    for (x, y) in c.line((9, 17), (14, 23), width=1):
        c.set(x, y, "#4A463E")                                                     # a crack
    c.outline("#2A2620")
    return c


def borrowed_monohoshi_zao() -> Canvas:
    """The Monohoshi Zao: a nodachi "over five shaku long, 150 centimeter", the Bitchu Aoe blade, thin and
    gently curved, a long dark-wrapped hilt, a small round guard; the three crossing flashes of Tsubame
    Gaeshi beside it."""
    c = Canvas(32, 32)
    for k in range(27):                                                            # the long blade, a gentle curve
        t = k / 26
        x, y = 8 + 22 * t, 23 - 22 * t + 2.2 * math.sin(math.pi * t)
        c.set(round(x), round(y), mix("#F4F8FF", "#9AA8C0", t * 0.4))
        c.set(round(x), round(y) + 1, mix("#B8C4D8", "#6A7890", t * 0.4))          # the back and its shade
    for (x, y) in c.line((3, 29), (7, 25), width=2):
        c.set(x, y, "#2A2440")                                                     # the long hilt, dark wrapped
    for (x, y) in [(4, 27), (6, 25)]:
        c.set(x, y, "#8A7AB8")                                                     # its diamond wrapping
    for (x, y) in [(7, 23), (8, 24), (6, 24), (7, 25), (9, 25), (8, 26)]:
        c.set(x, y, "#C8A040")                                                     # the round tsuba
    c.outline("#3A4458", alpha=170)                                                # a light outline: the blade is thin
    for (a, b) in [((12, 4), (28, 14)), ((14, 2), (16, 18)), ((22, 3), (11, 13))]:   # the three flashes
        for (x, y) in c.line(a, b, width=1):
            c.set(x, y, "#D8E8FF", 150)
    c.sparkle(26, 4, "#FFFFFF")
    return c


def borrowed_god_hand() -> Canvas:
    """God Hand, The Twelve Labours (wiki "Heracles (Berserker)"): no weapon but his body, made "a tough suit of
    armour", and twelve lives. The look is a gap-fill: his dark grey-bronze fist in a golden ring of twelve
    marks, one for each labour, one of them lit (the life a magus borrows)."""
    c = Canvas(32, 32)
    for k in range(12):                                                            # the twelve, round the fist
        a = 2 * math.pi * k / 12 - math.pi / 2
        x, y = 16 + 12.5 * math.cos(a), 16 + 12.5 * math.sin(a)
        lit = k == 0
        for (dx, dy) in [(0, 0), (1, 0), (0, 1), (1, 1)]:
            c.set(round(x - 0.5) + dx, round(y - 0.5) + dy, ("#FFF0B0" if lit else mix("#E8C060", "#8A6420", (y - 4) / 24)))
    for (x, y) in c.poly([(10, 11), (21, 10), (23, 14), (23, 21), (19, 24), (11, 24), (9, 19)]):
        c.set(x, y, mix("#7A6A58", "#2E2822", ((x - 9) * 0.3 + (y - 10)) / 16))  # the fist, lit from above left
    for (x, y) in c.poly([(10, 11), (21, 10), (21, 13), (10, 14)]):
        c.set(x, y, mix("#8E7E68", "#5A4C3E", (x - 10) / 11))                   # the knuckles' row
    for x0 in (13, 16, 19):
        for (x, y) in c.line((x0, 11), (x0, 14), width=1):
            c.set(x, y, "#2A221C")                                                 # between the fingers
    for (x, y) in c.line((9, 16), (14, 18), width=1):
        c.set(x, y, "#4A3E32")                                                     # the folded thumb
    for (x, y) in c.poly([(11, 22), (19, 22), (19, 25), (11, 25)]):
        c.set(x, y, mix("#6A6A72", "#3A3A42", (y - 22) / 3))                    # the bracer's edge
    c.outline("#120E0C")
    c.sparkle(16, 3, "#FFFFFF")
    return c


def borrowed_excalibur_morgan() -> Canvas:
    """Excalibur Morgan: the holy sword blackened with Saber ("Excalibur blackened with her", wiki "Artoria
    Pendragon Alter"), a black blade veined with red light, its hilt black and red [gap-fill: the hilt]."""
    c = Canvas(32, 32)
    _blade(c, lambda u, v: ("#C81E2E" if abs(v) < 0.3 else mix("#2E1018", "#0A0408", abs(v))) if u < 0.97 else "#FF5A5A")
    for (x, y) in c.line((5, 21), (11, 27), width=2):
        c.set(x, y, mix("#3A1A22", "#120609", (x - 5) / 6))   # the guard
    for (x, y) in c.line((4, 28), (8, 24), width=2):
        c.set(x, y, "#7A0A14")   # the grip
    c.set(3, 29, "#C81E2E")
    c.outline("#05020A")
    for (x, y) in ((24, 5), (18, 10)):
        c.sparkle(x, y, "#FF6A6A")
    return c


def borrowed_verg_avesta() -> Canvas:
    """Verg Avesta: "Falsely Transcribed Creation", a false Avesta, the curse that returns wounds (wiki "Angra
    Mainyu (Avenger)"). Drawn as the scripture's black glyphs over his bandaged arm, a red wound echoing back
    [gap-fill: the look]."""
    c = Canvas(32, 32)
    for (x, y) in c.poly([(8, 4), (22, 4), (26, 28), (6, 28)]):
        c.set(x, y, mix("#8A5A3A", "#5A3A22", (x - 6) / 20))          # dark skin
    for row in range(6, 27, 3):                                         # the glyphs carved over him
        for x in range(9, 24):
            if (x * 5 + row * 7) % 6 in (0, 1, 3):
                c.set(x, row, "#0A0608")
    for (x, y) in c.line((10, 13), (21, 19), width=2):
        c.set(x, y, "#C81E2E")                                          # the wound, returned
    for (x, y) in c.line((21, 19), (27, 14), width=1):
        c.set(x, y, "#FF5A5A")
    c.outline("#120608")
    return c


def avesta() -> Canvas:
    """The Avesta, the Einzbern's catalyst for Angra Mainyu (wiki: "Summoning Catalyst: Avesta"). Its look is a
    gap-fill: an old bound codex, dark leather, a fire-temple flame in faded gold on its cover."""
    c = Canvas(32, 32)
    for (x, y) in c.poly([(7, 5), (25, 5), (25, 27), (7, 27)]):
        c.set(x, y, mix("#5A2A1A", "#2A120A", ((x - 7) + (y - 5)) / 40))   # the cover
    for y in range(6, 27):
        c.set(25, y, "#E8DCC0")                                            # the page edges
        c.set(26, y, "#C8B898")
    for (x, y) in c.poly([(16, 9), (19, 15), (18, 19), (14, 19), (13, 15)]):
        c.set(x, y, mix("#F2C84A", "#B8862C", (y - 9) / 10))               # the flame of the fire temple
    for (x, y) in c.line((12, 21), (20, 21), width=1):
        c.set(x, y, "#B8862C")
    c.outline("#120804")
    return c


def black_mud() -> Canvas:
    """The black mud, All the World's Evils: pitch black, veined with red, here and there a burning ember
    [gap-fill: the look, after Fate/Zero's and Heaven's Feel's mud]."""
    c = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            n = (x * 37 + y * 61 + x * y * 7) % 29 / 29
            c.set(x, y, mix("#1E0C12", "#06020A", n))
    for (a, b) in (((0, 3), (7, 6)), ((7, 6), (15, 4)), ((3, 15), (9, 10)), ((9, 10), (15, 13))):
        for (x, y) in c.line(a, b, width=1):
            c.set(x, y, "#7A0A14")
    for (x, y) in ((7, 6), (9, 10), (12, 2)):
        c.set(x, y, "#FF5A2A")
    return c


def all_the_worlds_evils() -> Canvas:
    """The black mud's curse as a status icon: a drop of black mud ringed with red [gap-fill: the look]."""
    c = Canvas(18, 18)
    for (x, y) in c.poly([(9, 2), (13, 9), (13, 13), (9, 16), (5, 13), (5, 9)]):
        c.set(x, y, mix("#2A0E16", "#06020A", (y - 2) / 14))
    for (x, y) in c.line((7, 10), (10, 14), width=1):
        c.set(x, y, "#C81E2E")
    c.set(8, 6, "#FF5A2A")
    c.outline("#7A0A14")
    return c


ICONS = {"mob_effect/all_the_worlds_evils": all_the_worlds_evils, "item/borrowed_excalibur_morgan": borrowed_excalibur_morgan, "item/borrowed_verg_avesta": borrowed_verg_avesta, "item/avesta": avesta, "block/black_mud": black_mud, "item/borrowed_god_hand": borrowed_god_hand, "item/mountain_gate_stone": mountain_gate_stone, "item/borrowed_monohoshi_zao": borrowed_monohoshi_zao, "item/colchian_text": colchian_text, "item/borrowed_rule_breaker": borrowed_rule_breaker, "item/etrurian_mirror": etrurian_mirror, "item/borrowed_bellerophon": borrowed_bellerophon, "gui/command_spell_1": centre, "item/borrowed_gae_bolg": borrowed_gae_bolg, "item/borrowed_unlimited_blade_works": borrowed_unlimited_blade_works, "item/borrowed_excalibur": borrowed_excalibur, "item/borrowed_invisible_air": borrowed_invisible_air, "item/cu_earring": cu_earring, "item/heracles_slab": heracles_slab, "gui/command_spell_2": lambda: wing(-1), "gui/command_spell_3": lambda: wing(1)}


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
        sheet.save(HERE / "grail_icons_preview.png")
    else:
        sys.exit(write())
