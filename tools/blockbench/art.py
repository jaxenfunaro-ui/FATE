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
    """Every gem in Ufotable's oval table cut (as the 3D gem): seen from above and in front, an
    elongated octagon girdle around a big table and its ring of crown facets, with the deep
    pavilion narrowing below to its keel."""
    c = Canvas(size, size)
    s = size / 32
    edge = GEMS[name][4]
    cx, cy = 15.5 * s, 12 * s
    girdle = regular(cx, cy, 14 * s, 7.5 * s, 8, rot=math.pi / 8)
    table = regular(cx, cy - 0.8 * s, 8.4 * s, 4.2 * s, 8, rot=math.pi / 8)
    f = sorted((p for p in girdle if p[1] >= cy - 0.01), key=lambda p: p[0])   # the front girdle, left to right
    k0, k1 = (cx - 2.5 * s, 25 * s), (cx + 2.5 * s, 25 * s)                    # the pavilion's keel
    for poly, tone in (([f[0], f[1], k0], 0.22), ([f[1], f[2], k1, k0], 0.5), ([f[2], f[3], k1], 0.34)):
        c.fill(c.poly(poly), gem_tone(name, tone))
    faceted_top(c, name, girdle, table)
    c.outline(edge)
    c.sparkle(int(26 * s), int(3 * s), arm=2 if size >= 32 else 1)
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


def taper(stations):
    """Half width at u from [(u, half width)] stations (linear between them)."""
    def fn(u):
        for (u0, w0), (u1, w1) in zip(stations, stations[1:]):
            if u0 <= u <= u1:
                return w0 + (w1 - w0) * (u - u0) / max(u1 - u0, 1e-6)
        return stations[-1][1] if u > stations[-1][0] else stations[0][1]
    return fn


def disc(c: Canvas, centre, r, col_fn):
    cx, cy = centre
    for p in c.mask(lambda d: d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=1)):
        c.set(*p, col_fn(p[0] - cx, p[1] - cy, r))


def azoth_dagger(size=64) -> Canvas:
    """Azoth Sword, after the TYPE-MOON wiki's "Azoth.png" (as its 3D model): a white-to-violet
    blade with a dark engraved plate at its base, an olive braided grip whose wrap climbs over the
    blade, a dark straight guard with round end discs, and the red jewel carved "AZOTH" in a dark cup."""
    c = Canvas(size, size)
    k = 2.55                                    # px per model unit
    P = blade_space(c, (11, 53))
    def blade_col(u, v, hw):
        t = v / max(hw, 0.01)
        if abs(t) < 0.1: return "#FFFFFF"
        return mix("#F4F2FC", "#B9AEDC", -t) if t < 0 else mix("#9C8FCC", "#5A4A8C", t)
    blade = taper([(5.65 * k, 1.3 * k), (7.2 * k, 1.06 * k), (11.7 * k, 0.9 * k), (16.7 * k, 0.72 * k),
                   (19.0 * k, 0.37 * k), (20.1 * k, 0.3)])
    shaded_band(c, P, 5.65 * k, 20.1 * k, blade, blade_col)
    plate = taper([(6.9 * k, 0.5 * k), (9.4 * k, 0.36 * k), (10.55 * k, 0.2)])
    shaded_band(c, P, 6.9 * k, 10.55 * k, plate,
                lambda u, v, hw: "#A8343A" if abs(v) < 0.5 and int(u) % 3 else mix("#6A5858", "#2E2424", abs(v) / max(hw, 0.1)))
    braid = lambda u, v, hw: "#3A3A22" if int(u + abs(v)) % 3 == 0 else mix("#6A6A40", "#3E3E24", (v / max(hw, 0.1) + 1) / 2)
    shaded_band(c, P, 5.5 * k, 7.3 * k, taper([(5.5 * k, 1.2 * k), (6.3 * k, 1.1 * k), (7.3 * k, 0.3)]), braid)
    shaded_band(c, P, 0.3 * k, 5.0 * k, taper([(0.3 * k, 0.47 * k), (5.0 * k, 0.6 * k)]), braid)
    guard = lambda u, v, hw: mix("#8A7470", "#2E2220", (v / hw + 1) / 2)
    shaded_band(c, P, 4.95 * k, 5.65 * k, lambda u: 1.6 * k, guard)
    for side in (-1, 1):                        # the round end discs
        x, y = P(5.3 * k, side * 1.75 * k)
        disc(c, (x, y), 0.5 * k, lambda dx, dy, r: mix("#8A7470", "#2E2220", (dx + dy + 2 * r) / (4 * r)))
    shaded_band(c, P, -0.5 * k, 0.4 * k, taper([(-0.5 * k, 0.5 * k), (-0.2 * k, 0.78 * k), (0.4 * k, 0.5 * k)]), guard)
    jx, jy = P(-1.05 * k, 0)
    disc(c, (jx, jy), 0.9 * k, lambda dx, dy, r: mix("#FF6A6A", "#5A0808", (dx + dy + 2 * r) / (4 * r)))
    c.set(round(jx) - 1, round(jy) - 1, "#FFFFFF")
    c.outline("#1A1420")
    return c


def black_key(size=64) -> Canvas:
    """Black Key, after the TYPE-MOON wiki's "Black keys.png" (as its 3D model): a long needle blade
    with a centre ridge, a single straight crimson guard carved with black script and a ringed
    crimson grip, no pommel."""
    c = Canvas(size, size)
    k = 2.3
    P = blade_space(c, (10, 54))
    def col(u, v, hw):
        t = v / max(hw, 0.01)
        if abs(t) < 0.2: return "#E8ECF2"
        return "#F4F6FA" if t < 0 else "#8C95A2"
    shaded_band(c, P, 4.1 * k, 25.2 * k, taper([(4.1 * k, 0.42 * k), (22.5 * k, 0.34 * k), (24.5 * k, 0.2 * k), (25.2 * k, 0.3)]), col)
    shaded_band(c, P, 3.56 * k, 4.13 * k, lambda u: 1.72 * k,
                lambda u, v, hw: "#1A0206" if int(v * 1.7) % 3 == 0 and abs(u - 3.85 * k) < 0.5 else mix("#D0243A", "#7A0E1E", (v / hw + 1) / 2))
    shaded_band(c, P, 0, 3.56 * k, lambda u: 0.5 * k,
                lambda u, v, hw: "#3A0610" if int(u) % 3 == 0 else mix("#C21E34", "#7A0E1E", (v / hw + 1) / 2))
    c.outline("#20242C")
    return c


def zelretch(size=64) -> Canvas:
    """Jeweled Sword Zelretch, after the TYPE-MOON wiki's FGO Craft Essence and Ufotable's UBW art
    (as its 3D model): a faceted prismatic crystal blade widening to its middle, set in a rough
    cluster of dark crystal, on a slender dark steel grip with a flared trumpet pommel."""
    import colorsys
    c = Canvas(size, size)
    k = 2.5
    P = blade_space(c, (9, 55))
    hw_fn = taper([(6.6 * k, 0.55 * k), (8.8 * k, 1.25 * k), (12.0 * k, 1.62 * k), (15.2 * k, 1.42 * k),
                   (18.3 * k, 0.88 * k), (20.5 * k, 0.24 * k), (21.1 * k, 0.3)])
    def col(u, v, hw):
        t = v / max(hw, 0.01)
        facet = int((u * 0.5 + abs(v) * 1.3)) % 3
        if abs(t) < 0.1: return "#FFFFFF"
        col_ = (["#FFFFFF", "#E6F4FF", "#C9D3F2"] if t < 0 else ["#D2DBF5", "#B4C0EA", "#97A4D8"])[facet]
        if abs(t) > 0.86:
            col_ = hexc([255 * x for x in colorsys.hsv_to_rgb((u * 0.035) % 1, 0.35, 1)])
        return col_
    shaded_band(c, P, 6.6 * k, 21.1 * k, hw_fn, col)
    shaded_band(c, P, 0.3 * k, 5.9 * k, lambda u: 0.42 * k, lambda u, v, hw: "#6A6E76" if v < 0 else "#26282C")
    shaded_band(c, P, -0.95 * k, 0.3 * k, taper([(-0.95 * k, 0.85 * k), (-0.6 * k, 0.8 * k), (0.3 * k, 0.4 * k)]),
                lambda u, v, hw: mix("#A8AEB8", "#34363C", (v / hw + 1) / 2))
    rnd = __import__("random").Random(11)
    for i in range(9):                          # the dark crystal cluster at the blade's root
        u0, v0 = 6.2 * k, (i - 4) * 0.45 * k
        ang = (i - 4) * 0.32 + rnd.uniform(-0.15, 0.15)
        ln = rnd.uniform(1.0, 1.6) * k
        for t in range(int(ln * 2)):
            f = t / (ln * 2)
            for w in range(-1, 2):
                if abs(w) > (1 - f) * 1.6: continue
                x, y = P(u0 + f * ln * math.cos(ang) - 0.6 * k, v0 + f * ln * math.sin(ang) + w * 0.6)
                c.set(round(x), round(y), "#E8ECF4" if (t + i) % 5 == 0 else mix("#5A5C62", "#26272C", f))
    c.outline("#1E1E28")
    for u in (10 * k, 14 * k, 18 * k):
        x, y = P(u, -hw_fn(u) - 1.6)
        c.sparkle(round(x), round(y), "#FFFFFF", arm=1)
    return c


def volumen(size=64) -> Canvas:
    """Volumen Hydrargyrum as carried in the Fate/Zero anime and Kayneth's FGO Craft Essence: a
    glass test tube two thirds full of mirror-bright quicksilver, stoppered with cork (as its 3D
    model; the stopper's material is assumed)."""
    c = Canvas(size, size)
    P = blade_space(c, (17, 49))                # the tube lies on the diagonal, stopper up and right
    k = 3.2
    R = 1.15 * k
    def tube_hw(u):
        if u < 1.25 + R: return math.sqrt(max(0.0, R * R - (1.25 + R - u) ** 2))   # round bottom
        return R
    def body(u, v, hw):
        t = (v / max(hw, 0.01) + 1) / 2
        if u < 8.2 * k:                         # quicksilver: a bright reflection, a dark band, grey
            if t < 0.3: return mix("#F4F8FC", "#B9CADB", t / 0.3)
            if t < 0.45: return mix("#3A404A", "#596170", (t - 0.3) / 0.15)
            return mix("#8E96A2", "#4C5360", (t - 0.45) / 0.55)
        return "#FFFFFF" if 0.18 < t < 0.26 else mix("#E8F2F8", "#A9BCC8", t)
    shaded_band(c, P, 1.25, 12.8 * k, tube_hw, body)
    shaded_band(c, P, 12.8 * k, 13.3 * k, lambda u: 1.38 * k, lambda u, v, hw: mix("#F4FAFF", "#9AB0BE", (v / hw + 1) / 2))
    shaded_band(c, P, 13.3 * k, 14.6 * k, lambda u: 1.08 * k,
                lambda u, v, hw: "#7A5636" if (int(u) * 3 + int(v)) % 5 == 0 else mix("#D0A672", "#8A6440", (v / hw + 1) / 2))
    c.outline("#262A31")
    return c


# =============================================================================================

def _cov(d, w=1.0):
    """Coverage of a pixel whose centre is at signed distance d (px, negative inside) from an edge."""
    return max(0.0, min(1.0, 0.5 - d / w))


def _seg(px, py, ax, ay, bx, by):
    """Distance from (px, py) to segment a-b, and how far along it (0..1)."""
    dx, dy = bx - ax, by - ay
    L2 = dx * dx + dy * dy
    t = 0.0 if L2 == 0 else max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / L2))
    return math.hypot(px - ax - t * dx, py - ay - t * dy), t


