#!/usr/bin/env python3
"""3D held models for the Kaleidosticks, Magical Ruby and Magical Sapphire, as Blockbench meshes
exported to OBJ through the blockbench-copilot bridge (copilot_bridge.py).

    python tools/blockbench/magic_meshes.py [atlases] [ruby] [sapphire]

Atlases use the code layout (mesh_assets.code_swatches): metal (gold) 32,0, grip (handle) 32,16,
jewel (beads) 0,32, accent (wings) 16,32, dark (black wings) 32,32, glow (star) 48,32, trim (the
white disc, flat-mapped) 32,48, plate (the brush) 0,48.

Canon looks (TYPE-MOON wiki, Silver Link's Fate/kaleid liner PRISMA ILLYA sheets "FateKaleidLinerRuby"
and "FateKaleidLinerSapphire"): a long thin handle, a gold collar, a ring rimmed gold around a white
disc holding a raised gold star. Ruby: three pale pink-white feathers a side, the largest on top, two
red beads on the ring, a red handle ending in a small gold cross. Sapphire: a blue butterfly wing
spotted white each side over a small black one, a blue handle ending in a white brush. The wands'
thicknesses are gap-fills.
"""
from __future__ import annotations

import math
import sys

import copilot_bridge as cb
from art import Canvas, mix, swatch, metal
from meshes import ASSETS, NS, MeshModel, slab
from mesh_assets import add_part, code_swatches, lathe_part, on_diagonal, sphere_profile, tube
import build_assets as ba

TEX = ASSETS / "textures/item/3d"
HEAD_Y = 12.6   # the star's centre
XY = ((1, 0, 0), (0, 1, 0))   # the flat parts lie in the x-y plane, facing +z / -z


def atlas(kind: str) -> Canvas:
    c = Canvas(64, 64)
    swatch(c, 0, 0, 32, 32, lambda u, v, x, y: "#808080")
    swatch(c, 32, 0, 32, 16, metal("#FFE28A", "#B8862C"))                                    # gold
    handle = ("#D23A5A", "#7E1A32") if kind == "ruby" else ("#4050C0", "#1A2266")
    swatch(c, 32, 16, 32, 16, lambda u, v, x, y: mix(*handle, v * 0.7 + (0.15 if x % 8 < 2 else 0)))
    swatch(c, 0, 32, 16, 16, lambda u, v, x, y: mix("#F04050", "#A01020", v) if kind == "ruby" else "#FFFFFF")
    if kind == "ruby":   # pale pink-white feathers, a vane line down each
        swatch(c, 16, 32, 16, 16, lambda u, v, x, y: "#D8B0C8" if x % 5 == 0 else mix("#FFFFFF", "#ECCCDF", v))
    else:                # the blue wing, white spots
        swatch(c, 16, 32, 16, 16, lambda u, v, x, y: "#FFFFFF" if (x - 4) % 7 == 0 and (y - 3) % 6 == 0 else mix("#86A8F0", "#2A3A9A", v))
    swatch(c, 32, 32, 16, 16, lambda u, v, x, y: mix("#3A4440", "#161C1A", v))              # the small black wing
    swatch(c, 48, 32, 16, 16, metal("#FFF2A8", "#D8A030"))                                   # the star
    swatch(c, 0, 48, 32, 16, lambda u, v, x, y: "#F2F0F8")                                  # the white disc / brush
    swatch(c, 32, 48, 32, 16, lambda u, v, x, y: "#F4F2FA")                                  # the disc (flat-mapped)
    return c


def tex(name):
    return {"material": (f"{NS}:item/3d/{name}", TEX / f"{name}.png")}


def write_atlases():
    from materials_icons import to_image
    TEX.mkdir(parents=True, exist_ok=True)
    for k in ("magical_ruby", "magical_sapphire"):
        to_image(atlas(k.split("_")[1])).save(TEX / f"{k}.png")
        print("  atlas", k)


def flat(mesh, poly, thickness, role, z=8.0, edge_role=None):
    """A flat outline in the x-y plane at depth z."""
    add_part(mesh, slab(poly, thickness, role, edge_role, origin=(0, 0, z), axes=XY, normal=(0, 0, 1)),
             [(8.0, HEAD_Y, z - 1), (8.0, HEAD_Y, z + 1)])


def star(cx, cy, r_out, r_in):
    return [(cx + (r_out if i % 2 == 0 else r_in) * math.cos(math.pi / 2 + i * math.pi / 5),
             cy + (r_out if i % 2 == 0 else r_in) * math.sin(math.pi / 2 + i * math.pi / 5)) for i in range(10)]


def disc_poly(cx, cy, r, n=16):
    return [(cx + r * math.cos(2 * math.pi * k / n), cy + r * math.sin(2 * math.pi * k / n)) for k in range(n)]


