"""Procedural pixel art for Fate: Magecraft (32x32 and 64x64 textures, sprites, VFX).

Every function returns a Canvas: a size and a dict of (x, y) -> (#RRGGBB, alpha). Nothing here
writes files; build_assets.py hands each canvas to Blockbench, which paints it pixel by pixel
with its own brush, exports it into the mod and checks the result.

Design references (browsed, not traced): Rin Tohsaka's faceted jewels; the Azoth Dagger; Kirei's
Black Keys; Kayneth's Volumen Hydrargyrum; the Jeweled Sword Zelretch; Fate magic circles and
crests; Rin's Gandr.
"""
from __future__ import annotations

import math
import random
import zlib
from dataclasses import dataclass, field

from PIL import Image, ImageDraw


# =============================================================================================
# Canvas and helpers
# =============================================================================================

def hexc(rgb) -> str:
    r, g, b = (max(0, min(255, int(round(c)))) for c in rgb)
    return f"#{r:02X}{g:02X}{b:02X}"


def rgb(h: str):
    return int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16)


def mix(a: str, b: str, t: float) -> str:
    ra, rb = rgb(a), rgb(b)
    return hexc([ra[i] + (rb[i] - ra[i]) * t for i in range(3)])


def shade(h: str, f: float) -> str:
    """f < 1 darkens toward black, f > 1 lightens toward white."""
    return mix(h, "#000000", 1 - f) if f <= 1 else mix(h, "#FFFFFF", min(1.0, f - 1))


@dataclass
class Canvas:
    w: int
    h: int
    px: dict = field(default_factory=dict)  # (x, y) -> (hex, alpha)

    def set(self, x, y, color, alpha=255):
        x, y, alpha = int(x), int(y), int(alpha)
        if 0 <= x < self.w and 0 <= y < self.h and alpha > 0:
            self.px[(x, y)] = (color, alpha)

    def get(self, x, y):
        return self.px.get((int(x), int(y)))

    def mask(self, draw_fn) -> set:
        """Rasterise with PIL (no anti-aliasing) and return the covered pixels."""
        im = Image.new("1", (self.w, self.h), 0)
        draw_fn(ImageDraw.Draw(im))
        return {(x, y) for y in range(self.h) for x in range(self.w) if im.getpixel((x, y))}

    def poly(self, pts) -> set:
        return self.mask(lambda d: d.polygon([tuple(p) for p in pts], fill=1, outline=1))

    def line(self, a, b, width=1) -> set:
        return self.mask(lambda d: d.line([tuple(a), tuple(b)], fill=1, width=width))

    def fill(self, pixels, color, alpha=255):
        for (x, y) in pixels:
            self.set(x, y, color, alpha)

    def outline(self, color, alpha=255, diagonal=False):
        """Ring every opaque shape with a 1px border on transparent neighbours."""
        filled = {p for p, (_, a) in self.px.items() if a >= 160}
        dirs = [(1, 0), (-1, 0), (0, 1), (0, -1)] + ([(1, 1), (1, -1), (-1, 1), (-1, -1)] if diagonal else [])
        ring = set()
        for (x, y) in filled:
            for dx, dy in dirs:
                q = (x + dx, y + dy)
                if q not in self.px and 0 <= q[0] < self.w and 0 <= q[1] < self.h:
                    ring.add(q)
        self.fill(ring, color, alpha)

    def sparkle(self, x, y, color="#FFFFFF", arm=1):
        self.set(x, y, color)
        for i in range(1, arm + 1):
            a = 255 if i == 1 else 150
            for dx, dy in ((i, 0), (-i, 0), (0, i), (0, -i)):
                if (x + dx, y + dy) not in self.px:
                    self.set(x + dx, y + dy, color, a)


def facet_tone(normal, light=(-0.6, -0.8)) -> float:
    """Light from the upper left: 0 (shadow) .. 1 (lit)."""
    nx, ny = normal
    n = math.hypot(nx, ny) or 1
    return max(0.0, min(1.0, 0.5 + 0.5 * ((nx * light[0] + ny * light[1]) / n)))


# =============================================================================================
# Gems (32x32 icons and 64x64 3D-model textures share the palettes)
# =============================================================================================

GEMS = {
    #               deep       base       light      table      outline
    "cut_quartz":   ("#8E8A99", "#C9C6D2", "#EDEBF3", "#F7F6FB", "#4E4A57"),
    "cut_diamond":  ("#2E8FA3", "#6FD3E2", "#BDF4F8", "#E6FDFE", "#174E5C"),
    "cut_amethyst": ("#4E2486", "#8E54CF", "#C496F2", "#B07FE6", "#2A1245"),
    "cut_emerald":  ("#0E6B39", "#1FB062", "#63E39E", "#3BCF7E", "#073A1F"),
    "ruby":         ("#7A0A22", "#CC1B40", "#FF6683", "#EE3557", "#3E0410"),
    "sapphire":     ("#132E86", "#2C5ED2", "#77A2FF", "#4A7EF0", "#0A1748"),
    "topaz":        ("#8C4C07", "#E2921A", "#FFCB66", "#F7B43A", "#522A03"),
    "jade":         ("#1E5A3A", "#3FAF7A", "#8FE0B0", "#5FC890", "#0E3220"),
}
GEM_COLOR = {k: v[1] for k, v in GEMS.items()}


def gem_tone(name: str, t: float) -> str:
    deep, base, light, _, _ = GEMS[name]
    return mix(deep, base, t / 0.5) if t < 0.5 else mix(base, light, (t - 0.5) / 0.5)


def regular(cx, cy, rx, ry, n, rot=0.0):
    return [(cx + rx * math.cos(rot + 2 * math.pi * i / n), cy + ry * math.sin(rot + 2 * math.pi * i / n)) for i in range(n)]


def faceted_top(c: Canvas, name: str, girdle, table):
    """Top-view cut: a table polygon inside a girdle polygon with the same vertex count; each band
    between them becomes two triangular facets toned by their outward normal."""
    _, _, light, table_c, edge = GEMS[name]
    n = len(girdle)
    cx = sum(p[0] for p in table) / n
    cy = sum(p[1] for p in table) / n
    for i in range(n):
        g0, g1 = girdle[i], girdle[(i + 1) % n]
        t0, t1 = table[i], table[(i + 1) % n]
        mid = ((g0[0] + g1[0]) / 2 - cx, (g0[1] + g1[1]) / 2 - cy)
        tone = facet_tone(mid)
        c.fill(c.poly([t0, g0, g1]), gem_tone(name, min(1, tone + 0.08)))
        c.fill(c.poly([t0, g1, t1]), gem_tone(name, max(0, tone - 0.08)))
    # table: a glassy gradient (lit upper-left to mid-tone lower-right), not a flat blob
    tx0, ty0 = min(p[0] for p in table), min(p[1] for p in table)
    tx1, ty1 = max(p[0] for p in table), max(p[1] for p in table)
    for (x, y) in c.poly(table):
        k = ((x - tx0) / max(1, tx1 - tx0) + (y - ty0) / max(1, ty1 - ty0)) / 2
        c.set(x, y, mix(table_c, gem_tone(name, 0.45), k * 0.85))
    # facet edges, a shade darker, for the cut lines
    for i in range(n):
        for p in c.line(table[i], girdle[i]):
            if p in c.px:
                col, _ = c.px[p]
                c.set(*p, shade(col, 0.82))
    # streak of light across the table and a glint
    x0, y0 = min(p[0] for p in table), min(p[1] for p in table)
    for i in range(int(c.w * 0.18)):
        for p in [(x0 + 1 + i, y0 + 1 + i * 0.4)]:
            if c.get(*p) and c.get(*p)[0] == table_c:
                c.set(*p, light)
    c.outline(edge)


