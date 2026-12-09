#!/usr/bin/env python3
"""Phase 12 textures (the Matou): worm icons, the worm blocks, the alchemy notes and the Shadow
Tendril's VFX strip. Painted in Blockbench and exported into the mod, like phase10_icons.py.

    python tools/blockbench/phase12_icons.py            # paint in Blockbench, verify, export
    python tools/blockbench/phase12_icons.py preview    # write phase12_icons_preview.png only

Canon looks (TYPE-MOON wiki, Zouken Matou; Heaven's Feel stills found through Google Images):
Crest Worms are pale, fleshy segmented grubs with a round mouth ringed in teeth; Blood Worms make
up Zouken's body. Healing, Lust and Spine Worms, the Main-Body Worm as a block, the jar, the pit's
block, the cocoons and the alchemy notes have no canon look: those are gap-fills in the same style.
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
OUTLINE = "#140A10"


def _grub(c: Canvas, pts, radius, body, dark, light, mouth=True, segs=True):
    """A segmented grub along the polyline `pts` (head at pts[-1]), thickest in the middle."""
    n = len(pts)
    for i, (x, y) in enumerate(pts):
        t = i / (n - 1)
        r = radius * (0.55 + 0.45 * math.sin(math.pi * min(1, t * 1.1)))
        for dx in range(-int(r) - 1, int(r) + 2):
            for dy in range(-int(r) - 1, int(r) + 2):
                d = math.hypot(dx, dy)
                if d > r:
                    continue
                k = (dy - dx) / (2 * r)                      # light from the upper left
                col = mix(body, light if k < 0 else dark, min(1, abs(k) * 1.4))
                if segs and i % 3 == 0 and d > r * 0.35:
                    col = shade(col, 0.72)                   # the rings between segments
                c.set(x + dx, y + dy, col)
    if mouth:
        hx, hy = pts[-1]
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                d = math.hypot(dx, dy)
                if d <= 1.3:
                    c.set(hx + dx, hy + dy, "#5A0A14")       # the throat
                elif d <= 2.3:
                    c.set(hx + dx, hy + dy, "#EEE6D6" if (dx + dy) % 2 == 0 else "#B03040")   # teeth ring


def _curve(x0, y0, x1, y1, bend, steps=24):
    out = []
    for i in range(steps):
        t = i / (steps - 1)
        x = x0 + (x1 - x0) * t + bend * math.sin(math.pi * t) * 0.7
        y = y0 + (y1 - y0) * t - bend * math.sin(math.pi * t) * 0.7
        out.append((round(x), round(y)))
    return out


def crest_worm(size=32) -> Canvas:
    """A Crest Worm: a pale, fleshy grub with a round mouth ringed in teeth."""
    c = Canvas(size, size)
    _grub(c, _curve(5, 24, 26, 8, 11), 4.2, "#B8AC94", "#6E6252", "#E2D8C2")
    c.outline(OUTLINE)
    return c


def healing_worm(size=32) -> Canvas:
    """A healing worm (gap-fill look): a soft, flesh-red grub that closes wounds, a warm glow about it."""
    c = Canvas(size, size)
    for (x, y) in [(6, 8), (25, 24), (9, 22), (24, 9)]:
        c.sparkle(x, y, "#FFC8B0")
    _grub(c, _curve(6, 24, 25, 9, 10), 3.8, "#C8605A", "#7A2C30", "#F0A090")
    c.outline(OUTLINE)
    return c


def lust_worm(size=32) -> Canvas:
    """A Lust Worm (gap-fill look): darker and leaner than a Crest Worm, a feeder's barbed mouth."""
    c = Canvas(size, size)
    _grub(c, _curve(5, 25, 26, 8, -10), 3.4, "#6E4A66", "#32202E", "#A07898")
    c.outline(OUTLINE)
    return c


def spine_worm(size=32) -> Canvas:
    """A Spine Worm: a long worm made to lie in a spine's place, its back plated like vertebrae."""
    c = Canvas(size, size)
    pts = _curve(5, 27, 26, 5, 7, steps=30)
    _grub(c, pts, 2.2, "#8A7A70", "#4A3E3A", "#B8A89C", segs=False)
    for i in range(2, len(pts) - 3, 3):                       # vertebrae along its back
        x, y = pts[i]
        for dx, dy in ((-1, -1), (0, -1), (-1, 0), (0, 0), (1, -2)):
            c.set(x + dx, y + dy, "#E8E0CC" if dy < 0 else "#C8BCA6")
    c.outline(OUTLINE)
    return c


