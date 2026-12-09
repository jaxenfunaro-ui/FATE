#!/usr/bin/env python3
"""3D held models for the Mystic Codes section (step 7), as Blockbench meshes exported to OBJ, built
through the blockbench-copilot bridge (copilot_bridge.py).

    python tools/blockbench/mystic_code_meshes.py [atlases] [name ...]   # all, or e.g. staff contender

Each model keeps a 64 px atlas in the code layout (mesh_assets.code_swatches): metal 32,0, grip 32,16,
jewel 0,32, accent 16,32, dark 32,32, glow 48,32, trim 32,48; blade 0,0 and plate 0,48 unused here.

Canon looks: Tokiomi's staff, a long dark shaft with gold fittings holding a red jewel in a gold claw
(fan art of the Fate/Zero design, reference #6 of find_references; the wiki text gives no colour).
The Thompson Contender: a break-open single-shot pistol with a long round barrel, walnut grip and
forearm "reminiscent of a dagger in its scabbard" (wiki). Sisigou's shotgun: an unbranded sawed-off
side-by-side (wiki). Add: a cube kept in a bird cage (wiki). Proportions are gap-fills.
"""
from __future__ import annotations

import math
import sys

import art
import copilot_bridge as cb
from art import Canvas, mix, shade, swatch, metal, gem_swatch
from meshes import ASSETS, NS, MeshModel, slab
from mesh_assets import add_part, circle, code_swatches, lathe_part, on_diagonal, sphere_profile, tube
import build_assets as ba

TEX = ASSETS / "textures/item/3d"