def wand(kind: str) -> MeshModel:
    """Rises along +Y from the foot (y 0.4) to the head (y ~15), then laid on the diagonal."""
    m = MeshModel(f"magical_{kind}_3d", tex(f"magical_{kind}"), code_swatches(), density=3.0)
    ys = [0.8 + 0.8 * k for k in range(12)] + [9.6]   # short sections, so each face fits its swatch
    tube(m.mesh("handle"), [(8.0, y, 8.0) for y in ys], [0.34 - 0.004 * y for y in ys], "grip", sides=8)
    lathe_part(m.mesh("collar"), [(0.0, 9.5), (0.42, 9.5), (0.48, 10.0), (0.36, 10.3), (0.5, 10.6), (0.0, 10.7)], 8, "metal")
    head = m.mesh("head")
    flat(head, disc_poly(8.0, HEAD_Y, 2.05), 0.5, "trim")                        # the white disc
    ring = [(8.0 + 2.2 * math.cos(2 * math.pi * k / 20), HEAD_Y + 2.2 * math.sin(2 * math.pi * k / 20), 8.0) for k in range(21)]
    tube(head, ring, [0.3] * 21, "metal", sides=6, up=(0, 0, 1))                 # the gold rim
    st = star(8.0, HEAD_Y, 1.7, 0.72)   # built from convex pieces: a pentagon and five points
    flat(m.mesh("star"), [st[i] for i in range(1, 10, 2)], 0.95, "glow", edge_role="metal")
    for i in range(0, 10, 2):
        flat(m.mesh(f"star_point_{i // 2}"), [st[i - 1], st[i], st[(i + 1) % 10]], 0.9, "glow", edge_role="metal")
    wings = m.mesh("wings")
    if kind == "ruby":
        for side in (-1, 1):   # three feathers a side, the largest on top
            for k, (dy, ln, w, rise) in enumerate(((1.0, 3.4, 1.6, 1.8), (-0.1, 2.8, 1.3, 0.9), (-1.1, 2.2, 1.0, 0.2))):
                x0, y0 = 8.0 + side * 1.9, HEAD_Y + dy
                tip = (8.0 + side * (1.9 + ln), HEAD_Y + dy + rise)
                # a broad feather: straight lower edge, rounded upper edge to its tip
                poly = [(x0, y0 - w / 2), (tip[0], tip[1] - w * 0.15), (tip[0] - side * 0.5, tip[1] + w * 0.35),
                        (x0 + side * ln * 0.45, y0 + w * 0.65 + rise * 0.4), (x0, y0 + w / 2)]
                flat(wings, poly if side > 0 else poly[::-1], 0.18, "accent", z=8.0 - 0.06 * k)
        for side in (-1, 1):   # two red beads on the ring's shoulders
            lathe_part(m.mesh("bead_l" if side < 0 else "bead_r"), sphere_profile(0.3, HEAD_Y + 1.55, 4), 6, "jewel",
                       center=(8.0 + side * 1.55, 0.0, 8.0))
        cross = m.mesh("cross")   # the small gold cross at the foot
        flat(cross, [(7.85, 0.0), (8.15, 0.0), (8.15, 1.1), (7.85, 1.1)], 0.3, "metal")
        flat(cross, [(7.45, 0.45), (8.55, 0.45), (8.55, 0.75), (7.45, 0.75)], 0.32, "metal")
    else:
        for side in (-1, 1):
            up = [(8.0 + side * 1.9, HEAD_Y + 0.2), (8.0 + side * 3.0, HEAD_Y + 3.6), (8.0 + side * 5.4, HEAD_Y + 4.0),
                  (8.0 + side * 5.6, HEAD_Y + 1.0), (8.0 + side * 2.4, HEAD_Y - 1.0)]
            flat(wings, up if side < 0 else up[::-1], 0.2, "accent")
            low = [(8.0 + side * 1.6, HEAD_Y - 1.3), (8.0 + side * 3.6, HEAD_Y - 1.6), (8.0 + side * 2.6, HEAD_Y - 3.0),
                   (8.0 + side * 1.2, HEAD_Y - 2.4)]
            flat(m.mesh("wing_dark_l" if side < 0 else "wing_dark_r"), low if side < 0 else low[::-1], 0.16, "dark", z=7.9)
        lathe_part(m.mesh("brush"), [(0.0, -0.6), (0.18, -0.2), (0.42, 0.4), (0.36, 0.9), (0.0, 1.0)], 8, "trim")
    return on_diagonal(m)


BUILDERS = {
    "ruby": (lambda: wand("ruby"), ba.BLADE_DISPLAY, {"gui_light": "front"}),
    "sapphire": (lambda: wand("sapphire"), ba.BLADE_DISPLAY, {"gui_light": "front"}),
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
