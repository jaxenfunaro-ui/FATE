#!/usr/bin/env python3
"""Familiars as Blockbench meshes on GeckoLib rigs.

    python tools/blockbench/familiar_meshes.py [kind ...]      # all, or e.g. amethyst_owl crest_worm

Each familiar is
- part models (items/familiar_model.json selects them by custom model data): OBJ meshes built here
  (lathed bodies and heads, swept necks, bills, legs, wire and worm segments, slab wings and tails),
  plus Trimmau's cube head, bodice and limbs (familiars.py) with her mesh hair and skirt;
- a GeckoLib rig and animations, built and keyframed in Blockbench's GeckoLib format and exported to
  geckolib/models/entity/familiar/<kind>.geo.json and geckolib/animations/entity/familiar/<kind>.animation.json.
  The rig has one bone per part; FamiliarRenderer draws each part's item model at its bone.

Coordinates: parts are authored in entity space, in pixels, feet at the origin, facing +Z; each part
is then moved so its joint (its bone's pivot) sits at the model centre (8, 8, 8). Blockbench's
GeckoLib space faces north (-Z), so bone pivots go in as (-x, y, -z) and the renderer turns each part
a half turn about Y.

Canon (TYPE-MOON wiki; see familiars.py for the references): Rin's amethyst owl and the jade birds
are birds carved from those stones; Storch Ritter is a stork and Zähre an ibis of Einzbern wire;
Irisviel's wire eagle is a raptor of filigree; the Matou crest worm follows FGO Paper Moon (ring of
teeth, horn, forked tail); Trimmau follows her FGO portrait (long wavy silver hair, maid dress).
"""
from __future__ import annotations

import json
import math
import sys

from bb_client import Blockbench
from meshes import ASSETS, NS, Mesh, MeshModel, add, cross, mul, norm, slab, sweep, lathe
from mesh_assets import add_part, circle, lathe_part, sphere_profile, tube

TEX = "item/familiar"
GEO = ASSETS / "geckolib/models/entity/familiar"
ANIM = ASSETS / "geckolib/animations/entity/familiar"


def tex(kind):
    return {"material": (f"{NS}:{TEX}/{kind}", ASSETS / f"textures/{TEX}/{kind}.png")}


def to_model(p, pivot):
    return (p[0] - pivot[0] + 8, p[1] - pivot[1] + 8, p[2] - pivot[2] + 8)


class Part:
    """One part model: meshes authored in entity space, then moved so `pivot` is the model centre."""

    def __init__(self, kind, name, pivot, swatches, density=2.0, cutout=False):
        self.kind, self.name, self.pivot, self.cutout = kind, name, pivot, cutout
        self.model = MeshModel(f"{kind}_{name}", tex(kind), dict(swatches), density)

    def mesh(self, name="part"):
        return self.model.mesh(name)

    def decal(self, role, rect, centre, u, v, size):
        """A painted motif (eye, mouth) projected whole: centre in entity space."""
        self.model.swatches[role] = ("material", rect, "decal", (to_model(centre, self.pivot), u, v, size))

    def finish(self):
        for m in self.model.meshes:
            m.transformed(lambda p: to_model(p, self.pivot))
        return self


def roles_by_normal(mesh, fn):
    """Re-roles faces from their outward normal: fn(normal, role) -> role."""
    from meshes import face_normal
    mesh.roles = [fn(face_normal([mesh.vertices[i] for i in f]), r) for f, r in zip(mesh.faces, mesh.roles)]


def wing_part(kind, name, pivot, sw, outline, thick, role, edge, side, cutout=False):
    """A wing spreading from its shoulder along +X (side 1) or -X (side -1), chord along Z."""
    p = Part(kind, name, pivot, sw, cutout=cutout)
    poly = [(side * a, b) for a, b in outline]
    m = p.mesh("wing")
    add_part(m, slab(poly, thick, role, edge_role=edge, origin=pivot), [pivot, add(pivot, (side * 6, 0, 0))])
    return p.finish()