def _poly_sd(px, py, pts):
    """Signed distance to a polygon (negative inside)."""
    d = min(_seg(px, py, *pts[i], *pts[(i + 1) % len(pts)])[0] for i in range(len(pts)))
    inside = False
    for i in range(len(pts)):
        (x0, y0), (x1, y1) = pts[i], pts[(i + 1) % len(pts)]
        if (y0 > py) != (y1 > py) and px < (x1 - x0) * (py - y0) / (y1 - y0) + x0:
            inside = not inside
    return -d if inside else d


def _put(c, x, y, color, a):
    """Composite (color, a 0..1) over what is already at (x, y)."""
    if a <= 0.004:
        return
    old = c.px.get((x, y))
    if old is None:
        c.set(x, y, color, round(255 * min(1.0, a)))
        return
    oc, oa = old[0], old[1] / 255
    na = a + oa * (1 - a)
    col = mix(oc, color, a / na) if na > 0 else color
    c.set(x, y, col, round(255 * min(1.0, na)))


def _glow_stroke(c, segs, width, halo, color="#FFFFFF", core="#FFFFFF", halo_a=0.45):
    """Anti-aliased strokes with a soft halo (all in px)."""
    for y in range(c.h):
        for x in range(c.w):
            px, py = x + 0.5, y + 0.5
            d = min(_seg(px, py, *a, *b)[0] for a, b in segs)
            a_core = _cov(d - width / 2)
            a_halo = halo_a * math.exp(-(d / max(0.01, halo)) ** 2)
            if a_halo > 0.004:
                _put(c, x, y, color, a_halo)
            if a_core > 0:
                _put(c, x, y, core, a_core)


# ---- particles (64 px) ----------------------------------------------------------------------

def soft_dot(size, radius, core=1.0, cx=None, cy=None, color="#FFFFFF") -> Canvas:
    """A soft glowing dot; smooth falloff to the edge, white-hot centre."""
    c = Canvas(size, size)
    cx = size / 2 if cx is None else cx
    cy = size / 2 if cy is None else cy
    for y in range(size):
        for x in range(size):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / radius
            if r < 1:
                a = (1 - r) ** 1.6 * core
                c.set(x, y, mix(color, "#FFFFFF", max(0, 1 - r * 2)), round(255 * min(1, a)))
    return c


def prana_mote(frame: int, size=64) -> Canvas:
    return soft_dot(size, size / 16 * (7.5 - frame * 1.3), color="#E8E8E8")


def circuit_spark(frame: int, size=64) -> Canvas:
    """A thin bright filament with a small hot core, shrinking over 4 frames."""
    c = Canvas(size, size)
    s = size / 16
    m = size / 2
    L = (7 - frame * 1.6) * s
    segs = [((m - L, m), (m + L, m)), ((m, m - L / 2.5), (m, m + L / 2.5))]
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            d, t = min((_seg(px, py, *a, *b) for a, b in segs), key=lambda q: q[0])
            along = 1 - abs(t - 0.5) * 2                      # brightest mid-filament
            a = _cov(d - 0.6 * s * (0.4 + 0.6 * along)) * (0.35 + 0.65 * along ** 0.7)
            a = max(a, 0.5 * math.exp(-(d / (1.3 * s)) ** 2) * along)
            hot = math.exp(-(math.hypot(px - m, py - m) / (1.2 * s)) ** 2)
            _put(c, x, y, "#FFFFFF", min(1, a + hot))
    return c


def gem_shard(variant: int, size=64) -> Canvas:
    """A faceted fragment: triangles from the centre to each edge, toned by facing."""
    c = Canvas(size, size)
    s = size / 16
    shapes = [
        [(7, 1), (12, 6), (9, 14), (4, 9)],
        [(3, 4), (12, 2), (13, 9), (6, 13)],
        [(8, 2), (14, 10), (8, 14), (2, 8)],
        [(2, 6), (8, 1), (13, 5), (11, 13), (4, 12)],
    ]
    pts = [((px_ + 0.5) * s, (py_ + 0.5) * s) for px_, py_ in shapes[variant]]
    cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts)
    facets = []
    for i in range(len(pts)):
        a, b = pts[i], pts[(i + 1) % len(pts)]
        facets.append(([(cx, cy), a, b], facet_tone(((a[0] + b[0]) / 2 - cx, (a[1] + b[1]) / 2 - cy))))
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            sd = _poly_sd(px, py, pts)
            if sd > 1:
                continue
            tone = next((t for f, t in facets if _poly_sd(px, py, f) <= 0), facets[0][1])
            col = mix("#6A6A6A", "#FFFFFF", tone)
            if sd > -1.6 * s / 2:
                col = mix(col, "#3A3A3A", min(1, (sd + 1.6 * s / 2) / (1.6 * s / 2)))   # dark rim
            for f, _ in facets:                                                         # facet edges catch the light
                for i in (1,):
                    e = _seg(px, py, *f[0], *f[i])[0]
                    if e < 0.5 * s:
                        col = mix(col, "#FFFFFF", 0.35 * (1 - e / (0.5 * s)))
            _put(c, x, y, col, _cov(sd))
    gx, gy = cx - s, cy - s                                                             # glint
    for y in range(size):
        for x in range(size):
            g = math.exp(-((x + 0.5 - gx) ** 2 + (y + 0.5 - gy) ** 2) / (0.8 * s) ** 2)
            if g > 0.02 and (x, y) in c.px:
                _put(c, x, y, "#FFFFFF", g)
    return c


GLYPHS = [  # rune strokes on a 16x16 grid
    [((4, 3), (4, 12)), ((4, 3), (11, 7)), ((4, 8), (11, 12))],
    [((8, 2), (8, 13)), ((4, 5), (12, 5)), ((4, 10), (12, 10))],
    [((3, 12), (8, 3)), ((8, 3), (13, 12)), ((5, 8), (11, 8))],
    [((4, 4), (12, 12)), ((12, 4), (4, 12)), ((8, 2), (8, 6))],
    [((5, 2), (5, 13)), ((5, 7), (11, 3)), ((5, 7), (11, 13))],
    [((3, 8), (13, 8)), ((8, 3), (8, 13)), ((4, 4), (6, 6)), ((10, 10), (12, 12))],
]


def aria_glyph(variant: int, size=64) -> Canvas:
    c = Canvas(size, size)
    s = size / 16
    segs = [(((a[0] + 0.5) * s, (a[1] + 0.5) * s), ((b[0] + 0.5) * s, (b[1] + 0.5) * s)) for a, b in GLYPHS[variant]]
    _glow_stroke(c, segs, width=1.1 * s, halo=1.6 * s, halo_a=0.4)
    return c


def mercury_drop(frame: int, size=64) -> Canvas:
    """A bead of quicksilver: mirror-bright upper left, dark lower right, a thin dark rim."""
    c = Canvas(size, size)
    s = size / 16
    r = (5 - frame) * s
    cx, cy = size / 2, 9.5 * s
    tip = [(cx, cy - r - 3 * s), (cx - r * 0.62, cy - r * 0.45), (cx + r * 0.62, cy - r * 0.45)] if r >= 3 * s else None
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            sd = math.hypot(px - cx, py - cy) - r
            if tip:
                sd = min(sd, _poly_sd(px, py, tip))
            if sd > 1:
                continue
            k = ((px - cx) + (py - cy) + 2 * r) / (4 * r + 0.01)
            col = mix("#F4F8FC", "#4C5360", max(0, min(1, k)))
            col = mix(col, "#262A31", max(0, min(1, (sd + 0.9 * s) / (0.9 * s))) * 0.8)
            _put(c, x, y, col, _cov(sd))
    hx, hy = cx - r * 0.4, cy - r * 0.4
    for y in range(size):
        for x in range(size):
            g = math.exp(-((x + 0.5 - hx) ** 2 + (y + 0.5 - hy) ** 2) / (0.9 * s) ** 2)
            if g > 0.02 and (x, y) in c.px:
                _put(c, x, y, "#FFFFFF", g)
    return c


def _puffs(c, puffs, color_fn, alpha_scale=1.0):
    """Soft overlapping puffs; color_fn(density 0..1) -> hex."""
    for y in range(c.h):
        for x in range(c.w):
            a = 0.0
            for (px_, py_, pr) in puffs:
                r = math.hypot(x + 0.5 - px_, y + 0.5 - py_) / pr
                if r < 1:
                    a = max(a, (1 - r) ** 1.2)
            if a > 0.01:
                _put(c, x, y, color_fn(a), a ** 0.8 * alpha_scale)


def curse_smoke(frame: int, size=64) -> Canvas:
    c = Canvas(size, size)
    s = size / 16
    rnd = random.Random(frame * 31 + 5)
    puffs = [(rnd.uniform(5, 11) * s, rnd.uniform(5, 11) * s, (rnd.uniform(2.5, 4.5) + frame * 0.6) * s) for _ in range(5)]
    _puffs(c, puffs, lambda a: mix("#B5122E", "#1A0508", min(1, 0.35 + frame * 0.2 + (1 - a) * 0.5)), 1 - frame * 0.15)
    return c


# New particles: the mod's own, in place of vanilla's.

def heart(frame: int, size=64) -> Canvas:
    """Charm (gap-fill): a soft rose heart with a highlight, shrinking a little each frame."""
    c = Canvas(size, size)
    k = 1 - frame * 0.12
    for y in range(size):
        for x in range(size):
            u = (x + 0.5 - size / 2) / (size * 0.34 * k)
            v = -(y + 0.5 - size * 0.52) / (size * 0.34 * k)
            f = (u * u + v * v - 1) ** 3 - u * u * v ** 3     # the heart curve: inside where f <= 0
            if f > 0.02:
                continue
            a = max(0.0, min(1.0, -f * 60 + 0.5))
            col = mix("#FF8AA8", "#C8183C", max(0, min(1, (v + 1.2) / 2.4 * -1 + 0.8)))
            g = math.exp(-((u + 0.35) ** 2 + (v - 0.35) ** 2) / 0.05)
            col = mix(col, "#FFFFFF", min(1, g))
            _put(c, x, y, col, a)
    return c


def jinx_cloud(frame: int, size=64) -> Canvas:
    """Jinx (gap-fill): a heavy dark cloud, grey-violet, swelling and thinning."""
    c = Canvas(size, size)
    s = size / 16
    rnd = random.Random(frame * 17 + 3)
    puffs = [(rnd.uniform(4, 12) * s, rnd.uniform(6, 10) * s, (rnd.uniform(2.6, 4.2) + frame * 0.4) * s) for _ in range(6)]
    _puffs(c, puffs, lambda a: mix("#5A5468", "#141018", min(1, 0.3 + (1 - a) * 0.7)), 1 - frame * 0.18)
    return c


def ink_drop(frame: int, size=64) -> Canvas:
    """Jinx (gap-fill): a falling drop of black ink with a faint sheen."""
    c = Canvas(size, size)
    s = size / 16
    r = (3.6 - frame * 0.5) * s
    cx, cy = size / 2, 10 * s
    tip = [(cx, cy - r * 2.4), (cx - r * 0.75, cy - r * 0.5), (cx + r * 0.75, cy - r * 0.5)]
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            sd = min(math.hypot(px - cx, py - cy) - r, _poly_sd(px, py, tip))
            if sd > 1:
                continue
            col = mix("#2A2433", "#050407", max(0, min(1, (px - cx + r) / (2 * r))))
            g = math.exp(-((px - cx + r * 0.35) ** 2 + (py - cy + r * 0.3) ** 2) / (0.6 * s) ** 2)
            _put(c, x, y, mix(col, "#8A84A0", min(1, g)), _cov(sd))
    return c


