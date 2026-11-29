#!/usr/bin/env python3
"""Phase 7 assets in Blockbench: familiar textures and part models, and the jade gem.

    python tools/blockbench/familiars.py            # everything
    python tools/blockbench/familiars.py textures   # textures only
    python tools/blockbench/familiars.py models     # models only (needs the textures)

Canon references (TYPE-MOON wiki, see docstrings): Trimmau's FGO portrait and concept art; Illya's
Storch Ritter in "Winter Crystal"; Irisviel's wire eagle in "Irisviel alchemy"; the Matou worm in
FGO Paper Moon. The amethyst owl and jade bird have no canon art: they are birds carved from those
stones, as Jewel Magecraft describes them.

Every familiar is a set of part models, each authored with its joint at the model centre (8, 8, 8)
and facing +Z (south); FamiliarRenderer places and animates the parts. Birds stand with their feet
at y = 0, so their bodies sit half a block above the entity origin.
"""
from __future__ import annotations

import io
import json
import math
import random
import sys
import zlib
from pathlib import Path

from PIL import Image

import art
from art import Canvas, mix, shade
from bb_client import Blockbench, export_png, vanilla_texture
from build_assets import ASSETS, HERE, NS, Model, paint_canvas, verify, write_json, item_definition

TEX = "item/familiar"


# =============================================================================================
# Textures
# =============================================================================================