def gem_icon(name: str, size=32) -> Canvas:
    c = Canvas(size, size)
    s = size / 32
    if name in ("cut_quartz", "cut_diamond"):          # brilliant, side profile
        _, base, light, table_c, edge = GEMS[name]
        top, girdle_y, point = 7 * s, 13 * s, 28 * s
        xl, xr, tl, tr = 2 * s, 29 * s, 8 * s, 23 * s
        crown = c.poly([(tl, top), (tr, top), (xr, girdle_y), (xl, girdle_y)])
        pav = c.poly([(xl, girdle_y + 1 * s), (xr, girdle_y + 1 * s), (15.5 * s, point)])
        for (x, y) in crown:
            u = (x - xl) / (xr - xl)
            band = int(u * 6)
            t = [0.95, 0.75, 0.9, 0.62, 0.45, 0.3][min(5, band)]
            if y < top + 2 * s and tl + 1 <= x <= tr - 1: t = 1.1
            c.set(x, y, table_c if t > 1 else gem_tone(name, t))
        for (x, y) in pav:
            u = (x - xl) / (xr - xl)
            band = int(u * 5)
            t = [0.72, 0.55, 0.42, 0.3, 0.18][min(4, band)]
            c.set(x, y, gem_tone(name, t))
        for x in range(int(xl), int(xr) + 1):
            c.set(x, girdle_y, light)
        c.outline(edge)
        c.sparkle(int(25 * s), int(4 * s), arm=2 if size >= 32 else 1)
        c.set(int(11 * s), int(9 * s), "#FFFFFF")
    elif name == "cut_emerald":                         # step cut
        outer = [(4, 6), (27, 6), (29, 8), (29, 24), (27, 26), (4, 26), (2, 24), (2, 8)]
        mid_ = [(7, 9), (24, 9), (26, 11), (26, 21), (24, 23), (7, 23), (5, 21), (5, 11)]
        table = [(10, 12), (21, 12), (22, 13), (22, 19), (21, 20), (10, 20), (9, 19), (9, 13)]
        sc = lambda pts: [(x * s, y * s) for x, y in pts]
        faceted_top(c, name, sc(outer), sc(mid_))
        faceted_top_inner = Canvas(size, size)
        faceted_top(faceted_top_inner, name, sc(mid_), sc(table))
        for p, v in faceted_top_inner.px.items():
            if p in c.px and v[0] != GEMS[name][4]:
                c.px[p] = v
        c.sparkle(int(27 * s), int(3 * s), arm=2)
    elif name == "cut_amethyst":                        # pear
        girdle = []
        for i in range(16):
            a = 2 * math.pi * i / 16 - math.pi / 2
            r = 1.0
            x, y = math.cos(a), math.sin(a)
            if y < 0:  # narrow toward the tip at the top
                x *= 1 + y * 0.55
                y *= 1.35
            girdle.append((15.5 * s + x * 11 * s * r, 17 * s + y * 11 * s))
        table = [(15.5 * s + (gx - 15.5 * s) * 0.45, 17.5 * s + (gy - 17 * s) * 0.45) for gx, gy in girdle]
        faceted_top(c, name, girdle, table)
        c.sparkle(int(24 * s), int(5 * s), arm=2)
    else:                                               # ruby / sapphire / topaz: faceted cushion
        girdle = regular(15.5 * s, 16 * s, 13.5 * s, 12 * s, 16, rot=math.pi / 16)
        table = regular(15.5 * s, 15.5 * s, 6.5 * s, 5.5 * s, 16, rot=math.pi / 16)
        # octagonal table reads better than a 16-gon at this size
        table = [table[i - (i % 2)] for i in range(16)]
        faceted_top(c, name, girdle, table)
        c.sparkle(int(26 * s), int(4 * s), arm=2)
    return c


def gem_material(name: str, size=64) -> Canvas:
    """64x64 texture for the 3D gem models: four 32x32 swatches (table, light facet, mid facet,
    dark facet), each with facet lines and glints so cube faces read as cut stone."""
    c = Canvas(size, size)
    deep, base, light, table_c, edge = GEMS[name]
    tones = [table_c, gem_tone(name, 0.85), gem_tone(name, 0.55), gem_tone(name, 0.25)]
    for k, tone in enumerate(tones):
        ox, oy = (k % 2) * 32, (k // 2) * 32
        for y in range(32):
            for x in range(32):
                # gentle diagonal gradient + faint facet lines every 8px
                g = 1.0 + 0.10 * ((x + y) / 62 - 0.5) * -2
                col = shade(tone, g)
                if (x + y) % 16 == 0 or (x - y) % 16 == 0:
                    col = shade(col, 0.9)
                c.set(ox + x, oy + y, col)
        c.sparkle(ox + 6, oy + 6, light if k else "#FFFFFF", arm=1)
        c.set(ox + 22, oy + 20, "#FFFFFF", 180)
    return c


# =============================================================================================
# Ores (32x32): vanilla base upscaled, gems set in sockets
# =============================================================================================

ORE_SPOTS = [(4, 4), (21, 3), (11, 12), (24, 14), (4, 21), (16, 24), (26, 26)]


def ore(base_png: Image.Image, gem: str, flip: int) -> Canvas:
    c = Canvas(32, 32)
    base = base_png.convert("RGBA").resize((32, 32), Image.NEAREST)
    for y in range(32):
        for x in range(32):
            r, g, b, a = base.getpixel((x, y))
            c.set(x, y, hexc((r, g, b)), 255)
    rnd = random.Random(zlib.crc32(gem.encode()))  # stable across runs (str hash is salted)
    spots = ORE_SPOTS if flip == 0 else [(31 - x, y) for x, y in ORE_SPOTS] if flip == 1 else [(y, 31 - x) for x, y in ORE_SPOTS]
    deep, base_c, light, table_c, edge = GEMS[gem]
    for (sx, sy) in spots:
        size = rnd.choice([3, 4, 4, 5])
        # dark socket
        for dy in range(-1, size + 1):
            for dx in range(-1, size + 1):
                if abs(dx - size / 2 + 0.5) + abs(dy - size / 2 + 0.5) <= size / 2 + 1:
                    col, _ = c.get(sx + dx, sy + dy) or ("#000000", 0)
                    c.set(sx + dx, sy + dy, shade(col, 0.55))
        for dy in range(size):
            for dx in range(size):
                if abs(dx - size / 2 + 0.5) + abs(dy - size / 2 + 0.5) <= size / 2 + 0.3:
                    t = 1 - (dx + dy) / (2 * size)
                    c.set(sx + dx, sy + dy, gem_tone(gem, 0.25 + 0.7 * t))
        c.set(sx, sy, light)
        if size >= 3: c.set(sx + 1, sy, "#FFFFFF")
    return c


# =============================================================================================
# Magic Crest (32x32)
# =============================================================================================

def magic_crest(size=32) -> Canvas:
    c = Canvas(size, size)
    cx = cy = (size - 1) / 2
    R = size / 2 - 1
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy)
            if r > R: continue
            if r > R - 1.2: c.set(x, y, "#12070A")
            elif r > R - 3.4: c.set(x, y, mix("#1C8A5E", "#46F2AE", 0.5 + 0.5 * math.sin(math.atan2(y - cy, x - cx) * 6)))
            elif r > R - 4.4: c.set(x, y, "#12070A")
            else: c.set(x, y, mix("#2A0A12", "#4A1220", r / R))
    # hexagram of circuit lines
    for k in range(2):
        pts = [(cx + (R - 5) * math.sin(math.radians(120 * i + 60 * k)), cy - (R - 5) * math.cos(math.radians(120 * i + 60 * k))) for i in range(3)]
        for i in range(3):
            for p in c.line(pts[i], pts[(i + 1) % 3]):
                c.set(*p, "#3BE8A0")
    for p in c.mask(lambda d: d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], outline=1)):
        c.set(*p, "#9FFFD6")
    for p in c.mask(lambda d: d.ellipse([cx - 1, cy - 1, cx + 1, cy + 1], fill=1)):
        c.set(*p, "#E8FFF4")
    return c