def soul_worm_item(size=32) -> Canvas:
    """The Main-Body Worm: a small dark-red Blood Worm, wet-looking, a pale glint of the soul in it."""
    c = Canvas(size, size)
    _grub(c, _curve(8, 23, 24, 11, 7, steps=18), 3.6, "#7A1424", "#360812", "#C04050")
    c.sparkle(15, 15, "#F4E6C8")
    c.outline(OUTLINE)
    return c


def alchemy_notes(size=32) -> Canvas:
    """The Matou alchemy notes (gap-fill look): a worn leather notebook, brass clasp, a transmutation circle."""
    c = Canvas(size, size)
    cover = c.poly([(6, 4), (25, 4), (26, 28), (7, 28)])
    for (x, y) in cover:
        c.set(x, y, shade("#5A3A26", 1.15 - 0.3 * (y - 4) / 24))
    for y in range(5, 28):                                    # the page edges and the spine
        c.set(26, y, "#E6DCC2")
        c.set(7, y, "#3A2416")
    for a in range(0, 360, 12):                               # a gold circle with a triangle in it
        r = math.radians(a)
        c.set(round(16.5 + 5.5 * math.cos(r)), round(15.5 + 5.5 * math.sin(r)), "#C8A050")
    for p in c.line((16, 10), (21, 19)) | c.line((21, 19), (11, 19)) | c.line((11, 19), (16, 10)):
        c.set(*p, "#C8A050")
    for (x, y) in c.poly([(24, 13), (27, 13), (27, 18), (24, 18)]):
        c.set(x, y, "#D8B060" if y < 15 else "#9A7A38")       # the clasp
    c.outline(OUTLINE)
    return c


# ---- blocks -------------------------------------------------------------------------------

def worm_pit(size=64) -> Canvas:
    """The pit's floor: wet black earth, alive with pale worms."""
    rnd = random.Random(12)
    c = Canvas(size, size)
    for x in range(size):
        for y in range(size):
            n = rnd.random()
            c.set(x, y, mix("#1E1612", "#3A2C22", n * 0.8))
    for _ in range(9):
        x0, y0 = rnd.randrange(4, size - 4), rnd.randrange(4, size - 4)
        a = rnd.random() * math.tau
        pts = [(round(x0 + 10 * math.cos(a) * t + 3 * math.sin(t * 5)), round(y0 + 10 * math.sin(a) * t + 3 * math.cos(t * 4)))
               for t in [i / 15 for i in range(16)]]
        for i, (x, y) in enumerate(pts):
            for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
                c.set(x % size + dx, y % size + dy, "#A89A84" if i % 3 else "#7A6E5E")
        c.set(pts[-1][0] % size, pts[-1][1] % size, "#5A0A14")
    return c


def worm_jar(size=64) -> Canvas:
    """A Worm Jar's glass: murky water below, pale worms pressed against the glass."""
    rnd = random.Random(7)
    c = Canvas(size, size)
    for x in range(size):
        for y in range(size):
            if y < 22:
                c.set(x, y, "#B4C8CC", 90)
            else:
                c.set(x, y, mix("#1E2A26", "#3A3A2E", rnd.random() * 0.6), 225)
    for _ in range(6):
        x0, y0 = rnd.randrange(8, 56), rnd.randrange(30, 58)
        for i in range(10):
            x, y = x0 + i - 5, y0 + round(2 * math.sin(i * 0.9))
            for dy in (0, 1):
                c.set(x, y + dy, "#B8AC94" if i % 3 else "#8A7E6A")
    for y in range(0, size):
        c.set(18, y, "#E4F0F2", 120)                          # light on the glass
        c.set(19, y, "#E4F0F2", 70)
    return c