def feather_outline(span, chord, notches=3):
    """Wing outline (span along +X, front at +Z): a rounded leading edge, primaries notched at the tip."""
    c = chord / 2
    pts = [(0, c * 0.9), (span * 0.42, c * 1.05), (span * 0.75, c * 0.8), (span * 0.95, c * 0.25), (span, -c * 0.25)]
    for i in range(notches):           # primaries, tip inward along the trailing edge
        f = 1 - (i + 1) / (notches + 1)
        pts.append((span * (0.82 * f + 0.15), -c * (0.75 + 0.18 * (i % 2 == 0))))
        pts.append((span * (0.82 * f + 0.08), -c * 0.55))
    pts.append((0, -c * 0.85))
    return pts


# =============================================================================================
# Carved-gem birds (32 px atlas, 2 px per unit): body, wing, eye, beak, light, dark
# =============================================================================================

GEM_SW = {"body": ("material", (0, 0, 16, 16), "upright"), "wing": ("material", (16, 0, 32, 16), "upright"),
          "beak": ("material", (8, 16, 16, 24)), "light": ("material", (16, 16, 32, 32), "upright"),
          "dark": ("material", (0, 24, 16, 32))}
EYE_RECT = (0, 16, 8, 24)


def eye_disc(part, mesh, role, centre, r, facing):
    """A round eye set into the head: a thin disc facing `facing`, its swatch projected whole."""
    f = norm(facing)
    u = norm(cross((0, 1, 0), f)) if abs(f[1]) < 0.9 else (1, 0, 0)
    v = cross(f, u)
    poly = [(r * math.cos(a), r * math.sin(a)) for a in (2 * math.pi * k / 10 for k in range(10))]
    add_part(mesh, slab(poly, 0.3, role, edge_role="dark", origin=centre, axes=(u, v), normal=f), [add(centre, mul(f, -1))])
    part.decal(role, EYE_RECT, centre, u, v, 2.6 * r)


def amethyst_owl():
    """Rin's amethyst owl: a round carved-gem owl, ear tufts, a pale facial disc, gold eyes."""
    k = "amethyst_owl"
    body = Part(k, "body", (0, 8, 0), GEM_SW)
    m = body.mesh("body")
    lathe_part(m, [(0, 1.6), (2.2, 2.0), (3.0, 3.2), (3.2, 4.6), (3.0, 6.2), (2.6, 7.6), (2.3, 8.6)], 10, "body",
               center=(0, 0, -0.3), phase=math.pi / 2, scale_z=0.85, cap_role="body")
    roles_by_normal(m, lambda n, r: "dark" if n[1] < -0.6 else "light" if n[2] > 0.6 and n[1] < 0.2 else r)
    tail_axes = ((1, 0, 0), norm((0, -0.45, -1)))
    add_part(m, slab([(-1.6, 0), (1.6, 0), (1.9, 2.2), (0.9, 2.8), (0, 2.4), (-0.9, 2.8), (-1.9, 2.2)], 0.5, "wing",
                     edge_role="dark", origin=(0, 3.2, -2.3), axes=tail_axes, normal=cross(*tail_axes)), [(0, 3.2, -2.3)])
    for x in (-1.2, 1.2):
        tube(m, [(x, 2.2, 0.2), (x, 0.3, 0.9)], [0.35, 0.3], "beak", sides=6)
        tube(m, [(x, 0.3, 0.6), (x, 0.15, 1.9)], [0.25, 0.08], "beak", sides=6)
    head = Part(k, "head", (0, 8.2, -0.2), GEM_SW)
    h = head.mesh("head")
    lathe_part(h, [(2.5, 8.0), (3.2, 9.0), (3.4, 10.6), (3.1, 12.0), (2.3, 12.9), (0, 13.3)], 10, "body",
               center=(0, 0, 0), phase=math.pi / 2, scale_z=0.9, cap_role="dark")
    roles_by_normal(h, lambda n, r: "light" if n[2] > 0.55 else r)
    for x in (-2.1, 2.1):   # ear tufts
        lathe_part(h, [(0.75, 12.1), (0.45, 13.5), (0, 14.9)], 6, "body", center=(x, 0, -0.2))
    tube(h, [(0, 10.0, 2.9), (0, 9.2, 3.9)], [0.5, 0.03], "beak", sides=6)
    eyes = head.mesh("eye")
    for x, role in ((-1.25, "eye_l"), (1.25, "eye_r")):
        eye_disc(head, eyes, role, (x, 10.7, 2.95), 1.0, (x * 0.25, 0, 1))
    wings = [wing_part(k, f"wing_{s}", (sd * 3.0, 7.0, 0), GEM_SW, feather_outline(6.2, 4.4), 0.7, "wing", "dark", sd)
             for s, sd in (("r", 1), ("l", -1))]
    return [body.finish(), head.finish(), *wings]