# =============================================================================================
# Blades (64x64 icons): drawn in blade space (u along, v across) and rotated 45 degrees
# =============================================================================================

def blade_space(c: Canvas, origin, angle_deg=-45):
    a = math.radians(angle_deg)
    ox, oy = origin
    def to_px(u, v):
        return (ox + u * math.cos(a) - v * math.sin(a), oy + u * math.sin(a) + v * math.cos(a))
    return to_px


def shaded_band(c: Canvas, to_px, u0, u1, half_width_fn, color_fn, step=0.25):
    """Fill the band u0..u1, |v| <= half_width(u), colour picked per (u, v)."""
    u = u0
    while u <= u1:
        hw = half_width_fn(u)
        v = -hw
        while v <= hw:
            x, y = to_px(u, v)
            c.set(round(x), round(y), color_fn(u, v, hw))
            v += step
        u += step


def azoth_dagger(size=64) -> Canvas:
    """Azoth Sword (TYPE-MOON wiki: Fate/stay night weapon art): a broad double-edged steel blade
    with a violet sheen, a dark bronze cross guard that droops slightly, a dark wrapped grip, and a
    bronze pommel holding the red jewel carved "AZOTH"."""
    c = Canvas(size, size)
    P = blade_space(c, (12, 52))
    L = 40
    def blade_col(u, v, hw):
        k = v / max(hw, 0.01)
        if abs(k) < 0.12: return "#FFFFFF"
        if k < 0: return mix("#F1EEFA", "#C6BCE4", -k)
        return mix("#A99BD6", "#5E4F94", k)
    shaded_band(c, P, 10, 10 + L, lambda u: max(0.6, 4.4 * (1 - (u - 10) / L) ** 0.75), blade_col)
    def guard_col(u, v, hw):
        return mix("#B8925A", "#4A3418", (v / hw + 1) / 2) if abs(v) < hw - 1 else "#3A2810"
    shaded_band(c, P, 8.4, 10.6, lambda u: 8.0, guard_col)
    for vv in (-8, -7.2, 7.2, 8):             # drooping quillon tips
        x, y = P(7.6, vv); c.set(round(x), round(y), "#8C6A36")
    shaded_band(c, P, -1, 8.4, lambda u: 2.0, lambda u, v, hw: ("#4A3420" if int(u * 1.4) % 2 else "#2A1C10") if v < hw * 0.5 else "#1A1008")
    shaded_band(c, P, -3.5, -1, lambda u: 2.8, lambda u, v, hw: mix("#B8925A", "#4A3418", (v / hw + 1) / 2))
    cx, cy = P(-5.2, 0)
    for p in c.mask(lambda d: d.ellipse([cx - 2.6, cy - 2.6, cx + 2.6, cy + 2.6], fill=1)):
        c.set(*p, mix("#FF5A72", "#7A0A22", (p[0] - cx + p[1] - cy + 5) / 10))
    c.set(round(cx) - 1, round(cy) - 1, "#FFFFFF")
    c.outline("#1A1420")
    tip = P(10 + L, 0)
    c.sparkle(round(tip[0]) + 1, round(tip[1]) - 1, "#F3E6FF", arm=2)
    return c


def black_key(size=64) -> Canvas:
    c = Canvas(size, size)
    P = blade_space(c, (10, 54))
    blade_len = 52
    def col(u, v, hw):
        k = v / max(hw, 0.01)
        if abs(k) < 0.3: return "#5C6673"        # fuller groove
        return "#F4F6FA" if k < 0 else "#A3ACB8"
    shaded_band(c, P, 8, 8 + blade_len, lambda u: 1.6 if u < 8 + blade_len - 6 else 1.6 * (8 + blade_len - u) / 6, col)
    shaded_band(c, P, 6.2, 8, lambda u: 4.2, lambda u, v, hw: mix("#E2E6EC", "#7C8592", (v / hw + 1) / 2))
    shaded_band(c, P, -4, 6.2, lambda u: 1.8, lambda u, v, hw: ("#A3192A" if int(u) % 3 else "#6E0E1B") if v < 0.6 else "#4E0A12")
    shaded_band(c, P, -6, -4, lambda u: 2.4, lambda u, v, hw: "#C9CFD8" if v < 0 else "#7C8592")
    c.outline("#20242C")
    return c


def zelretch(size=64) -> Canvas:
    """Jeweled Sword Zelretch (TYPE-MOON wiki): a broad leaf-shaped faceted crystal blade, widest
    near the middle, rising from a petal-like crystal collar on a slender silver shaft - "while it is
    called a sword its true form is that of a staff". No cross guard."""
    import colorsys
    c = Canvas(size, size)
    P = blade_space(c, (9, 55))
    base, L = 15, 37
    def hw_fn(u):
        k = (u - base) / L
        return max(0.6, 6.2 * math.sin(math.pi * min(1, k * 0.92 + 0.08)) ** 0.8 * (1 - k * 0.35))
    def col(u, v, hw):
        k = v / max(hw, 0.01)
        facet = int((u * 0.5 + abs(v) * 1.3)) % 3
        if abs(k) < 0.1: return "#FFFFFF"
        tones = ["#FFFFFF", "#E6F4FF", "#C9D3F2"] if k < 0 else ["#D2DBF5", "#B4C0EA", "#97A4D8"]
        col_ = tones[facet]
        if abs(k) > 0.86:  # thin prismatic rim
            hue = (u * 0.035) % 1
            col_ = hexc([255 * x for x in colorsys.hsv_to_rgb(hue, 0.35, 1)])
        return col_
    shaded_band(c, P, base, base + L, hw_fn, col)
    # petal collar: a ring of crystal petals where blade meets shaft
    for i, vv in enumerate((-4.5, -2.5, 0, 2.5, 4.5)):
        for t in range(4):
            x, y = P(base - 1 - t * 0.6, vv * (1 - t * 0.18))
            c.set(round(x), round(y), ["#FFFFFF", "#DDEBFF", "#B9C8EE", "#8E9CCB"][t])
    # slender silver shaft and end knob
    shaded_band(c, P, -4, base - 2, lambda u: 1.2, lambda u, v, hw: "#F2F5FA" if v < 0 else "#8A93A0")
    cx, cy = P(-5.5, 0)
    for p in c.mask(lambda d: d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=1)):
        c.set(*p, mix("#FFFFFF", "#8A93A0", (p[0] - cx + p[1] - cy + 4) / 8))
    c.outline("#2A2840")
    for u in (24, 34, 44):
        x, y = P(u, -hw_fn(u) - 1.6)
        c.sparkle(round(x), round(y), "#FFFFFF", arm=1)
    return c