def stone_chip(variant: int, size=64) -> Canvas:
    """Petrification: a chip of grey stone, faceted, with a hairline crack."""
    c = Canvas(size, size)
    s = size / 16
    shapes = [
        [(5, 3), (11, 4), (13, 10), (8, 13), (3, 9)],
        [(4, 5), (10, 2), (13, 7), (11, 13), (5, 12)],
        [(6, 2), (13, 6), (10, 12), (3, 11), (3, 5)],
        [(3, 4), (9, 3), (12, 9), (7, 13), (4, 10)],
    ]
    pts = [(px_ * s, py_ * s) for px_, py_ in shapes[variant]]
    cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts)
    rnd = random.Random(variant * 7 + 1)
    crack = [(cx + rnd.uniform(-3, -1) * s, cy + rnd.uniform(-3, -1) * s), (cx, cy), (cx + rnd.uniform(1, 3) * s, cy + rnd.uniform(1, 3) * s)]
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            sd = _poly_sd(px, py, pts)
            if sd > 1:
                continue
            light = 0.5 + 0.5 * ((cx - px) + (cy - py)) / (8 * s)                 # lit from the upper left
            n = 0.08 * math.sin(px * 0.9 + py * 0.4) * math.sin(py * 0.7 - px * 0.3)
            col = mix("#5C5A60", "#C4C2C8", max(0, min(1, light + n)))
            if sd > -1.2 * s:
                col = mix(col, "#38363C", min(1, (sd + 1.2 * s) / (1.2 * s)) * 0.7)
            d = min(_seg(px, py, *crack[0], *crack[1])[0], _seg(px, py, *crack[1], *crack[2])[0])
            if d < 0.5 * s:
                col = mix(col, "#2A282E", 1 - d / (0.5 * s))
            _put(c, x, y, col, _cov(sd))
    return c


def flame_wisp(frame: int, size=64) -> Canvas:
    """A tongue of flame: white-gold heart, orange body, red tip, shrinking as it burns out."""
    c = Canvas(size, size)
    k = 1 - frame * 0.17
    cx, base = size / 2, size * 0.8
    H, Wd = size * 0.62 * k, size * 0.24 * k
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            t = (base - py) / H                                   # 0 at the base, 1 at the tip
            if t < -0.35 or t > 1:
                continue
            half = Wd * (math.sqrt(max(0, 1 - (t / -0.35) ** 2)) if t < 0 else (1 - t) ** 0.8)
            lean = math.sin(t * 3 + frame) * Wd * 0.25 * t
            d = abs(px - cx - lean) - half
            a = _cov(d, 1.5)
            if a <= 0:
                continue
            inner = 1 - min(1, abs(px - cx - lean) / max(0.1, half))
            heat = max(0.0, min(1.0, inner * (1 - max(0, t)) * 1.4))
            col = mix(mix("#E03010", "#FF8A20", min(1, (1 - t) * 1.3)), "#FFF4C0", heat)
            _put(c, x, y, col, a * (0.65 + 0.35 * heat))
    return c


def _along(px, py, a, b):
    """Position of (px, py) along a->b (t, 0..1 at the ends) and across it (n, px)."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    L = math.hypot(dx, dy)
    ux, uy = dx / L, dy / L
    rx, ry = px - a[0], py - a[1]
    return (rx * ux + ry * uy) / L, -rx * uy + ry * ux, L


def _hilt(c, a, b, guard_t, guard_w, grip="#2A2228", guard="#8A8A90", pommel=None, wrap=None):
    """Grip from a to the guard at guard_t along a->b, a crossguard, and a pommel at a."""
    s = c.w / 64
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            if -0.04 < t < guard_t:
                d = abs(n) - 1.7 * s
                if d < 1:
                    col = grip
                    if wrap and int(t * L / (2.2 * s)) % 2 == 0:
                        col = wrap
                    col = mix(col, "#000000", max(0, min(1, (n + 1.7 * s) / (3.4 * s))) * 0.35)
                    _put(c, x, y, col, _cov(d))
            if abs(t - guard_t) * L < 1.6 * s:
                d = abs(n) - guard_w * s
                if d < 1:
                    _put(c, x, y, mix(guard, "#FFFFFF", 0.25 if n < 0 else 0), _cov(d))
    if pommel:
        for y in range(c.h):
            for x in range(c.w):
                d = math.hypot(x + 0.5 - a[0], y + 0.5 - a[1]) - 2.6 * s
                if d < 1:
                    _put(c, x, y, pommel, _cov(d))


def _cupped_guard(c, a, b, t0, half, color):
    """A cupped metal guard across the blade's root (an ellipse across the axis), lit on one side."""
    s = c.w / 64
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            d = math.hypot((t - t0) * L / (2.0 * s), n / half) - 1
            if d < 0.15:
                col = mix(color, "#FFFFFF", 0.35) if n < -half * 0.2 else (mix(color, "#000000", 0.35) if n > half * 0.5 else color)
                _put(c, x, y, col, _cov(d * 2.0 * s))


def _falchion(c, body, inlay, hexes=None):
    """Kanshou/Bakuya after the TYPE-MOON wiki's art ("Kanshou bakuya v3.png"): a falchion whose
    blade widens toward a diagonally clipped tip, a contrasting triangular inlay rising from the
    guard with a yin-yang at its base, a cupped copper guard, a black-wrapped grip and a copper
    pommel. Drawn on the sprite diagonal, hilt at the lower left."""
    s = c.w / 64
    a, b = (9 * s, 55 * s), (57 * s, 7 * s)
    g = 0.3
    # grip and pommel
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            if 0.03 < t < g:
                d = abs(n) - 1.9 * s
                if d < 1:
                    band = int(t * L / (2.4 * s) + n / (2.4 * s)) % 2 == 0     # the diagonal wrap
                    col = "#2E2A2C" if band else "#121012"
                    _put(c, x, y, col, _cov(d))
            pd = math.hypot((t - 0.03) * L / (1.8 * s), n / (3.0 * s)) - 1
            if pd < 0.2:
                _put(c, x, y, "#A86434" if n < 0 else "#6E3A1C", _cov(pd * 1.8 * s))
    # the blade
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            if t < g - 0.01 or t > 1:
                continue
            u = max(0.0, (t - g) / (1 - g))
            curve = 2.2 * s * math.sin(math.pi * u * 0.9)                    # the blade bows forward
            nn = n - curve
            back = 2.0 * s
            edge = (3.2 + 5.6 * u ** 0.9) * s                                # widening toward the tip
            if u > 0.8:                                                      # the clipped tip: edge recedes to the spine
                edge = edge - (edge + back) * ((u - 0.8) / 0.2) ** 1.1
            d = max(-nn - back, nn - edge)
            if d > 1:
                continue
            col = body
            if hexes:
                q = (x * 0.5 + y * 0.29) / (3.4 * s); r = (y * 0.58) / (3.4 * s)
                fq, fr = q - math.floor(q), r - math.floor(r)
                if min(fq, 1 - fq, fr, 1 - fr, abs(fq - fr)) < 0.045:
                    col = hexes
            shade = max(0, min(1, (nn + back) / (edge + back)))
            col = mix(col, "#FFFFFF", 0.12 * (1 - shade)) if body < "#808080" else mix(col, "#9A90B0", 0.25 * shade)
            # the inlay: a slim triangle from the guard to a point mid-blade
            tri = abs(nn - (3.2 * s - back) / 2) - 2.4 * s * max(0, 1 - u / 0.42)
            if tri < 0.6:
                col = mix(col, inlay, min(1, 0.6 - tri))
            _put(c, x, y, col, _cov(d))
    # the yin-yang at the inlay's base
    t0 = g + 0.05
    cx = a[0] + (b[0] - a[0]) * t0
    cy = a[1] + (b[1] - a[1]) * t0
    r = 1.9 * s
    for y in range(c.h):
        for x in range(c.w):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy) - r
            if d < 1:
                light = (dx > 0) != (math.hypot(dx, dy - r / 2) < r / 2) or math.hypot(dx, dy + r / 2) < r / 2
                _put(c, x, y, "#F4F0F8" if light else "#141216", _cov(d))
    _cupped_guard(c, a, b, g, 4.6 * s, "#B07038")


def kanshou_icon(size=64) -> Canvas:
    """Kanshou: the yang blade, black, with a red hexagonal (tortoise-shell) lattice and a pale inlay."""
    c = Canvas(size, size)
    _falchion(c, "#18161C", "#E8E0F4", hexes="#7A1E26")
    return c


def bakuya_icon(size=64) -> Canvas:
    """Bakuya: the yin blade, white with a lavender sheen, and a black inlay."""
    c = Canvas(size, size)
    _falchion(c, "#EEEAF6", "#1A181E")
    return c


def archers_bow_icon(frame=-1, size=64) -> Canvas:
    """The bow: "a matte black Western-style straight bow" (TYPE-MOON wiki). frame 0..2 draws it."""
    c = Canvas(size, size)
    s = size / 64
    pull = 0 if frame < 0 else (frame + 1) * 3.2 * s
    top, bot = (54 * s, 6 * s), (6 * s, 54 * s)
    mid = (30 * s, 30 * s)
    bend = 7 * s + pull * 0.35
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            t, n, L = _along(px, py, bot, top)
            if t < -0.02 or t > 1.02:
                continue
            arc = bend * math.sin(math.pi * max(0, min(1, t)))
            thick = (2.4 - 1.4 * abs(t - 0.5) * 2) * s
            d = abs(n - arc) - thick
            if d < 1:
                col = mix("#3A3840", "#121116", max(0, min(1, (n - arc + thick) / (2 * thick))))
                if abs(t - 0.5) < 0.07:
                    col = "#4A2A22"
                _put(c, x, y, col, _cov(d))
    # The limbs bow toward the lower right (away from the archer); the string runs straight between
    # the tips and is drawn back toward the upper left.
    k = 1 / math.sqrt(2)
    nock = (mid[0] - pull * k, mid[1] - pull * k)
    for y in range(size):
        for x in range(size):
            d = min(_seg(x + 0.5, y + 0.5, *top, *nock)[0], _seg(x + 0.5, y + 0.5, *nock, *bot)[0])
            if d < 1.5 * s:
                _put(c, x, y, "#E8E2D0", _cov(d - 0.55 * s))
    return c


def caladbolg_icon(size=64) -> Canvas:
    """Caladbolg II after the wiki's art ("Caladbolg v2.png"): a long tapering blade wound with a
    helical ridge (silver, blue in the grooves), a gold winged guard in Excalibur's manner, a blue
    grip and a small pommel."""
    c = Canvas(size, size)
    s = size / 64
    a, b = (8 * s, 56 * s), (59 * s, 5 * s)
    g = 0.24
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            if 0.02 < t < g:
                d = abs(n) - 1.6 * s
                if d < 1:
                    _put(c, x, y, "#2A4890" if int(t * L / (2.2 * s)) % 2 else "#4A6CC0", _cov(d))
            pd = math.hypot((t - 0.02) * L / (1.6 * s), n / (2.2 * s)) - 1
            if pd < 0.2:
                _put(c, x, y, "#E8C860", _cov(pd * 1.6 * s))
            if t < g or t > 1:
                continue
            u = (t - g) / (1 - g)
            half = 3.6 * s * (1 - u) ** 0.9 + 0.35 * s
            d = abs(n) - half
            if d > 1:
                continue
            ph = u * L / (3.6 * s) * math.pi + n / max(0.4, half) * 1.4       # the winding ridge
            ridge = math.sin(ph)
            col = mix("#868C98", "#F8FAFF", (0.5 + 0.5 * ridge) ** 0.6)
            if -0.995 < ridge < -0.965:
                col = "#3A58A8"                                                # a thin blue line in the groove
            _put(c, x, y, col, _cov(d))
    # the gold winged guard: swept back toward the hilt at its tips
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            sweep = g - 0.006 * (abs(n) / s) ** 1.4
            d = max(abs(t - sweep) * L - (2.6 - 0.15 * abs(n) / s) * s, abs(n) - 7.5 * s)
            if d < 1:
                _put(c, x, y, "#F4D878" if n < 0 else "#B8902E", _cov(d))
    return c


