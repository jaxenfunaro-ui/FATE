#!/usr/bin/env python3
"""The mod's curved assets as Blockbench meshes (see meshes.py), replacing their cube builds.

    python tools/blockbench/mesh_assets.py [name ...]     # all, or e.g. gems blades orbs familiars

Gems are true faceted cuts (lathed with the facet count of the cut); the Gandr orb and the Volumen's
quicksilver are smooth spheres; blades are swept lenticular sections that taper to a point; the
familiars' bodies, wings, wire, worm and Trimmau's hair and skirt are lathed, swept and slabbed.
Textures are the existing Blockbench-painted materials; every face samples its swatch at the
model's single density.
"""
from __future__ import annotations

import math
import sys

from bb_client import Blockbench
from meshes import ASSETS, NS, Mesh, MeshModel, add, dot, face_normal, lathe, mul, norm, orient_outward, rot_y, slab, sweep

LIGHT = norm((-0.55, 0.65, -0.5))   # upper left, as the painted materials assume


def shade_roles(mesh: Mesh, up="table", light="light", mid="mid", dark="dark", up_cos=0.92):
    """Assigns gem swatches by facet orientation: flat tops are the table, the rest by how much
    they face the light."""
    roles = []
    for f in mesh.faces:
        n = face_normal([mesh.vertices[i] for i in f])
        if n[1] > up_cos:
            roles.append(up)
        else:
            t = dot(n, LIGHT)
            roles.append(light if t > 0.35 else mid if t > -0.1 else dark)
    mesh.roles = roles
    return mesh


# =============================================================================================
# Gems: four cuts, texture variable #gem so all eight gems share them
# =============================================================================================

GEM_SW = {"table": ("gem", (0, 0, 32, 32)), "light": ("gem", (32, 0, 64, 32)),
          "mid": ("gem", (0, 32, 32, 64)), "dark": ("gem", (32, 32, 64, 64))}
GEM_TEX = ("fatemagecraft:item/3d/gem_ruby", ASSETS / "textures/item/3d/gem_ruby.png")
GEM_DISPLAY = None  # filled from build_assets at run time


def gem(cut: str) -> MeshModel:
    m = MeshModel(f"gem_{cut}_3d", {"gem": GEM_TEX}, GEM_SW, density=4.0)
    mesh = m.mesh("stone")
    if cut == "brilliant":      # round brilliant: 8 main facets, pointed culet, table
        prof = [(0, 1.5), (3.2, 4.5), (6.0, 7.0), (6.0, 7.7), (4.6, 9.2), (3.2, 10.0)]
        mesh.extend(*lathe(prof, 8, "mid", phase=math.pi / 8, cap_role="table"))
    elif cut == "cushion":      # cushion: rounded square, 12 facets, short pavilion
        prof = [(0, 2.0), (3.8, 4.4), (6.2, 6.6), (6.2, 7.3), (5.0, 8.8), (3.4, 9.6)]
        mesh.extend(*lathe(prof, 12, "mid", phase=math.pi / 12, cap_role="table"))
        mesh.transformed(lambda v: (8 + (v[0] - 8) * (1 + 0.12 * abs(math.cos(2 * math.atan2(v[2] - 8, v[0] - 8)))), v[1],
                                    8 + (v[2] - 8) * (1 + 0.12 * abs(math.cos(2 * math.atan2(v[2] - 8, v[0] - 8))))))
    elif cut == "pear":         # pear (teardrop): a round brilliant drawn out to a point on one side
        prof = [(0, 1.5), (3.0, 4.5), (5.4, 7.0), (5.4, 7.7), (4.1, 9.2), (2.8, 10.0)]
        mesh.extend(*lathe(prof, 10, "mid", phase=0.0, cap_role="table"))

        def pull(v):
            dx, dz = v[0] - 8, v[2] - 8
            if dx > 0:   # the pointed end, toward +X
                dx *= 1 + 0.9 * (dx / 5.4) ** 1.5
                dz *= 1 - 0.55 * min(1, dx / 9)
            return (8 + dx - 1.5, v[1], 8 + dz)
        mesh.transformed(pull)
    elif cut == "step":         # step (emerald) cut: an octagon stretched to a rectangle, stepped crown
        prof = [(0, 2.5), (2.6, 4.2), (5.2, 6.2), (6.2, 7.0), (6.2, 7.6), (5.2, 8.6), (4.0, 9.6)]
        mesh.extend(*lathe(prof, 8, "mid", phase=math.pi / 8, cap_role="table", scale_z=0.7))
        mesh.transformed(lambda v: (8 + (v[0] - 8) * 1.15, v[1], v[2]))
    orient_outward(mesh)
    shade_roles(mesh)
    return m