def volumen(size=64) -> Canvas:
    """Volumen Hydrargyrum (TYPE-MOON wiki): mercury Kayneth carries in a large porcelain vase; it
    oozes from the mouth and forms a mirror-sheened ball with tentacles. Image colour: brass."""
    c = Canvas(size, size)
    # porcelain vase (lower half)
    vx = 30
    def vase_hw(y):
        if y >= 58: return 7                                         # foot
        if y >= 38: return 5 + 9 * math.sin(math.pi * (y - 37) / 21)  # round belly
        if y >= 35: return 4.5                                       # neck
        return 6.5                                                   # lip
    for y in range(33, 61):
        hw = vase_hw(y)
        for x in range(int(vx - hw), int(vx + hw) + 1):
            k = min(1.0, max(0.0, (x - (vx - hw)) / max(1, 2 * hw)))
            col = mix("#FFFFFF", "#B9C2CC", k ** 1.4)
            if y in (40, 41):        # brass band at the shoulder
                col = mix("#F2D27A", "#8C6418", k)
            if 46 <= y <= 52 and abs(x - vx) < 8 and (x + y) % 4 == 0:
                col = "#5A7FC8"      # blue glaze motif
            c.set(x, y, col)
    # mercury welling from the mouth into a mirror ball
    cx, cy, R = 30, 20, 13
    for y in range(size):
        for x in range(size):
            dx, dy = (x - cx) / R, (y - cy) / R
            if dx * dx + dy * dy > 1: continue
            ry = dy * 1.6 - 0.25
            if ry < -0.15: col = mix("#F4F8FC", "#B9CADB", (ry + 1) / 0.85)
            elif ry < 0.05: col = mix("#3A404A", "#596170", (ry + 0.15) / 0.2)
            else: col = mix("#8E96A2", "#4C5360", min(1, ry))
            c.set(x, y, shade(col, 0.8 + 0.3 * math.sqrt(max(0, 1 - dx * dx - dy * dy))))
    for x in range(26, 35):          # neck of mercury into the vase mouth
        for y in range(31, 35):
            c.set(x, y, mix("#C9D1D9", "#596170", (x - 26) / 8))
    for p in c.mask(lambda d: d.ellipse([cx - 8, cy - 9, cx - 3, cy - 5], fill=1)):
        c.set(*p, "#FFFFFF")
    def tendril(p0, p1, p2, w0, w1):
        for i in range(60):
            t = i / 59
            x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0]
            y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1]
            w = w0 + (w1 - w0) * t
            for q in c.mask(lambda d: d.ellipse([x - w, y - w, x + w, y + w], fill=1)):
                c.set(*q, mix("#E8EEF4", "#7C8592", (q[0] - x + w) / (2 * w + 0.01)))
    tendril((40, 12), (52, 4), (60, 6), 2.6, 0.7)
    tendril((19, 14), (8, 6), (4, 14), 2.0, 0.6)
    c.outline("#262A31")
    return c


# =============================================================================================

def soft_dot(size, radius, core=1.0, cx=None, cy=None, color="#FFFFFF") -> Canvas:
    c = Canvas(size, size)
    cx = (size - 1) / 2 if cx is None else cx
    cy = (size - 1) / 2 if cy is None else cy
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy) / radius
            if r < 1:
                a = 255 * (1 - r) ** 1.6 * core
                c.set(x, y, mix(color, "#FFFFFF", max(0, 1 - r * 2)), max(0, min(255, a)))
    return c


def prana_mote(frame: int) -> Canvas:
    return soft_dot(16, 7.5 - frame * 1.3, color="#E8E8E8")


def circuit_spark(frame: int) -> Canvas:
    """A thin bright filament with a small hot core, shrinking over 4 frames."""
    c = Canvas(16, 16)
    L = 7 - frame * 1.6
    for i in range(-int(L), int(L) + 1):
        a = 255 * (1 - abs(i) / (L + 1)) ** 0.7
        c.set(7 + i, 7, "#FFFFFF", a)
        c.set(7 + i, 8, "#FFFFFF", a * 0.45)
        if abs(i) <= L / 2.5:
            c.set(7, 7 + i, "#FFFFFF", a * 0.7)
    for (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)):
        c.set(x, y, "#FFFFFF", 255)
    return c


def gem_shard(variant: int) -> Canvas:
    c = Canvas(16, 16)
    shapes = [
        [(7, 1), (12, 6), (9, 14), (4, 9)],
        [(3, 4), (12, 2), (13, 9), (6, 13)],
        [(8, 2), (14, 10), (8, 14), (2, 8)],
        [(2, 6), (8, 1), (13, 5), (11, 13), (4, 12)],
    ]
    pts = shapes[variant]
    cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts)
    for i in range(len(pts)):
        a, b = pts[i], pts[(i + 1) % len(pts)]
        tone = facet_tone(((a[0] + b[0]) / 2 - cx, (a[1] + b[1]) / 2 - cy))
        c.fill(c.poly([(cx, cy), a, b]), mix("#6A6A6A", "#FFFFFF", tone))
    c.outline("#3A3A3A")
    c.set(int(cx) - 1, int(cy) - 1, "#FFFFFF")
    return c


GLYPHS = [  # rune strokes on a 16x16 grid
    [((4, 3), (4, 12)), ((4, 3), (11, 7)), ((4, 8), (11, 12))],
    [((8, 2), (8, 13)), ((4, 5), (12, 5)), ((4, 10), (12, 10))],
    [((3, 12), (8, 3)), ((8, 3), (13, 12)), ((5, 8), (11, 8))],
    [((4, 4), (12, 12)), ((12, 4), (4, 12)), ((8, 2), (8, 6))],
    [((5, 2), (5, 13)), ((5, 7), (11, 3)), ((5, 7), (11, 13))],
    [((3, 8), (13, 8)), ((8, 3), (8, 13)), ((4, 4), (6, 6)), ((10, 10), (12, 12))],
]


def aria_glyph(variant: int) -> Canvas:
    c = Canvas(16, 16)
    for a, b in GLYPHS[variant]:
        for p in c.line(a, b, width=1):
            c.set(*p, "#FFFFFF")
    # soft halo so it glows
    halo = set()
    for (x, y) in list(c.px):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if (x + dx, y + dy) not in c.px:
                    halo.add((x + dx, y + dy))
    c.fill(halo, "#FFFFFF", 90)
    return c


def mercury_drop(frame: int) -> Canvas:
    c = Canvas(16, 16)
    r = 5 - frame
    cy = 9
    for p in c.mask(lambda d: d.ellipse([8 - r, cy - r, 8 + r, cy + r], fill=1)):
        dx, dy = p[0] - 8, p[1] - cy
        c.set(*p, mix("#F4F8FC", "#4C5360", (dx + dy + 2 * r) / (4 * r + 0.01)))
    if r >= 3:
        for p in c.poly([(8, cy - r - 3), (8 - r * 0.6, cy - r + 1), (8 + r * 0.6, cy - r + 1)]):
            c.set(*p, "#C9D1D9")
    c.set(8 - r // 2, cy - r // 2, "#FFFFFF")
    c.outline("#262A31", 200)
    return c


def curse_smoke(frame: int) -> Canvas:
    c = Canvas(16, 16)
    rnd = random.Random(frame * 31 + 5)
    puffs = [(rnd.uniform(5, 11), rnd.uniform(5, 11), rnd.uniform(2.5, 4.5)) for _ in range(4)]
    for y in range(16):
        for x in range(16):
            a = 0
            for (px_, py_, pr) in puffs:
                r = math.hypot(x - px_, y - py_) / (pr + frame * 0.6)
                if r < 1: a = max(a, 1 - r)
            if a > 0:
                col = mix("#B5122E", "#1A0508", min(1, 0.35 + frame * 0.2 + (1 - a) * 0.5))
                c.set(x, y, col, 255 * a ** 0.8 * (1 - frame * 0.15))
    return c


# =============================================================================================
# Rendered-VFX textures
# =============================================================================================

def magic_circle(size=64) -> Canvas:
    """White line art (tinted gold in game): double ring, rune ticks, pentagram, inner ring."""
    c = Canvas(size, size)
    cx = cy = (size - 1) / 2
    R = size / 2 - 1
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy)
            ang = math.atan2(y - cy, x - cx)
            if R - 1.2 <= r <= R: c.set(x, y, "#FFFFFF")
            elif R - 5.5 <= r <= R - 4.5: c.set(x, y, "#FFFFFF")
            elif R - 4.4 < r < R - 1.3:
                # rune band: ticks and dots
                k = (ang + math.pi) / (2 * math.pi) * 40
                if abs(k - round(k)) < 0.12 or (int(k) % 5 == 0 and abs(k - int(k) - 0.5) < 0.2):
                    c.set(x, y, "#FFFFFF", 220)
                else:
                    c.set(x, y, "#FFFFFF", 40)
            elif 7.5 <= r <= 8.5: c.set(x, y, "#FFFFFF")
    pts = [(cx + (R - 6) * math.sin(math.radians(72 * i)), cy - (R - 6) * math.cos(math.radians(72 * i))) for i in range(5)]
    for i in range(5):
        for p in c.line(pts[i], pts[(i + 2) % 5]):
            c.set(*p, "#FFFFFF")
    for p in pts:
        for q in c.mask(lambda d: d.ellipse([p[0] - 1.5, p[1] - 1.5, p[0] + 1.5, p[1] + 1.5], fill=1)):
            c.set(*q, "#FFFFFF")
    for q in c.mask(lambda d: d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=1)):
        c.set(*q, "#FFFFFF")
    # faint fill so the disc reads as a glowing plane
    for y in range(size):
        for x in range(size):
            if (x, y) not in c.px and math.hypot(x - cx, y - cy) < R:
                c.set(x, y, "#FFFFFF", 22)
    return c


