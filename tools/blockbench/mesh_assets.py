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

import art
from bb_client import Blockbench
from meshes import ASSETS, NS, Mesh, MeshModel, add, cross, dot, face_normal, lathe, mul, norm, orient_outward, rot_y, slab, sub, sweep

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


def gem(cut: str = "oval") -> MeshModel:
    """Canon: every jewel in Ufotable's UBW jewel scenes (wiki "Rin jewel nullify.gif", "Rin jewel
    attacks.gif", "Rin jewel block.gif") has one cut: an oval stone (an elongated octagon girdle)
    with a big flat table about 60% of its width, one ring of trapezoid crown facets and a deep
    pavilion. All eight gems share it; their colour tells them apart."""
    m = MeshModel(f"gem_{cut}_3d", {"gem": GEM_TEX}, GEM_SW, density=4.0)
    mesh = m.mesh("stone")
    prof = [(0, 2.2), (3.2, 4.9), (5.9, 6.7), (5.9, 7.2), (3.7, 9.0)]   # culet, pavilion, girdle, crown, table
    mesh.extend(*lathe(prof, 8, "mid", phase=math.pi / 8, cap_role="table", scale_z=0.66))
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
# Mystic Codes: blades, the Volumen's test tube of quicksilver, the Gandr orb
# =============================================================================================
#
# Each code keeps its painted 64 px atlas (art.code_material): blade 0,0 32x32 (gradient across:
# edge, ridge, edge), metal 32,0 32x16, grip 32,16 32x16, jewel 0,32, accent 16,32, dark 32,32,
# glow 48,32 (16x16 each), plate 0,48 and trim 32,48 (32x16). Density 4 px per model unit.
#
# Declared mapping exceptions (blockbench-texturing: designed gradients): the blade's broad faces
# span the swatch width edge-to-ridge-to-edge whatever their width ("across"), and spheres map
# longitude across and height down the swatch ("sphere") so the painted reflection reads top to
# bottom. audit_obj.py skips these meshes by name (blade, mercury, orb).

def code_swatches(blade_mode="across"):
    return {"blade": ("material", (0, 0, 32, 32), blade_mode), "metal": ("material", (32, 0, 64, 16)),
            "grip": ("material", (32, 16, 64, 32)), "jewel": ("material", (0, 32, 16, 48)),
            "accent": ("material", (16, 32, 32, 48)), "dark": ("material", (32, 32, 48, 48)),
            "glow": ("material", (48, 32, 64, 48)), "plate": ("material", (0, 48, 32, 64), "across"),
            "trim": ("material", (32, 48, 64, 64))}


def code_tex(name):
    return {"material": (f"{NS}:item/3d/{name}", ASSETS / f"textures/item/3d/{name}.png")}


# an eight-point lens: edges at x = +-1, ridge at y = +-1; u runs edge (0) to ridge (0.5) to edge (1)
LENS = [(1, 0), (0.55, 0.55), (0, 1), (-0.55, 0.55), (-1, 0), (-0.55, -0.55), (0, -1), (0.55, -0.55)]
LENS_U = [(1 - x) / 2 for x, _ in LENS]


def blade_sweep(mesh, stations, role="blade"):
    """A blade rising along +Y at x = z = 8: stations [(y, half width, half thickness)], the last
    one closing to a point. Width runs along X, thickness along Z."""
    path = [(8.0, y, 8.0) for y, _, _ in stations]
    scales = [(hw, ht) for _, hw, ht in stations]
    return add_part(mesh, sweep(path, LENS, scales, role, up=(0, 0, 1), section_u=LENS_U), path)


def bar_x(mesh, x0, x1, y, ry, rz, role, cap_role=None, n=5):
    """A straight round bar along X at height y (a cross guard)."""
    path = [(x0 + (x1 - x0) * i / (n - 1), y, 8.0) for i in range(n)]
    return add_part(mesh, sweep(path, circle(8, math.pi / 8), [(rz, ry)] * n, role, cap_role=cap_role), path)


def on_diagonal(model: MeshModel):
    """Held blades lie on the sprite diagonal (tip up and to the right), like vanilla swords."""
    for m in model.meshes:
        m.transformed(lambda v: rot_z(v, -45))
    return model


def from_art(rows, y_base, img_base, scale, thick):
    """Blade stations measured off a straight-on canon drawing: rows [(image y, width px)] from
    the hilt to the tip -> [(model y, half width, half thickness)]; thick(t) gives the half
    thickness at t = 0 (hilt) .. 1 (tip)."""
    top = rows[-1][0]
    return [(y_base + (img_base - iy) * scale, w / 2 * scale, thick((img_base - iy) / (img_base - top)))
            for iy, w in rows]