# =============================================================================================
# Shared helpers
# =============================================================================================

def sub_v(a, b): return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def circle(n, phase=0.0):
    """A closed n-gon of radius 1, counter-clockwise."""
    return [(math.cos(phase + 2 * math.pi * k / n), math.sin(phase + 2 * math.pi * k / n)) for k in range(n)]


def sphere_profile(R, cy, rings):
    """Lathe profile of a sphere, bottom pole to top pole."""
    return [(R * math.sin(math.pi * i / rings), cy - R * math.cos(math.pi * i / rings)) for i in range(rings + 1)]


def densify(pts, step=0.25):
    out = []
    for a, b in zip(pts, pts[1:]):
        n = max(1, int(math.dist(a, b) / step))
        out += [tuple(a[k] + (b[k] - a[k]) * i / n for k in range(3)) for i in range(n)]
    return out + [pts[-1]]


def add_part(mesh: Mesh, prim, axis):
    """Adds a primitive and winds its new faces outward from its axis (a polyline): each face
    faces away from the nearest axis point, or from the part's centre where that is ambiguous
    (caps, poles)."""
    verts, faces, roles = prim[0], prim[1], prim[2]
    params = prim[3] if len(prim) > 3 else None
    first = len(mesh.faces)
    mesh.extend(verts, faces, roles, params)
    axis = densify(axis)
    cen = tuple(sum(v[k] for v in verts) / len(verts) for k in range(3))
    for fi in range(first, len(mesh.faces)):
        f = mesh.faces[fi]
        pts = [mesh.vertices[i] for i in f]
        n = face_normal(pts)
        c = tuple(sum(p[k] for p in pts) / len(pts) for k in range(3))
        a = min(axis, key=lambda q: math.dist(q, c))
        d = sub_v(c, a)
        if abs(dot(n, norm(d))) < 0.25:
            d = sub_v(c, cen)
        if dot(n, d) < 0:
            mesh.faces[fi] = f[::-1]
    return mesh


def lathe_part(mesh, profile, segments, role, center=(8.0, 0.0, 8.0), **kw):
    ys = [y for _, y in profile]
    axis = [(center[0], min(ys) + center[1], center[2]), (center[0], max(ys) + center[1], center[2])]
    return add_part(mesh, lathe(profile, segments, role, center=center, **kw), axis)


def tube(mesh, path, radii, role, sides=8, cap_role=None, up=(0, 1, 0)):
    """A round tube along a path, radius per station."""
    return add_part(mesh, sweep(path, circle(sides, math.pi / sides), radii, role, up=up, cap_role=cap_role), path)


def rot_z(p, deg, c=(8.0, 8.0, 8.0)):
    a = math.radians(deg)
    x, y = p[0] - c[0], p[1] - c[1]
    return (c[0] + x * math.cos(a) - y * math.sin(a), c[1] + x * math.sin(a) + y * math.cos(a), p[2])


# =============================================================================================
# Mystic Codes: blades, the Volumen's vase and quicksilver, the Gandr orb
# =============================================================================================
#
# Each code keeps its painted 64 px atlas (art.code_material): blade 0,0 32x32 (gradient across:
# edge, ridge, edge), metal 32,0 32x16, grip 32,16 32x16, jewel 0,32, accent 16,32, dark 32,32,
# glow 48,32 (16x16 each). Density 4 px per model unit, as the cube builds used.
#
# Declared mapping exceptions (blockbench-texturing: designed gradients): the blade's broad faces
# span the swatch width edge-to-ridge-to-edge whatever their width ("across"), and spheres map
# longitude across and height down the swatch ("sphere") so the painted reflection reads top to
# bottom. audit_obj.py skips these meshes by name (blade, mercury, orb).