def hrunting_icon(size=64) -> Canvas:
    """Hrunting after the wiki's art ("Hruntingarrow1.png"): a slender pitch-black core with jagged
    blades swept back along it, an angled guard and a flared pommel; a faint red glow, as when
    loosed."""
    c = Canvas(size, size)
    s = size / 64
    a, b = (8 * s, 56 * s), (59 * s, 5 * s)
    g = 0.22
    spikes = [(0.30, 1), (0.42, -1), (0.55, 1), (0.66, -1), (0.78, 1)]
    for y in range(c.h):
        for x in range(c.w):
            t, n, L = _along(x + 0.5, y + 0.5, a, b)
            d = 9.0
            if 0.02 < t < g:
                d = abs(n) - 1.4 * s
            pd = math.hypot((t - 0.02) * L / (1.4 * s), n / (3.0 * s)) - 1
            d = min(d, pd * 1.4 * s)
            gd = max(abs(t - g) * L - 1.2 * s, abs(n) - 4.5 * s)            # the angled guard
            d = min(d, gd)
            if g <= t <= 1:
                u = (t - g) / (1 - g)
                d = min(d, abs(n) - (2.0 * s * (1 - u) + 0.5 * s))
                for (tk, side) in spikes:                                     # swept-back blades
                    if tk - 0.1 < t < tk:
                        k = (t - (tk - 0.1)) / 0.1                            # 0 at the base, 1 at the tip
                        w = 5.2 * s * (1 - u * 0.45) * (1 - k) ** 0.8
                        if side * n >= 0:
                            d = min(d, side * n - w)
            if d < 1:
                rim = d > -0.9 * s                                            # a grey rim lights the silhouette
                _put(c, x, y, "#5A5662" if rim and n < 0 else ("#24202A" if rim else "#08070A"), _cov(d))
            elif d < 3.5 * s:
                _put(c, x, y, "#E0242E", 0.35 * math.exp(-(d / (1.6 * s)) ** 2))
    return c


def water_drop(frame: int, size=64) -> Canvas:
    """A drop of water: clear blue with a white glint; later frames break into spray."""
    c = Canvas(size, size)
    s = size / 16
    rnd = random.Random(frame * 13)
    drops = [(size / 2, 9 * s, (3.4 - frame * 0.4) * s)] if frame < 2 else \
            [(rnd.uniform(4, 12) * s, rnd.uniform(5, 12) * s, rnd.uniform(0.9, 1.8) * s) for _ in range(3 + frame)]
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            for (cx, cy, r) in drops:
                sd = math.hypot(px - cx, py - cy) - r
                if frame < 2:
                    sd = min(sd, _poly_sd(px, py, [(cx, cy - r * 2.2), (cx - r * 0.72, cy - r * 0.5), (cx + r * 0.72, cy - r * 0.5)]))
                if sd > 1:
                    continue
                rim = max(0, min(1, (sd + 0.8 * s) / (0.8 * s)))
                col = mix(mix("#9AD8FF", "#2A78D0", max(0, min(1, (px - cx + py - cy + r) / (3 * r)))), "#E8F8FF", rim * 0.6)
                g = math.exp(-((px - cx + r * 0.35) ** 2 + (py - cy + r * 0.35) ** 2) / (0.5 * s) ** 2)
                _put(c, x, y, mix(col, "#FFFFFF", min(1, g)), _cov(sd) * (0.6 + 0.4 * rim))
    return c


# =============================================================================================
# Rendered-VFX textures (HD)
# =============================================================================================

def _ring(r, R, w):
    """Coverage of a ring of radius R, width w (px) at distance r from the centre."""
    return _cov(abs(r - R) - w / 2)


def magic_circle(size=256) -> Canvas:
    """White line art (tinted gold in game): double ring, rune ticks, pentagram, inner ring."""
    c = Canvas(size, size)
    s = size / 64
    cx = cy = size / 2
    R = size / 2 - 1.5 * s
    pts = [(cx + (R - 6 * s) * math.sin(math.radians(72 * i)), cy - (R - 6 * s) * math.cos(math.radians(72 * i))) for i in range(5)]
    star = [(pts[i], pts[(i + 2) % 5]) for i in range(5)]
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            r = math.hypot(px - cx, py - cy)
            if r > R + 2:
                continue
            ang = math.atan2(py - cy, px - cx)
            a = max(_ring(r, R - 0.6 * s, 1.2 * s), _ring(r, R - 5 * s, 1.0 * s), _ring(r, 8 * s, 1.0 * s))
            if R - 4.4 * s < r < R - 1.3 * s:                     # rune band: ticks and dots
                k = (ang + math.pi) / (2 * math.pi) * 40
                tick = max(0.0, 1 - abs(k - round(k)) / 0.12)
                dot = max(0.0, 1 - abs(k - int(k) - 0.5) / 0.2) if int(k) % 5 == 0 else 0
                a = max(a, 0.86 * max(tick, dot), 0.16)
            d = min(_seg(px, py, *p, *q)[0] for p, q in star)
            a = max(a, _cov(d - 0.55 * s))
            for p in pts:
                a = max(a, _cov(math.hypot(px - p[0], py - p[1]) - 1.5 * s))
            a = max(a, _cov(r - 2 * s))
            if r < R:
                a = max(a, 0.086)                                  # the disc reads as a glowing plane
            if a > 0:
                c.set(x, y, "#FFFFFF", round(255 * a))
    return c


def aria_ring(size=256) -> Canvas:
    """Gold-and-crimson inner ring of glyphs (drawn untinted)."""
    c = Canvas(size, size)
    s = size / 64
    cx = cy = size / 2
    R = size / 2 - 2 * s
    glyph_segs = []
    for i in range(8):
        a = 2 * math.pi * i / 8
        gx, gy = cx + (R - 4.5 * s) * math.cos(a), cy + (R - 4.5 * s) * math.sin(a)
        for (p0, p1) in GLYPHS[i % len(GLYPHS)]:
            k = 0.32 * s
            glyph_segs.append(((gx + (p0[0] - 8) * k, gy + (p0[1] - 8) * k), (gx + (p1[0] - 8) * k, gy + (p1[1] - 8) * k)))
    square = []
    for i in range(4):
        a = 2 * math.pi * i / 4 + math.pi / 4
        square.append(((cx + (R - 9 * s) * math.cos(a), cy + (R - 9 * s) * math.sin(a)),
                       (cx + (R - 9 * s) * math.cos(a + math.pi / 2), cy + (R - 9 * s) * math.sin(a + math.pi / 2))))
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            r = math.hypot(px - cx, py - cy)
            if r > R + 2:
                continue
            gold = _ring(r, R - 0.5 * s, 1.0 * s)
            red = _ring(r, R - 8.5 * s, 1.0 * s)
            dg = min(_seg(px, py, *p, *q)[0] for p, q in glyph_segs)
            glyph = max(_cov(dg - 0.45 * s), 0.35 * math.exp(-(dg / (0.9 * s)) ** 2))
            ds = min(_seg(px, py, *p, *q)[0] for p, q in square)
            red = max(red, 0.78 * _cov(ds - 0.45 * s))
            if gold > 0: _put(c, x, y, "#FFD98A", gold)
            if red > 0: _put(c, x, y, "#E2364C", red)
            if glyph > 0.004: _put(c, x, y, "#FFF1C2", glyph)
    return c


def shockwave(size=256) -> Canvas:
    c = Canvas(size, size)
    cx = cy = size / 2
    R = size / 2 - 1
    for y in range(size):
        for x in range(size):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / R
            if r <= 1:
                a = math.exp(-((r - 0.86) / 0.07) ** 2) + math.exp(-((r - 0.6) / 0.12) ** 2) * 0.24
                a *= _cov((r - 1) * R)
                if a > 0.012:
                    c.set(x, y, "#FFFFFF", round(255 * min(1, a)))
    return c


def glow(size=128) -> Canvas:
    return soft_dot(size, size / 2, color="#FFFFFF")


def beam(size=128) -> Canvas:
    """Across V: soft edges, white core, prismatic fringes. Along U: faint facet banding."""
    import colorsys
    c = Canvas(size, size)
    for y in range(size):
        v = (y + 0.5 - size / 2) / (size / 2)
        a = max(0, 1 - abs(v) ** 1.5)
        for x in range(size):
            if abs(v) < 0.25:
                col = mix("#FFFFFF", "#FFFFFF", 0)
            else:
                hue = (x / size + abs(v) * 0.6) % 1
                col = hexc([255 * k for k in colorsys.hsv_to_rgb(hue, 0.5 * abs(v) + 0.15, 1)])
                col = mix("#FFFFFF", col, min(1, (abs(v) - 0.25) / 0.15))     # no hard edge at the core
            band = 0.85 + 0.15 * math.cos(x / size * math.pi * 4)
            c.set(x, y, col, round(255 * a * band))
    return c


def rho_aias_petal(w=128, h=256) -> Canvas:
    """One petal of Rho Aias, after the TYPE-MOON wiki's art: a broad, rounded magenta petal of
    light whose root (bottom of the image, at the flower's heart) burns white, with soft
    flame-like edges and faint streaks running out along it. V runs from the root (v = 0, the
    bottom row) to the tip (v = 1)."""
    c = Canvas(w, h)
    for y in range(h):
        v = 1 - (y + 0.5) / h
        for x in range(w):
            u = (x + 0.5) / w - 0.5
            # a broad oval blade joined to a narrow root at the heart
            wob = 0.035 * math.sin(v * 13 + u * 5) + 0.02 * math.sin(v * 29 - u * 11)
            d_oval = math.hypot(u / ((0.47 + wob) * min(1, 0.35 + v * 1.6)), (v - 0.5) / 0.48) - 1
            d_root = abs(u) / (0.06 + 0.7 * v) - 1 if v < 0.3 else 9
            d = min(d_oval, d_root)
            if d > 0.3:
                continue
            edge = max(0, min(1, -d / 0.3)) ** 1.2          # soft, brushed edge
            n = max(0, min(1, d + 1))                       # 0 deep inside, 1 at the rim
            streak = 0.96 + 0.04 * math.sin(u * 70 + v * 5)
            heart = math.exp(-(v / 0.2) ** 2)
            col = mix("#FF5AAE", "#D01068", n ** 1.5)
            col = mix(col, "#FFF0F8", min(1, heart * 1.3))
            a = edge * streak * (0.95 - 0.2 * v)
            if a > 0.012:
                c.set(x, y, col, round(255 * min(1, a)))
    return c


def _lattice(ix, iy, seed):
    h = (ix * 374761393 + iy * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def _tnoise(x, y, px, py, seed=0, octaves=4):
    """Fractal value noise in 0..1, periodic: px cells across x and py cells down y at the first octave."""
    total, amp, norm = 0.0, 1.0, 0.0
    for o in range(octaves):
        fx, fy = px * 2 ** o, py * 2 ** o
        gx, gy = x * fx, y * fy
        x0, y0 = math.floor(gx), math.floor(gy)
        tx, ty = gx - x0, gy - y0
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)

        def L(i, j):
            return _lattice(int((x0 + i) % fx), int((y0 + j) % fy), seed + o * 101)
        top = L(0, 0) + (L(1, 0) - L(0, 0)) * tx
        bot = L(0, 1) + (L(1, 1) - L(0, 1)) * tx
        total += amp * (top + (bot - top) * ty)
        norm += amp
        amp *= 0.5
    return total / norm