def jade_bird():
    """Tokiomi's and Rin's jade bird: a small songbird carved from jade."""
    k = "jade_bird"
    body = Part(k, "body", (0, 3.2, 0), GEM_SW)
    m = body.mesh("body")
    add_part(m, sweep([(0, 2.4, -2.4), (0, 3.0, -1.0), (0, 3.4, 0.6), (0, 3.8, 1.8), (0, 4.4, 2.4)], circle(8, math.pi / 8),
                      [0.5, 1.6, 2.0, 1.7, 1.0], "body", cap_role="body"),
             [(0, 2.4, -2.4), (0, 3.4, 0.6), (0, 4.4, 2.4)])
    roles_by_normal(m, lambda n, r: "light" if n[1] < -0.3 and n[2] > -0.2 else "dark" if n[1] < -0.7 else r)
    tail_axes = ((1, 0, 0), norm((0, 0.25, -1)))
    add_part(m, slab([(-0.8, 0), (0.8, 0), (1.1, 3.2), (0, 2.8), (-1.1, 3.2)], 0.4, "wing", edge_role="dark",
                     origin=(0, 2.9, -2.0), axes=tail_axes, normal=cross(*tail_axes)), [(0, 2.9, -2.0)])
    for x in (-0.6, 0.6):
        tube(m, [(x, 2.2, 0.3), (x, 0.0, 0.5)], [0.22, 0.18], "beak", sides=6)
    head = Part(k, "head", (0, 4.6, 2.0), GEM_SW)
    h = head.mesh("head")
    lathe_part(h, sphere_profile(1.5, 5.6, 6), 8, "body", center=(0, 0, 2.6), phase=math.pi / 8)
    roles_by_normal(h, lambda n, r: "light" if n[1] < -0.4 else r)
    tube(h, [(0, 5.5, 3.9), (0, 5.3, 5.2)], [0.4, 0.03], "beak", sides=6)
    eyes = head.mesh("eye")
    for x, role in ((-1.32, "eye_l"), (1.32, "eye_r")):
        eye_disc(head, eyes, role, (x, 5.9, 2.9), 0.45, (x, 0, 0.6))
    wings = [wing_part(k, f"wing_{s}", (sd * 1.6, 4.0, 0.2), GEM_SW, feather_outline(4.6, 3.6, 2), 0.5, "wing", "dark", sd)
             for s, sd in (("r", 1), ("l", -1))]
    return [body.finish(), head.finish(), *wings]


# =============================================================================================
# Einzbern wire birds (32 px atlas, 2 px per unit): open filigree, dense mesh; cutout
# =============================================================================================

WIRE_SW = {"open": ("material", (0, 0, 32, 16), "upright"), "mesh": ("material", (0, 16, 32, 32), "upright")}