def aria_ring(size=64) -> Canvas:
    """Gold-and-crimson inner ring of glyphs (drawn untinted)."""
    c = Canvas(size, size)
    cx = cy = (size - 1) / 2
    R = size / 2 - 2
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy)
            if R - 1 <= r <= R: c.set(x, y, "#FFD98A")
            elif R - 9 <= r <= R - 8: c.set(x, y, "#E2364C")
    for i in range(8):
        a = 2 * math.pi * i / 8
        gx, gy = cx + (R - 4.5) * math.cos(a), cy + (R - 4.5) * math.sin(a)
        for (p0, p1) in GLYPHS[i % len(GLYPHS)]:
            s = 0.32
            A = (gx + (p0[0] - 8) * s, gy + (p0[1] - 8) * s)
            Bp = (gx + (p1[0] - 8) * s, gy + (p1[1] - 8) * s)
            for p in c.line(A, Bp):
                c.set(*p, "#FFF1C2")
    for i in range(4):
        a = 2 * math.pi * i / 4 + math.pi / 4
        A = (cx + (R - 9) * math.cos(a), cy + (R - 9) * math.sin(a))
        Bp = (cx + (R - 9) * math.cos(a + math.pi / 2), cy + (R - 9) * math.sin(a + math.pi / 2))
        for p in c.line(A, Bp):
            c.set(*p, "#E2364C", 200)
    return c


def shockwave(size=64) -> Canvas:
    c = Canvas(size, size)
    cx = cy = (size - 1) / 2
    R = size / 2 - 1
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy) / R
            if r <= 1:
                a = math.exp(-((r - 0.86) / 0.07) ** 2) * 255 + math.exp(-((r - 0.6) / 0.12) ** 2) * 60
                if a > 3:
                    c.set(x, y, "#FFFFFF", min(255, a))
    return c


def glow(size=32) -> Canvas:
    return soft_dot(size, size / 2, color="#FFFFFF")


def beam(size=32) -> Canvas:
    """Across V: soft edges, white core, prismatic fringes. Along U: faint facet banding."""
    import colorsys
    c = Canvas(size, size)
    for y in range(size):
        v = (y - (size - 1) / 2) / (size / 2)
        a = max(0, 1 - abs(v) ** 1.5)
        for x in range(size):
            if abs(v) < 0.25:
                col = "#FFFFFF"
            else:
                hue = (x / size + abs(v) * 0.6) % 1
                col = hexc([255 * k for k in colorsys.hsv_to_rgb(hue, 0.5 * abs(v) + 0.15, 1)])
            band = 0.85 + 0.15 * math.cos(x / size * math.pi * 4)
            c.set(x, y, col, 255 * a * band)
    return c


def gandr_trail(w=32, h=16) -> Canvas:
    """Hazy black smoke with a crimson edge glow."""
    c = Canvas(w, h)
    for y in range(h):
        v = abs((y - (h - 1) / 2) / (h / 2))
        for x in range(w):
            a = (1 - v ** 1.3) * 230
            col = mix("#1A0406", "#C21F35", min(1, v * 1.4))
            if a > 0:
                c.set(x, y, col, a)
    return c