def azoth_dagger() -> MeshModel:
    """Canon: the TYPE-MOON wiki's "Azoth.png" (Fate/stay night): a long tapering double-edged
    blade, white at the edges shading to violet, its base mounted with a dark pointed plate engraved
    with red script; the olive leather wrap of the grip braided in a chevron that also climbs over
    the blade's base; a dark straight guard ending in round discs; a dark cup holding the red jewel
    carved "AZOTH". Proportions measured off the drawing (1 px = 0.00728 units)."""
    s = 0.00728
    m = MeshModel("azoth_dagger_3d", code_tex("azoth_dagger"), code_swatches(), density=4.0)
    hilt = m.mesh("hilt")
    lathe_part(hilt, sphere_profile(0.88, -1.05, 6), 10, "jewel")
    lathe_part(hilt, [(0.5, -0.55), (0.78, -0.3), (0.7, 0.05), (0.5, 0.35)], 10, "metal")
    lathe_part(hilt, [(0.47, 0.3), (0.5, 1.5), (0.54, 3.0), (0.58, 4.4), (0.6, 4.85)], 10, "grip")
    bar_x(hilt, 6.3, 9.7, 5.3, 0.36, 0.34, "metal")
    for side in (-1, 1):   # the guard's end discs
        cx = 8 + side * 1.72
        disc = lathe([(0.3, -0.16), (0.52, -0.08), (0.52, 0.08), (0.3, 0.16)], 10, "accent", cap_role="accent")
        v = [(cx + y, 5.3 + r_x, 8 + r_z) for (r_x, y, r_z) in [((p[0] - 8), p[1], p[2] - 8) for p in disc[0]]]
        add_part(hilt, (v, disc[1], disc[2]), [(cx - 0.2, 5.3, 8), (cx + 0.2, 5.3, 8)])
    # the wrap's chevron over the blade's base: a flattened sleeve narrowing to the V's point
    lathe_part(hilt, [(1.2, 5.6), (1.12, 6.3), (0.55, 7.15), (0.12, 7.35)], 10, "grip", scale_z=0.3)
    # the engraved plate mounted on the blade's base, standing proud of both faces
    blade_sweep(m.mesh("plate"), [(6.9, 0.46, 0.34), (8.2, 0.44, 0.33), (9.4, 0.34, 0.31), (10.2, 0.16, 0.29),
                       (10.55, 0.02, 0.27)], role="plate")
    rows = [(2050, 360), (2002, 346), (1925, 310), (1848, 292), (1694, 270), (1463, 255), (1232, 246),
            (1001, 236), (770, 222), (539, 197), (385, 157), (231, 101), (154, 58), (100, 22), (70, 3)]
    blade_sweep(m.mesh("blade"), from_art(rows, 5.65, 2050, s, lambda t: 0.27 - 0.24 * t ** 1.3))
    return on_diagonal(m)


def black_key() -> MeshModel:
    """Canon: the TYPE-MOON wiki's "Black keys.png": a straight needle-thin blade with a centre
    ridge, more than six times the hilt's length; a single straight crimson cross guard carved with
    black script (the hilt is a hardened scripture page); a plain crimson grip ringed with grooves,
    no pommel. Proportions measured off the drawing (1 px = 0.0081 units)."""
    s = 0.0081
    m = MeshModel("black_key_3d", code_tex("black_key"), code_swatches(), density=4.0)
    hilt = m.mesh("hilt")
    lathe_part(hilt, [(0.31, 0.0), (0.33, 0.12), (0.33, 1.2), (0.33, 2.4), (0.33, 3.6)], 8, "grip", cap_role="accent")
    path = [(8 - 1.72 + 3.44 * i / 4, 3.85, 8.0) for i in range(5)]
    rect = [(1, 0.7), (0.7, 1), (-0.7, 1), (-1, 0.7), (-1, -0.7), (-0.7, -1), (0.7, -1), (1, -0.7)]
    add_part(hilt, sweep(path, rect, [(0.3, 0.29)] * 5, "trim", cap_role="accent"), path)
    rows = [(2650, 84), (2449, 81), (2054, 79), (1580, 75), (1027, 69), (474, 67), (237, 67), (158, 60),
            (79, 39), (40, 4)]
    blade_sweep(m.mesh("blade"), from_art(rows, 4.13, 2650, s, lambda t: 0.13 - 0.1 * t ** 2))
    return on_diagonal(m)


def crystal_point(base, direction, r, h, sides=5, twist=0.0):
    """A small pointed crystal (bipyramid) from base along direction: (verts, faces, roles, params)."""
    v, f, ro, pa = lathe([(0, 0), (r, h * 0.3), (r * 0.8, h * 0.7), (0, h)], sides, "dark", center=(0, 0, 0), phase=twist)
    d = norm(direction)
    side = norm(cross(d, (0, 0, 1) if abs(d[2]) < 0.9 else (1, 0, 0)))
    fwd = cross(side, d)
    out = [add(base, add(add(mul(side, p[0]), mul(d, p[1])), mul(fwd, p[2]))) for p in v]
    return (out, f, ro, pa), [base, add(base, mul(d, h))]