def ubw_sky(landscape: str, w=256, h=128) -> Canvas:
    """The sky of Unlimited Blade Works, wrapped round the inside of the marble dome: U runs
    round the horizon (tiling), V from the zenith (top) to the horizon (bottom). "twilight" is
    Shirou's burning sunset; "embers" is Archer's cold ash-grey smog, a dull rust glow low on the
    horizon (the drifting ash and embers are drawn live, not painted here)."""
    c = Canvas(w, h)
    for y in range(h):
        v = (y + 0.5) / h
        for x in range(w):
            u = (x + 0.5) / w
            cloud = _tnoise(u, v, 6, 3, seed=7 if landscape == "twilight" else 11, octaves=5)
            streak = _tnoise(u, v, 3, 14, seed=5, octaves=3)              # long bands along the horizon
            if landscape == "twilight":
                col = mix("#4A1410", "#B8381A", min(1, v * 1.4))
                col = mix(col, "#FFB24A", max(0, (v - 0.55) / 0.45) ** 1.4)
                col = mix(col, "#5A1C14", min(1, max(0, cloud - 0.55) * 1.6 * (1 - v * 0.5)))
                col = mix(col, "#FFD890", min(1, max(0, streak - 0.62) * 1.8 * v))
            else:
                # cold ash-grey smog, almost colourless; only a thin dull-rust glow on the horizon
                col = mix("#16181C", "#3C3E42", min(1, v * 1.3))
                col = mix(col, "#6A6864", min(1, max(0, cloud - 0.5) * 1.8))
                col = mix(col, "#0A0B0D", min(1, max(0, 0.42 - cloud) * 1.6))
                col = mix(col, "#7A3018", max(0, (v - 0.78) / 0.22) ** 1.8)
            c.set(x, y, col, 255)
    return c


def ubw_ground(size=128) -> Canvas:
    """The wasteland: dry, cracked earth (tiling), painted a neutral warm grey-brown so the
    renderer can tint it to the landscape light."""
    c = Canvas(size, size)
    pts = [(_lattice(i, 1, 21), _lattice(i, 2, 21)) for i in range(40)]
    for y in range(size):
        for x in range(size):
            u, v = (x + 0.5) / size, (y + 0.5) / size
            d1 = d2 = 9.0
            for (px, py) in pts:                                              # wrap-around Voronoi: crack lines
                dx = min(abs(u - px), 1 - abs(u - px))
                dy = min(abs(v - py), 1 - abs(v - py))
                d = math.hypot(dx, dy)
                if d < d1:
                    d1, d2 = d, d1
                elif d < d2:
                    d2 = d
            n = _tnoise(u, v, 8, 8, seed=3)
            col = mix("#8A7262", "#B89C84", n)
            crack = d2 - d1
            jag = 0.004 * (_tnoise(u, v, 16, 16, seed=8, octaves=2) - 0.5)
            if crack + jag < 0.006:
                col = mix(col, "#3A2C24", 0.8 * (1 - max(0, crack + jag) / 0.006))
            elif crack + jag < 0.014:
                col = mix(col, "#C8AC92", 0.2)                                      # lit lip of the crack
            c.set(x, y, col, 255)
    return c


def ubw_gear(size=256) -> Canvas:
    """One of the great gears turning in the marble sky: dark bronze, sixteen teeth, six spokes,
    a hub; lit from above-left."""
    c = Canvas(size, size)
    cx = cy = size / 2
    R = size / 2 - 2
    teeth = 16
    for y in range(size):
        for x in range(size):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy) / R
            a = math.atan2(dy, dx)
            tooth = 0.5 + 0.5 * math.cos(a * teeth)
            outer = 0.86 + (0.13 if tooth > 0.45 else 0)                    # square-ish teeth
            d = r - outer
            spoke = abs(math.sin((a - 0.3) * 3)) * r                         # six spokes
            solid = r > 0.62 or (0.09 < r < 0.2) or (spoke < 0.07 and r < 0.62)
            if r < 0.09 or not solid or d > 0.01:
                continue
            light = 0.5 + 0.35 * (-dx - dy) / (math.hypot(dx, dy) + 1e-3)
            col = mix("#3A2614", "#9A6A38", max(0, min(1, light)))
            if abs(r - 0.62) < 0.025 or abs(r - 0.2) < 0.02 or abs(d) < 0.02:
                col = mix(col, "#C89050", 0.5)                                 # worn rims
            col = mix(col, "#20140C", 0.35 * _tnoise(x / size, y / size, 6, 6, seed=9))
            c.set(x, y, col, round(255 * _cov(d * R)))
    return c


def ubw_fire(w=128, h=128) -> Canvas:
    """The heatless fire that runs across the ground as the marble opens: flame tongues (tiling
    across U), white-gold at the base to red at the tips, clear above."""
    c = Canvas(w, h)
    for x in range(w):
        u = (x + 0.5) / w
        top = 0.25 + 0.55 * _tnoise(u, 0.0, 9, 1, seed=13, octaves=3)
        for y in range(h):
            v = 1 - (y + 0.5) / h                                             # 0 at the base
            flick = _tnoise(u, v, 12, 4, seed=17, octaves=2)
            f = v / max(0.05, top + 0.15 * (flick - 0.5))
            if f > 1.05:
                continue
            col = mix("#FFF2C0", "#FF9A2A", min(1, f * 1.4))
            col = mix(col, "#D02A10", min(1, max(0, f - 0.6) / 0.4))
            alpha = min(1, (1.05 - f) / 0.3) * (0.85 + 0.15 * flick)
            if alpha > 0.01:
                c.set(x, y, col, round(255 * alpha))
    return c


def gandr_trail(w=128, h=64) -> Canvas:
    """Hazy black smoke with a crimson edge glow, wisps along its length."""
    c = Canvas(w, h)
    for y in range(h):
        v = abs((y + 0.5 - h / 2) / (h / 2))
        for x in range(w):
            wisp = 0.12 * math.sin(x / w * math.pi * 6 + v * 3) * math.sin(x / w * math.pi * 2.3)
            vv = max(0.0, min(1.0, v + wisp))
            a = (1 - vv ** 1.3) * 0.9
            col = mix("#1A0406", "#C21F35", min(1, vv * 1.4))
            if a > 0.004:
                c.set(x, y, col, round(255 * a))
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


# ---- Phase 9: 3D Kanshou and Bakuya --------------------------------------------------------
#
# The falchions are measured off the TYPE-MOON wiki's "Kanshou bakuya v3.png" (1050x1517, the
# left blade). Image pixel (ix, iy) -> model (8 + (ix - KB_CX) * KB_S, (KB_BASE - iy) * KB_S): the
# pommel's foot sits at model y 0 and the blade's spine runs up the middle of the 16-unit column.
# The blade's broad faces carry a decal: a 24x24-unit square centred on KB_DECAL_C, painted at
# 16 px per unit into the atlas's top-left 384x384.
KB_S, KB_CX, KB_BASE = 0.014, 260, 1500
KB_DECAL_C, KB_DECAL_SIZE, KB_DECAL_PX = (8.0, 12.5), 24.0, 384


def _hex_edge(x, y, r):
    """Distance (in units of r) from a point to the nearest edge of a flat-topped hex lattice."""
    q = (2 / 3 * x) / r
    rr = (-1 / 3 * x + math.sqrt(3) / 3 * y) / r
    # cube rounding to the nearest hex centre
    cx, cz = q, rr
    cy = -cx - cz
    rx, ry, rz = round(cx), round(cy), round(cz)
    dx, dy, dz = abs(rx - cx), abs(ry - cy), abs(rz - cz)
    if dx > dy and dx > dz: rx = -ry - rz
    elif dy > dz: ry = -rx - rz
    else: rz = -rx - ry
    hx = r * 3 / 2 * rx
    hy = r * math.sqrt(3) * (rz + rx / 2)
    px, py = abs(x - hx), abs(y - hy)
    # flat-topped hex of circumradius r: inradius r*sqrt(3)/2
    d = max(py, px * math.sqrt(3) / 2 + py / 2)
    return (r * math.sqrt(3) / 2 - d) / r


def falchion_material(kind: str) -> Canvas:
    """Kanshou (black, a dark-red tortoise-shell hex lattice, a pale inlay) or Bakuya (white with a
    lavender sheen, a black inlay), after "Kanshou bakuya v3.png". Both: a slim triangular inlay
    rising from the guard, a yin-yang at its foot, a copper guard and pommel, black leather wrap.
    512x512 at 16 px per unit: blade decal (0,0 384x384), copper (384,0 128x128), wrap (384,128
    128x128), silver ring (384,256 128x128), dark (0,384 128x128)."""
    c = Canvas(512, 512)
    black = kind == "kanshou"
    def paint(ix, iy):
            t = max(0.0, min(1.0, (1140 - iy) / 1090))          # 0 at the guard, 1 at the tip
            across = max(0.0, min(1.0, (ix - 160) / 200))       # 0 at the edge, 1 at the spine
            if black:
                col = mix("#2A272C", "#121014", abs(across - 0.35) * 1.6)
                if _hex_edge(ix, iy, 40) < 0.05:
                    col = "#6A1A20"
            else:
                col = mix("#F6F2FC", "#B9A8DC", abs(across - 0.3) * 1.3)
                col = mix(col, "#FFFFFF", max(0.0, 0.35 - abs(t - 0.22)) * 1.2)   # the sheen above the hilt
            # the inlay: apex at (262, 818), widening to the guard
            if 818 < iy < 1110:
                half = (iy - 818) / (1110 - 818) * 44
                if abs(ix - 260) < half:
                    col = mix("#E2D8F2", "#FFFFFF", 0.3 * (1 - (iy - 818) / 300)) if black else "#141216"
            # the yin-yang at the inlay's foot
            dx, dy = ix - 250, iy - 1090
            r = 38
            if math.hypot(dx, dy) < r:
                light = (dx > 0) != (math.hypot(dx, dy - r / 2) < r / 2) or math.hypot(dx, dy + r / 2) < r / 2
                if math.hypot(dx, dy - r / 2) < r / 7: light = False
                if math.hypot(dx, dy + r / 2) < r / 7: light = True
                col = "#F2EEF8" if light else "#141216"
            return col

    # each texel averages 3x3 samples so the inlay and the yin-yang keep smooth edges
    for py in range(KB_DECAL_PX):
        for px in range(KB_DECAL_PX):
            acc = [0, 0, 0]
            for sy in (0.17, 0.5, 0.83):
                for sx in (0.17, 0.5, 0.83):
                    X = KB_DECAL_C[0] + ((px + sx) / KB_DECAL_PX - 0.5) * KB_DECAL_SIZE
                    Y = KB_DECAL_C[1] - ((py + sy) / KB_DECAL_PX - 0.5) * KB_DECAL_SIZE
                    r, g, b = rgb(paint(KB_CX + (X - 8) / KB_S, KB_BASE - Y / KB_S))
                    acc[0] += r; acc[1] += g; acc[2] += b
            c.set(px, py, hexc([v / 9 for v in acc]))
    swatch(c, 384, 0, 128, 128, lambda u, v, x, y: shade(mix("#D08A44", "#7A3E1C", v), 1.1) if (x * 3 + y) % 9 == 0
           else mix("#D08A44", "#7A3E1C", v))                                       # copper
    def strap(u, v, x, y):   # leather straps wound on the bias: each turn lit along its middle, dark where it overlaps the next
        k = ((x * 0.8 + y) % 14) / 14
        if k > 0.88: return "#0A0809"
        return mix("#4A4548", "#1A1719", abs(k - 0.4) * 2)
    swatch(c, 384, 128, 128, 128, strap)                                             # leather wrap

    def flutes(u, v, x, y):  # dark bronze, lit on the edge side, carved with grooves running down the cap
        col = mix("#C0702A", "#3A200E", min(1.0, u * 1.2))
        if x % 6 == 0 and y > 4:
            col = mix(col, "#1E1006", 0.7)
        return col
    swatch(c, 412, 128, 36, 128, flutes)
    swatch(c, 448, 128, 64, 64, lambda u, v, x, y: mix("#6A3A16", "#3A200E", (u + v) / 2))   # the pommel's foot
    swatch(c, 384, 256, 128, 128, lambda u, v, x, y: mix("#E8ECF2", "#7A808A", v))     # silver ring
    swatch(c, 0, 384, 128, 128, lambda u, v, x, y: mix("#2A2A30", "#18181C", v))
    return c