def gandr_material(size=64) -> Canvas:
    """Gandr (TYPE-MOON wiki): "a hazy black orb". Rows run top to bottom of the 3D orb, so each
    slice of the model samples its own height: black body, crimson curse veins, a smouldering band."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            u, v = x / size, y / size
            vein = math.sin((u * 5 + v * 3) * math.pi + math.sin(v * 7) * 1.4)
            band = math.exp(-((v - 0.55) / 0.18) ** 2)
            col = mix("#050203", "#1E0508", 0.5 + 0.5 * math.sin(u * 9 + v * 4))
            col = mix(col, "#5A0A16", band * 0.6)
            if abs(vein) < 0.07: col = mix("#B5122E", "#FF5A70", band)
            c.set(x, y, col)
    return c


# =============================================================================================

def swatch(c: Canvas, ox, oy, w, h, fn):
    for y in range(h):
        for x in range(w):
            col = fn(x / max(1, w - 1), y / max(1, h - 1), x, y)
            if col: c.set(ox + x, oy + y, *(col if isinstance(col, tuple) else (col,)))


def blade_material(left, mid, right, ridge="#FFFFFF") -> callable:
    """Across the blade along U (edge, ridge, edge); constant along V (the blade's length), so
    segments of one blade join seamlessly and any length of strip reads the same."""
    def fn(u, v, x, y):
        if abs(u - 0.5) < 0.07: return ridge
        col = mix(left, mid, u * 2) if u < 0.5 else mix(mid, right, (u - 0.5) * 2)
        return shade(col, 1.04) if x % 11 == 3 else col   # faint lengthwise grind lines
    return fn


def metal(light, dark):
    return lambda u, v, x, y: mix(light, dark, v) if (x + y) % 7 else shade(mix(light, dark, v), 1.12)


def wrap(c1, c2, period=3):
    return lambda u, v, x, y: c1 if (y // period) % 2 == 0 else c2


def gem_swatch(light, dark):
    return lambda u, v, x, y: "#FFFFFF" if (x, y) == (2, 2) else mix(light, dark, (u + v) / 2)


def code_material(kind: str) -> Canvas:
    """Each model's 64x64 atlas: blade (0,0 32x32, gradient across U), metal (32,0 32x16),
    grip (32,16 32x16), jewel (0,32 16x16), accent (16,32 16x16), dark (32,32 16x16),
    glow (48,32 16x16). For Volumen the blade slot holds the quicksilver reflection, with rows
    running top to bottom of the sphere."""
    c = Canvas(64, 64)
    if kind == "azoth_dagger":   # steel with violet sheen, dark bronze furniture, red jewel
        swatch(c, 0, 0, 32, 32, blade_material("#F1EEFA", "#C6BCE4", "#5E4F94"))
        swatch(c, 32, 0, 32, 16, metal("#B8925A", "#4A3418"))
        swatch(c, 32, 16, 32, 16, wrap("#4A3420", "#2A1C10"))
        swatch(c, 0, 32, 16, 16, gem_swatch("#FF6A88", "#7A0A22"))
        swatch(c, 16, 32, 16, 16, metal("#9C7A44", "#3E2C14"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#1A1008")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#E2DAF6", u))
    elif kind == "black_key":    # silver needle, short crimson hilt and cross
        swatch(c, 0, 0, 32, 32, blade_material("#F4F6FA", "#C3CAD4", "#6C7582", ridge="#5C6673"))
        swatch(c, 32, 0, 32, 16, metal("#E2E6EC", "#7C8592"))
        swatch(c, 32, 16, 32, 16, wrap("#A3192A", "#6E0E1B", 2))
        swatch(c, 0, 32, 16, 16, gem_swatch("#E2E6EC", "#7C8592"))
        swatch(c, 16, 32, 16, 16, metal("#C9CFD8", "#7C8592"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#4E0A12")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#DDE2EA", u))
    elif kind == "jeweled_sword_zelretch":   # clear faceted crystal, silver staff shaft
        def crystal(u, v, x, y):
            facet = ((x // 4) + (y // 6)) % 3
            k = abs(u - 0.5) * 2
            tones = ["#FFFFFF", "#E6F4FF", "#C9D3F2"] if u < 0.5 else ["#D2DBF5", "#B4C0EA", "#97A4D8"]
            col = tones[facet] if k > 0.12 else "#FFFFFF"
            if k > 0.9:
                import colorsys
                col = hexc([255 * q for q in colorsys.hsv_to_rgb((y / 32) % 1, 0.3, 1)])
            return col
        swatch(c, 0, 0, 32, 32, crystal)
        swatch(c, 32, 0, 32, 16, metal("#F2F5FA", "#8A93A0"))
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#E8ECF2", "#7C8592", v))
        swatch(c, 0, 32, 16, 16, gem_swatch("#FFFFFF", "#9FB4E6"))
        swatch(c, 16, 32, 16, 16, gem_swatch("#EAF4FF", "#B9C8EE"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#5A6270")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#DDEBFF", u))
    elif kind == "volumen_hydrargyrum":      # quicksilver, porcelain vase, brass band
        def quicksilver(u, v, x, y):
            ry = v * 1.6 - 0.6
            if ry < -0.15: return mix("#F4F8FC", "#B9CADB", (ry + 1) / 0.85)
            if ry < 0.05: return mix("#3A404A", "#596170", (ry + 0.15) / 0.2)
            return mix("#8E96A2", "#4C5360", min(1, ry))
        swatch(c, 0, 0, 32, 32, quicksilver)
        swatch(c, 32, 0, 32, 16, metal("#F2D27A", "#8C6418"))                       # brass
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: "#5A7FC8" if (x + y) % 6 == 0 and 3 < y < 12
               else mix("#FFFFFF", "#C9D0D8", u ** 1.5))                            # porcelain + glaze
        swatch(c, 0, 32, 16, 16, gem_swatch("#FFFFFF", "#9AA4B0"))
        swatch(c, 16, 32, 16, 16, lambda u, v, x, y: mix("#E8ECF0", "#AEB6C0", v))  # porcelain shade
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#1E2228")                      # vase mouth
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#E8EEF4", u))
    swatch(c, 0, 48, 64, 16, lambda u, v, x, y: mix("#2A2A30", "#18181C", v))
    return c


# =============================================================================================

def table_top(base: Image.Image) -> Canvas:
    c = Canvas(32, 32)
    b = base.convert("RGBA").resize((32, 32), Image.NEAREST)
    for y in range(32):
        for x in range(32):
            r, g, bb, _ = b.getpixel((x, y))
            c.set(x, y, hexc((r, g, bb)))
    cx = cy = 15.5
    for y in range(32):
        for x in range(32):
            r = math.hypot(x - cx, y - cy)
            if 13.0 <= r < 14.2: c.set(x, y, "#C21F35")
            elif 10.4 <= r < 11.2: c.set(x, y, "#8E1426")
            elif 11.2 <= r < 13.0:
                ang = math.atan2(y - cy, x - cx)
                k = (ang + math.pi) / (2 * math.pi) * 24
                if abs(k - round(k)) < 0.15: c.set(x, y, "#E2364C")
    pts = [(cx + 10.6 * math.sin(math.radians(72 * i)), cy - 10.6 * math.cos(math.radians(72 * i))) for i in range(5)]
    for i in range(5):
        for p in c.line(pts[i], pts[(i + 2) % 5]):
            c.set(*p, "#E2364C")
    for p in pts:
        c.set(round(p[0]), round(p[1]), "#FF8A96")
    for q in c.mask(lambda d: d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=1)):
        c.set(*q, "#FFD0D6")
    for (x, y) in [(0, 0), (31, 0), (0, 31), (31, 31), (1, 0), (0, 1), (30, 0), (31, 1), (0, 30), (1, 31), (30, 31), (31, 30)]:
        c.set(x, y, "#D9A53A")
    return c


def table_side(base: Image.Image) -> Canvas:
    """Top 6 rows: the desk edge (dark trim, gold inlay with rubies). Rest: dark log."""
    c = Canvas(32, 32)
    b = base.convert("RGBA").resize((32, 32), Image.NEAREST)
    for y in range(32):
        for x in range(32):
            r, g, bb, _ = b.getpixel((x, y))
            c.set(x, y, hexc((r, g, bb)))
    for x in range(32):
        c.set(x, 0, "#1E140C"); c.set(x, 5, "#1E140C")
        gold = mix("#FFE08A", "#B5861E", 0.3 if x % 2 else 0.6)
        for y in (1, 2, 3, 4):
            c.set(x, y, gold if y in (2, 3) else mix("#B5861E", "#6A4A10", 0.4))
    for x in range(3, 32, 8):
        for (dx, dy) in ((0, 2), (1, 2), (0, 3), (1, 3)):
            c.set(x + dx, dy, "#E0284A" if (dx, dy) != (0, 2) else "#FF8A9A")
    return c


def table_detail() -> Canvas:
    """Props atlas: book cover (0,0), pages (16,0), candle wax (0,16), flame (16,16)."""
    c = Canvas(32, 32)
    swatch(c, 0, 0, 16, 16, lambda u, v, x, y: "#D9A53A" if x in (0, 15) or y in (0, 15) else mix("#6E1020", "#3A0810", v))
    swatch(c, 16, 0, 16, 16, lambda u, v, x, y: "#2E2A22" if y % 3 == 0 and 2 < x < 13 else mix("#F2E8D0", "#D8C8A4", u))
    swatch(c, 0, 16, 16, 16, lambda u, v, x, y: mix("#F4EEDC", "#C9BC98", u))
    swatch(c, 16, 16, 16, 16, lambda u, v, x, y: mix("#FFF3B0", "#FF8A2A", v))
    return c


# =============================================================================================
# Lineage and learning (Phase 4): grimoires and mob effect icons
# =============================================================================================

def grimoire(written: bool, size=32) -> Canvas:
    """A thick tome seen slightly from the right: oxblood leather over boards, page block on the
    fore-edge and tail, brass corner pieces and a strap clasp. Written tomes carry a gold magic
    circle tooled into the cover (TYPE-MOON grimoires are "magical books recording spells";
    reference: Caster's spellbook in Fate/Zero, a heavy clasped codex)."""
    c = Canvas(size, size)
    s = size / 32
    X0, X1, Y0, Y1 = round(5 * s), round(24 * s), round(3 * s), round(26 * s)   # front cover
    leather, dark, light = ("#5C1A1C", "#2E0B0E", "#8A2E2A") if written else ("#4A3020", "#24160E", "#6E4A30")
    # page block: visible past the cover's right and bottom edges (thickness to the lower right)
    for d in range(1, round(4 * s) + 1):
        for y in range(Y0 + d, Y1 + d + 1):
            c.set(X1 + d, y, mix("#E8DCC0", "#B8A47E", d / (4 * s)) if (y + d) % 3 else "#A8946E")
        for x in range(X0 + d, X1 + d + 1):
            c.set(x, Y1 + d, mix("#D8CAA8", "#A08C68", d / (4 * s)) if (x + d) % 3 else "#968260")
    # back board peeking out at the far edges
    for y in range(Y0 + round(4 * s), Y1 + round(5 * s)):
        c.set(X1 + round(5 * s), y, dark)
    for x in range(X0 + round(4 * s), X1 + round(6 * s)):
        c.set(x, Y1 + round(5 * s), dark)
    # cover leather with a soft top-left light and grain
    rnd = random.Random(zlib.crc32(b"grimoire" + bytes([written])))
    for y in range(Y0, Y1 + 1):
        for x in range(X0, X1 + 1):
            t = 0.55 * (x - X0) / (X1 - X0) + 0.45 * (y - Y0) / (Y1 - Y0)
            col = mix(light, leather, min(1, t * 1.6)) if t < 0.62 else mix(leather, dark, (t - 0.62) / 0.38)
            if rnd.random() < 0.12: col = shade(col, 0.86)
            c.set(x, y, col)
    # spine: raised bands on the left edge
    for y in range(Y0, Y1 + 1):
        c.set(X0, y, dark); c.set(X0 + 1, y, shade(leather, 0.8))
    for k in range(4):
        by = Y0 + round((3 + k * 6) * s)
        c.set(X0, by, light); c.set(X0 + 1, by, light); c.set(X0 + 1, by + 1, dark)
    # blind-tooled border
    for x in range(X0 + 3, X1 - 1):
        c.set(x, Y0 + 2, shade(leather, 0.7)); c.set(x, Y1 - 2, shade(leather, 0.7))
    for y in range(Y0 + 2, Y1 - 1):
        c.set(X0 + 3, y, shade(leather, 0.7)); c.set(X1 - 2, y, shade(leather, 0.7))
    # brass corner pieces (triangles) on the four corners of the cover
    brass, brass_d, brass_l = "#C8A048", "#7A5A22", "#F2D98A"
    L = round(4 * s)
    for (cx, cy, dx, dy) in ((X0 + 1, Y0, 1, 1), (X1, Y0, -1, 1), (X0 + 1, Y1, 1, -1), (X1, Y1, -1, -1)):
        for i in range(L):
            for j in range(L - i):
                c.set(cx + dx * i, cy + dy * j, brass if (i + j) < L - 1 else brass_d)
        c.set(cx, cy, brass_l)
    # strap and clasp over the fore-edge
    cy0 = (Y0 + Y1) // 2 - 1
    for x in range(X1 - round(5 * s), X1 + round(4 * s) + 1):
        for y in (cy0, cy0 + 1, cy0 + 2):
            c.set(x, y, "#3A2416" if y != cy0 else "#5A3A24")
    for y in range(cy0 - 1, cy0 + 4):
        for x in range(X1 - 1, X1 + 2):
            c.set(x, y, brass if (x, y) != (X1 + 1, cy0 + 3) else brass_d)
    c.set(X1 - 1, cy0 - 1, brass_l)
    c.set(X1, cy0 + 1, "#2A1A0E")  # keyhole
    if written:
        # gold magic circle: ring, inner ring, hexagram and a central jewel
        mx, my = (X0 + X1) / 2 + 0.5, (Y0 + Y1) / 2
        R = (X1 - X0) / 2 - 3.5 * s
        for p in c.mask(lambda d: d.ellipse([mx - R, my - R, mx + R, my + R], outline=1)):
            c.set(*p, "#E7C15C")
        r2 = R - 2 * s
        for p in c.mask(lambda d: d.ellipse([mx - r2, my - r2, mx + r2, my + r2], outline=1)):
            c.set(*p, "#B08A34")
        for k in range(2):
            pts = [(mx + r2 * math.sin(math.radians(120 * i + 60 * k)), my - r2 * math.cos(math.radians(120 * i + 60 * k))) for i in range(3)]
            for i in range(3):
                for p in c.line(pts[i], pts[(i + 1) % 3]):
                    if c.get(*p) and c.get(*p)[0] != "#E7C15C": c.set(*p, "#D4AE4E")
        for p in c.mask(lambda d: d.ellipse([mx - 1.5, my - 1.5, mx + 1.5, my + 1.5], fill=1)):
            c.set(*p, "#C21F35")
        c.set(int(mx) - 1, int(my) - 1, "#FF8A96")
    else:
        # blank: a plain blind-tooled lozenge
        mx, my = (X0 + X1) // 2 + 1, (Y0 + Y1) // 2
        r = round(4 * s)
        for p in c.poly([(mx, my - r), (mx + r, my), (mx, my + r), (mx - r, my)]):
            if abs(p[0] - mx) + abs(p[1] - my) >= r - 1: c.set(*p, shade(leather, 0.7))
    c.outline("#140808")
    return c


def effect_shadow_pinned(size=18) -> Canvas:
    """A Black Key driven into a pool of shadow (Kotomine's shadow-pinning, Kage-nui)."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            d = ((x - 8.5) / 7.5) ** 2 + ((y - 13.5) / 3.2) ** 2
            if d <= 1: c.set(x, y, mix("#3A2050", "#0C0612", d), 255 if d < 0.8 else 170)
    blade = c.line((12, 5), (8, 14))
    c.fill(blade, "#D8DCE6")
    for (x, y) in c.line((13, 5), (9, 14)):
        if (x, y) not in blade: c.set(x, y, "#7C8494")
    for p in c.line((9, 4), (15, 6)):            # cross-guard, square to the blade
        c.set(*p, "#9A1626")
    for p in c.line((12, 3), (13, 1)):           # short crimson hilt
        c.set(*p, "#C21F35")
    c.set(13, 0, "#E7C15C")                      # pommel
    c.set(8, 14, "#FFFFFF")
    c.outline("#05030A")
    return c


def effect_crest_rejection(size=18) -> Canvas:
    """The jade Magic Crest torn by crimson rejection veins."""
    c = Canvas(size, size)
    cx = cy = 8.5
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy)
            if r > 8: continue
            if r > 6.6: c.set(x, y, mix("#1C8A5E", "#46F2AE", 0.5 + 0.5 * math.sin(math.atan2(y - cy, x - cx) * 5)))
            elif r > 5.6: c.set(x, y, "#12070A")
            else: c.set(x, y, mix("#2A0A12", "#4A1220", r / 6))
    for i in range(3):
        a, b = (cx + 4.8 * math.sin(math.radians(120 * i)), cy - 4.8 * math.cos(math.radians(120 * i))), \
               (cx + 4.8 * math.sin(math.radians(120 * (i + 1))), cy - 4.8 * math.cos(math.radians(120 * (i + 1))))
        for p in c.line(a, b): c.set(*p, "#3BE8A0")
    # crimson cracks spreading from the centre outward
    for path in (((8, 9), (5, 6), (3, 5), (1, 6)), ((9, 8), (12, 6), (14, 3)), ((9, 9), (10, 13), (13, 15))):
        for a, b in zip(path, path[1:]):
            for p in c.line(a, b): c.set(*p, "#FF3B4E")
    c.set(8, 8, "#FFD0D6"); c.set(9, 9, "#FF8A96")
    c.outline("#05030A")
    return c


# =============================================================================================
# Bounded Fields and Workshops (Phase 5)
# =============================================================================================

def _base(base: Image.Image, size=32, tint=None, t=0.0) -> Canvas:
    c = Canvas(size, size)
    b = base.convert("RGBA").resize((size, size), Image.NEAREST)
    for y in range(size):
        for x in range(size):
            r, g, bl, _ = b.getpixel((x, y))
            col = hexc((r, g, bl))
            c.set(x, y, mix(col, tint, t) if tint else col)
    return c


def field_stone(bricks: Image.Image, smooth: Image.Image) -> Canvas:
    """Boundary stone atlas (32x32, 2 px per model unit).
    Left half (UV 0-8): the shaft, weathered stone with a column of carved rune grooves.
    Top right (UV 8-16, 0-8): capstone, chiselled with a ring. Bottom right: dark plinth."""
    c = Canvas(32, 32)
    b = bricks.convert("RGBA").resize((32, 32), Image.NEAREST)
    s = smooth.convert("RGBA").resize((32, 32), Image.NEAREST)
    rnd = random.Random(zlib.crc32(b"field_stone"))
    for y in range(32):
        for x in range(32):
            if x < 16:
                r, g, bl, _ = s.getpixel((x, y))
                col = mix(hexc((r, g, bl)), "#8C8676", 0.25)
                if rnd.random() < 0.08: col = shade(col, 0.85)
                if x in (0, 15): col = shade(col, 0.8)
            else:
                r, g, bl, _ = b.getpixel((x, y))
                col = hexc((r, g, bl))
                if y >= 16: col = shade(col, 0.72)
            c.set(x, y, col)
    # rune grooves down the shaft face (x 5-10): stacked glyphs, recessed (dark) with a lit lower lip
    glyphs = [((6, 3), (9, 3), (7, 6)), ((6, 9), (9, 12), (6, 12), (9, 9)), ((7, 15), (8, 15), (8, 19), (6, 18)),
              ((6, 22), (9, 22), (9, 25), (6, 25)), ((7, 27), (9, 29))]
    for g in glyphs:
        for a, bb in zip(g, g[1:]):
            for p in c.line(a, bb):
                c.set(*p, "#3A362E")
                if p[1] + 1 < 32 and c.get(p[0], p[1] + 1) and c.get(p[0], p[1] + 1)[0] != "#3A362E":
                    c.set(p[0], p[1] + 1, "#B8B09A")
    # capstone ring
    for p in c.mask(lambda d: d.ellipse([18, 2, 29, 13], outline=1)):
        c.set(*p, "#4A463C")
    return c


FIELD_GEMS = {"off": ("#6E6A60", "#2A2824"), "alarm": ("#FFE9A0", "#A8741A"),
              "repel": ("#FF8A96", "#7A0F1E"), "conceal": ("#D4BCFF", "#3E1E8A")}


def field_gem(mode: str, size=16) -> Canvas:
    """A small faceted gem for the boundary stone; also used for the glowing rune inlays."""
    light, dark = FIELD_GEMS[mode]
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            u, v = x / (size - 1), y / (size - 1)
            t = 0.55 * u + 0.45 * v
            facet = ((x // 4) + (y // 4)) % 2
            col = mix(light, dark, min(1, t + (0.12 if facet else 0)))
            c.set(x, y, col)
    for i in range(size):
        c.set(i, i, mix(light, "#FFFFFF", 0.3) if i < size // 2 else mix(dark, light, 0.4))
    c.set(2, 2, "#FFFFFF"); c.set(3, 2, mix(light, "#FFFFFF", 0.6)); c.set(2, 3, mix(light, "#FFFFFF", 0.6))
    return c


def workshop_top(slate: Image.Image) -> Canvas:
    """Workshop core plate: dark polished slate under a gold magic circle (ring, rune band,
    hexagram, four cardinal points) with a jade centre for the leyline."""
    c = _base(slate, tint="#1A1420", t=0.35)
    cx = cy = 15.5
    for y in range(32):
        for x in range(32):
            r = math.hypot(x - cx, y - cy)
            if 13.2 <= r < 14.3: c.set(x, y, "#E7C15C")
            elif 10.6 <= r < 11.4: c.set(x, y, "#B08A34")
            elif 11.4 <= r < 13.2:
                ang = math.atan2(y - cy, x - cx)
                k = (ang + math.pi) / (2 * math.pi) * 20
                if abs(k - round(k)) < 0.18: c.set(x, y, "#D4AE4E")
    for k in range(2):
        pts = [(cx + 10.4 * math.sin(math.radians(120 * i + 60 * k)), cy - 10.4 * math.cos(math.radians(120 * i + 60 * k))) for i in range(3)]
        for i in range(3):
            for p in c.line(pts[i], pts[(i + 1) % 3]):
                c.set(*p, "#E7C15C")
    for (x, y) in ((15, 0), (16, 0), (15, 31), (16, 31), (0, 15), (0, 16), (31, 15), (31, 16)):
        c.set(x, y, "#FFE9A0")
    for p in c.mask(lambda d: d.ellipse([cx - 2.5, cy - 2.5, cx + 2.5, cy + 2.5], fill=1)):
        c.set(*p, "#3BE8A0")
    c.set(14, 14, "#E8FFF4")
    return c


def workshop_side(slate: Image.Image) -> Canvas:
    """Atlas: rows 0-5 a brass band with rivets (UV 0-3), the rest dark stone panels (UV 3-16)."""
    c = _base(slate, tint="#1A1420", t=0.3)
    for x in range(32):
        c.set(x, 0, "#3A2A10"); c.set(x, 5, "#3A2A10")
        for y in (1, 2, 3, 4):
            c.set(x, y, mix("#F2D98A", "#B08A34", 0.25 if y in (2, 3) else 0.7) if x % 2 else mix("#E7C15C", "#8A6A22", 0.5 if y in (2, 3) else 0.8))
    for x in range(3, 32, 8):
        c.set(x, 2, "#FFF4C8"); c.set(x, 3, "#7A5A22")
    for x in (0, 15, 16, 31):  # panel seams
        for y in range(6, 32):
            c.set(x, y, "#0C0A10")
    for y in range(8, 30, 7):  # faint gold runes on the panels
        for x0 in (6, 22):
            c.set(x0, y, "#8A6A2A"); c.set(x0 + 1, y + 1, "#8A6A2A"); c.set(x0 + 2, y, "#8A6A2A")
    return c


def workshop_crystal(size=16) -> Canvas:
    """The floating focus crystal: pale jade-to-sapphire, lit from the upper left."""
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            t = 0.5 * x / (size - 1) + 0.5 * y / (size - 1)
            col = mix("#D8FFF0", "#3BE8A0", min(1, t * 1.4)) if t < 0.5 else mix("#3BE8A0", "#1A4A8A", (t - 0.5) * 2)
            if (x + y) % 5 == 0: col = mix(col, "#FFFFFF", 0.25)
            c.set(x, y, col)
    c.set(2, 2, "#FFFFFF"); c.set(3, 3, "#F0FFF8")
    return c


# =============================================================================================
# Origins (Phase 6): effect icons
# =============================================================================================

def effect_severed(size=18) -> Canvas:
    """Origin Bullet's wound: a grey bullet trail cutting a red line that is stitched back wrong."""
    c = Canvas(size, size)
    for p in c.line((2, 14), (15, 3), width=2):                       # the cut
        c.set(*p, "#C21F35")
    for p in c.line((3, 15), (16, 4)):
        c.set(*p, "#6A0C18")
    for (x, y) in ((5, 9), (8, 7), (11, 5), (6, 13), (9, 11), (12, 9)):  # crooked stitches across it
        for p in c.line((x - 1, y - 1), (x + 2, y + 2)):
            c.set(*p, "#D8D8E0")
    for p in c.mask(lambda d: d.ellipse([12, 1, 16, 5], fill=1)):      # the bullet
        c.set(*p, "#9A9AA8")
    c.set(13, 2, "#FFFFFF")
    c.outline("#05030A")
    return c


def effect_taboo(size=18) -> Canvas:
    """Prohibition's seal: a violet ring barred by a chained cross."""
    c = Canvas(size, size)
    cx = cy = 8.5
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - cx, y - cy)
            if 6.4 <= r < 8: c.set(x, y, mix("#9A6CFF", "#5A2A8A", (y / size)))
            elif r < 6.4: c.set(x, y, "#1A0E26", 220)
    for a, b in (((4, 4), (13, 13)), ((13, 4), (4, 13))):
        for p in c.line(a, b, width=2):
            c.set(*p, "#C8B0FF")
    for (x, y) in ((6, 6), (11, 6), (6, 11), (11, 11)):               # chain links
        c.set(x, y, "#E7C15C"); c.set(x + 1, y, "#8A6A22")
    c.set(8, 8, "#FFFFFF"); c.set(9, 9, "#FFFFFF")
    c.outline("#05030A")
    return c