def zelretch() -> MeshModel:
    """Canon: the TYPE-MOON wiki's "Jeweled Sword Zelretch CE.png" (FGO) and Ufotable's UBW art of
    Rin wielding it: a long faceted prismatic crystal blade widening to its middle, set in a rough
    cluster of dark crystal at the hilt, on a slender dark steel grip with a collar and a flared,
    trumpet-shaped pommel. No cross guard."""
    m = MeshModel("jeweled_sword_zelretch_3d", code_tex("jeweled_sword_zelretch"), code_swatches(), density=4.0)
    staff = m.mesh("staff")
    lathe_part(staff, [(0.0, -0.95), (0.8, -0.95), (0.82, -0.7), (0.5, -0.3), (0.34, 0.3)], 10, "metal")
    lathe_part(staff, [(0.33, 0.25), (0.34, 2.0), (0.36, 3.8), (0.38, 5.6)], 10, "grip")
    lathe_part(staff, [(0.46, 4.9), (0.52, 5.1), (0.52, 5.4), (0.46, 5.6)], 10, "metal")
    lathe_part(staff, [(0.6, 5.5), (0.95, 5.9), (1.0, 6.6), (0.7, 7.2)], 7, "dark", cap_role="dark")
    rnd = __import__("random").Random(11)
    for i in range(9):   # the rough cluster: crystals jutting out and up around the blade's root
        a = 2 * math.pi * i / 9 + rnd.uniform(-0.2, 0.2)
        up = rnd.uniform(0.35, 1.1)
        base = (8 + math.cos(a) * 0.55, 5.9 + rnd.uniform(0, 0.8), 8 + math.sin(a) * 0.45)
        prim, axis = crystal_point(base, (math.cos(a), up, math.sin(a) * 0.8), rnd.uniform(0.28, 0.4),
                                   rnd.uniform(0.9, 1.5), twist=rnd.uniform(0, 1))
        add_part(staff, prim, axis)
    stations = [(6.6, 0.55), (7.4, 0.9), (8.8, 1.25), (10.4, 1.5), (12.0, 1.62), (13.6, 1.58), (15.2, 1.42),
                (16.8, 1.18), (18.3, 0.88), (19.6, 0.55), (20.5, 0.24), (21.1, 0.02)]
    blade_sweep(m.mesh("blade"), [(y, hw, min(0.42, 0.06 + hw * 0.22)) for y, hw in stations])
    return on_diagonal(m)


def volumen() -> MeshModel:
    """Canon: in the Fate/Zero anime (ep. 7, wiki "Volumen Hydrargyrum") and Kayneth's FGO Craft
    Essence, the mercury is carried in a small glass test tube, from which it congeals on the
    ground into the ball (the novels' porcelain vase is the alternative; the user chose the tube).
    Glass with a rolled lip, filled two thirds with mirror-bright quicksilver, stoppered. The
    stopper's material is not shown clearly in canon: cork is assumed."""
    sw = code_swatches()
    sw["mercury"] = ("material", (0, 0, 32, 32), "sphere")
    m = MeshModel("volumen_hydrargyrum_3d", code_tex("volumen_hydrargyrum"), sw, density=4.0)
    tube_ = m.mesh("tube")
    R, fill = 1.15, 8.2
    bottom = [(R * math.sin(math.pi / 2 * i / 4), 2.4 - R * math.cos(math.pi / 2 * i / 4)) for i in range(5)]
    lathe_part(m.mesh("mercury"), bottom + [(R, 4.6), (R, 6.4), (R, fill)], 12, "mercury")
    lathe_part(tube_, [(R, fill), (R, 10.5), (R, 12.6), (1.38, 12.8), (1.38, 13.2), (1.1, 13.3)], 12, "glow")
    lathe_part(m.mesh("stopper"), [(0.0, 12.4), (0.98, 12.4), (1.02, 13.3), (1.1, 14.6), (0.0, 14.6)], 12, "trim")
    return m


def gandr_orb() -> MeshModel:
    """Canon: "a hazy black orb". Black body with crimson curse veins, rows running top to bottom
    (sphere mapping); the renderer adds the crimson haze and trail. No thorns."""
    sw = {"orb": ("material", (0, 0, 64, 64), "sphere")}
    m = MeshModel("gandr_orb", code_tex("gandr_orb"), sw, density=4.0)
    lathe_part(m.mesh("orb"), sphere_profile(4.2, 8.0, 10), 14, "orb")
    return m


# =============================================================================================
# Phase 9: Archer's arsenal
# =============================================================================================

# The falchions' blade section: a sharp cutting edge at x = -1, a flat, thick spine at x = +1.
FALCHION_SECTION = [(-1, 0), (-0.3, -0.72), (0.55, -1), (1, -0.85), (1, 0.85), (0.55, 1), (-0.3, 0.72)]
# Kanshou's outline off "Kanshou bakuya v3.png", rows from the tip down to the blade's foot:
# (image y, cutting edge x, spine x).
FALCHION_ROWS = [(44, 364, 365), (50, 362, 366), (60, 356, 364), (80, 340, 363), (100, 324, 361), (130, 299, 360),
                 (160, 277, 359), (190, 257, 361), (220, 239, 363), (250, 223, 364), (280, 209, 369), (310, 197, 374),
                 (340, 186, 371), (370, 178, 360), (400, 174, 351), (430, 170, 343), (460, 166, 337), (490, 164, 331),
                 (520, 162, 326), (550, 161, 321), (580, 160, 318), (640, 160, 314), (700, 160, 314), (760, 160, 315),
                 (820, 161, 319), (880, 163, 325), (940, 163, 336), (1000, 161, 351), (1030, 159, 358), (1060, 155, 360),
                 (1090, 149, 352), (1120, 141, 346), (1148, 131, 262)]