def stork(k: str, s: float, ibis: bool):
    """Engel Lied's wire birds: Storch Ritter, a stork (long neck, long straight bill, long legs),
    and Zähre, an ibis (the down-curved bill)."""
    S = lambda p: (p[0] * s, p[1] * s, p[2] * s)
    body = Part(k, "body", S((0, 10.8, 0)), WIRE_SW, cutout=True)
    m = body.mesh("body")
    path = [S(p) for p in [(0, 10.0, -4.2), (0, 10.4, -2.4), (0, 10.8, 0), (0, 11.2, 2.0), (0, 11.8, 3.2)]]
    add_part(m, sweep(path, circle(8, math.pi / 8), [(0.6 * s, 0.5 * s), (2.0 * s, 1.7 * s), (2.5 * s, 2.1 * s),
                                                     (2.1 * s, 1.8 * s), (1.0 * s, 0.9 * s)], "mesh", cap_role="mesh"), path)
    tail_axes = ((1, 0, 0), norm((0, -0.2, -1)))
    add_part(m, slab([(a * s, b * s) for a, b in [(-1.4, 0), (1.4, 0), (1.8, 2.4), (0, 2.0), (-1.8, 2.4)]], 0.4 * s, "open",
                     origin=S((0, 10.6, -3.8)), axes=tail_axes, normal=cross(*tail_axes)), [S((0, 10.6, -3.8))])
    for x in (-1.2, 1.2):   # long legs, knees bending back, toes forward
        leg = [S(p) for p in [(x, 9.0, 0.2), (x, 4.2, -0.6), (x, 0.3, 0.2)]]
        tube(m, leg, [0.35 * s, 0.3 * s, 0.28 * s], "mesh", sides=6)
        for dx, dz in ((0, 1.6), (-0.7, 1.1), (0.7, 1.1)):
            tube(m, [S((x, 0.25, 0.2)), S((x + dx, 0.15, 0.2 + dz))], [0.18 * s, 0.06 * s], "mesh", sides=5)
    head = Part(k, "head", S((0, 11.6, 3.0)), WIRE_SW, cutout=True)
    h = head.mesh("head")
    neck = [S(p) for p in ([(0, 11.6, 3.0), (0, 13.4, 4.0), (0, 15.0, 3.6), (0, 16.6, 4.0)] if not ibis else
                           [(0, 11.6, 3.0), (0, 13.0, 3.9), (0, 14.4, 3.6), (0, 15.6, 4.0)])]
    tube(h, neck, [0.8 * s, 0.7 * s, 0.65 * s, 0.6 * s], "mesh", sides=6)
    top = neck[-1][1] / s
    skull = [S(p) for p in [(0, top + 0.5, 3.6), (0, top + 0.7, 4.6), (0, top + 0.7, 5.8)]]
    add_part(h, sweep(skull, circle(8, math.pi / 8), [(0.7 * s, 0.7 * s), (1.2 * s, 1.1 * s), (0.8 * s, 0.8 * s)], "mesh",
                      cap_role="mesh"), skull)
    if ibis:   # the ibis's long down-curved bill
        bill = [S(p) for p in [(0, top + 0.6, 5.6), (0, top + 0.3, 7.6), (0, top - 0.8, 9.4), (0, top - 2.4, 10.4)]]
    else:      # the stork's long straight bill
        bill = [S(p) for p in [(0, top + 0.6, 5.6), (0, top + 0.3, 9.0), (0, top - 0.1, 12.0)]]
    radii = [0.45 * s] + [0.45 * s * (1 - (i + 1) / (len(bill) - 1)) + 0.03 * s for i in range(len(bill) - 1)]
    tube(h, bill, radii, "mesh", sides=6)
    wings = [wing_part(k, f"wing_{n}", S((sd * 2.0, 11.6, 0.6)), WIRE_SW,
                       [(a * s, b * s) for a, b in feather_outline(9.0, 6.0, 3)], 0.5 * s, "open", "open", sd, cutout=True)
             for n, sd in (("r", 1), ("l", -1))]
    return [body.finish(), head.finish(), *wings]


def wire_eagle():
    """Irisviel's wire-mesh eagle (Shape ist Leben): a raptor of filigree, hooked beak, great wings."""
    k = "wire_eagle"
    body = Part(k, "body", (0, 4.8, 0), WIRE_SW, cutout=True)
    m = body.mesh("body")
    path = [(0, 3.0, -3.0), (0, 4.4, -1.0), (0, 5.8, 1.0), (0, 6.8, 2.4)]
    add_part(m, sweep(path, circle(10, math.pi / 10), [(1.2, 1.0), (2.8, 2.4), (2.7, 2.4), (1.8, 1.6)], "mesh",
                      cap_role="mesh"), path)
    tail_axes = ((1, 0, 0), norm((0, -0.25, -1)))
    add_part(m, slab([(-2.2, 0), (2.2, 0), (3.0, 5.0), (1.4, 4.4), (0, 5.0), (-1.4, 4.4), (-3.0, 5.0)], 0.5, "open",
                     origin=(0, 3.6, -2.8), axes=tail_axes, normal=cross(*tail_axes)), [(0, 3.6, -2.8)])
    for x in (-1.4, 1.4):   # feathered legs and talons
        tube(m, [(x, 3.8, 0.4), (x, 0.4, 1.2)], [0.6, 0.45], "mesh", sides=6)
        for dx, dz in ((0, 1.5), (-0.6, 1.0), (0.6, 1.0), (0, -0.9)):
            tube(m, [(x, 0.35, 1.2), (x + dx, 0.1, 1.2 + dz)], [0.22, 0.05], "mesh", sides=5)
    head = Part(k, "head", (0, 7.0, 2.6), WIRE_SW, cutout=True)
    h = head.mesh("head")
    lathe_part(h, sphere_profile(2.0, 8.6, 6), 10, "mesh", center=(0, 0, 3.4), phase=math.pi / 10)
    tube(h, [(0, 8.8, 5.0), (0, 8.9, 6.6), (0, 8.0, 7.6), (0, 7.0, 7.2)], [0.75, 0.6, 0.38, 0.05], "mesh", sides=6)
    wings = [wing_part(k, f"wing_{n}", (sd * 2.4, 6.0, 0.4), WIRE_SW, feather_outline(14, 8, 4), 0.6, "open", "open", sd,
                       cutout=True) for n, sd in (("r", 1), ("l", -1))]
    return [body.finish(), head.finish(), *wings]


