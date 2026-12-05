#!/usr/bin/env python3
"""3D held models for Time Alteration: Avalon and Norikata Emiya's remains, as Blockbench meshes
exported to OBJ through the blockbench-copilot bridge (copilot_bridge.py).

    python tools/blockbench/emiya_meshes.py [atlases] [avalon] [norikata]

Atlases use the code layout (mesh_assets.code_swatches): metal 32,0, grip 32,16, jewel 0,32,
accent 16,32, dark 32,32, glow 48,32, trim 32,48, plate 0,48.

Canon looks. Avalon (find_references "Avalon scabbard Fate stay night", #1-#5, #8: the Fate/stay
night design): a long tapering scabbard, flattened, pale gold with blue bands interlaced in a
diamond lattice down its length, a gold throat at the mouth and a pointed chape. Norikata's remains
(wiki "Doctor Heartless": "his brain, eyes, nervous system, and Magic Circuits in a jar"; canon
shows no picture we could find): a glass jar of preserving fluid, a brain, two eyes and the nerves
trailing from it, a brass lid. Proportions, the fluid and the lid are gap-fills.
"""
from __future__ import annotations

import math
import sys

import copilot_bridge as cb
from art import Canvas, mix, shade, swatch, metal
from meshes import ASSETS, NS, MeshModel
from mesh_assets import blade_sweep, code_swatches, lathe_part, on_diagonal, sphere_profile, tube
import build_assets as ba

TEX = ASSETS / "textures/item/3d"
GOLD_L, GOLD_D, BLUE, BLUE_D = "#F4E2A6", "#B89A52", "#2A4A9A", "#16285E"


def lattice(u, v, x, y):
    """Pale gold crossed by blue bands in a diamond lattice (the scabbard's interlace)."""
    a, b = (x + y) % 16, (x - y) % 16
    if a < 3 or b < 3:
        return mix(BLUE, BLUE_D, v)
    if a == 3 or b == 3:
        return "#E8F0FF"   # the thin silver edge of each band
    return mix(GOLD_L, GOLD_D, v) if (x + y) % 9 else shade(mix(GOLD_L, GOLD_D, v), 1.08)


def atlas(kind: str) -> Canvas:
    c = Canvas(64, 64)
    swatch(c, 0, 0, 32, 32, lambda u, v, x, y: "#808080")
    if kind != "avalon":   # the jar's glass takes the (unused) blade square
        swatch(c, 0, 0, 32, 32, lambda u, v, x, y: ("#FFFFFF", 150) if x in (5, 6) else (mix("#E8F4F0", "#A8C8C0", v), 70))
    if kind == "avalon":
        swatch(c, 32, 0, 32, 16, lattice)                                      # the scabbard's body
        swatch(c, 32, 16, 32, 16, metal("#FFF0B8", "#C8A050"))                 # the gold throat
        swatch(c, 0, 32, 16, 16, lambda u, v, x, y: mix(BLUE, BLUE_D, (u + v) / 2))
        swatch(c, 16, 32, 16, 16, metal("#F8E8B0", "#A88A40"))                 # the chape
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#10182E")                # the mouth's dark inside
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: "#E8F0FF")
        swatch(c, 0, 48, 32, 16, lambda u, v, x, y: mix(BLUE, BLUE_D, u))
        swatch(c, 32, 48, 32, 16, metal("#E8D08A", "#9A7A34"))
    else:  # norikata_remains
        swatch(c, 32, 0, 32, 16, metal("#C8A060", "#6A4A20"))                  # brass lid
        swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix("#D88A96", "#9A4A58", v) if (x * 3 + y * 5) % 7 else "#7A3040")  # brain folds
        swatch(c, 0, 32, 16, 16, lambda u, v, x, y: "#F2EEE6" if math.hypot(x - 7.5, y - 7.5) > 4 else
               ("#141414" if math.hypot(x - 7.5, y - 7.5) < 1.8 else "#5A6A3A"))   # eyes: white, an iris, a pupil
        swatch(c, 16, 32, 16, 16, lambda u, v, x, y: mix("#E8D8C0", "#B8A088", u))   # nerves
        swatch(c, 32, 32, 16, 16, lambda u, v, x, y: "#2A1E10")
        swatch(c, 48, 32, 16, 16, lambda u, v, x, y: (mix("#E8F4F0", "#A8C8C0", v), 110))   # glass
        swatch(c, 0, 48, 32, 16, lambda u, v, x, y: (mix("#E8E0A8", "#C8B870", v), 45))   # preserving fluid
        swatch(c, 32, 48, 32, 16, metal("#B89050", "#5A3A14"))
    return c