def gem_bird(deep, base, light, eye, beak, size=32) -> Canvas:
    """Carved-gem plumage (amethyst owl, jade bird). Swatches, 2 px per unit:
    body (0,0)-(16,16) faceted stone; wing (16,0)-(32,16) layered feather facets;
    eye (0,16)-(8,24); beak (8,16)-(16,24); light (16,16)-(32,32) polished highlight."""
    c = Canvas(size, size)
    for y in range(16):
        for x in range(16):
            facet = ((x // 4) + (y // 4)) % 3
            t = 0.35 + 0.25 * facet + 0.2 * (1 - y / 15)
            c.set(x, y, mix(deep, light, min(1, t)) if t < 0.7 else mix(base, light, (t - 0.7) * 2))
            if (x + 2 * y) % 9 == 0: c.set(x, y, mix(light, "#FFFFFF", 0.4))
    for y in range(16):
        for x in range(16, 32):
            row = y // 3
            t = 0.3 + 0.12 * row + (0.2 if (x - 16) % 4 == 0 else 0)
            c.set(x, y, mix(deep, base, min(1, t)) if row % 2 else mix(base, light, min(1, t - 0.2)))
            if (x - 16) % 4 == 3: c.set(x, y, shade(deep, 0.8))
    for y in range(16, 24):
        for x in range(8):
            c.set(x, y, eye if 2 <= x <= 5 and 18 <= y <= 21 else shade(deep, 0.7))
        c.set(3, 19, "#141010"); c.set(4, 19, "#141010"); c.set(3, 18, "#FFFFFF")
        for x in range(8, 16):
            c.set(x, y, mix(beak, "#000000", (y - 16) / 12))
    for y in range(16, 32):
        for x in range(16, 32):
            c.set(x, y, mix(light, base, ((x - 16) + (y - 16)) / 30))
    for y in range(24, 32):
        for x in range(16):
            c.set(x, y, mix(base, deep, (y - 24) / 8))
    return c


def wire(core: str, glow: str, density: float, seed: str, size=32) -> Canvas:
    """Wire-construct lattice: luminous filaments over transparency (Einzbern hair/metal wire).
    Upper half (UV 0-8): open filigree for wings and tails; lower half (UV 8-16): dense mesh for
    bodies and heads."""
    c = Canvas(size, size)
    rnd = random.Random(zlib.crc32(seed.encode()))
    for half, strands in ((0, int(7 * density)), (16, int(13 * density))):
        for _ in range(strands):
            x0, y0 = rnd.uniform(0, 32), rnd.uniform(half, half + 16)
            ang = rnd.uniform(0, math.pi * 2)
            curl = rnd.uniform(-0.3, 0.3)
            for step in range(rnd.randint(10, 26)):
                x, y = int(x0) % 32, half + int(y0 - half) % 16
                c.set(x, y, core, 255)
                if step % 3 == 0:
                    q = ((x + 1) % 32, y)
                    if q not in c.px: c.set(*q, glow, 120)
                ang += curl
                x0 += math.cos(ang); y0 += math.sin(ang)
        for x in range(32):  # a frame strand so cube edges read as wire
            c.set(x, half, core); c.set(x, half + 15, core)
        for y in range(half, half + 16):
            c.set(0, y, core); c.set(31, y, core)
    return c


def crest_worm(size=32) -> Canvas:
    """The Matou worm as in FGO Paper Moon: grey-green lacquered shell plates, a ring of white teeth
    in a red-rimmed mouth, a dark segmented underbody, and a pale horn and forked steel tail.
    Swatches: shell (0,0)-(16,16); mouth (16,0)-(32,16); underbody (0,16)-(16,32);
    horn (16,16)-(24,32); tail (24,16)-(32,32)."""
    c = Canvas(size, size)
    for y in range(16):
        for x in range(16):
            band = y % 5
            col = mix("#B8C8B8", "#5E7266", band / 4)
            if band == 4: col = "#33403A"
            if (x + y * 3) % 11 == 0: col = mix(col, "#E4F0E4", 0.5)
            c.set(x, y, col)
    cx, cy = 23.5, 7.5
    for y in range(16):
        for x in range(16, 32):
            r = math.hypot(x - cx, y - cy)
            ang = math.atan2(y - cy, x - cx)
            if r < 3.0: c.set(x, y, "#140A0C")
            elif r < 6.0:
                tooth = (math.cos(ang * 10) + 1) / 2
                c.set(x, y, "#F2EDE0" if tooth > 0.45 and r > 3.3 else "#5A0E18")
            elif r < 7.2: c.set(x, y, "#A8344A")
            else: c.set(x, y, mix("#B8C8B8", "#5E7266", (y % 5) / 4))
    for y in range(16, 32):
        for x in range(16):
            c.set(x, y, "#2A3530" if (y - 16) % 4 else "#18201C")
    for y in range(16, 32):
        for x in range(16, 24):
            c.set(x, y, mix("#E8F0E8", "#8FA096", (x - 16) / 8))
        for x in range(24, 32):
            c.set(x, y, mix("#9AA6B0", "#3A4450", (y - 16) / 16))
    return c


# ---- Trimmau: a face-sized atlas (blockbench-texturing UV-scale guidance) -------------------
#
# One density for every face, TRIMMAU_PX image pixels per model unit, so the dress, hair and skin
# read at the same scale on every part. Each face gets a region sized from its own dimensions
# (north/south X x Y, east/west Z x Y, up/down X x Z); identical faces with the same role share
# pixels (both arms, both legs). Regions are shelf-packed into a 128x128 sheet.

TRIMMAU_PX = 2
TRIMMAU_SIZE = 128
SIDES = ("north", "south", "east", "west", "up", "down")

# part -> [(cube, from, to, {face: role or None})]. Joints sit at the model centre (8, 8, 8):
# hips for legs and torso, shoulders for arms, the neck for the head. Proportions follow a
# player (12 px legs, 12 px torso, 8 px head); FamiliarRenderer scales her to 0.9.
TRIMMAU_PARTS = {
    "head": [
        ("head", [4, 8, 4], [12, 16, 12], {"south": "face", "north": "hair", "east": "hair_side", "west": "hair_side",
                                           "up": "hair", "down": "skin"}),
        ("hair_back", [2.5, -4, 2.5], [13.5, 15, 5], {"south": "hair", "north": "hair_long", "east": "hair_long",
                                                      "west": "hair_long", "up": "hair", "down": "hair_end"}),
        ("hair_l", [2.5, 0, 5], [4, 14, 10], {"west": "hair_long", "east": "hair", "south": "hair_long", "up": "hair",
                                              "down": "hair_end", "north": None}),
        ("hair_r", [12, 0, 5], [13.5, 14, 10], {"east": "hair_long", "west": "hair", "south": "hair_long", "up": "hair",
                                                "down": "hair_end", "north": None}),
        ("headdress", [4.5, 15.5, 5.5], [11.5, 17, 9], {f: "cap" for f in SIDES}),
    ],
    "torso": [
        ("bodice", [4, 8, 6], [12, 20, 10], {"south": "bodice_front", "north": "bodice_back", "east": "dress",
                                             "west": "dress", "up": "collar", "down": None}),
        ("skirt", [2, -3, 4], [14, 8, 12], {"south": "apron", "north": "skirt", "east": "skirt", "west": "skirt",
                                            "up": "dress", "down": "hem"}),
    ],
    "arm_r": [
        ("sleeve", [6.5, -4, 6.5], [9.5, 8, 9.5], {"south": "sleeve", "north": "sleeve", "east": "sleeve",
                                                   "west": "sleeve", "up": "dress", "down": "skin"}),
        ("puff", [6, 5, 6], [10, 8.5, 10], {f: "puff" for f in SIDES}),
    ],
    "leg_r": [
        ("leg", [6.5, -4, 6.5], [9.5, 8, 9.5], {"south": "leg", "north": "leg", "east": "leg", "west": "leg",
                                               "up": None, "down": "sole"}),
    ],
}
TRIMMAU_PARTS["arm_l"] = TRIMMAU_PARTS["arm_r"]
TRIMMAU_PARTS["leg_l"] = TRIMMAU_PARTS["leg_r"]


def face_dims(frm, to, face):
    dx, dy, dz = (abs(to[i] - frm[i]) for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[face]


def trimmau_layout():
    """(role, w px, h px) -> (x, y) on the sheet, shelf-packed tallest first."""
    regions = set()
    for cubes in TRIMMAU_PARTS.values():
        for _, frm, to, faces in cubes:
            for f, role in faces.items():
                if role:
                    w, h = face_dims(frm, to, f)
                    regions.add((role, round(w * TRIMMAU_PX), round(h * TRIMMAU_PX)))
    place, x, y, shelf = {}, 0, 0, 0
    for r in sorted(regions, key=lambda r: (-r[2], -r[1], r[0])):
        if x + r[1] > TRIMMAU_SIZE:
            x, y, shelf = 0, y + shelf, 0
        place[r] = (x, y)
        x += r[1]
        shelf = max(shelf, r[2])
    assert y + shelf <= TRIMMAU_SIZE, f"Trimmau atlas overflows: {y + shelf}px"
    return place


SKIN, SKIN_D = "#D8DCE2", "#9EA4AE"
HAIR, HAIR_D, HAIR_L = "#C4C8D0", "#868C98", "#F0F2F6"
MAROON, MAROON_D, MAROON_L = "#5A1E22", "#3A1014", "#7A2C30"
WHITE, WHITE_D = "#F4F4F6", "#C8CCD6"
RED, GOLD = "#D8283A", "#E7C15C"


def _wave(x, y):
    """Wavy silver hair: curls about 3 px across, the same scale on every face."""
    w = math.sin(y * 0.8 + x * 0.9) + math.sin(x * 0.5 - y * 0.35)
    return HAIR_L if w > 1.3 else HAIR_D if w < -1.0 else HAIR


def trimmau_paint(role, x, y, w, h):
    """Colour of pixel (x, y) in a w x h region with this role (2 px per model unit)."""
    if role in ("hair", "hair_side", "hair_long"):
        return _wave(x, y)
    if role == "hair_end":
        return HAIR_D
    if role == "face":   # 16 x 16: hair framing the face, closed eyes, small mouth (her portraits)
        if y < 3 or x < 2 or x > w - 3: return _wave(x, y)
        if y == 9 and x in (4, 5, 6, 9, 10, 11): return "#6A6E78"
        if y == 8 and x in (4, 5, 6, 9, 10, 11): return SKIN_D
        if y == 12 and x in (7, 8): return "#B07A84"
        return SKIN
    if role == "skin":
        return SKIN
    if role == "cap":    # white frilled maid headdress
        return WHITE if (x + y) % 4 else WHITE_D
    if role == "collar":
        return WHITE if 2 <= y < h - 2 else MAROON
    if role == "bodice_front":   # 16 x 24: white collar, red bow, white apron bib over the maroon bodice
        if y < 2: return WHITE
        if y < 5 and w // 2 - 2 <= x <= w // 2 + 1: return RED
        if 3 <= x <= w - 4 and y >= 5: return WHITE if (x + y) % 11 else WHITE_D
        return MAROON
    if role == "bodice_back":    # the apron's bow tied behind
        if 14 <= y <= 18 and w // 2 - 2 <= x <= w // 2 + 1: return WHITE
        return MAROON_D if x % 8 == 0 else MAROON
    if role == "dress":
        return MAROON_D if (x + y) % 9 == 0 else MAROON
    if role == "apron":          # 24 x 22: long apron, pockets edged in maroon, ruffled hem, dress at the edges
        if x < 3 or x > w - 4: return MAROON_D if x in (0, w - 1) else MAROON
        if y >= h - 4: return WHITE if (x + y) % 3 else WHITE_D
        # two pockets, each with a double maroon trim along its opening and a faint seam (FGO portrait)
        for px0 in (4, w - 10):
            if px0 <= x <= px0 + 5 and 3 <= y <= 10:
                if y in (3, 5): return MAROON
                if x in (px0, px0 + 5) or y == 10: return WHITE_D
        return WHITE if (x + 2 * y) % 13 else WHITE_D
    if role == "skirt":          # maroon with pleats every 3 units
        return MAROON_D if x % 6 == 0 else MAROON_L if x % 6 == 1 else MAROON
    if role == "hem":
        return MAROON_D
    if role == "sleeve":         # 6 x 24: maroon sleeve, red cuff with a gold stripe, silver hand
        if y >= h - 4: return SKIN
        if y >= h - 8: return GOLD if y == h - 6 else RED
        return MAROON_D if x == 0 else MAROON
    if role == "puff":
        return MAROON_L if (x + y) % 5 == 0 else MAROON
    if role == "leg":            # 6 x 24: white stocking, dark Mary Jane at the foot
        if y >= h - 3: return "#2A1418"
        if y == h - 4: return "#3A1C20"
        return WHITE
    if role == "sole":
        return "#1A0C10"
    raise KeyError(role)


def trimmau() -> Canvas:
    c = Canvas(TRIMMAU_SIZE, TRIMMAU_SIZE)
    for (role, w, h), (x0, y0) in trimmau_layout().items():
        for y in range(h):
            for x in range(w):
                c.set(x0 + x, y0 + y, trimmau_paint(role, x, y, w, h))
    return c


# =============================================================================================
# Part models
# =============================================================================================

def tex(kind: str, size: int = 32):
    return f"{NS}:{TEX}/{kind}", ASSETS / f"textures/{TEX}/{kind}.png"


def single(name: str, kind: str, swatches: dict) -> Model:
    rid, png = tex(kind)
    return Model(name, rid, swatches, png)


GEM_SW = {"body": (0, 0, 8, 8), "wing": (8, 0, 16, 8), "eye": (0, 8, 4, 12), "beak": (4, 8, 8, 12),
          "light": (8, 8, 16, 16), "dark": (0, 12, 8, 16)}
WIRE_SW = {"open": (0, 0, 16, 8), "mesh": (0, 8, 16, 16)}
WORM_SW = {"shell": (0, 0, 8, 8), "mouth": (8, 0, 16, 8), "under": (0, 8, 8, 16), "horn": (8, 8, 12, 16), "tail": (12, 8, 16, 16)}


def wings(name: str, kind: str, sw: dict, mat: str, span: float, chord: float, thick: float = 1.0,
          feathers: int = 0):
    """Right and left wing parts: a panel spreading from the shoulder at the model centre, with
    optional stepped primaries toward the tip."""
    out = []
    for side, suffix in ((1, "wing_r"), (-1, "wing_l")):
        m = single(f"{name}_{suffix}", kind, sw)
        x0, x1 = (8, 8 + span) if side > 0 else (8 - span, 8)
        m.cube("panel", [x0, 8 - thick / 2, 8 - chord / 2], [x1, 8 + thick / 2, 8 + chord / 2], mat)
        for i in range(feathers):
            f0 = 8 + side * span * (0.45 + 0.18 * i)
            fx = sorted([f0, f0 + side * span * 0.16])
            m.cube(f"primary_{i}", [fx[0], 8 - thick / 2, 8 - chord / 2 - 1.5 - i], [fx[1], 8 + thick / 2, 8 - chord / 2], mat)
        out.append(m)
    return out


def amethyst_owl():
    """Rin's amethyst owl: a round carved-gem owl with ear tufts and gold eyes."""
    k = "amethyst_owl"
    m = single(f"{k}_body", k, GEM_SW)
    m.cube("body", [5, 2, 5], [11, 8, 10], {"side": "body", "up": "body", "down": "dark", "north": "wing"})
    m.cube("head", [5, 8, 5.5], [11, 13, 10.5], {"side": "body", "up": "light", "down": "dark", "south": "light"})
    m.cube("tuft_l", [5, 13, 7.5], [6.5, 14.5, 9], "body")
    m.cube("tuft_r", [9.5, 13, 7.5], [11, 14.5, 9], "body")
    m.cube("eye_l", [5.6, 10, 10.5], [7.6, 12, 10.8], {"south": "eye"})
    m.cube("eye_r", [8.4, 10, 10.5], [10.4, 12, 10.8], {"south": "eye"})
    m.cube("beak", [7.5, 9, 10.5], [8.5, 10.5, 11.5], "beak")
    m.cube("tail", [6, 2, 3.5], [10, 4.5, 5], "wing")
    m.cube("foot_l", [6, 0, 7], [7.5, 2, 9], "beak")
    m.cube("foot_r", [8.5, 0, 7], [10, 2, 9], "beak")
    return [m, *wings(k, k, GEM_SW, "wing", 5.5, 4.5, 1.0, 2)]


def jade_bird():
    """Tokiomi's and Rin's jade bird: a small songbird carved from jade."""
    k = "jade_bird"
    m = single(f"{k}_body", k, GEM_SW)
    m.cube("body", [6, 1.5, 5], [10, 5, 10], {"side": "body", "up": "light", "down": "dark"})
    m.cube("head", [6.5, 4.5, 9], [9.5, 7.5, 12], {"side": "body", "up": "light", "down": "dark"})
    m.cube("eye_l", [6.3, 5.5, 10.2], [6.5, 6.5, 11.2], {"west": "eye"})
    m.cube("eye_r", [9.5, 5.5, 10.2], [9.7, 6.5, 11.2], {"east": "eye"})
    m.cube("beak", [7.5, 5, 12], [8.5, 6, 13.5], "beak")
    m.cube("tail", [7, 3, 1], [9, 4, 5], "wing")
    m.cube("leg_l", [7, 0, 7], [7.5, 1.5, 7.5], "beak")
    m.cube("leg_r", [8.5, 0, 7], [9, 1.5, 7.5], "beak")
    return [m, *wings(k, k, GEM_SW, "wing", 4.5, 4, 0.8, 1)]


def stork(k: str, scale: float, ibis: bool):
    """Engel Lied's wire birds: Storch Ritter (a stork: long neck, long straight bill, long legs)
    and Zähre (an ibis: shorter, with the down-curved bill)."""
    s = scale
    m = single(f"{k}_body", k, WIRE_SW)
    leg = 8 * s
    m.cube("body", [8 - 2.5 * s, leg, 8 - 4 * s], [8 + 2.5 * s, leg + 4 * s, 8 + 3.5 * s], "mesh")
    m.cube("tail", [8 - 1.5 * s, leg + 1.5 * s, 8 - 6 * s], [8 + 1.5 * s, leg + 3.5 * s, 8 - 4 * s], "open")
    neck_y = leg + 3.5 * s
    m.cube("neck", [8 - 0.75 * s, neck_y, 8 + 2.2 * s], [8 + 0.75 * s, neck_y + 5 * s, 8 + 3.7 * s], "mesh",
           [-22.5, 0, 0], [8, neck_y, 8 + 3 * s])
    head_y = neck_y + 4.6 * s
    m.cube("head", [8 - 1.25 * s, head_y, 8 + 4 * s], [8 + 1.25 * s, head_y + 2.5 * s, 8 + 6.5 * s], "mesh")
    if ibis:
        m.cube("bill_a", [8 - 0.5 * s, head_y + 0.5 * s, 8 + 6.5 * s], [8 + 0.5 * s, head_y + 1.5 * s, 8 + 9.5 * s], "mesh",
               [22.5, 0, 0], [8, head_y + 1 * s, 8 + 6.5 * s])
        m.cube("bill_b", [8 - 0.4 * s, head_y - 1.6 * s, 8 + 9 * s], [8 + 0.4 * s, head_y - 0.6 * s, 8 + 11.5 * s], "mesh",
               [45, 0, 0], [8, head_y - 1.1 * s, 8 + 9 * s])
    else:
        m.cube("bill", [8 - 0.5 * s, head_y + 0.5 * s, 8 + 6.5 * s], [8 + 0.5 * s, head_y + 1.5 * s, 8 + 12.5 * s], "mesh")
    for side in (-1, 1):
        x = 8 + side * 1.2 * s
        m.cube(f"leg_{'r' if side > 0 else 'l'}", [x - 0.4 * s, 0, 8 - 0.4 * s], [x + 0.4 * s, leg, 8 + 0.4 * s], "mesh")
    return [m, *wings(k, k, WIRE_SW, "open", 9 * s, 6 * s, 0.6, 2)]


def wire_eagle():
    """Irisviel's wire-mesh eagle (Shape ist Leben): a raptor of filigree, hooked beak, great wings."""
    k = "wire_eagle"
    m = single(f"{k}_body", k, WIRE_SW)
    m.cube("body", [5, 3, 3], [11, 8, 12], "mesh")
    m.cube("chest", [5.5, 2, 9], [10.5, 7, 12.5], "mesh")
    m.cube("head", [6, 7, 11], [10, 11, 15], "mesh")
    m.cube("beak", [7.25, 8, 15], [8.75, 9.5, 16.5], "mesh")
    m.cube("beak_hook", [7.4, 6.5, 15.6], [8.6, 8, 16.8], "mesh", [22.5, 0, 0], [8, 8, 16])
    m.cube("tail", [5, 4, -3], [11, 5.5, 3], "open")
    m.cube("talon_l", [5.8, 0, 8], [7.2, 3, 10], "mesh")
    m.cube("talon_r", [8.8, 0, 8], [10.2, 3, 10], "mesh")
    return [m, *wings(k, k, WIRE_SW, "open", 14, 8, 0.8, 3)]


def crest_worm_model():
    """The Matou worm after FGO Paper Moon: an armoured head with a ring of teeth facing forward,
    a horn sweeping back, tapering shell segments, and a forked steel tail."""
    k = "crest_worm"
    m = single(f"{k}_body", k, WORM_SW)
    m.cube("head", [5.5, 0, 9], [10.5, 5, 13], {"south": "mouth", "side": "shell", "up": "shell", "down": "under"})
    m.cube("horn", [7.5, 4, 9.5], [8.5, 9, 10.5], "horn", [-22.5, 0, 0], [8, 4, 10])
    z = 9.0
    for i, w in enumerate((4.4, 3.8, 3.2, 2.6)):
        m.cube(f"seg_{i}", [8 - w / 2, 0, z - 2.6], [8 + w / 2, w, z], {"side": "shell", "up": "shell", "down": "under"})
        z -= 2.6
    m.cube("stalk", [7.6, 0.4, z - 2], [8.4, 1.2, z], "tail")
    m.cube("prong_l", [7.0, 0.4, z - 4.5], [7.6, 1.2, z - 1.5], "tail", [0, -22.5, 0], [7.6, 0.8, z - 1.5])
    m.cube("prong_r", [8.4, 0.4, z - 4.5], [9.0, 1.2, z - 1.5], "tail", [0, 22.5, 0], [8.4, 0.8, z - 1.5])
    return [m]


def trimmau_models():
    """Trimmau's six parts, each face mapped to its own region of the face-sized atlas."""
    k = "trimmau"
    rid, png = tex(k)
    place = trimmau_layout()
    unit = TRIMMAU_SIZE / 16           # image pixels per UV unit
    parts = []
    for name, cubes in TRIMMAU_PARTS.items():
        m = Model(f"{k}_{name}", rid, {"any": (0, 0, 1, 1)}, png)
        for cube, frm, to, faces in cubes:
            uvs, mats = {}, {}
            for f in SIDES:
                role = faces.get(f)
                if not role:
                    mats[f] = None
                    continue
                w, h = face_dims(frm, to, f)
                pw, ph = round(w * TRIMMAU_PX), round(h * TRIMMAU_PX)
                x0, y0 = place[(role, pw, ph)]
                uvs[f] = [x0 / unit, y0 / unit, (x0 + pw) / unit, (y0 + ph) / unit]
                mats[f] = "any"
            m.cube(cube, frm, to, mats, uv=uvs)
        parts.append(m)
    return parts


# =============================================================================================
# Build
# =============================================================================================

def textures() -> dict:
    t = {
        f"{TEX}/amethyst_owl": gem_bird(*art.GEMS["cut_amethyst"][:3], "#F2C94C", "#3A1E55"),
        f"{TEX}/jade_bird": gem_bird(*art.GEMS["jade"][:3], "#141810", "#1E3A2A"),
        f"{TEX}/storch_ritter": wire("#FFF4FA", "#FF8FC8", 0.9, "storch"),
        f"{TEX}/zahre": wire("#FFF4FA", "#FF8FC8", 0.9, "zahre"),
        f"{TEX}/wire_eagle": wire("#E6F0FF", "#6E9CFF", 1.0, "eagle"),
        f"{TEX}/crest_worm": crest_worm(),
        f"{TEX}/trimmau": trimmau(),
        "item/jade": art.gem_icon("jade"),
        "item/3d/gem_jade": art.gem_material("jade"),
    }
    stone = Image.open(io.BytesIO(vanilla_texture("stone")))
    deep = Image.open(io.BytesIO(vanilla_texture("deepslate")))
    t["block/jade_ore"] = art.ore(stone, "jade", 2)
    t["block/deepslate_jade_ore"] = art.ore(deep, "jade", 2)
    return t


def build_textures(bb: Blockbench) -> int:
    project = bb.call("create_project", name="textures_familiars", format="java_block")
    uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
    bad_total = 0
    for path, c in textures().items():
        name = path.replace("/", "__")
        paint_canvas(bb, name, c)
        png = export_png(bb, name)
        bad = verify(png, c)
        out = ASSETS / "textures" / f"{path}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(png)
        bad_total += bad > 0
        print(f"  {path:42s} {c.w}x{c.h} {'ok' if not bad else f'{bad} px differ'}")
    (HERE / "textures_familiars.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    return bad_total


def build_models(bb: Blockbench):
    parts = [*amethyst_owl(), *jade_bird(), *stork("storch_ritter", 1.0, False), *stork("zahre", 0.85, True),
             *wire_eagle(), *crest_worm_model(), *trimmau_models()]
    cases = []
    for m in parts:
        model = m.build(bb)
        write_json(ASSETS / f"models/familiar/{m.name}.json", model)
        cases.append({"when": m.name, "model": {"type": "minecraft:model", "model": f"{NS}:familiar/{m.name}"}})
        print(f"  {m.name}: {len(model['elements'])} cubes")
    write_json(ASSETS / "items/familiar_model.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0,
        "cases": cases, "fallback": {"type": "minecraft:model", "model": f"{NS}:familiar/amethyst_owl_body"}}})
    # jade: flat icon in the inventory, the 3D cushion cut elsewhere
    write_json(ASSETS / "models/item/jade_3d.json", {"parent": f"{NS}:item/gem_cushion_3d",
                                                    "textures": {"gem": f"{NS}:item/3d/gem_jade", "particle": f"{NS}:item/3d/gem_jade"}})
    item_definition("jade", f"{NS}:item/jade", f"{NS}:item/jade_3d")
    write_json(ASSETS / "models/item/degen.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{NS}:item/degen"}})
    write_json(ASSETS / "items/degen.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/degen"}})


