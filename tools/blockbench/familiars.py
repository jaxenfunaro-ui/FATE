#!/usr/bin/env python3
"""Phase 7 assets in Blockbench: familiar textures and part models, and the jade gem.

    python tools/blockbench/familiars.py            # everything
    python tools/blockbench/familiars.py textures   # textures only
    python tools/blockbench/familiars.py models     # models only (needs the textures)

Canon references (TYPE-MOON wiki, see docstrings): Trimmau's FGO portrait and concept art; Illya's
Storch Ritter in "Winter Crystal"; Irisviel's wire eagle in "Irisviel alchemy"; the Matou worm in
FGO Paper Moon. The jade bird has no canon art: it is a bird carved from jade, as Jewel Magecraft
describes it. Rin's owl is a copilot-built GeckoLib model (amethyst_owl_rig.bbmodel) after the Studio Deen
UBW film (wiki file "Owl familiar.gif").

Every familiar is a set of part models, each authored with its joint at the model centre (8, 8, 8)
and facing +Z (south). The birds, wire birds and crest worm are meshes (familiar_meshes.py, which also
builds the GeckoLib rigs the parts ride on). Trimmau and the amethyst owl are full GeckoLib models built
with the Blockbench copilot workflow (tools/blockbench/trimmau_rig.bbmodel, amethyst_owl_rig.bbmodel).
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
    """Carved-gem plumage (jade bird). Swatches, 2 px per unit:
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


# =============================================================================================
# Part models
# =============================================================================================

def tex(kind: str, size: int = 32):
    return f"{NS}:{TEX}/{kind}", ASSETS / f"textures/{TEX}/{kind}.png"


# =============================================================================================
# Build
# =============================================================================================

def textures() -> dict:
    t = {
        f"{TEX}/jade_bird": gem_bird(*art.GEMS["jade"][:3], "#141810", "#1E3A2A"),
        f"{TEX}/storch_ritter": wire("#FFF4FA", "#FF8FC8", 0.9, "storch"),
        f"{TEX}/zahre": wire("#FFF4FA", "#FF8FC8", 0.9, "zahre"),
        f"{TEX}/wire_eagle": wire("#E6F0FF", "#6E9CFF", 1.0, "eagle"),
        f"{TEX}/crest_worm": crest_worm(),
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
    """The jade/degen items. Familiar parts are meshes, and items/familiar_model.json is written
    by familiar_meshes.py, which also builds the rigs. Trimmau is a copilot-built GeckoLib model
    (tools/blockbench/trimmau_rig.bbmodel)."""
    import familiar_meshes
    familiar_meshes.write_selector()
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