def tex(name):
    return {"material": (f"{NS}:item/3d/{name}", TEX / f"{name}.png")}


def write_atlases():
    from materials_icons import to_image
    TEX.mkdir(parents=True, exist_ok=True)
    for k in ("avalon", "norikata_remains"):
        to_image(atlas(k)).save(TEX / f"{k}.png")
        print("  atlas", k)


def avalon() -> MeshModel:
    """Rises along +Y from the mouth (y 1.6) to the chape's point (y 15.4), then laid on the diagonal."""
    m = MeshModel("avalon_3d", tex("avalon"), code_swatches(), density=4.0)
    body = m.mesh("body")
    # (y, half width, half thickness): a flattened lens tapering to the point
    blade_sweep(body, [(2.2, 1.1, 0.5), (5.0, 1.0, 0.46), (8.0, 0.86, 0.42), (11.0, 0.7, 0.36), (13.4, 0.52, 0.3)], role="metal")
    blade_sweep(m.mesh("chape"), [(13.2, 0.58, 0.34), (14.4, 0.4, 0.24), (15.6, 0.04, 0.03)], role="accent")
    throat = m.mesh("throat")
    blade_sweep(throat, [(0.7, 1.42, 0.66), (1.5, 1.48, 0.68), (2.4, 1.26, 0.58), (2.45, 0.02, 0.02)], role="grip")
    tube(throat, [(6.8, 2.4, 8.0), (7.5, 3.4, 8.0), (8.0, 3.7, 8.0), (8.5, 3.4, 8.0), (9.2, 2.4, 8.0)], [0.12] * 5, "trim", sides=5, up=(0, 0, 1))
    return on_diagonal(m)


def norikata_remains() -> MeshModel:
    sw = code_swatches()
    sw["glass"] = ("material", (0, 0, 32, 32))
    sw["fluid"] = ("material", (0, 48, 32, 64))   # the plate square, mapped flat (plate itself is mapped across)
    m = MeshModel("norikata_remains_3d", tex("norikata_remains"), sw, density=2.5)
    R = 3.0
    lathe_part(m.mesh("fluid"), [(0.0, 1.2), (R - 0.25, 1.2), (R - 0.25, 8.6), (0.0, 8.6)], 14, "fluid")
    lathe_part(m.mesh("brain"), [(r, 5.9 + (y - 5.9) * 0.75) for r, y in sphere_profile(2.3, 5.9, 8)], 12, "grip")
    for dx in (-0.9, 0.9):   # the two eyes, below the brain, looking out
        lathe_part(m.mesh("eye_l" if dx < 0 else "eye_r"), sphere_profile(0.6, 3.0, 6), 8, "jewel", center=(8.0 + dx, 0.0, 6.3))
    nerves = m.mesh("nerves")
    for k in range(5):   # the nervous system trailing from the brain stem down to the floor
        a = math.pi * (0.2 + 0.15 * k)
        tube(nerves, [(8.0, 4.0, 8.3), (8 + 0.8 * math.cos(a), 3.0, 8.3 + 0.6 * math.sin(a)),
                      (8 + 1.9 * math.cos(a), 1.8, 8.3 + 1.4 * math.sin(a))], [0.14, 0.11, 0.08], "accent", sides=4)
    glass = m.mesh("glass")
    lathe_part(glass, [(0.0, 0.8), (R, 0.8), (R + 0.1, 1.2), (R + 0.1, 9.2), (R - 0.3, 9.6), (R - 0.3, 10.0)], 16, "glass")
    lathe_part(m.mesh("lid"), [(R - 0.15, 9.8), (R + 0.25, 9.8), (R + 0.25, 10.8), (R - 0.4, 11.1), (0.0, 11.2)], 16, "metal")
    return m


BUILDERS = {
    "avalon": (avalon, ba.BLADE_DISPLAY, {"gui_light": "front"}),
    "norikata": (norikata_remains, ba.ORB_DISPLAY, {"gui_light": "front", "render_type": "minecraft:translucent"}),
}


def main(argv):
    if not argv or "atlases" in argv:
        write_atlases()
    for key, (builder, display, extra) in BUILDERS.items():
        if argv and key not in argv:
            continue
        cb.write(builder(), "item", display=display, extra=extra)


if __name__ == "__main__":
    main(sys.argv[1:])