# Caladbolg II is measured off the TYPE-MOON wiki's "Caladbolg v2.png" (386x2214): image pixel
# (ix, iy) -> model (8 + (ix - CAL_CX) * CAL_S, (CAL_BASE - iy) * CAL_S). The guard's outline and
# its two navy lightning-shaped inlays are kept here so the mesh and its decal share them.
CAL_S, CAL_CX, CAL_BASE = 0.0115, 190, 2195
CAL_GUARD = [(118, 1600), (104, 1610), (90, 1619), (76, 1627), (62, 1633), (48, 1639), (34, 1645), (20, 1652), (34, 1686),
             (48, 1704), (62, 1716), (76, 1723), (90, 1727), (104, 1736), (118, 1744), (140, 1742), (160, 1725),
             (178, 1745), (192, 1790), (206, 1745), (222, 1725), (244, 1738), (272, 1737), (286, 1727), (300, 1719),
             (314, 1716), (328, 1703), (342, 1685), (356, 1650), (342, 1637), (328, 1633), (314, 1628), (300, 1619),
             (286, 1610), (272, 1600)]
CAL_INLAYS = [[(55, 1680), (113, 1660), (87, 1690), (147, 1673)], [(321, 1680), (263, 1660), (289, 1690), (229, 1673)]]
CAL_DECAL_C, CAL_DECAL_SIZE, CAL_DECAL_PX = (188, 1680), 4.6, 74


def _seg_dist(p, a, b):
    ax, ay = b[0] - a[0], b[1] - a[1]
    t = max(0.0, min(1.0, ((p[0] - a[0]) * ax + (p[1] - a[1]) * ay) / max(1e-9, ax * ax + ay * ay)))
    return math.hypot(p[0] - a[0] - ax * t, p[1] - a[1] - ay * t)


def _inside(p, poly):
    c = False
    for (x1, y1), (x2, y2) in zip(poly, poly[1:] + poly[:1]):
        if (y1 > p[1]) != (y2 > p[1]) and p[0] < x1 + (x2 - x1) * (p[1] - y1) / (y2 - y1):
            c = not c
    return c


def caladbolg_material() -> Canvas:
    """Caladbolg II after "Caladbolg v2.png", 256x256 at 16 px per unit.
    - helix (0,0 64x128): the drill, mapped across by the position within each turn (0 just under a
      ridge, 1 at the ridge's edge): deep shadow under the ridge, the thin navy line, then polished
      chrome rising to a white highlight and a bright rim at the edge.
    - guard decal (64,0 74x74): cream gold shading to ochre at the inked outline, two navy inlays.
    - step (64,80 32x32): the ridge's underside. Then light/mid/dark tones, picked by which way a face
      points: steel (144,0), gold (0,128), blue (64,128), dark steel (128,128)."""
    c = Canvas(256, 256)

    def helix(u, v, x, y):
        stops = [(0.0, "#4C5260"), (0.04, "#4C5260"), (0.045, "#22309A"), (0.10, "#22309A"), (0.105, "#6E7482"),
                 (0.16, "#9CA2AE"), (0.42, "#F8FAFC"), (0.68, "#D8DCE4"), (0.92, "#9EA4B0"), (0.94, "#FFFFFF"), (1.0, "#FFFFFF")]
        for (a, ca), (b, cb) in zip(stops, stops[1:]):
            if a <= u <= b:
                return mix(ca, cb, (u - a) / max(1e-6, b - a))
        return "#FFFFFF"
    swatch(c, 0, 0, 64, 128, helix)

    def guard_px(px, py):
        ix = CAL_DECAL_C[0] + ((px + 0.5) / CAL_DECAL_PX - 0.5) * CAL_DECAL_SIZE / CAL_S
        iy = CAL_DECAL_C[1] + ((py + 0.5) / CAL_DECAL_PX - 0.5) * CAL_DECAL_SIZE / CAL_S
        p = (ix, iy)
        if not _inside(p, CAL_GUARD):
            return "#94783A"
        if any(_seg_dist(p, a, b) < 8.5 for line in CAL_INLAYS for a, b in zip(line, line[1:])):
            return "#1E2A7A"
        d = min(_seg_dist(p, a, b) for a, b in zip(CAL_GUARD, CAL_GUARD[1:] + CAL_GUARD[:1]))
        if d < 2.5:
            return "#5E4E28"
        col = mix("#FFF8DA", "#EADBA2", max(0.0, min(1.0, (iy - 1610) / 140)))
        return mix("#C2A660", col, min(1.0, d / 16))
    for py in range(CAL_DECAL_PX):
        for px in range(CAL_DECAL_PX):
            c.set(64 + px, py, guard_px(px, py))
    swatch(c, 64, 80, 32, 32, lambda u, v, x, y: mix("#1E2A80", "#141A50", v))
    tones = {(144, 0): ("#FBFCFE", "#E4E8EE"), (144, 32): ("#C2C8D2", "#A6ACB8"), (144, 64): ("#7C828E", "#5A5F6B"),
             (0, 128): ("#FFF9DC", "#F4EAC0"), (0, 160): ("#EADCA4", "#D8C68A"), (0, 192): ("#B89C58", "#94783A"),
             (64, 128): ("#6E80E0", "#5466CC"), (64, 160): ("#3446B0", "#28389A"), (64, 192): ("#1A2468", "#121A4E"),
             (128, 128): ("#A4AAB4", "#8A909A"), (160, 128): ("#3E424A", "#30333A"), (192, 128): ("#16171B", "#0E0F12")}
    for (x0, y0), (a, b) in tones.items():
        swatch(c, x0, y0, 64 if x0 < 128 or y0 < 128 else 32, 32, lambda u, v, x, y, a=a, b=b: mix(a, b, v))
    return c


# Hrunting is measured off the TYPE-MOON wiki's "Hruntingarrow1.png" (688x2012): image pixel (ix, iy)
# -> model (8 + (ix - HR_CX) * HR_S, (HR_BASE - iy) * HR_S). HR_OUTLINE is its silhouette, traced
# from the art's alpha and simplified (image px, clockwise): the swept-back barbs are flat blades,
# so the outline given thickness is their shape.
HR_S, HR_CX, HR_BASE = 0.012, 346, 2000
HR_OUTLINE = [(350, 18), (350, 30), (358, 50), (358, 86), (362, 90), (362, 182), (366, 186), (370, 274), (374, 278), (374, 302), (378, 306), (378, 330), (382, 334), (382, 378), (374, 406), (378, 442), (366, 478), (366, 506), (362, 510), (370, 514), (366, 526), (366, 706), (370, 710), (370, 726), (374, 730), (374, 746), (378, 750), (390, 818), (398, 830), (418, 890), (418, 894), (410, 890), (358, 838), (354, 842), (354, 914), (366, 926), (366, 970), (362, 974), (362, 1002), (354, 1022), (350, 1110), (354, 1114), (354, 1134), (366, 1138), (378, 1126), (386, 1106), (386, 1118), (382, 1122), (382, 1166), (378, 1170), (378, 1242), (374, 1246), (374, 1258), (378, 1262), (382, 1414), (386, 1418), (386, 1454), (390, 1458), (390, 1482), (394, 1486), (398, 1526), (418, 1590), (426, 1602), (394, 1558), (366, 1498), (362, 1502), (362, 1586), (366, 1590), (370, 1690), (374, 1694), (374, 1718), (378, 1722), (382, 1762), (390, 1782), (390, 1790), (382, 1798), (374, 1822), (374, 1866), (382, 1882), (406, 1906), (426, 1918), (426, 1926), (406, 1962), (362, 1990), (330, 1990), (306, 1982), (290, 1970), (270, 1946), (262, 1930), (262, 1918), (278, 1910), (306, 1882), (314, 1866), (314, 1822), (310, 1818), (310, 1806), (298, 1786), (310, 1746), (318, 1666), (322, 1662), (326, 1506), (330, 1502), (330, 1322), (326, 1318), (326, 1306), (322, 1302), (318, 1306), (310, 1334), (274, 1398), (282, 1374), (286, 1334), (294, 1310), (294, 1282), (298, 1278), (302, 1190), (306, 1186), (306, 1126), (310, 1122), (310, 1038), (318, 1026), (314, 970), (310, 966), (310, 930), (306, 926), (306, 902), (302, 898), (302, 874), (298, 870), (294, 842), (306, 862), (326, 878), (334, 870), (334, 806), (318, 786), (314, 790), (286, 830), (266, 870), (266, 878), (266, 842), (270, 838), (270, 822), (274, 818), (274, 802), (282, 778), (282, 750), (294, 710), (294, 686), (306, 646), (306, 622), (310, 618), (310, 594), (314, 590), (310, 442), (306, 438), (306, 418), (302, 414), (294, 370), (302, 386), (314, 398), (318, 394), (318, 326), (322, 322), (322, 298), (326, 294), (326, 270), (330, 266), (334, 178), (338, 174), (338, 102), (342, 98), (342, 54), (346, 50)]
HR_DECAL_C, HR_DECAL_SIZE, HR_DECAL_PX = (346, 1000), 24.5, 196