def loft_part(mesh, rings, role, cap_role=None, sides=12, swatch_units=None):
    """A closed shape lofted through rings, each an ellipse given by the two ends of its long axis
    (a, b) in the XY plane and its half depth along Z: lets a ring sit on a slant, as a pommel's
    band does. Around the ring the U parameter folds (0 at a, 1 at b), so an "across" swatch wraps
    without a seam; the along parameter is the distance down each column of vertices (slanted rings
    sit closer together on one side than the other). With swatch_units
    (the swatch width in model units), each ring's U span shrinks to its own half circumference,
    so a tapering shape keeps one texel density all the way round."""
    verts, faces, roles, params, centres = [], [], [], [], []
    along = [0.0] * sides
    prev = None
    for r, (a, b, depth) in enumerate(rings):
        c = mul(add(a, b), 0.5)
        centres.append(c)
        half = mul(sub_v(b, a), 0.5)
        ring = [add(c, add(mul(half, -math.cos(2 * math.pi * k / sides)), (0.0, 0.0, depth * math.sin(2 * math.pi * k / sides))))
                for k in range(sides)]
        arc = [0.0]   # arc length from a to b along one side
        for k in range(1, sides // 2 + 1):
            arc.append(arc[-1] + math.dist(ring[k - 1], ring[k]))
        span = arc[-1] / swatch_units if swatch_units else 1.0
        for k in range(sides):
            if prev:
                along[k] += math.dist(prev[k], ring[k])
            f = arc[k if k <= sides // 2 else sides - k] / arc[-1]
            verts.append(ring[k])
            params.append((0.5 + (f - 0.5) * span, along[k]))
        prev = ring
    for r in range(len(rings) - 1):
        for k in range(sides):
            k2 = (k + 1) % sides
            faces.append([r * sides + k, r * sides + k2, (r + 1) * sides + k2, (r + 1) * sides + k])
            roles.append(role)
    if cap_role:
        for r in (0, len(rings) - 1):
            ci = len(verts)
            verts.append(centres[r])
            params.append((None, 0.0))
            for k in range(sides):
                faces.append([ci, r * sides + k, r * sides + (k + 1) % sides])
                roles.append(cap_role)
    return add_part(mesh, (verts, faces, roles, params), centres)


def falchion(kind: str) -> MeshModel:
    """Kanshou or Bakuya, measured off the TYPE-MOON wiki's "Kanshou bakuya v3.png": a curved
    single-edged falchion widening toward a clipped point, its spine nearly straight; a copper guard
    cupping the yin-yang at the foot of the blade's inlay, with a rivet; a black leather-wrapped grip
    that bends toward the edge side; a ringed silver collar and a copper pommel. The blade's faces
    carry the painted decal (art.falchion_material): Kanshou black with a dark-red tortoise-shell
    lattice and a pale inlay, Bakuya white-violet with a black inlay. Both blades are the same
    shape (canon: a matched pair)."""
    s, cx, base = art.KB_S, art.KB_CX, art.KB_BASE

    def P(ix, iy, z=8.0):
        return (8 + (ix - cx) * s, (base - iy) * s, z)

    sw = {"blade": ("material", (0, 0, 384, 384), "decal",
                    (rot_z((art.KB_DECAL_C[0], art.KB_DECAL_C[1], 8.0), -45), rot_z((1, 0, 0), -45, (0, 0, 0)),
                     rot_z((0, 1, 0), -45, (0, 0, 0)), art.KB_DECAL_SIZE)),
          "metal": ("material", (384, 0, 512, 128)), "grip": ("material", (384, 128, 512, 256)),
          # the leather wrap: around the grip (half way, mirrored) across 26 px, along it at 16 px/unit
          "wrap": ("material", (384, 128, 410, 256), "across"),
          # the pommel's carved bronze: around (folded) across 30 px, along at 16 px/unit; its foot flat
          "pommel": ("material", (412, 128, 448, 256), "across"), "pommel_foot": ("material", (448, 128, 512, 192)),
          "accent": ("material", (384, 256, 512, 384)), "dark": ("material", (0, 384, 128, 512))}
    m = MeshModel(f"{kind}_3d", code_tex(kind), sw, density=16.0)

    # the blade, swept up its centre line from the foot to the tip
    rows = FALCHION_ROWS[::-1]
    span = rows[0][0] - rows[-1][0]
    path, scales = [], []
    for iy, left, right in rows:
        t = (rows[0][0] - iy) / span                       # 0 at the foot, 1 at the tip
        path.append(P((left + right) / 2, iy))
        scales.append((max(0.01, (right - left) / 2 * s), 0.3 - 0.24 * t ** 1.2))
    add_part(m.mesh("blade"), sweep(path, FALCHION_SECTION, scales, "blade", up=(0, 0, 1), cap_role="blade"), path)

    hilt = m.mesh("hilt")
    # the copper guard: a plate cupping the yin-yang, from the blade's foot to the horn by the spine
    cup = [(250 + 46 * math.cos(math.radians(a)), 1092 + 46 * math.sin(math.radians(a))) for a in range(15, 170, 15)]
    outline = [(190, 1146), (240, 1178), (318, 1186), (338, 1160), (352, 1105), (374, 1062), (344, 1066), (306, 1088)] \
        + cup + [(206, 1124)]
    poly = [P(ix, iy)[:2] for ix, iy in outline]
    poly = poly[::-1] if sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1])) < 0 else poly
    add_part(hilt, slab(poly, 0.9, "metal", origin=(0, 0, 8), axes=((1, 0, 0), (0, 1, 0)), normal=(0, 0, 1)),
             [P(200, 1150), P(340, 1150)])
    rx, ry = P(287, 1174)[:2]                              # the rivet, through both faces
    tube(hilt, [(rx, ry, 7.45), (rx, ry, 8.55)], [0.09, 0.09], "accent", sides=6, cap_role="accent", up=(0, 1, 0))
    # the grip, bending toward the edge side, wrapped in black leather
    grip = [P(290, 1180), P(292, 1240), P(296, 1300), P(305, 1350), P(318, 1392), P(328, 1428)]
    ring10 = circle(10)   # vertices on the fold lines (0 and 180 degrees), so no face spans the fold
    add_part(m.mesh("grip"), sweep(grip, ring10, [(0.56, 0.48)] * len(grip), "wrap",
                                    section_u=[abs(math.atan2(y, x)) / math.pi for x, y in ring10]), grip)
    # the pommel: a hoof-shaped bronze cap carved with flutes, under a thin silver band that crosses
    # the grip's end on a slant (low on the edge side); the cap bulges toward the edge and ends in a
    # flat, slanted foot. Rings measured off the art: (edge-side point, spine-side point, half depth).
    band = [((298, 1436), (358, 1389), 0.53), ((296, 1443), (363, 1394), 0.53)]
    loft_part(hilt, [(P(*a), P(*b), d) for a, b, d in band], "accent", cap_role="accent")
    cap = [((296, 1442), (362, 1394), 0.5), ((290, 1458), (376, 1413), 0.58), ((289, 1474), (377, 1438), 0.62),
           ((290, 1487), (370, 1465), 0.56), ((291, 1492), (362, 1480), 0.5), ((293, 1496), (350, 1492), 0.42)]
    loft_part(m.mesh("pommel"), [(P(*a), P(*b), d) for a, b, d in cap], "pommel", cap_role="pommel_foot",
              swatch_units=36 / 16)
    return on_diagonal(m)