# =============================================================================================
# The Matou crest worm (32 px atlas, 2 px per unit): shell, mouth, under, horn, tail
# =============================================================================================

WORM_SW = {"shell": ("material", (0, 0, 16, 16), "upright"), "under": ("material", (0, 16, 16, 32)),
           "horn": ("material", (16, 16, 24, 32), "upright"), "tail": ("material", (24, 16, 32, 32), "upright")}
WORM_BONES = [("head", None, (0, 2.2, 3.5)), ("seg_0", "head", (0, 2.2, 3.5)), ("seg_1", "seg_0", (0, 1.9, 1.0)),
              ("seg_2", "seg_1", (0, 1.6, -1.5)), ("seg_3", "seg_2", (0, 1.3, -4.0)), ("tail", "seg_3", (0, 1.1, -6.5))]


def shell_roles(mesh):
    roles_by_normal(mesh, lambda n, r: "under" if n[1] < -0.45 else r)


def crest_worm_parts():
    """The Matou worm after FGO Paper Moon: an armoured head with a ring of teeth facing forward, a
    horn sweeping back, tapering shell segments, and a forked steel tail."""
    k = "crest_worm"
    piv = {n: p for n, _, p in WORM_BONES}
    head = Part(k, "head", piv["head"], WORM_SW)
    h = head.mesh("head")
    path = [(0, 2.2, 3.5), (0, 2.4, 5.0), (0, 2.4, 7.0), (0, 2.3, 8.2)]
    add_part(h, sweep(path, circle(10, math.pi / 10), [2.0, 2.5, 2.6, 2.4], "shell"), path)
    shell_roles(h)
    tube(h, [(0, 4.4, 6.0), (0, 6.2, 5.0), (0, 7.4, 3.2)], [0.55, 0.35, 0.03], "horn", sides=6)
    mouth = head.mesh("mouth")
    poly = [(2.4 * math.cos(a), 2.4 * math.sin(a)) for a in (2 * math.pi * k_ / 14 for k_ in range(14))]
    add_part(mouth, slab(poly, 0.3, "mouth", edge_role="shell", origin=(0, 2.3, 8.2), axes=((1, 0, 0), (0, 1, 0)),
                         normal=(0, 0, 1)), [(0, 2.3, 7.0)])
    head.decal("mouth", (16, 0, 32, 16), (0, 2.3, 8.35), (1, 0, 0), (0, 1, 0), 5.33)
    parts = [head.finish()]
    for i, (name, z0, z1, r) in enumerate((("seg_0", 3.6, 1.0, 2.2), ("seg_1", 1.1, -1.5, 1.9),
                                           ("seg_2", -1.4, -4.0, 1.6), ("seg_3", -3.9, -6.5, 1.3))):
        p = Part(k, name, piv[name], WORM_SW)
        m = p.mesh("segment")
        c = piv[name][1]
        path = [(0, c, z0), (0, c, (z0 + z1) / 2), (0, c, z1)]
        add_part(m, sweep(path, circle(10, math.pi / 10), [r * 0.88, r, r * 0.85], "shell", cap_role="shell"), path)
        shell_roles(m)
        parts.append(p.finish())
    tail = Part(k, "tail", piv["tail"], WORM_SW)
    t = tail.mesh("tail")
    tube(t, [(0, 1.2, -6.3), (0, 1.0, -8.6)], [0.55, 0.45], "tail", sides=6)
    for x in (-1.4, 1.4):
        tube(t, [(0, 1.0, -8.4), (x * 0.6, 0.95, -9.8), (x, 0.9, -11.2)], [0.4, 0.25, 0.04], "tail", sides=6)
    parts.append(tail.finish())
    return parts