def code_swatches(blade_mode="across"):
    return {"blade": ("material", (0, 0, 32, 32), blade_mode), "metal": ("material", (32, 0, 64, 16)),
            "grip": ("material", (32, 16, 64, 32)), "jewel": ("material", (0, 32, 16, 48)),
            "accent": ("material", (16, 32, 32, 48)), "dark": ("material", (32, 32, 48, 48)),
            "glow": ("material", (48, 32, 64, 48))}


def code_tex(name):
    return {"material": (f"{NS}:item/3d/{name}", ASSETS / f"textures/item/3d/{name}.png")}


# an eight-point lens: edges at x = +-1, ridge at y = +-1; u runs edge (0) to ridge (0.5) to edge (1)
LENS = [(1, 0), (0.55, 0.55), (0, 1), (-0.55, 0.55), (-1, 0), (-0.55, -0.55), (0, -1), (0.55, -0.55)]
LENS_U = [(1 - x) / 2 for x, _ in LENS]


def blade_sweep(mesh, stations):
    """A blade rising along +Y at x = z = 8: stations [(y, half width, half thickness)], the last
    one closing to a point. Width runs along X, thickness along Z."""
    path = [(8.0, y, 8.0) for y, _, _ in stations]
    scales = [(hw, ht) for _, hw, ht in stations]
    return add_part(mesh, sweep(path, LENS, scales, "blade", up=(0, 0, 1), section_u=LENS_U), path)


def on_diagonal(model: MeshModel):
    """Held blades lie on the sprite diagonal (tip up and to the right), like vanilla swords."""
    for m in model.meshes:
        m.transformed(lambda v: rot_z(v, -45))
    return model


def azoth_dagger() -> MeshModel:
    """Canon (TYPE-MOON wiki, Fate/stay night weapon art): a broad double-edged blade with a violet
    sheen, a dark bronze cross guard drooping slightly at the tips, a dark wrapped grip, and a
    bronze pommel set with the red jewel carved "AZOTH"."""
    m = MeshModel("azoth_dagger_3d", code_tex("azoth_dagger"), code_swatches(), density=4.0)
    hilt = m.mesh("hilt")
    lathe_part(hilt, [(0, -2.1), (0.7, -1.7), (0.95, -1.2), (0.7, -0.7), (0, -0.35)], 8, "jewel")
    lathe_part(hilt, [(0.55, -0.75), (0.9, -0.45), (0.9, 0.15), (0.62, 0.55)], 8, "accent", cap_role="accent")
    lathe_part(hilt, [(0.6, 0.5), (0.64, 1.6), (0.58, 2.7), (0.64, 3.8), (0.6, 5.0)], 8, "grip")
    for y in (1.4, 2.8, 4.2):
        lathe_part(hilt, [(0.72, y), (0.72, y + 0.3)], 8, "metal")
    guard = [(4.0, 4.85, 8), (5.2, 5.35, 8), (6.5, 5.6, 8), (8, 5.65, 8), (9.5, 5.6, 8), (10.8, 5.35, 8), (12.0, 4.85, 8)]
    add_part(hilt, sweep(guard, circle(8, math.pi / 8), [(0.62, 0.45), (0.7, 0.5), (0.75, 0.55), (0.75, 0.55),
                                                       (0.75, 0.55), (0.7, 0.5), (0.62, 0.45)],
                         "metal", cap_role="accent"), guard)
    blade_sweep(m.mesh("blade"), [(5.8, 1.2, 0.28), (8.6, 1.2, 0.27), (11.2, 1.15, 0.26), (13.5, 1.05, 0.24),
                                  (15.4, 0.92, 0.22), (16.9, 0.72, 0.18), (18.2, 0.48, 0.13), (19.1, 0.22, 0.08),
                                  (19.7, 0.03, 0.02)])
    return on_diagonal(m)