def worm_jar_lid(size=32) -> Canvas:
    rnd = random.Random(3)
    c = Canvas(size, size)
    for x in range(size):
        for y in range(size):
            c.set(x, y, mix("#4A3020", "#6A4630", (math.sin(x * 0.6) + 1) / 2 * 0.6 + rnd.random() * 0.2))
    return c


def worm_cocoon(size=32) -> Canvas:
    """A Crest Worm's cocoon (gap-fill look): a pale, silk-wound husk, a shape dark within."""
    c = Canvas(size, size)
    for y in range(3, 30):
        half = 7.5 * math.sin(math.pi * (y - 3) / 27)
        for x in range(round(16 - half), round(16 + half) + 1):
            k = (x - 16) / max(1, half)
            col = mix("#E8E0CC", "#9C9080", max(0, k) * 0.9)
            if (y + x // 2) % 5 == 0:
                col = shade(col, 0.82)                         # the silk's winding
            if abs(x - 16) < half * 0.35 and 9 < y < 24:
                col = mix(col, "#4A3A3A", 0.35)                # the worm inside
            c.set(x, y, col)
    c.outline("#5A5046")
    return c


def giant_worm_cocoon(size=64) -> Canvas:
    """A Giant Worm's cocoon wall (gap-fill look): thick pale silk over a dark chitin shape."""
    rnd = random.Random(21)
    c = Canvas(size, size)
    for x in range(size):
        for y in range(size):
            fibre = (math.sin((x + y * 0.4) * 0.5) + 1) / 2
            col = mix("#D8CEB8", "#A89C86", fibre * 0.7 + rnd.random() * 0.2)
            d = math.hypot((x - 32) / 22, (y - 34) / 26)
            if d < 1:
                col = mix(col, "#3A4038", (1 - d) * 0.45)       # the body showing through
            c.set(x, y, col)
    return c


def soul_worm_block(size=32) -> Canvas:
    rnd = random.Random(5)
    c = Canvas(size, size)
    for x in range(size):
        for y in range(size):
            ring = 0.78 if x % 6 == 0 else 1.0
            c.set(x, y, shade(mix("#6A1020", "#9A2434", rnd.random() * 0.5), ring))
    for x in range(2, size, 7):
        c.set(x, 3, "#E0A0A8")                                # wet glints
    return c


# ---- VFX ----------------------------------------------------------------------------------

def shadow_tendril(w=128, h=64) -> Canvas:
    """Across V: a near-black core, a deep violet-red rim, soft edges with thorny notches. Along U:
    faint ridges, so the ribbon reads as a living thing rather than a beam."""
    c = Canvas(w, h)
    for x in range(w):
        thorn = 0.12 * max(0, math.sin(x / w * math.pi * 8)) ** 6   # barbs every eighth of a tile
        for y in range(h):
            v = abs((y + 0.5 - h / 2) / (h / 2))
            edge = 0.86 + thorn
            if v > edge:
                continue
            a = 1 if v < edge - 0.12 else (edge - v) / 0.12
            rim = max(0.0, (v - 0.45) / 0.4)
            col = mix("#0A0610", "#5A1430", min(1, rim))
            col = shade(col, 0.9 + 0.1 * math.cos(x / w * math.pi * 6))
            c.set(x, y, col, round(255 * a))
    return c


ICONS = {
    "item/crest_worm": crest_worm,
    "item/healing_worm": healing_worm,
    "item/lust_worm": lust_worm,
    "item/spine_worm": spine_worm,
    "item/soul_worm": soul_worm_item,
    "item/alchemy_notes": alchemy_notes,
    "block/worm_pit": worm_pit,
    "block/worm_jar": worm_jar,
    "block/worm_jar_lid": worm_jar_lid,
    "block/worm_cocoon": worm_cocoon,
    "block/giant_worm_cocoon": giant_worm_cocoon,
    "block/soul_worm": soul_worm_block,
    "vfx/shadow_tendril": shadow_tendril,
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
    project = bb.call("create_project", name="textures_phase12_icons", format="java_block")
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
    (HERE / "textures_phase12_icons.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    return failures


if __name__ == "__main__":
    if sys.argv[1:] == ["preview"]:
        preview(HERE / "phase12_icons_preview.png")
    else:
        sys.exit(1 if build() else 0)
