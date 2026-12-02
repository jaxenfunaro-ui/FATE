#!/usr/bin/env python3
"""Phase 10 textures (the Holy Church and Dead Apostles): icons, the vestments as worn, and the
Excarnation Rite's crows. Painted in Blockbench and exported into the mod.

Needs Blockbench running with its MCP plugin, like build_assets.py, whose painter this reuses.

    python tools/blockbench/phase10_icons.py            # paint in Blockbench, verify, export
    python tools/blockbench/phase10_icons.py preview    # write phase10_icons_preview.png only

Items (32x32): the Ash Lock, the Executor's Vestments, the Vial of Black Blood.
Effects (18x18): Purified, Excarnation.
Worn (64x32 armour layout): the Executor's Vestments on a body.
Particle (64x64, 4 frames): a crow, wings beating, for the Excarnation Rite.
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402
from art import Canvas, mix, shade  # noqa: E402

HERE = Path(__file__).parent
OUTLINE = "#0C0C12"


def ash_lock(size=32) -> Canvas:
    """Ash Lock (灰錠): the Scriptural Weapon most Executors prefer, "from armored gauntlets to small
    knives ... disguised as gloves or boots until the tag is removed". Drawn as the gauntlet, in the
    ash grey of its name, with the paper tag still tied to the cuff."""
    c = Canvas(size, size)
    steel, dark, light = "#8E9198", "#55585F", "#C9CCD2"

    def plate(pts, base):
        ys = [p[1] for p in pts]
        for (x, y) in c.poly(pts):
            t = (y - min(ys)) / max(1, max(ys) - min(ys))
            c.set(x, y, shade(base, 1.18 - 0.4 * t))

    # the flared cuff, the back of the hand, the knuckle guard
    plate([(8, 30), (23, 30), (21, 22), (10, 22)], dark)
    plate([(10, 22), (21, 22), (22, 14), (9, 14)], steel)
    plate([(8, 15), (23, 15), (23, 12), (8, 12)], light)
    # four fingers in two lames each, shorter at the outside
    for i, top in enumerate((5, 3, 3, 5)):
        x = 9 + i * 3.5
        plate([(x, 12), (x + 3, 12), (x + 3, top + 4), (x, top + 4)], steel)
        plate([(x, top + 4), (x + 3, top + 4), (x + 2.5, top), (x + 0.5, top)], light)
        for px in range(int(x), int(x + 3) + 1):
            c.set(px, top + 4, dark)
    for x in (12, 16, 19):                      # the gaps between the fingers
        for y in range(3, 12):
            if c.get(x, y): c.set(x, y, "#2E3036")
    # the thumb, set off to the side
    plate([(5, 20), (9, 18), (9, 13), (6, 12), (4, 15)], steel)
    # rivets along the cuff and the edge of each plate
    for x in (11, 15, 19):
        c.set(x, 26, light)
        c.set(x, 27, dark)
    for x in range(10, 22):
        c.set(x, 22, dark)
    c.outline(OUTLINE)
    # the tag: cream paper on a red thread
    for (x, y) in c.line((22, 24), (26, 21)):
        c.set(x, y, "#A0303A")
    for (x, y) in c.poly([(25, 17), (30, 19), (28, 24), (23, 22)]):
        c.set(x, y, "#EFE6CC" if (x + y) % 5 else "#B8AC8A")
    return c


def executor_vestments(size=32) -> Canvas:
    """An Executor's vestments: the long dark coat "enchanted with protection spells", with the silver
    cross worn on the chest (TYPE-MOON wiki, "Executor.jpg")."""
    c = Canvas(size, size)
    cloth, fold = "#22232E", "#14151C"
    body = c.poly([(10, 5), (22, 5), (27, 9), (29, 20), (25, 21), (24, 13), (24, 30), (8, 30), (8, 13), (7, 21), (3, 20), (5, 9)])
    for (x, y) in body:
        lit = 1.25 - 0.5 * (x / size) - 0.15 * (y / size)
        c.set(x, y, shade(cloth, lit))
    # the coat's opening, the folds of its skirt, the sash
    for y in range(8, 30):
        c.set(16, y, fold)
    for x in (11, 13, 19, 21):
        for y in range(19, 30):
            c.set(x, y, shade(cloth, 0.7))
    for (x, y) in c.poly([(8, 16), (24, 16), (24, 18), (8, 18)]):
        c.set(x, y, mix("#4A3560", "#2E2040", (x - 8) / 16))
    # the standing collar with its white notch
    for (x, y) in c.poly([(12, 4), (20, 4), (19, 7), (13, 7)]):
        c.set(x, y, shade(cloth, 1.35))
    c.set(15, 6, "#F0EDE4"); c.set(16, 6, "#F0EDE4"); c.set(17, 6, "#D0CDC4")
    # the silver cross
    for y in range(9, 15):
        c.set(16, y, "#DDE2EA")
        c.set(17, y, "#9AA2AE")
    for x in range(14, 20):
        c.set(x, 11, "#DDE2EA")
    c.outline(OUTLINE)
    return c


def black_blood(size=32) -> Canvas:
    """A vial of a Dead Apostle's black blood: the "black blood" a vampire puts into a victim's
    veins. Black with a dark red edge where the glass thins it."""
    c = Canvas(size, size)
    cx = 15.5
    glass = c.poly([(13, 8), (18, 8), (18, 12), (22, 17), (22, 26), (19, 29), (12, 29), (9, 26), (9, 17), (13, 12)])
    for (x, y) in glass:
        c.set(x, y, "#9FB4BE", 120)
    for (x, y) in glass:
        if y < 15:
            continue
        edge = abs(x - cx) / 6.5
        col = mix("#0B0508", "#5A0A14", max(0.0, edge - 0.55) * 2.2)
        if y == 15:
            col = "#3A0810"   # the meniscus
        c.set(x, y, col)
    # the cork and the lip of the neck
    for (x, y) in c.poly([(13, 4), (18, 4), (18, 8), (13, 8)]):
        c.set(x, y, shade("#9A6B3A", 1.2 - 0.12 * (y - 4)))
    for x in range(12, 20):
        c.set(x, 8, "#C8D8E0")
    # light on the glass
    for y in range(17, 25):
        c.set(11, y, "#E8F4FA", 200)
    c.set(12, 16, "#E8F4FA", 200)
    c.set(19, 26, "#7A1420")
    c.outline(OUTLINE)
    return c


def effect_purified(size=18) -> Canvas:
    """Purified: the Baptism Rite's sign (TYPE-MOON wiki, "Sacraments"), an upright crossed by two
    strokes with a ring at its head, in the pale gold it shines with."""
    c = Canvas(size, size)
    bright, glow = "#FFF8DC", "#D8B84E"
    strokes = set()
    strokes |= c.line((8, 4), (8, 16))
    strokes |= c.line((3, 6), (13, 14))
    strokes |= c.line((13, 6), (3, 14))
    strokes |= c.mask(lambda d: d.ellipse([8, 1, 12, 5], outline=1))
    for (x, y) in strokes:
        c.set(x, y, bright)
    c.outline(glow, alpha=150)
    return c


def effect_excarnation(size=18) -> Canvas:
    """Excarnation: the Rite by which "countless crows ... descend upon the target". One of them,
    wings up, stooping."""
    c = Canvas(size, size)
    black, sheen = "#1B1824", "#5A5474"
    wing = c.poly([(7, 9), (4, 1), (7, 2), (10, 5), (12, 9)])          # raised behind the body
    body = c.mask(lambda d: d.ellipse([4, 8, 13, 13], fill=1))
    head = c.mask(lambda d: d.ellipse([11, 6, 15, 10], fill=1))
    tail = c.poly([(5, 10), (1, 12), (1, 14), (6, 12)])
    for (x, y) in wing | body | head | tail:
        c.set(x, y, black)
    for (x, y) in c.line((6, 3), (10, 8)) | c.line((6, 10), (11, 10)):
        c.set(x, y, sheen)
    # the beak, the eye, and the feet reaching down for the prey
    c.set(16, 8, "#9A9484"); c.set(17, 9, "#9A9484"); c.set(16, 9, "#6A6458")
    c.set(13, 7, "#E0304A")
    for x in (8, 10):
        c.set(x, 14, "#6A6458"); c.set(x, 15, "#6A6458"); c.set(x + 1, 16, "#6A6458")
    c.outline("#08070C", alpha=230)
    return c


def vestments_worn(w=64, h=32) -> Canvas:
    """The vestments on a body, in the armour layout (body at 16,16; arm at 40,16): the long dark coat
    with its white collar notch and silver cross, the purple sash at the waist, sleeves to the wrist
    with a cuff, the hands left bare. The chest slot dresses the torso and arms only."""
    c = Canvas(w, h)
    cloth = "#1F2130"

    def coat(x0, y0, x1, y1, lit=1.0, seam=None):
        for y in range(y0, y1):
            for x in range(x0, x1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                fold = 0.82 if (x - x0) % 3 == 2 else 1.0
                c.set(x, y, shade(cloth, (1.22 - 0.3 * t) * lit * fold))
        if seam is not None:
            for y in range(y0, y1):
                c.set(seam, y, "#0E0F16")

    def sash(x0, x1, y=29):
        for x in range(x0, x1):
            c.set(x, y, mix("#5A3F78", "#3A2852", (x - x0) / max(1, x1 - x0)))
            c.set(x, y + 1, "#2A1C3C")

    # body: top, bottom, then right side, front, left side, back
    coat(20, 16, 28, 20, 1.15)
    coat(28, 16, 36, 20, 0.6)
    coat(16, 20, 20, 32, 0.85)
    coat(20, 20, 28, 32, 1.0, seam=24)
    coat(28, 20, 32, 32, 0.85)
    coat(32, 20, 40, 32, 0.9, seam=36)
    sash(16, 40)
    for x in range(22, 26):                         # the standing collar, white at the notch
        c.set(x, 20, shade(cloth, 1.5))
    c.set(23, 20, "#F0EDE4"); c.set(24, 20, "#D8D4CA")
    for y in range(22, 27):                         # the silver cross
        c.set(23, y, "#DDE2EA"); c.set(24, y, "#9AA2AE")
    for x in range(22, 26):
        c.set(x, 23, "#DDE2EA")
    for x in range(34, 38):                         # the collar behind
        c.set(x, 20, shade(cloth, 1.5))
    # arm: top, then outer side, front, inner side, back; the last two rows bare for the hand
    coat(44, 16, 48, 20, 1.15)
    for x0, lit in ((40, 0.85), (44, 1.0), (48, 0.75), (52, 0.9)):
        coat(x0, 20, x0 + 4, 29, lit)
        for x in range(x0, x0 + 4):
            c.set(x, 29, shade("#2C2E40", 1.3 * lit))
    return c


def crow(frame: int, size=64) -> Canvas:
    """One of the Excarnation Rite's crows, seen from below as it circles: wings up, level, down,
    level. Symmetric, so it reads the same whichever way it turns on screen."""
    c = Canvas(size, size)
    black, under, sheen = "#15131C", "#0C0B10", "#463F5E"
    tip_y = (10, 24, 38, 24)[frame]
    cx = 32
    for side in (-1, 1):
        # the arm of the wing, then the long fingered primaries splayed at the tip
        root, elbow, tip = (cx + side * 5, 31), (cx + side * 17, (31 + tip_y) / 2 + 1), (cx + side * 29, tip_y)
        # the trailing edge follows the leading one a few pixels behind, so the wing keeps its breadth
        wing = c.poly([root, elbow, tip, (cx + side * 27, tip_y + 6), (cx + side * 16, elbow[1] + 7), (cx + side * 5, 38)])
        for (x, y) in wing:
            c.set(x, y, mix(black, under, min(1.0, abs(x - cx) / 30)))
        for k in range(4):                           # the fingers
            fx = cx + side * (29 - k * 2.6)
            fy = tip_y + k * 1.5
            for (x, y) in c.line((fx, fy), (fx + side * 4, fy + 2 - k * 0.3), width=2):
                c.set(x, y, under)
            for (x, y) in c.line((fx - side * 1.5, fy + 3), (fx - side * 1.5, fy + 5)):
                c.px.pop((x, y), None)               # the notches between them
        for (x, y) in c.line(root, elbow) | c.line(elbow, tip):
            c.set(x, y, sheen)                       # light along the leading edge
    for (x, y) in c.mask(lambda d: d.ellipse([cx - 5, 26, cx + 5, 44], fill=1)):
        c.set(x, y, shade(black, 1.15 - 0.4 * (y - 26) / 18))
    for (x, y) in c.mask(lambda d: d.ellipse([cx - 4, 18, cx + 4, 28], fill=1)):
        c.set(x, y, black)
    for (x, y) in c.poly([(cx - 1, 17), (cx + 1, 17), (cx, 13)]):
        c.set(x, y, "#4A4650")                       # the beak
    c.set(cx - 2, 21, "#8A8090"); c.set(cx + 2, 21, "#8A8090")
    for (x, y) in c.poly([(cx - 3, 42), (cx + 3, 42), (cx + 6, 52), (cx, 50), (cx - 6, 52)]):
        c.set(x, y, mix(black, under, (y - 42) / 10))   # the tail fanned
    for x in (cx - 2, cx + 2):                       # the feet, drawn up
        c.set(x, 44, "#3A3640"); c.set(x, 45, "#3A3640")
    c.outline("#050408", alpha=200)
    return c


def grimoire_scripture(size=32) -> Canvas:
    """A grimoire of the Sacraments, which the Church keeps as scripture ("the Sacraments ... chanted
    from the Holy Scripture"): the same clasped tome as every grimoire, bound in black with silver
    fittings, a silver cross on the cover and a red ribbon marker hanging from the pages. The
    binding is a gap-fill: canon shows no such book."""
    base = art.grimoire(False, size)
    brass = {"#C8A048": "#C8CED8", "#7A5A22": "#6A707C", "#F2D98A": "#F4F7FC"}
    c = Canvas(size, size)
    for (x, y), (col, a) in base.px.items():
        col = col.upper()
        r, g, b = art.rgb(col)
        if col in brass:
            col = brass[col]
        elif (0.3 * r + 0.59 * g + 0.11 * b) / 255 < 0.45:   # leather and strap; the pages are lighter
            lum = (r + g + b) / (3 * 110)
            col = shade("#1C1C26", 0.6 + 0.9 * lum)
        c.set(x, y, col, a)
    # the silver cross, centred on the cover with its foot long
    s = size / 32
    X0, X1, Y0, Y1 = round(5 * s), round(24 * s), round(3 * s), round(26 * s)
    mx = (X0 + X1) // 2
    for y in range(Y0 + round(5 * s), Y1 - round(4 * s)):
        c.set(mx, y, "#E4E8F0"); c.set(mx + 1, y, "#9AA2AE")
    for x in range(mx - round(4 * s), mx + round(5 * s) + 1):
        c.set(x, Y0 + round(9 * s), "#E4E8F0"); c.set(x, Y0 + round(10 * s), "#9AA2AE")
    # the ribbon marker out of the tail of the page block
    for y in range(Y1 + round(4 * s), min(size, Y1 + round(7 * s))):
        c.set(X0 + round(8 * s), y, "#A0202E"); c.set(X0 + round(9 * s), y, "#6A1018")
    return c


def seventh_scripture(size=32) -> Canvas:
    """The Seventh Holy Scripture: "an enormous pile bunker" (TYPE-MOON wiki), Ciel's remodel of a
    bayonet-shaped holy relic, its stake the horn of a unicorn. Laid diagonally: a grip at the lower
    left, the long iron housing with a silver cross, and the pale horn stake driving out at the top
    right, two spent scripture pages fluttering from the breech."""
    c = Canvas(size, size)
    iron, dark, light = "#3A3E48", "#1E2028", "#7A808E"

    def band(p0, p1, half, col_fn):
        (x0, y0), (x1, y1) = p0, p1
        dx, dy = x1 - x0, y1 - y0
        n = math.hypot(dx, dy)
        nx, ny = -dy / n * half, dx / n * half
        pts = [(x0 + nx, y0 + ny), (x1 + nx, y1 + ny), (x1 - nx, y1 - ny), (x0 - nx, y0 - ny)]
        for (x, y) in c.poly(pts):
            t = ((x - x0) * nx + (y - y0) * ny) / (half * half)   # -1 .. 1 across the band
            c.set(x, y, col_fn(t))

    band((21, 10), (29, 2), 2.1, lambda t: mix("#F4F1E6", "#B8B09A", (t + 1) / 2))        # the horn stake
    band((8, 23), (23, 8), 4.2, lambda t: shade(iron, 1.3 - 0.35 * (t + 1)))           # the housing
    band((9, 22), (22, 9), 1.2, lambda t: shade(light, 1.0 - 0.2 * t))                 # its top rail
    band((3, 28), (9, 22), 1.6, lambda t: mix("#5A3A24", "#2E1C10", (t + 1) / 2))       # the grip
    for (x, y) in c.line((10, 26), (12, 28)) | c.line((13, 23), (15, 25)):              # the trigger guard
        c.set(x, y, dark)
    for (x, y) in c.line((14, 17), (17, 14)):                                           # the silver cross
        c.set(x, y, "#E4E8F0")
    for (x, y) in c.line((14, 14), (17, 17)):
        if abs(x - 15.5) < 1.2: c.set(x, y, "#E4E8F0")
    c.set(21, 9, "#C8A048"); c.set(22, 10, "#C8A048")                                   # the muzzle ring
    c.outline(OUTLINE)
    for (x0, y0) in ((25, 18), (28, 22)):                                               # spent pages
        for (x, y) in c.poly([(x0, y0), (x0 + 3, y0 - 1), (x0 + 4, y0 + 2), (x0 + 1, y0 + 3)]):
            c.set(x, y, "#EFE6CC" if (x + y) % 3 else "#C8BC98")
    return c


ICONS = {
    "item/seventh_scripture": seventh_scripture,
    "item/grimoire_scripture": grimoire_scripture,
    "item/ash_lock": ash_lock,
    "item/executor_vestments": executor_vestments,
    "item/black_blood": black_blood,
    "mob_effect/purified": effect_purified,
    "mob_effect/excarnation": effect_excarnation,
    "entity/equipment/humanoid/executor_vestments": vestments_worn,
    **{f"particle/crow_{i}": (lambda i=i: crow(i)) for i in range(4)},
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


def build() -> int:
    import build_assets as ba
    from bb_client import Blockbench, export_png
    bb = Blockbench()
    failures = 0
    project = bb.call("create_project", name="textures_phase10_icons", format="java_block")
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
        print(f"  {path:28s} {c.w}x{c.h} {'ok' if not bad else f'{bad} px differ'}")
    (HERE / "textures_phase10_icons.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    (ba.ASSETS / "particles" / "crow.json").write_text(
        json.dumps({"textures": [f"fatemagecraft:crow_{i}" for i in range(4)]}, indent=2) + "\n", encoding="utf-8")
    return failures


if __name__ == "__main__":
    if sys.argv[1:] == ["preview"]:
        preview(HERE / "phase10_icons_preview.png")
    else:
        sys.exit(1 if build() else 0)