# =============================================================================================
# Trimmau: mesh hair and skirt on the cube figure (128 px atlas, 2 px per unit)
# =============================================================================================

def trimmau_parts():
    import familiars as fam
    place = fam.trimmau_layout()
    reg = {role: (x, y, x + w, y + h) for (role, w, h), (x, y) in place.items() if role.endswith("_mesh")}
    sw = {r: ("material", rect, "upright") for r, rect in reg.items()}
    k = "trimmau"
    hair = Part(k, "hair", (0, 24, 0), sw)
    m = hair.mesh("hair")
    # the long back hair: a crescent shell around the back of the head, falling to the waist
    outer = [(math.cos(math.radians(a)), math.sin(math.radians(a))) for a in range(195, 346, 25)]
    inner = [(0.8 * x, 0.8 * y) for x, y in reversed(outer)]
    path = [(0, 32.8, -0.6), (0, 30.0, -1.4), (0, 26.0, -2.6), (0, 21.0, -3.6), (0, 16.0, -4.0), (0, 12.5, -4.0)]
    scales = [(4.7, 4.9), (4.9, 5.0), (5.0, 4.4), (4.6, 2.6), (4.2, 2.0), (3.6, 1.4)]
    add_part(m, sweep(path, outer + inner, scales, "hair_mesh", up=(0, 0, 1), cap_role="hair_mesh"), path)
    for x in (-1, 1):   # side locks falling before the shoulders
        tube(m, [(x * 3.9, 29.0, 2.2), (x * 4.3, 24.0, 2.6), (x * 4.0, 18.0, 2.4), (x * 3.5, 15.0, 2.0)],
             [0.95, 0.85, 0.7, 0.4], "hair_mesh", sides=6, cap_role="hair_mesh")
    skirt = Part(k, "skirt", (0, 12, 0), sw)
    s = skirt.mesh("skirt")
    lathe_part(s, [(7.0, 2.0), (6.8, 3.2), (6.2, 5.6), (5.4, 8.4), (4.7, 11.0), (4.3, 12.6)], 16, "skirt_mesh",
               center=(0, 0, 0), phase=math.pi / 16, scale_z=0.72, cap_role="hem_mesh")
    roles_by_normal(s, lambda n, r: "apron_mesh" if r == "skirt_mesh" and n[2] > 0.5 else r)
    lathe_part(s, [(7.25, 1.6), (7.3, 2.4)], 16, "hem_mesh", center=(0, 0, 0), phase=math.pi / 16, scale_z=0.74)
    return [hair.finish(), skirt.finish()]


# =============================================================================================
# Rigs and animations (GeckoLib, built in Blockbench). Pivots in entity space; rotations in degrees
# as Blockbench's GeckoLib format stores them.
# =============================================================================================

def bird_rig(parts):
    piv = {p.name: p.pivot for p in parts}
    return [("body", None, piv["body"]), ("head", "body", piv["head"]),
            ("wing_r", "body", piv["wing_r"]), ("wing_l", "body", piv["wing_l"])]


def bird_anims(beat=0.5, owl=False):
    fold, half = 70, beat / 2
    idle = {"wing_r": [(0, {"rotation": [0, 0, -fold]}), (2.0, {"rotation": [0, 0, -fold]})],
            "wing_l": [(0, {"rotation": [0, 0, fold]}), (2.0, {"rotation": [0, 0, fold]})],
            "body": [(0, {"position": [0, 0, 0]}), (1.0, {"position": [0, 0.25, 0]}), (2.0, {"position": [0, 0, 0]})]}
    if owl:      # the owl's slow head swivel
        idle["head"] = [(0, {"rotation": [0, 0, 0]}), (0.5, {"rotation": [0, 55, 0]}), (1.1, {"rotation": [0, 55, 0]}),
                        (1.5, {"rotation": [0, -35, 0]}), (2.0, {"rotation": [0, 0, 0]})]
    else:
        idle["head"] = [(0, {"rotation": [0, 0, 0]}), (0.6, {"rotation": [8, 15, 0]}), (1.2, {"rotation": [-4, -12, 0]}),
                        (2.0, {"rotation": [0, 0, 0]})]
    fly = {"wing_r": [(0, {"rotation": [0, 0, 40]}), (half, {"rotation": [0, 0, -35]}), (beat, {"rotation": [0, 0, 40]})],
           "wing_l": [(0, {"rotation": [0, 0, -40]}), (half, {"rotation": [0, 0, 35]}), (beat, {"rotation": [0, 0, -40]})],
           "body": [(0, {"position": [0, -0.3, 0], "rotation": [-8, 0, 0]}), (half, {"position": [0, 0.3, 0], "rotation": [-8, 0, 0]}),
                    (beat, {"position": [0, -0.3, 0], "rotation": [-8, 0, 0]})]}
    return {"idle": (2.0, idle), "fly": (beat, fly)}