def helix_ribbon(mesh, y0, y1, radius, pitch, inner, outer, half_t, top_role, bottom_role, step_deg=18.0, phase=0.0):
    """A ridge wound round a vertical axis at x = z = 8 from height y0 up to y1: radius(y) is the
    surface it stands on, pitch(y) the rise per turn, inner/outer(y) how far inside and outside the
    surface it reaches, half_t(y) its half thickness along the axis. Its top and outer edge take
    top_role, its underside bottom_role."""
    rings, y, theta = [], y0, phase
    while y < y1:
        d = (math.cos(theta), 0.0, math.sin(theta))
        r, t = radius(y), half_t(y)
        ri, ro = r - inner(y), r + outer(y)
        rings.append([add((8.0, y + t, 8.0), mul(d, ri)), add((8.0, y + t * 0.35, 8.0), mul(d, ro)),
                      add((8.0, y - t * 0.35, 8.0), mul(d, ro)), add((8.0, y - t, 8.0), mul(d, ri))])
        dtheta = math.radians(step_deg)
        y += pitch(y) * dtheta / (2 * math.pi)
        theta += dtheta
    verts, faces, roles, mids = [], [], [], []
    for ring in rings:
        verts += ring
    centre = [tuple(sum(p[k] for p in ring) / 4 for k in range(3)) for ring in rings]
    for i in range(len(rings) - 1):
        a, b = 4 * i, 4 * (i + 1)
        mid = mul(add(centre[i], centre[i + 1]), 0.5)
        for k, role in ((0, top_role), (1, top_role), (2, bottom_role)):
            faces.append([a + k, a + k + 1, b + k + 1, b + k])
            roles.append(role)
            mids.append(mid)
    last = len(rings) - 1
    for i, away in ((0, sub(centre[0], centre[1])), (last, sub(centre[last], centre[last - 1]))):
        faces.append([4 * i, 4 * i + 1, 4 * i + 2, 4 * i + 3])
        roles.append(bottom_role)
        mids.append(sub(centre[i], away))   # a point behind the cap, so the cap faces along the ridge
    for fi, f in enumerate(faces):           # every face points away from its own stretch of ribbon
        pts = [verts[i] for i in f]
        c = tuple(sum(p[k] for p in pts) / len(pts) for k in range(3))
        if dot(face_normal(pts), sub(c, mids[fi])) < 0:
            faces[fi] = f[::-1]
    mesh.extend(verts, faces, roles)
    return mesh


def strip(poly_line, width):
    """A flat band of the given width along a 2D polyline: its outline, counter-clockwise."""
    left, right = [], []
    for i, p in enumerate(poly_line):
        a = poly_line[max(0, i - 1)]
        b = poly_line[min(len(poly_line) - 1, i + 1)]
        dx, dy = b[0] - a[0], b[1] - a[1]
        n = math.hypot(dx, dy) or 1
        ox, oy = -dy / n * width / 2, dx / n * width / 2
        left.append((p[0] + ox, p[1] + oy))
        right.append((p[0] - ox, p[1] - oy))
    return left + right[::-1]