def hrunting_material() -> Canvas:
    """Hrunting: glossy black metal. 256x256. The blade decal (0,0 196x196, 8 px per unit) is lit
    down the spine and along the outline's edges, dark between; the round parts take light, mid
    and dark gunmetal by which way they face (196,0 60x32 each, 16 px per unit)."""
    c = Canvas(256, 256)
    poly = HR_OUTLINE
    for py in range(HR_DECAL_PX):
        for px_ in range(HR_DECAL_PX):
            ix = HR_DECAL_C[0] + ((px_ + 0.5) / HR_DECAL_PX - 0.5) * HR_DECAL_SIZE / HR_S
            iy = HR_DECAL_C[1] + ((py + 0.5) / HR_DECAL_PX - 0.5) * HR_DECAL_SIZE / HR_S
            p = (ix, iy)
            if not _inside(p, poly):
                c.set(px_, py, "#101014")
                continue
            edge = min(_seg_dist(p, a, b) for a, b in zip(poly, poly[1:] + poly[:1]))
            spine = abs(ix - HR_CX)
            col = mix("#3E4048", "#141418", min(1.0, spine / 26))
            if edge < 5:
                col = mix("#6A6E78", col, edge / 5)
            c.set(px_, py, col)
    for i, (a, b) in enumerate((("#7A7E88", "#5C6068"), ("#34363E", "#26282E"), ("#141518", "#0C0C0F"))):
        swatch(c, 196, 32 * i, 60, 32, lambda u, v, x, y, a=a, b=b: mix(a, b, v))
    swatch(c, 196, 96, 60, 32, lambda u, v, x, y: "#2C2E34" if (y // 3) % 2 else "#1A1B20")   # the carved grip
    return c


# The Overedge forms are measured off the TYPE-MOON wiki's "Kanshou bakuya M.png" (left sword, 1050x2450):
# image pixel (ix, iy) -> model (8 + (ix - OE_CX) * OE_S, (OE_BASE - iy) * OE_S). OE_OUTLINE is its
# silhouette traced from the art's alpha and simplified (image px): the feathered spikes along the
# back are flat, so the outline given thickness is their shape. Both blades share it (a matched pair).
OE_S, OE_CX, OE_BASE = 0.0115, 300, 2440
OE_OUTLINE = [(418, 22), (426, 50), (430, 170), (434, 174), (430, 378), (426, 382), (426, 434), (422, 438), (422, 506), (374, 742), (374, 850), (370, 854), (370, 898), (390, 926), (390, 970), (398, 1006), (394, 1010), (382, 998), (362, 1006), (382, 1066), (386, 1098), (394, 1106), (410, 1078), (414, 1078), (414, 1110), (398, 1138), (406, 1174), (402, 1190), (386, 1214), (382, 1250), (370, 1274), (374, 1282), (402, 1266), (398, 1274), (402, 1310), (374, 1346), (366, 1366), (370, 1382), (382, 1362), (398, 1358), (390, 1370), (390, 1386), (394, 1390), (414, 1390), (398, 1434), (414, 1450), (414, 1462), (402, 1482), (394, 1534), (382, 1554), (374, 1590), (382, 1594), (410, 1566), (410, 1590), (394, 1638), (398, 1654), (394, 1658), (410, 1670), (410, 1698), (414, 1702), (422, 1702), (434, 1686), (462, 1674), (422, 1750), (422, 1774), (438, 1786), (438, 1822), (442, 1826), (466, 1806), (490, 1794), (466, 1826), (462, 1846), (446, 1874), (446, 1898), (450, 1902), (470, 1902), (462, 1922), (446, 1942), (450, 1946), (470, 1946), (474, 1942), (478, 1946), (498, 1946), (498, 1950), (422, 1998), (430, 2010), (410, 2022), (434, 2038), (402, 2054), (418, 2074), (378, 2074), (366, 2086), (362, 2098), (342, 2118), (334, 2150), (334, 2178), (338, 2262), (354, 2318), (362, 2326), (378, 2374), (366, 2410), (346, 2426), (314, 2434), (290, 2422), (286, 2418), (294, 2402), (298, 2366), (282, 2298), (274, 2282), (274, 2254), (270, 2250), (274, 2122), (266, 2102), (250, 2090), (234, 2090), (214, 2102), (194, 2102), (194, 2014), (186, 1994), (186, 1970), (198, 1918), (166, 1882), (170, 1306), (166, 1302), (166, 934), (162, 930), (162, 894), (166, 890), (170, 742), (174, 738), (186, 598), (190, 594), (202, 502), (210, 486), (230, 402), (258, 314), (286, 258), (286, 250), (298, 234), (314, 190), (366, 94)]
OE_DECAL_C, OE_DECAL_SIZE, OE_DECAL_PX = (300, 1220), 28.5, 448


def overedge_material(kind: str) -> Canvas:
    """Overedge Kanshou (black, a dark-red tortoise-shell lattice) or Bakuya (white-violet): the
    blade decal (0,0 448x448) is lit along the outline's edges, sheened down the middle, and its
    lower back is broken into feather-like streaks, as in the art. Swatches at x 448: the grip's
    dark wrap (448,0 64x128) and the copper collars (448,128 64x64)."""
    from PIL import ImageFilter
    c = Canvas(512, 512)
    n = OE_DECAL_PX
    per = OE_DECAL_SIZE / OE_S / n                          # image px per decal px
    ox, oy = OE_DECAL_C[0] - n / 2 * per, OE_DECAL_C[1] - n / 2 * per
    mask = Image.new("L", (n, n), 0)
    ImageDraw.Draw(mask).polygon([((x - ox) / per, (y - oy) / per) for x, y in OE_OUTLINE], fill=255)
    inner = mask.filter(ImageFilter.MinFilter(5))
    mk, ik = mask.load(), inner.load()
    dark = kind == "kanshou"
    base, sheen, streak, rim = (("#23262C", "#6A7078", "#9098A2", "#8A9098") if dark
                                else ("#C8C2E2", "#F2F0FA", "#8A84B4", "#FFFFFF"))
    rnd = random.Random(7 if dark else 11)
    streaks = set()
    for _ in range(900):                                    # short slanted strokes, thickest low on the back
        iy = rnd.uniform(700, 2100)
        ix = rnd.uniform(180, 470)
        w = min(1, (iy - 700) / 900) * min(1, max(0, (ix - 220) / 140))
        if rnd.random() > w:
            continue
        L = rnd.uniform(25, 70)
        for t in range(int(L)):
            sx, sy = ix + t * 0.35, iy - t
            streaks.add((int((sx - ox) / per), int((sy - oy) / per)))
    for py in range(n):
        for px_ in range(n):
            if not mk[px_, py]:
                c.set(px_, py, "#101014")
                continue
            ix, iy = ox + (px_ + 0.5) * per, oy + (py + 0.5) * per
            col = mix(base, sheen, max(0.0, 1 - abs(ix - 290) / 110) * 0.55 * max(0.0, 1 - abs(iy - 900) / 900))
            if dark and iy < 1900:                          # the hexagonal lattice, dark red, fading low
                r0 = int(iy / 78)                           # hex cell centres: rows 78 px apart, offset by half
                ds = sorted(math.hypot(ix - (q + 0.5 * (r % 2)) * 90, iy - r * 78)
                            for r in range(r0 - 1, r0 + 3) for q in range(int(ix / 90) - 1, int(ix / 90) + 3))
                if ds[1] - ds[0] < 9:                       # on the edge between the two nearest cells
                    col = mix(col, "#8A1A1E", 0.7 * min(1.0, (1900 - iy) / 500))
            if (px_, py) in streaks:
                col = streak
            if not ik[px_, py]:
                col = mix(col, rim, 0.6)
            c.set(px_, py, col)
    swatch(c, 448, 0, 64, 128, lambda u, v, x, y: "#2E342E" if (y // 4) % 2 else "#1C201C")
    swatch(c, 448, 128, 64, 64, lambda u, v, x, y: mix("#D08A40", "#7A4418", v))
    return c


def bow_material() -> Canvas:
    """Archer's bow: matte black limbs (light, mid and dark by facing, 0,0 / 0,16 / 0,32, 64x16 at
    16 px per unit), a dark leather grip wrap (0,48) and the pale string (60,48)."""
    c = Canvas(64, 64)
    for i, (a, b) in enumerate((("#4A4850", "#3A3840"), ("#2A282F", "#222027"), ("#151418", "#0F0E11"))):
        swatch(c, 0, 16 * i, 64, 16, lambda u, v, x, y, a=a, b=b: mix(a, b, v))
    swatch(c, 0, 48, 60, 16, lambda u, v, x, y: "#4A2A22" if (x // 3) % 2 else "#3A201A")
    swatch(c, 60, 48, 4, 16, lambda u, v, x, y: "#E8E2D0")
    return c


def code_material(kind: str) -> Canvas:
    """Each model's 64x64 atlas: blade (0,0 32x32, gradient across U), metal (32,0 32x16),
    grip (32,16 32x16), jewel (0,32 16x16), accent (16,32 16x16), dark (32,32 16x16),
    glow (48,32 16x16), plate (0,48 32x16) and trim (32,48 32x16). For Volumen the blade slot holds
    the quicksilver reflection, the glow slot its glass and trim its cork."""
    c = Canvas(64, 64)
    if kind == "azoth_dagger":   # wiki "Azoth.png": white-to-violet steel, dark mauve furniture, olive braid
        swatch(c, 0, 0, 32, 32, blade_material("#F4F2FC", "#B9AEDC", "#5A4A8C"))
        swatch(c, 32, 0, 32, 16, metal("#7A6460", "#2E2220"))                       # guard, jewel cup
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: "#3A3A22" if (x + y) % 4 == 0 or (x - y) % 4 == 0
               else mix("#5E5E3A", "#4A4A2C", u))                                 # braided olive leather
        swatch(c, 0, 32, 16, 16, gem_swatch("#F04848", "#5A0808"))
        swatch(c, 16, 32, 16, 16, metal("#6A5450", "#2A1E1C"))                      # guard discs
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#1A1010")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#E2DAF6", u))
        def plate(u, v, x, y):   # the dark plate with its red engraved script down the middle
            col = mix("#6A5858", "#2E2424", abs(u - 0.5) * 2)
            if abs(u - 0.5) < 0.12 and y % 4 != 0 and (x * 7 + y * 3) % 5 < 3:
                return "#A8343A"
            return col
        swatch(c, 0, 48, 32, 16, plate)
    elif kind == "black_key":    # wiki "Black keys.png": steel needle, crimson hilt carved in black
        swatch(c, 0, 0, 32, 32, blade_material("#F4F6FA", "#B8BEC8", "#5E6672", ridge="#E8ECF2"))
        swatch(c, 32, 0, 32, 16, metal("#E2E6EC", "#7C8592"))
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: "#3A0610" if y % 5 == 0 else mix("#C21E34", "#7A0E1E", u))
        swatch(c, 0, 32, 16, 16, gem_swatch("#E2E6EC", "#7C8592"))
        swatch(c, 16, 32, 16, 16, lambda u, v, x, y: mix("#B01A2E", "#6E0E1B", v))   # end caps
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#4E0A12")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#DDE2EA", u))
        glyph = ["0110011000101101", "1001010110100101", "1010010010110010", "0101101001001011"]
        def guard(u, v, x, y):   # crimson, carved with black script strokes
            if 4 <= y <= 11 and glyph[(y - 4) // 2][x % 16] == "1" and (x + y) % 3:
                return "#1A0206"
            return mix("#D0243A", "#7A0E1E", v)
        swatch(c, 32, 48, 32, 16, guard)
    elif kind == "jeweled_sword_zelretch":   # FGO CE / Ufotable: prismatic crystal, dark steel hilt
        def crystal(u, v, x, y):
            facet = ((x // 4) + (y // 6)) % 3
            k = abs(u - 0.5) * 2
            tones = ["#FFFFFF", "#E6F4FF", "#C9D3F2"] if u < 0.5 else ["#D2DBF5", "#B4C0EA", "#97A4D8"]
            col = tones[facet] if k > 0.12 else "#FFFFFF"
            if k > 0.9 or (facet == 2 and (x + y) % 9 == 0):
                import colorsys
                col = hexc([255 * q for q in colorsys.hsv_to_rgb((y / 32 + x / 64) % 1, 0.35, 1)])
            return col
        swatch(c, 0, 0, 32, 32, crystal)
        swatch(c, 32, 0, 32, 16, metal("#9AA0AA", "#34363C"))                      # pommel, collar
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#5E626A", "#24262A", u))  # grip
        swatch(c, 0, 32, 16, 16, gem_swatch("#FFFFFF", "#9FB4E6"))
        swatch(c, 16, 32, 16, 16, gem_swatch("#EAF4FF", "#B9C8EE"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#E8ECF4" if (x * 5 + y * 3) % 17 == 0
               else mix("#5A5C62", "#26272C", (u + v) / 2))                       # dark crystal cluster
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#DDEBFF", u))
    elif kind == "volumen_hydrargyrum":      # anime / FGO CE: quicksilver in a glass test tube
        def quicksilver(u, v, x, y):
            ry = v * 1.6 - 0.6
            if ry < -0.15: return mix("#F4F8FC", "#B9CADB", (ry + 1) / 0.85)
            if ry < 0.05: return mix("#3A404A", "#596170", (ry + 0.15) / 0.2)
            return mix("#8E96A2", "#4C5360", min(1, ry))
        swatch(c, 0, 0, 32, 32, quicksilver)
        swatch(c, 32, 0, 32, 16, metal("#F2D27A", "#8C6418"))
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#FFFFFF", "#C9D0D8", u ** 1.5))
        swatch(c, 0, 32, 16, 16, gem_swatch("#FFFFFF", "#9AA4B0"))
        swatch(c, 16, 32, 16, 16, lambda u, v, x, y: mix("#E8ECF0", "#AEB6C0", v))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#1E2228")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#E8F2F8", "#C4D4DE", v))  # glass
        swatch(c, 32, 48, 32, 16, lambda u, v, x, y: shade("#B88A58", 0.85) if (x * 3 + y * 5) % 7 == 0
               else mix("#C49A68", "#8A6440", v))                                  # cork
    for x0 in (0, 32):   # unused bottom slots stay dark
        if not c.get(x0, 48):
            swatch(c, x0, 48, 32, 16, lambda u, v, x, y: mix("#2A2A30", "#18181C", v))
    return c


# =============================================================================================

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


# =============================================================================================
# Mystic Eyes (Phase 8)
# =============================================================================================

# Iris colours. Canon where it shows: Medusa's Cybele has square pupils in a pale violet iris;
# Shiki's Death Perception glows blue; Enchantment is Gold (Arcueid); Seeing Emotions is cut from
# malachite; Flame from ruby. "Normal Mystic Eyes shine red or green, strong ones glow a luminous Gold":
# ordinary eyes are red or green; Faker's Compulsion glows orange, Fujino's Distortion is blood-red.
EYE_IRIS = {
    "charm": "#C8283E", "binding": "#E04A3A", "flame": "#E0115F", "precognition": "#7ADF9A",
    "illusion": "#3ACF72", "jinx": "#9A1A2A", "retrocognition": "#1E7A48", "compulsion": "#FF8A2A",
    "distortion": "#8A0A14", "enchantment": "#F2C84A", "seeing_emotions": "#2FA86A",
    "petrification": "#C8B8F0", "death_perception": "#4AA8FF",
}


def _eyeball(c: Canvas, cx, cy, r, iris, square_pupil=False):
    """A preserved eyeball seen from the front: white globe, coloured iris, dark pupil, a highlight."""
    for p in c.mask(lambda d: d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=1)):
        k = math.hypot(p[0] - cx + 0.8, p[1] - cy + 0.8) / r
        c.set(*p, mix("#F4F0EA", "#B8AEA4", min(1, k ** 2)))
    ri = r * 0.58
    for p in c.mask(lambda d: d.ellipse([cx - ri, cy - ri, cx + ri, cy + ri], fill=1)):
        k = math.hypot(p[0] - cx, p[1] - cy) / ri
        c.set(*p, mix(shade(iris, 1.25), shade(iris, 0.6), k))
    rp = r * 0.26
    if square_pupil:
        c.fill(c.poly([(cx - rp, cy - rp), (cx + rp, cy - rp), (cx + rp, cy + rp), (cx - rp, cy + rp)]), "#120A18")
    else:
        c.fill(c.mask(lambda d: d.ellipse([cx - rp, cy - rp, cx + rp, cy + rp], fill=1)), "#0E0A10")
    c.set(round(cx - ri * 0.5), round(cy - ri * 0.5), "#FFFFFF")


def mystic_eye_icon(kind: str, size=32) -> Canvas:
    """A Mystic Eye as the Rail Zeppelin keeps them: in a glass cylinder of preserving fluid
    (TYPE-MOON wiki, Rail Zeppelin: "glass cylinders containing more than ten thousand eyeballs";
    "Mystic Eyeball.jpg": the eye with its nerve trailing below). Iris in the eye's colour."""
    c = Canvas(size, size)
    s = size / 32
    x0, x1, y0, y1 = 8 * s, 23 * s, 5 * s, 28 * s
    for y in range(int(y0), int(y1) + 1):                      # the glass and its fluid
        for x in range(int(x0), int(x1) + 1):
            u = (x - x0) / (x1 - x0)
            col = mix("#BFE0E8", "#6E9AA8", u ** 1.3)
            if y > y0 + 3 * s: col = mix(col, "#9AC8A0", 0.35)   # the preserving fluid
            if 0.12 < u < 0.22: col = mix(col, "#FFFFFF", 0.6)    # highlight down the glass
            c.set(x, y, col, 200)
    for x in range(int(x0) - 1, int(x1) + 2):                  # brass caps
        for y in list(range(int(y0) - 2, int(y0) + 1)) + list(range(int(y1), int(y1) + 3)):
            c.set(x, y, mix("#F2D27A", "#7A5410", (x - x0 + 1) / (x1 - x0 + 2)))
    cx, cy = 15.5 * s, 13.5 * s
    for i in range(10):                                         # the optic nerve trailing down
        t = i / 9
        x = cx + 2.2 * s * math.sin(t * 3.2) + 1 * s
        y = cy + 4 * s + t * 8 * s
        w = 1.6 * s * (1 - t * 0.6)
        for p in c.mask(lambda d: d.ellipse([x - w, y - w * 0.7, x + w, y + w * 0.7], fill=1)):
            c.set(*p, mix("#E8C8C0", "#A07870", t))
    _eyeball(c, cx, cy, 5.5 * s, EYE_IRIS[kind], square_pupil=(kind == "petrification"))
    c.outline("#1E2A30")
    return c


def malachite_icon(size=32) -> Canvas:
    """Malachite: a rounded green stone in concentric bands, polished on top."""
    c = Canvas(size, size)
    cx, cy, rx, ry = 15.5, 17, 12.5, 10
    for p in c.mask(lambda d: d.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=1)):
        x, y = p
        r = math.hypot((x - cx + 4) / rx, (y - cy + 6) / ry)
        band = (r * 9) % 1
        col = "#0E5A36" if band < 0.22 else mix("#2FB874", "#16804A", band)
        k = math.hypot((x - cx) / rx, (y - cy) / ry)
        c.set(x, y, shade(col, 1.18 - 0.35 * k))
    c.set(11, 11, "#E8FFF2"); c.set(12, 11, "#B8F0D0"); c.set(11, 12, "#B8F0D0")
    c.outline("#06301C")
    return c


# Mystic Eye Killers styles: (lens half-width, half-height, corner radius, rim px, drop, half-rim,
# frame colour). Shiki Tohno's are canon; the rest follow glasses TYPE-MOON characters wear
# (approved gap-fill). Matches client.vfx.EyeFaceLayer.Frames.
KILLER_STYLES = {
    "shiki": (5, 4, 2, 1, 0, False, "#24202A"),
    "ciel": (5, 4, 4, 1, 0, False, "#262030"),
    "mikiya": (5.5, 4, 0.5, 2, 0, False, "#101014"),
    "touko": (5, 2.5, 0.5, 1, 1, False, "#30221C"),
    "mash": (5, 4, 2, 1, 0, True, "#201A2A"),
}


def eye_killers_icon(style="shiki", size=32) -> Canvas:
    """Mystic Eye Killers in one of KILLER_STYLES: two lenses, faintly tinted, with a glint."""
    hx, hy, r, rim, drop, half, frame = KILLER_STYLES[style]
    c = Canvas(size, size)
    cy = 15 + drop
    for lc in (8, 24):
        box = [lc - hx, cy - hy, lc + hx, cy + hy]
        lens = c.mask(lambda d: d.rounded_rectangle(box, radius=r, fill=1))
        c.fill(lens, "#B8CCE0", 150)
        for p in c.line((lc - hx + 2, cy - hy + 1), (lc - hx + 4, cy - hy + 1)): c.set(*p, "#FFFFFF")
        ring = c.mask(lambda d: d.rounded_rectangle(box, radius=r, outline=1, width=rim))
        if half:
            ring = {(x, y) for (x, y) in ring if y <= cy}
        c.fill(ring, frame)
    by = cy - hy + 1
    for p in c.line((8 + hx, by), (24 - hx, by), width=rim): c.set(*p, frame)   # bridge
    for p in c.line((8 - hx, by), (1, by - 3), width=rim): c.set(*p, frame)     # temples
    for p in c.line((24 + hx, by), (31, by - 3), width=rim): c.set(*p, frame)
    return c


def petrified_stone(size=64) -> Canvas:
    """Cybele's stone, laid over a victim's model: mottled grey rock with fine dark cracks.
    Tiles over any model's UVs (the stone layer stretches it across the entity texture)."""
    import random
    rnd = random.Random(7)
    c = Canvas(size, size)
    for y in range(size):
        for x in range(size):
            n = (math.sin(x * 0.45 + y * 0.2) + math.sin(x * 0.13 - y * 0.37) + math.sin((x + y) * 0.71)) / 3
            g = 0.5 + 0.35 * n + rnd.uniform(-0.12, 0.12)
            c.set(x, y, mix("#6E6C72", "#C4C2C8", max(0.0, min(1.0, g))))
    for _ in range(9):                                   # cracks: short zigzag runs
        x, y = rnd.uniform(0, size), rnd.uniform(0, size)
        ang = rnd.uniform(0, math.tau)
        for _ in range(rnd.randint(6, 12)):
            ang += rnd.uniform(-0.9, 0.9)
            nx, ny = x + math.cos(ang) * 3, y + math.sin(ang) * 3
            for p in c.line((x, y), (nx, ny)):
                c.set(p[0] % size, p[1] % size, "#3E3C42")
            x, y = nx, ny
    return c


def _effect_eye(c: Canvas, iris, lid="#2A1A20"):
    """An almond eye filling an 18px effect icon."""
    eye = c.mask(lambda d: d.polygon([(1, 9), (5, 4), (12, 4), (16, 9), (12, 14), (5, 14)], fill=1))
    c.fill(eye, "#F2EEE8")
    for p in c.mask(lambda d: d.ellipse([5, 5, 12, 12], fill=1)):
        if p in eye: c.set(*p, mix(shade(iris, 1.2), shade(iris, 0.6), math.hypot(p[0] - 8.5, p[1] - 8.5) / 4))
    for p in c.mask(lambda d: d.ellipse([7, 7, 10, 10], fill=1)): c.set(*p, "#0E0A10")
    c.set(7, 7, "#FFFFFF")


def effect_beguiled(size=18) -> Canvas:
    """Charm and Illusion: a red-glowing eye and a small heart."""
    c = Canvas(size, size)
    _effect_eye(c, "#E0405A")
    for p in c.mask(lambda d: d.polygon([(13, 1), (15, 0), (17, 2), (14, 5), (11, 2), (12, 0)], fill=1)): c.set(*p, "#FF6A88")
    c.outline("#05030A")
    return c


def effect_bound(size=18) -> Canvas:
    """Binding: a blue eye crossed by chains."""
    c = Canvas(size, size)
    _effect_eye(c, "#3A8CE8")
    for p in c.line((0, 3), (17, 15)): c.set(*p, "#9AA4B0")
    for p in c.line((0, 15), (17, 3)): c.set(*p, "#9AA4B0")
    c.outline("#05030A")
    return c


def effect_misfortune(size=18) -> Canvas:
    """Jinx: a dim yellow eye under a falling crack."""
    c = Canvas(size, size)
    _effect_eye(c, "#B8A83A")
    for a, b in (((9, 0), (7, 4)), ((7, 4), (10, 9)), ((10, 9), (8, 17))):
        for p in c.line(a, b): c.set(*p, "#1A1A10")
    c.outline("#05030A")
    return c


def effect_petrifying(size=18) -> Canvas:
    """Petrification: a grey stone eye, cracked, with Cybele's square pupil."""
    c = Canvas(size, size)
    _effect_eye(c, "#C8B8F0")
    for (x, y), (col, a) in list(c.px.items()):
        g = sum(int(col[i:i + 2], 16) for i in (1, 3, 5)) // 3
        c.set(x, y, mix("#5A5A5E", "#B8B8BC", g / 255), a)
    c.fill(c.poly([(7, 7), (10, 7), (10, 10), (7, 10)]), "#2A2A2E")
    for p in c.line((3, 6), (6, 9)): c.set(*p, "#2A2A2E")
    for p in c.line((12, 11), (15, 9)): c.set(*p, "#2A2A2E")
    c.outline("#05030A")
    return c


def effect_enthralled(size=18) -> Canvas:
    """Enchantment: the vampire's golden eye."""
    c = Canvas(size, size)
    _effect_eye(c, "#F2C84A")
    for x in (2, 15):
        c.set(x, 2, "#FFE9A0"); c.set(x, 16, "#FFE9A0")
    c.outline("#05030A")
    return c


def effect_eye_rejection(size=18) -> Canvas:
    """An artificial eye rejected: a jewel-cut iris ringed with inflamed red veins."""
    c = Canvas(size, size)
    _effect_eye(c, "#2FC8B8")
    for a, b in (((1, 9), (5, 8)), ((16, 9), (12, 10)), ((4, 5), (6, 7)), ((13, 13), (11, 11))):
        for p in c.line(a, b): c.set(*p, "#E0304A")
    c.outline("#05030A")
    return c