def worm_anims():
    def wave(amp, length, phase_step):
        bones = {}
        for i, b in enumerate(("seg_0", "seg_1", "seg_2", "seg_3", "tail")):
            keys = []
            for j in range(5):
                t = length * j / 4
                keys.append((t, {"rotation": [0, round(amp * math.sin(2 * math.pi * j / 4 - i * phase_step), 2), 0]}))
            bones[b] = keys
        return bones
    idle = wave(8, 2.0, 0.9)
    idle["head"] = [(0, {"rotation": [0, 0, 0]}), (1.0, {"rotation": [-10, 0, 0]}), (2.0, {"rotation": [0, 0, 0]})]
    move = wave(22, 0.8, 1.1)
    return {"idle": (2.0, idle), "move": (0.8, move)}


TRIMMAU_BONES = [("torso", None, (0, 12, 0)), ("skirt", "torso", (0, 12, 0)), ("head", "torso", (0, 24, 0)),
                 ("hair", "head", (0, 24, 0)), ("arm_r", "torso", (5.5, 22, 0)), ("arm_l", "torso", (-5.5, 22, 0)),
                 ("leg_r", None, (2, 12, 0)), ("leg_l", None, (-2, 12, 0))]


def trimmau_anims():
    rest = 18   # hands folded before her, as in her portraits
    idle = {"arm_r": [(0, {"rotation": [rest, 0, -6]}), (3.0, {"rotation": [rest, 0, -6]})],
            "arm_l": [(0, {"rotation": [rest, 0, 6]}), (3.0, {"rotation": [rest, 0, 6]})],
            "head": [(0, {"rotation": [0, 0, 0]}), (1.5, {"rotation": [3, 0, -3]}), (3.0, {"rotation": [0, 0, 0]})],
            "hair": [(0, {"rotation": [0, 0, 0]}), (1.5, {"rotation": [-2, 0, 0]}), (3.0, {"rotation": [0, 0, 0]})],
            "skirt": [(0, {"rotation": [0, 0, 0]}), (1.5, {"rotation": [0, 3, 0]}), (3.0, {"rotation": [0, 0, 0]})]}
    a = 25
    walk = {"leg_r": [(0, {"rotation": [a, 0, 0]}), (0.5, {"rotation": [-a, 0, 0]}), (1.0, {"rotation": [a, 0, 0]})],
            "leg_l": [(0, {"rotation": [-a, 0, 0]}), (0.5, {"rotation": [a, 0, 0]}), (1.0, {"rotation": [-a, 0, 0]})],
            "arm_r": [(0, {"rotation": [-a * 0.7, 0, -4]}), (0.5, {"rotation": [a * 0.7, 0, -4]}), (1.0, {"rotation": [-a * 0.7, 0, -4]})],
            "arm_l": [(0, {"rotation": [a * 0.7, 0, 4]}), (0.5, {"rotation": [-a * 0.7, 0, 4]}), (1.0, {"rotation": [a * 0.7, 0, 4]})],
            "skirt": [(0, {"rotation": [0, 4, 0]}), (0.5, {"rotation": [0, -4, 0]}), (1.0, {"rotation": [0, 4, 0]})],
            "hair": [(0, {"rotation": [-4, 0, 0]}), (0.5, {"rotation": [-7, 0, 0]}), (1.0, {"rotation": [-4, 0, 0]})]}
    return {"idle": (3.0, idle), "walk": (1.0, walk)}