def auger(mesh, y0, y1, radius, pitch, segs=20, per_turn=8, phase=0.0):
    """A drill bit rising from y0 to a point at y1 round the axis x = z = 8: each turn of the
    surface ramps outward round the axis and then drops back in a sharp step, so the silhouette is
    a sawtooth whose teeth alternate sides. radius(y) is the core's mean radius, pitch(y) the rise
    per turn. The ramps take the "helix" role, mapped across by their position within the turn
    (so the painted navy line and the chrome banding follow the spiral); the drops take "step"."""
    rings, y = [], y0
    while True:
        last = y >= y1
        y = min(y, y1)
        rings.append((y, phase))
        if last:
            break
        dy = pitch(y) / per_turn
        phase += dy / pitch(y)
        y += dy
    verts, fracs, params = [], [], []
    for i, (y, ph) in enumerate(rings):
        r0 = radius(y) * (1 - (i == len(rings) - 1))
        for k in range(segs):
            th = 2 * math.pi * k / segs
            f = (k / segs - ph) % 1.0               # 0 just after a step, rising to 1 before the next
            r = r0 * (0.8 + 0.7 * f)
            verts.append((8 + r * math.cos(th), y, 8 + r * math.sin(th)))
            fracs.append(f)
            params.append((f, y))
    faces, roles = [], []
    for i in range(len(rings) - 1):
        for k in range(segs):
            k2 = (k + 1) % segs
            q = [i * segs + k, i * segs + k2, (i + 1) * segs + k2, (i + 1) * segs + k]
            fs = [fracs[j] for j in q]
            step = max(fs) - min(fs) > 0.5           # the sawtooth drops across this face
            if i == len(rings) - 2:   # the last ring is the point: close it with triangles
                faces.append([q[0], q[1], q[2]])
                roles.append("step" if step else "helix")
            elif step:   # the drop is steep and twisted: two flat triangles unwrap without stretching
                faces += [[q[0], q[1], q[2]], [q[0], q[2], q[3]]]
                roles += ["step", "step"]
            else:
                faces.append(q)
                roles.append("helix")
    c = len(verts)
    verts.append((8.0, y0, 8.0))
    params.append((None, y0))
    for k in range(segs):
        faces.append([c, k, (k + 1) % segs])
        roles.append("step")
    return add_part(mesh, (verts, faces, roles, params), [(8.0, y0, 8.0), (8.0, y1, 8.0)])


LIGHT_ITEM = norm((-0.45, 0.7, 0.55))   # the held item's key light: up, to the left, toward the viewer


def tone_roles(mesh, bases=("steel", "gold", "blue", "dark")):
    """Polished parts: each face of a base role takes its light, mid or dark tone by how squarely it
    faces the key light, so metal reads with crisp reflections rather than one flat colour."""
    for fi, (f, role) in enumerate(zip(mesh.faces, mesh.roles)):
        if role in bases:
            t = dot(face_normal([mesh.vertices[i] for i in f]), LIGHT_ITEM)
            mesh.roles[fi] = role + ("_l" if t > 0.45 else "_m" if t > -0.05 else "_d")


def caladbolg(pitch_k=5.2, phase=0.5) -> MeshModel:
    """Caladbolg II, measured off the TYPE-MOON wiki's "Caladbolg v2.png": a long polished drill
    whose turns ramp out round the axis and step back, closing up toward a needle point, a thin navy
    line running under every ridge; a cream-gold guard of two drooping wings set with navy
    lightning-shaped inlays, a point hanging between them; a silver collar into a royal-blue grip
    wound once with a silver band; a pale-gold ring and a glossy gunmetal tip for a pommel."""
    s, cx, base = art.CAL_S, art.CAL_CX, art.CAL_BASE

    def Y(iy): return (base - iy) * s

    def P(ix, iy, z=8.0): return (8 + (ix - cx) * s, Y(iy), z)

    dc = P(*art.CAL_DECAL_C)
    sw = {"helix": ("material", (0, 0, 64, 128), "across"), "step": ("material", (64, 80, 96, 112)),
          "guard_face": ("material", (64, 0, 64 + art.CAL_DECAL_PX, art.CAL_DECAL_PX), "decal",
                         (rot_z(dc, -45), rot_z((1, 0, 0), -45, (0, 0, 0)), rot_z((0, 1, 0), -45, (0, 0, 0)), art.CAL_DECAL_SIZE))}
    for base_role, (x0, y0, w) in {"steel": (144, 0, 64), "gold": (0, 128, 64), "blue": (64, 128, 64), "dark": (128, 128, 32)}.items():
        for i, tone in enumerate(("_l", "_m", "_d")):
            if base_role == "dark":
                sw[base_role + tone] = ("material", (x0 + 32 * i, y0, x0 + 32 * i + 32, y0 + 32))
            else:
                sw[base_role + tone] = ("material", (x0, y0 + 32 * i, x0 + w, y0 + 32 * i + 32))
    m = MeshModel("caladbolg_3d", code_tex("caladbolg"), sw, density=16.0)

    # the drill: the core's half width off the art (image y, px), tip to collar
    core = [(22, 0), (70, 11), (130, 22), (250, 29), (490, 36), (730, 44), (970, 50), (1210, 56), (1450, 62), (1480, 66)]

    def radius(y):   # the core's radius (model units) at model height y
        iy = base - y / s
        for (ya, ra), (yb, rb) in zip(core, core[1:]):
            if ya <= iy <= yb:
                return (ra + (rb - ra) * (iy - ya) / (yb - ya)) * s
        return core[-1][1] * s
    auger(m.mesh("drill"), Y(1480), Y(22), radius, pitch=lambda y: max(0.55, pitch_k * radius(y)), phase=phase)

    hilt = m.mesh("hilt")
    collar = [(1478, 66), (1540, 70), (1590, 80), (1612, 92), (1680, 78), (1745, 60), (1762, 50)]   # (image y, half width px)
    lathe_part(hilt, [(r * s, Y(iy)) for iy, r in collar[::-1]], 12, "steel")
    grip = [(1760, 48), (1790, 40), (1840, 33), (1880, 31), (1920, 32), (1960, 35), (2000, 40), (2040, 45), (2056, 48),
            (2068, 40)]   # (image y, half width px)
    lathe_part(hilt, [(r * s, Y(iy)) for iy, r in grip[::-1]], 12, "blue")

    def grip_r(y):
        iy = base - y / s
        for (ya, ra), (yb, rb) in zip(grip, grip[1:]):
            if ya <= iy <= yb:
                return (ra + (rb - ra) * (iy - ya) / (yb - ya)) * s
        return grip[-1][1] * s
    helix_ribbon(hilt, Y(2050), Y(1770), grip_r, pitch=lambda y: 4.0, inner=lambda y: 0.02,
                 outer=lambda y: 0.04, half_t=lambda y: 0.08, top_role="steel", bottom_role="steel", phase=1.0)
    lathe_part(hilt, [(r * s, Y(iy)) for r, iy in [(36, 2128), (38, 2118), (38, 2080), (36, 2068)]], 12, "gold")
    lathe_part(hilt, [(r * s, Y(iy)) for r, iy in [(0, 2190), (8, 2185), (18, 2170), (26, 2150), (30, 2128)]], 12, "dark")

    # the guard: two drooping wings and the point hanging between them, 0.7 thick; its faces carry
    # the painted decal (cream gold, inked outline, navy inlays), its edges the dark gold
    poly = [P(ix, iy)[:2] for ix, iy in art.CAL_GUARD]
    poly = poly[::-1] if sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1])) < 0 else poly
    add_part(m.mesh("guard"), slab(poly, 0.7, "guard_face", edge_role="gold_d", origin=(0, 0, 8), axes=((1, 0, 0), (0, 1, 0)),
                                   normal=(0, 0, 1)), [P(40, 1680), P(340, 1680)])
    on_diagonal(m)
    for mesh in m.meshes:
        tone_roles(mesh)
    return m


