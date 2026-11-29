#!/usr/bin/env python3
"""Phase 7 assets in Blockbench: familiar textures and part models, and the jade gem.

    python tools/blockbench/familiars.py            # everything
    python tools/blockbench/familiars.py textures   # textures only
    python tools/blockbench/familiars.py models     # models only (needs the textures)

Canon references (TYPE-MOON wiki, see docstrings): Trimmau's FGO portrait and concept art;
Irisviel's wire eagle in "Irisviel alchemy";
the Matou crest worm the FGO Paper Moon worm. Rin's owl follows the Studio Deen UBW film (wiki file "Owl familiar.gif") and the
jade bird the faceted violet crystal bird of UBW episode 12 (wiki file "Jade familiar.jpg"); the Storch
Ritter is the glowing dove-shaped wire bird of the FGO card and the UBW anime ("Storch Rider guide.gif"), and Zähre the paler, longer-winged wire ibis of the UBW anime
(Illya's gallery: "ZelleCreation", "ZelleDefense", "ZelleAttack").

Irisviel's wire eagle is a set of part models, each authored with its joint at the model centre
(8, 8, 8) and facing +Z (south), built as meshes by familiar_meshes.py, which also builds the GeckoLib
rigs the parts ride on. Trimmau, the owl, the jade bird, the Storch Ritter, Zähre and the crest worm are full GeckoLib models
built with the Blockbench copilot workflow (tools/blockbench/trimmau_rig.bbmodel, amethyst_owl_rig.bbmodel,
jade_bird_rig.bbmodel, storch_ritter_rig.bbmodel, zahre_rig.bbmodel, crest_worm_rig.bbmodel; the wire birds' textures come from
wire_filigree.py and their saved UV layouts, storch_ritter_uv.json and zahre_uv.json).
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



def tex(kind: str, size: int = 32):
    return f"{NS}:{TEX}/{kind}", ASSETS / f"textures/{TEX}/{kind}.png"


# =============================================================================================
# Build
# =============================================================================================

def textures() -> dict:
    t = {
        f"{TEX}/wire_eagle": wire("#E6F0FF", "#6E9CFF", 1.0, "eagle"),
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