def black_key() -> MeshModel:
    """Canon: a rapier-like needle blade over a metre long on an extremely short crimson hilt
    with a small cross (the hilt is a hardened scripture page)."""
    m = MeshModel("black_key_3d", code_tex("black_key"), code_swatches(), density=4.0)
    hilt = m.mesh("hilt")
    lathe_part(hilt, [(0, -1.3), (0.55, -1.15), (0.75, -0.6), (0.6, 0.05)], 8, "metal")
    lathe_part(hilt, [(0.58, 0.0), (0.6, 1.2), (0.58, 2.4), (0.6, 3.5), (0.58, 4.6)], 8, "grip")
    bar = [(5.6, 5.0, 8), (6.8, 5.0, 8), (8, 5.0, 8), (9.2, 5.0, 8), (10.4, 5.0, 8)]
    add_part(hilt, sweep(bar, circle(8, math.pi / 8), [(0.45, 0.4)] * 5, "metal", cap_role="accent"), bar)
    cross_ = [(8, 5.0, 5.6), (8, 5.0, 6.8), (8, 5.0, 8), (8, 5.0, 9.2), (8, 5.0, 10.4)]
    add_part(hilt, sweep(cross_, circle(8, math.pi / 8), [(0.45, 0.4)] * 5, "accent", cap_role="accent"), cross_)
    blade_sweep(m.mesh("blade"), [(5.0, 0.47, 0.16), (9.2, 0.46, 0.15), (13.2, 0.43, 0.15), (17.2, 0.38, 0.14),
                                  (21.2, 0.3, 0.12), (23.4, 0.15, 0.08), (24.4, 0.02, 0.02)])
    return on_diagonal(m)


def zelretch() -> MeshModel:
    """Canon: a broad leaf-shaped faceted crystal blade, widest near the middle, rising from a
    petal-like crystal collar on a slender silver shaft ("its true form is that of a staff").
    No cross guard."""
    m = MeshModel("jeweled_sword_zelretch_3d", code_tex("jeweled_sword_zelretch"), code_swatches(), density=4.0)
    staff = m.mesh("staff")
    lathe_part(staff, sphere_profile(0.85, -1.6, 6), 8, "metal")
    lathe_part(staff, [(0.45, -0.9), (0.45, 1.5), (0.45, 3.9), (0.45, 6.4)], 8, "grip")
    lathe_part(staff, [(0.66, 2.4), (0.66, 2.8)], 8, "metal")
    lathe_part(staff, [(0.5, 6.1), (1.1, 6.6), (1.15, 7.3), (0.8, 7.8)], 8, "jewel", cap_role="jewel")
    for i in range(5):     # crystal petals rising and opening around the collar
        a = 2 * math.pi * i / 5 + 0.3
        d = (math.cos(a), 0.0, math.sin(a))
        side = (-d[2], 0.0, d[0])
        up = norm(add(mul(d, 0.45), (0, 1, 0)))
        leaf = [(0, 0), (0.45, 0.5), (0.5, 1.3), (0.2, 2.0), (-0.2, 2.0), (-0.5, 1.3), (-0.45, 0.5)]
        origin = (8 + d[0] * 0.8, 6.3, 8 + d[2] * 0.8)
        add_part(staff, slab(leaf, 0.22, "accent", origin=origin, axes=(side, up), normal=d),
                 [origin, add(origin, mul(up, 2.0))])
    stations = [(7.4, 0.6), (9.0, 0.9), (10.6, 1.5), (12.4, 1.9), (14.2, 2.1), (16.0, 2.0), (17.8, 1.75),
                (19.4, 1.4), (20.8, 1.0), (22.0, 0.6), (22.9, 0.03)]
    blade_sweep(m.mesh("blade"), [(y, hw, min(0.45, 0.08 + hw * 0.2)) for y, hw in stations])
    return on_diagonal(m)