def hrunting() -> MeshModel:
    """Hrunting, measured off the TYPE-MOON wiki's "Hruntingarrow1.png": glossy black metal. Its
    silhouette (the long spearhead, the two clusters of thin barbs swept along the shaft, the fan
    pommel) is the traced outline given a blade's thickness; over it a lens-section spearhead, a
    round shaft, a carved grip and a flattened fan pommel give it body."""
    s, cx, base = art.HR_S, art.HR_CX, art.HR_BASE

    def Y(iy): return (base - iy) * s

    def P(ix, iy, z=8.0): return (8 + (ix - cx) * s, Y(iy), z)

    dc = P(*art.HR_DECAL_C)
    sw = {"blade": ("material", (0, 0, art.HR_DECAL_PX, art.HR_DECAL_PX), "decal",
                    (rot_z(dc, -45), rot_z((1, 0, 0), -45, (0, 0, 0)), rot_z((0, 1, 0), -45, (0, 0, 0)), art.HR_DECAL_SIZE)),
          "dark_l": ("material", (196, 0, 256, 32)), "dark_m": ("material", (196, 32, 256, 64)),
          "dark_d": ("material", (196, 64, 256, 96)), "grip": ("material", (196, 96, 256, 128))}
    m = MeshModel("hrunting_3d", code_tex("hrunting"), sw, density=16.0)

    blade = m.mesh("blade")
    poly = [P(ix, iy)[:2] for ix, iy in art.HR_OUTLINE]
    poly = poly[::-1] if sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1])) < 0 else poly
    add_part(blade, slab(poly, 0.16, "blade", origin=(0, 0, 8), axes=((1, 0, 0), (0, 1, 0)), normal=(0, 0, 1)),
             [P(cx, 1990), P(cx, 20)])
    # the spearhead: a lens section from where the barbs begin to the point
    rows = [(420, 34), (380, 33), (340, 33), (300, 27), (260, 22), (220, 19), (180, 15), (140, 13), (100, 12), (60, 10),
            (30, 4), (20, 1)]
    stations = [(Y(iy), hw * s, 0.16 - 0.13 * (420 - iy) / 400) for iy, hw in rows]
    path = [(8.0, y, 8.0) for y, _, _ in stations]
    add_part(blade, sweep(path, LENS, [(hw, ht) for _, hw, ht in stations], "blade", up=(0, 0, 1), section_u=LENS_U), path)

    hilt = m.mesh("hilt")
    n = int((Y(430) - Y(1705)) / 1.5) + 1   # stations every 1.5 units so each face fits its swatch
    lathe_part(hilt, [(0.16 - 0.02 * i / n, Y(1705) + (Y(430) - Y(1705)) * i / n) for i in range(n + 1)], 10, "dark")
    lathe_part(hilt, [(0.3, Y(1885)), (0.4, Y(1860)), (0.4, Y(1760)), (0.33, Y(1715)), (0.18, Y(1700))], 10, "grip")
    lathe_part(hilt, [(0.0, Y(1992)), (0.55, Y(1985)), (0.95, Y(1950)), (0.8, Y(1925)), (0.35, Y(1890)), (0.28, Y(1880))], 12,
               "dark", scale_z=0.35)
    on_diagonal(m)
    tone_roles(hilt, bases=("dark",))
    return m