def bb_pivot(p):
    return [round(-p[0], 4), round(p[1], 4), round(-p[2], 4)]


def build_rig(bb, kind, bones, anims):
    """Builds the GeckoLib rig and keyframed animations in Blockbench and exports both."""
    def txt(r):
        return next((c["text"] for c in r["content"] if c.get("type") == "text"), "")
    bb.call("create_project", name=f"{kind}_rig", format="geckolib_model")
    bb.call("geckolib_set_project_settings", modid=NS, model_type="Entity", object_id=kind)
    for name, parent, pivot in bones:
        bb.call("add_group", name=name, origin=bb_pivot(pivot), parent=parent or "root")
    for anim, (length, keys) in anims.items():
        bones_arg = {b: [{"time": t, **v} for t, v in ks] for b, ks in keys.items()}
        bb.call("create_animation", name=anim, loop=True, animation_length=length, bones=bones_arg)
    geo = json.loads(json.loads(txt(bb.call("geckolib_export_model")))["content"])
    ani = json.loads(json.loads(txt(bb.call("geckolib_export_animations")))["content"])
    GEO.mkdir(parents=True, exist_ok=True)
    ANIM.mkdir(parents=True, exist_ok=True)
    (GEO / f"{kind}.geo.json").write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    (ANIM / f"{kind}.animation.json").write_text(json.dumps(ani, indent=2) + "\n", encoding="utf-8")
    print(f"  rig {kind}: {len(bones)} bones, animations {', '.join(ani['animations'])}")


# =============================================================================================

KINDS = {
    "amethyst_owl": (amethyst_owl, lambda p: bird_rig(p), lambda: bird_anims(0.5, owl=True)),
    "jade_bird": (jade_bird, lambda p: bird_rig(p), lambda: bird_anims(0.3)),
    "storch_ritter": (lambda: stork("storch_ritter", 1.0, False), lambda p: bird_rig(p), lambda: bird_anims(0.6)),
    "zahre": (lambda: stork("zahre", 0.85, True), lambda p: bird_rig(p), lambda: bird_anims(0.55)),
    "wire_eagle": (wire_eagle, lambda p: bird_rig(p), lambda: bird_anims(0.9)),
    "crest_worm": (crest_worm_parts, lambda p: WORM_BONES, worm_anims),
    "trimmau": (trimmau_parts, lambda p: TRIMMAU_BONES, trimmau_anims),
}


def all_part_names():
    """Every part model the familiar_model item selects (meshes plus Trimmau's cube parts)."""
    names = []
    for kind, (parts, rig, _) in KINDS.items():
        names += [f"{kind}_{name}" for name, _, _ in rig(parts())]
    return names


def run(kinds):
    bb = Blockbench()
    for kind in kinds or KINDS:
        parts_fn, rig_fn, anims_fn = KINDS[kind]
        print(f"{kind}:")
        parts = parts_fn()
        for p in parts:
            extra = {"render_type": "minecraft:cutout"} if p.cutout else None
            p.model.write(bb, "familiar", extra=extra)
        if kind == "trimmau":   # her cube head, bodice and limbs (familiars.py)
            build_trimmau_cubes(bb)
        build_rig(bb, kind, rig_fn(parts), anims_fn())
    write_selector()


def build_trimmau_cubes(bb):
    import familiars as fam
    from build_assets import write_json
    for m in fam.trimmau_models():
        model = m.build(bb)
        write_json(ASSETS / f"models/familiar/{m.name}.json", model)
        print(f"  familiar/{m.name}: {len(model['elements'])} cubes")


def write_selector():
    """items/familiar_model.json: one case per part model, by the custom model data string."""
    cases = []
    for name in all_part_names():
        if (ASSETS / f"models/familiar/{name}.json").exists():
            cases.append({"when": name, "model": {"type": "minecraft:model", "model": f"{NS}:familiar/{name}"}})
    (ASSETS / "items/familiar_model.json").write_text(json.dumps({"model": {
        "type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0, "cases": cases,
        "fallback": {"type": "minecraft:model", "model": f"{NS}:familiar/amethyst_owl_body"}}}, indent=2) + "\n", encoding="utf-8")
    print(f"familiar_model: {len(cases)} part models")


if __name__ == "__main__":
    run(sys.argv[1:])