def volumen() -> MeshModel:
    """Canon: Kayneth keeps the mercury in a large porcelain vase; it wells from the mouth and forms
    a mirror-sheened ball with tentacles. Brass is his image colour (the vase's shoulder band)."""
    sw = code_swatches()
    sw["mercury"] = ("material", (0, 0, 32, 32), "sphere")
    sw["quick"] = ("material", (0, 20, 32, 32))       # the reflection's lower rows, for the neck
    m = MeshModel("volumen_hydrargyrum_3d", code_tex("volumen_hydrargyrum"), sw, density=4.0)
    vase = m.mesh("vase")
    prof = [(2.6, 0.0), (2.6, 0.8), (3.6, 1.6), (4.0, 2.7), (4.0, 3.9), (3.7, 4.8), (3.2, 5.4), (2.3, 5.8),
            (1.75, 6.2), (1.7, 6.8), (2.3, 7.0), (2.3, 7.4)]
    roles = ["porcelain" if not 4 <= j <= 5 else "metal" for j in range(len(prof) - 1)]
    roles = [r if r != "porcelain" else "grip" for r in roles]
    lathe_part(vase, prof, 12, "grip", phase=math.pi / 12, roles_by_ring=roles, cap_role="dark")
    # the cap at the foot is the base, the one at the lip the dark mouth: re-role the base
    for fi, f in enumerate(vase.faces):
        if vase.roles[fi] == "dark" and all(vase.vertices[i][1] < 0.1 for i in f):
            vase.roles[fi] = "accent"
    quick = m.mesh("quicksilver")
    lathe_part(quick, [(1.0, 7.1), (0.95, 8.0), (1.15, 8.9), (1.7, 9.4)], 8, "quick")
    for pts, r0, r1 in (([(10.6, 13.4, 8.0), (11.8, 14.8, 8.4), (12.8, 16.2, 8.8), (13.2, 17.6, 9.0), (12.8, 18.8, 9.2)], 0.6, 0.22),
                        ([(5.4, 13.0, 7.4), (4.3, 14.4, 7.0), (3.7, 15.8, 6.8), (3.8, 17.0, 7.0)], 0.5, 0.2)):
        radii = [r0 + (r1 - r0) * i / (len(pts) - 1) for i in range(len(pts))]
        tube(quick, pts, radii, "jewel", cap_role="jewel")
    lathe_part(m.mesh("mercury"), sphere_profile(3.6, 12.4, 10), 12, "mercury")
    return m


def gandr_orb() -> MeshModel:
    """Canon: "a hazy black orb". Black body with crimson curse veins, rows running top to bottom
    (sphere mapping); the renderer adds the crimson haze and trail. No thorns."""
    sw = {"orb": ("material", (0, 0, 64, 64), "sphere")}
    m = MeshModel("gandr_orb", code_tex("gandr_orb"), sw, density=4.0)
    lathe_part(m.mesh("orb"), sphere_profile(4.2, 8.0, 10), 14, "orb")
    return m


def run_codes(bb, ba):
    print("codes:")
    for builder in (azoth_dagger, black_key, zelretch):
        builder().write(bb, "item", display=ba.BLADE_DISPLAY, extra={"gui_light": "front"})
    volumen().write(bb, "item", display=ba.ORB_DISPLAY)
    gandr_orb().write(bb, "item", display=ba.ORB_DISPLAY)


def run(names):
    bb = Blockbench()
    import build_assets as ba
    if not names or "codes" in names:
        run_codes(bb, ba)
    if not names or "gems" in names:
        print("gems:")
        for cut in ("brilliant", "cushion", "pear", "step"):
            model = gem(cut)
            model.write(bb, "item", display=ba.GEM_DISPLAY)
            # the cut's base model carries the geometry; each gem's _3d model only names its texture
            base = ASSETS / f"models/item/gem_{cut}_3d.json"
            import json
            j = json.loads(base.read_text())
            j["textures"] = {"gem": "#gem", "particle": "#gem"}
            base.write_text(json.dumps(j, indent=2) + "\n")


if __name__ == "__main__":
    run(sys.argv[1:])