def degen(size=32) -> Canvas:
    """Illya's Degen: Zähre drawn out into a slender wire épée, white filament glowing pink."""
    c = Canvas(size, size)
    for i in range(22):
        x, y = 6 + i, 25 - i
        c.set(x, y, "#FFF4FA")
        c.set(x + 1, y, "#FF8FC8", 150)
        c.set(x, y - 1, "#FFC8E4", 120)
    for p in c.mask(lambda d: d.ellipse([3, 21, 11, 29], outline=1)):   # swept wire guard
        c.set(*p, "#FFF4FA")
    for p in c.line((2, 30), (6, 26), width=2):                           # grip
        c.set(*p, "#E8E8F0")
    c.set(28, 3, "#FFFFFF")
    c.outline("#5A2A4A", 200)
    return c


if __name__ == "__main__":
    art.GEMS.setdefault("jade", ("#1E5A3A", "#3FAF7A", "#8FE0B0", "#5FC890", "#0E3220"))
    what = sys.argv[1] if len(sys.argv) > 1 else "all"
    bb = Blockbench()
    fails = 0
    if what in ("all", "textures"):
        print("textures:")
        TEXTURES_EXTRA = {"item/degen": degen()}
        fails += build_textures(bb)
        for path, c in TEXTURES_EXTRA.items():
            paint_canvas(bb, path.replace("/", "__"), c)
            png = export_png(bb, path.replace("/", "__"))
            (ASSETS / "textures" / f"{path}.png").write_bytes(png)
            print(f"  {path:42s} {c.w}x{c.h} {'ok' if not verify(png, c) else 'differs'}")
    if what in ("all", "models"):
        print("models:")
        build_models(bb)
    sys.exit(1 if fails else 0)