def overedge(kind: str) -> MeshModel:
    """Kanshou or Bakuya Overedge, the pair Reinforced into longswords, measured off the TYPE-MOON
    wiki's "Kanshou bakuya M.png": a long curved blade whose back breaks into feathered spikes, a
    wrapped grip bending toward the edge and copper collars. The traced outline is given a blade's
    thickness; the grip is round over it."""
    s, cx, base = art.OE_S, art.OE_CX, art.OE_BASE

    def P(ix, iy, z=8.0): return (8 + (ix - cx) * s, (base - iy) * s, z)

    dc = P(*art.OE_DECAL_C)
    sw = {"blade": ("material", (0, 0, art.OE_DECAL_PX, art.OE_DECAL_PX), "decal",
                    (rot_z(dc, -45), rot_z((1, 0, 0), -45, (0, 0, 0)), rot_z((0, 1, 0), -45, (0, 0, 0)), art.OE_DECAL_SIZE)),
          "grip": ("material", (448, 0, 512, 128)), "copper": ("material", (448, 128, 512, 192))}
    m = MeshModel(f"{kind}_overedge_3d", code_tex(f"{kind}_overedge"), sw, density=16.0)
    poly = [P(ix, iy)[:2] for ix, iy in art.OE_OUTLINE]
    poly = poly[::-1] if sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(poly, poly[1:] + poly[:1])) < 0 else poly
    add_part(m.mesh("blade"), slab(poly, 0.22, "blade", origin=(0, 0, 8), axes=((1, 0, 0), (0, 1, 0)), normal=(0, 0, 1)),
             [P(cx, 2430), P(cx, 40)])
    hilt = m.mesh("hilt")
    grip = [P(305, 2135), P(303, 2190), P(309, 2250), P(320, 2310), P(330, 2365)]
    add_part(hilt, sweep(grip, circle(10), [(0.42, 0.36)] * len(grip), "grip", up=(0, 0, 1)), grip)
    for a, b, r in (((300, 2095), (305, 2140), 0.5), ((330, 2365), (334, 2435), 0.46)):
        seg = [P(*a), P(*b)]
        add_part(hilt, sweep(seg, circle(10), [(r, r * 0.85)] * 2, "copper", up=(0, 0, 1), cap_role="copper"), seg)
    return on_diagonal(m)


def archers_bow(frame=-1) -> MeshModel:
    """Archer's bow, "a matte black Western-style straight bow" (TYPE-MOON wiki), sized and laid on
    the sprite diagonal like its flat icon so the vanilla bow's hand transforms fit: two tapering
    limbs bowed toward the target, a wrapped grip and the string. frame 0..2 draws it back."""
    pull = 0.0 if frame < 0 else (frame + 1) * 1.3
    half, bend = 8.5, 1.75 + 0.4 * pull
    sw = {"dark_l": ("material", (0, 0, 64, 16)), "dark_m": ("material", (0, 16, 64, 32)),
          "dark_d": ("material", (0, 32, 64, 48)), "grip": ("material", (0, 48, 60, 64)),
          "string": ("material", (60, 48, 64, 64))}
    name = "archers_bow_3d" if frame < 0 else f"archers_bow_pulling_{frame}_3d"
    m = MeshModel(name, code_tex("archers_bow"), sw, density=16.0)
    limb = m.mesh("limb")
    n = 22
    ts = [i / n for i in range(n + 1)]
    path = [(8 + bend * math.sin(math.pi * t), 8 + half * (2 * t - 1), 8.0) for t in ts]
    # thickest at the grip, tapering to the tips; deeper (x) than a sprite's 1 px, wider (z) still
    scales = [(0.4 - 0.22 * abs(2 * t - 1), 0.5 - 0.24 * abs(2 * t - 1)) for t in ts]
    add_part(limb, sweep(path, circle(8, math.pi / 8), scales, "dark", up=(0, 0, 1), cap_role="dark"), path)
    grip = m.mesh("grip")
    gp = [(8 + bend * math.sin(math.pi * t) + 0.02, 8 + half * (2 * t - 1), 8.0) for t in (0.44, 0.47, 0.5, 0.53, 0.56)]
    add_part(grip, sweep(gp, circle(8, math.pi / 8), [(0.46, 0.56)] * 5, "grip", up=(0, 0, 1), cap_role="grip"), gp)
    string = m.mesh("string")
    nock = (8 - pull, 8.0, 8.0)
    for tip in (path[0], path[-1]):
        seg = [tip, nock]
        k = max(1, int(math.dist(tip, nock) / 0.8) + 1)
        seg = [tuple(tip[j] + (nock[j] - tip[j]) * i / k for j in range(3)) for i in range(k + 1)]
        add_part(string, sweep(seg, circle(4, math.pi / 4), [0.05] * len(seg), "string", up=(0, 0, 1)), seg)
    on_diagonal(m)
    tone_roles(limb, bases=("dark",))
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
    if not names or "arsenal" in names:
        print("arsenal:")
        for kind in ("kanshou", "bakuya"):
            falchion(kind).write(bb, "item", display=ba.BLADE_DISPLAY, extra={"gui_light": "front"})
        caladbolg().write(bb, "item", display=ba.BLADE_DISPLAY, extra={"gui_light": "front"})
        hrunting().write(bb, "item", display=ba.BLADE_DISPLAY, extra={"gui_light": "front"})
    if not names or "overedge" in names:
        for kind in ("kanshou", "bakuya"):
            overedge(kind).write(bb, "item", display=ba.BLADE_DISPLAY, extra={"gui_light": "front"})
    if not names or "bow" in names:
        for frame in (-1, 0, 1, 2):
            archers_bow(frame).write(bb, "item", display=ba.BOW_DISPLAY, extra={"gui_light": "front"})
    if not names or "gems" in names:
        print("gems:")
        for cut in ("oval",):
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