def atlas(kind: str) -> Canvas:
    c = Canvas(64, 64)
    swatch(c, 0, 0, 32, 32, lambda u, v, x, y: "#808080")
    swatch(c, 0, 48, 32, 16, lambda u, v, x, y: "#808080")
    if kind == "tokiomi_staff":
        swatch(c, 32, 0, 32, 16, metal("#F2D27A", "#9A6E1E"))                                  # gold fittings
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#4A2A1A", "#2A160E", u) if x % 6 else "#22120A")  # dark wood
        swatch(c, 0, 32, 16, 16, gem_swatch("#FF5A6E", "#7A0A1E"))                              # the jewel
        swatch(c, 16, 32, 16, 16, metal("#D8B24A", "#7A5414"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#1A0E08")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#FFD0D8", u))
        swatch(c, 32, 48, 32, 16, metal("#E8C060", "#8A6018"))
    elif kind == "thompson_contender":
        swatch(c, 32, 0, 32, 16, metal("#5A6270", "#22262E"))                                  # blued steel
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#7A4A28", "#4A2A16", (x * 3 + y) % 9 / 9))  # walnut
        swatch(c, 0, 32, 16, 16, metal("#8A92A0", "#3A3E46"))
        swatch(c, 16, 32, 16, 16, metal("#3A3E46", "#16181C"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#101216")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: "#C8CCD4")
        swatch(c, 32, 48, 32, 16, metal("#6A7080", "#2A2E36"))
    elif kind == "sisigou_shotgun":
        swatch(c, 32, 0, 32, 16, metal("#6A6E76", "#2A2C30"))                                  # worn steel
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#5A3418", "#3A2010", (x + y * 2) % 7 / 7))
        swatch(c, 0, 32, 16, 16, metal("#9A9EA6", "#4A4C52"))
        swatch(c, 16, 32, 16, 16, metal("#4A4C52", "#1A1C20"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#0E0E10")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: "#B8BCC4")
        swatch(c, 32, 48, 32, 16, metal("#7A7E86", "#3A3C42"))
    elif kind == "add_cage":
        swatch(c, 32, 0, 32, 16, metal("#E8C870", "#8A6A20"))                                  # brass bars
        swatch(c, 32, 16, 32, 16, metal("#C8A850", "#6A4E14"))
        swatch(c, 0, 32, 16, 16, lambda u, v, x, y: mix("#9AB8E8", "#2A3A6A", (u + v) / 2) if (x % 5 and y % 5) else "#E8F0FF")  # the cube
        swatch(c, 16, 32, 16, 16, metal("#D8B860", "#7A5A18"))
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#2A2010")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: mix("#FFFFFF", "#C8DCFF", u))
        swatch(c, 32, 48, 32, 16, metal("#B89840", "#5A4010"))
    return c


def tex(name):
    return {"material": (f"{NS}:item/3d/{name}", TEX / f"{name}.png")}


def write_atlases():
    for k in ("tokiomi_staff", "thompson_contender", "sisigou_shotgun", "add_cage"):
        TEX.mkdir(parents=True, exist_ok=True)
        from materials_icons import to_image
        to_image(atlas(k)).save(TEX / f"{k}.png")
        print("  atlas", k)


def box(mesh, x0, y0, z0, x1, y1, z1, role):
    """An axis-aligned box as a slab (its outline in XY, extruded along Z)."""
    poly = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
    return side(mesh, poly, (z0 + z1) / 2, z1 - z0, role)


def side(mesh, poly, z, thick, role):
    """A side-on outline [(x, y)] in the XY plane, extruded along Z around depth z."""
    prim = slab(poly, thick, role, origin=(0, 0, z), axes=((1, 0, 0), (0, 1, 0)), normal=(0, 0, 1))
    cx = sum(p[0] for p in poly) / len(poly); cy = sum(p[1] for p in poly) / len(poly)
    return add_part(mesh, prim, [(cx, cy, z - thick / 2), (cx, cy, z + thick / 2)])


def tokiomi_staff() -> MeshModel:
    m = MeshModel("tokiomi_staff_3d", tex("tokiomi_staff"), code_swatches(), density=4.0)
    shaft = m.mesh("shaft")
    lathe_part(shaft, [(0.3, -2.0), (0.42, -1.6), (0.42, -1.1)], 8, "metal", cap_role="metal")      # ferrule
    lathe_part(shaft, [(0.36, -1.1), (0.4, 4.0), (0.44, 9.0), (0.48, 10.6)], 8, "grip")           # dark shaft
    lathe_part(shaft, [(0.5, 10.6), (0.72, 10.9), (0.72, 11.5), (0.55, 11.8)], 8, "metal")         # collar
    head = m.mesh("claw")
    for k in range(4):   # the gold claw: four prongs swelling round the jewel and closing over it
        a = math.pi / 4 + k * math.pi / 2
        pts = [(8 + r * math.cos(a), y, 8 + r * math.sin(a)) for r, y in ((0.5, 11.7), (1.2, 12.6), (1.35, 13.6), (1.0, 14.6), (0.45, 15.1))]
        tube(head, pts, [0.16, 0.17, 0.15, 0.13, 0.1], "accent", sides=6)
    jewel = m.mesh("jewel")
    prof = [(r, 13.45 + (y - 13.45) * 1.35) for r, y in sphere_profile(1.0, 13.45, 8)]
    lathe_part(jewel, prof, 10, "jewel")
    return on_diagonal(m)


def thompson_contender() -> MeshModel:
    """Side-on along X, muzzle at +X; the bore at y = 9."""
    m = MeshModel("thompson_contender_3d", tex("thompson_contender"), code_swatches(), density=4.0)
    steel = m.mesh("steel")
    bore = [(4.4 + 11.0 * i / 4, 9.0, 8.0) for i in range(5)]
    tube(steel, bore, [0.48, 0.47, 0.46, 0.45, 0.44], "metal", sides=10, cap_role="dark", up=(0, 0, 1))
    box(steel, 1.9, 8.2, 7.45, 4.6, 10.0, 8.55, "trim")                     # the frame
    side(steel, [(2.2, 9.9), (2.9, 9.9), (2.4, 10.8), (2.0, 10.6)], 8.0, 0.5, "accent")   # the hammer
    side(steel, [(14.8, 9.4), (15.3, 9.4), (15.3, 9.9), (14.9, 9.9)], 8.0, 0.25, "accent")  # front sight
    tube(steel, [(3.0, 8.2, 8.0), (3.2, 7.4, 8.0), (4.0, 7.2, 8.0), (4.5, 8.1, 8.0)], [0.1] * 4, "accent", sides=5)  # guard
    side(steel, [(3.6, 8.2), (3.9, 8.2), (3.6, 7.6)], 8.0, 0.2, "dark")    # trigger
    wood = m.mesh("walnut")
    side(wood, [(2.0, 8.3), (3.2, 8.3), (2.8, 6.4), (2.3, 4.6), (0.9, 4.7), (1.3, 6.6)], 8.0, 1.0, "grip")   # grip
    side(wood, [(4.8, 8.55), (11.6, 8.5), (11.4, 8.0), (5.0, 7.9)], 8.0, 0.95, "grip")                     # forearm
    return m


def sisigou_shotgun() -> MeshModel:
    m = MeshModel("sisigou_shotgun_3d", tex("sisigou_shotgun"), code_swatches(), density=4.0)
    steel = m.mesh("steel")
    for z in (7.52, 8.48):   # two short barrels side by side
        tube(steel, [(5.0 + 7.5 * i / 3, 9.2, z) for i in range(4)], [0.47] * 4, "metal", sides=10, cap_role="dark", up=(0, 0, 1))
    box(steel, 2.6, 8.4, 7.0, 5.2, 10.0, 9.0, "trim")                       # the action
    tube(steel, [(3.4, 8.4, 8.0), (3.6, 7.6, 8.0), (4.4, 7.4, 8.0), (4.9, 8.3, 8.0)], [0.1] * 4, "accent", sides=5)
    side(steel, [(4.0, 8.4), (4.3, 8.4), (4.0, 7.8)], 8.0, 0.2, "dark")
    wood = m.mesh("stock")
    side(wood, [(2.7, 8.6), (3.6, 8.4), (2.8, 6.8), (1.4, 5.4), (0.6, 6.0), (1.6, 7.8)], 8.0, 1.6, "grip")   # cut-down stock
    side(wood, [(5.3, 8.85), (9.0, 8.85), (8.8, 8.2), (5.4, 8.2)], 8.0, 1.9, "grip")                       # forend
    return m


def add_cage() -> MeshModel:
    m = MeshModel("add_3d", tex("add_cage"), code_swatches(), density=4.0)
    cube = m.mesh("cube")
    box(cube, 6.4, 4.4, 6.4, 9.6, 7.6, 9.6, "jewel")
    cage = m.mesh("cage")
    lathe_part(cage, [(3.4, 2.0), (3.4, 2.6)], 12, "trim", cap_role="trim")                        # base
    for k in range(10):   # bars rising from the base and bowing in to the dome's crown
        a = 2 * math.pi * k / 10
        pts = [(8 + r * math.cos(a), y, 8 + r * math.sin(a)) for r, y in ((3.1, 2.6), (3.1, 4.4), (3.1, 6.2), (3.1, 8.0), (2.6, 10.0), (1.4, 11.3), (0.3, 11.8))]
        tube(cage, pts, [0.12] * len(pts), "metal", sides=4)
    lathe_part(cage, [(3.2, 6.9), (3.25, 7.2)], 12, "accent")                                      # a band round the middle
    tube(cage, [(8, 11.7, 8), (8, 12.6, 8)], [0.18, 0.18], "metal", sides=6)                        # the hook's stem
    hook = [(8 + 0.7 * math.cos(t), 13.3 + 0.7 * math.sin(t), 8) for t in [math.pi * (-0.5 + 1.5 * i / 8) for i in range(9)]]
    tube(m.mesh("hook"), hook, [0.14] * len(hook), "accent", sides=5, up=(0, 0, 1))
    return m


GUN_DISPLAY = {   # muzzle (+X) forward and the sights (+Y) up, by the blades' display frame
    "thirdperson_righthand": {"rotation": [0, -90, 90], "translation": [0, 4.0, -0.5], "scale": [0.7, 0.7, 0.7]},
    "thirdperson_lefthand": {"rotation": [0, 90, -90], "translation": [0, 4.0, -0.5], "scale": [0.7, 0.7, 0.7]},
    "firstperson_righthand": {"rotation": [0, -90, 90], "translation": [1.13, 3.2, 1.13], "scale": [0.55, 0.55, 0.55]},
    "firstperson_lefthand": {"rotation": [0, 90, -90], "translation": [1.13, 3.2, 1.13], "scale": [0.55, 0.55, 0.55]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [0.8, 0.8, 0.8]},
}

BUILDERS = {
    "staff": (tokiomi_staff, ba.BLADE_DISPLAY),
    "contender": (thompson_contender, GUN_DISPLAY),
    "shotgun": (sisigou_shotgun, GUN_DISPLAY),
    "add": (add_cage, ba.ORB_DISPLAY),
}


def main(argv):
    if not argv or "atlases" in argv:
        write_atlases()
    for key, (builder, display) in BUILDERS.items():
        if argv and key not in argv:
            continue
        cb.write(builder(), "item", display=display, extra={"gui_light": "front"})


if __name__ == "__main__":
    main(sys.argv[1:])
