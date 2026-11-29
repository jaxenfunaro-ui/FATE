#!/usr/bin/env python3
"""Mesh assets for Fate: Magecraft, built in Blockbench's Generic Model format and shipped as OBJ.

Round, curved and organic shapes are real meshes rather than stacked cubes. Each model is a set of
meshes generated here from a few primitives:

- ``lathe``: a profile of (radius, y) points spun around the Y axis (gems, orbs, vases, bodies,
  skirts). Few segments give facets; many give a smooth surface.
- ``sweep``: a cross-section carried along a path with a scale per station (blades, wires, necks,
  bills, legs, the worm's body, curls of hair).
- ``slab``: a flat polygon given thickness (feather fans, wing membranes).

UVs follow blockbench-texturing's UV-scale guidance: every face is unwrapped flat at one density
(image pixels per model unit) for the whole model, and placed inside the material swatch its role
asks for, so a pattern reads at the same scale everywhere. ``MeshModel.build`` places the meshes,
sets every face's UVs and exports OBJ through Blockbench; ``write_obj`` then names the materials
after the model's texture slots and writes the MTL that NeoForge's OBJ loader reads
(``"loader": "neoforge:obj"``, ``"flip_v": true``). Model coordinates are the usual 0..16 of a Java
model; the exporter divides by 16 into block units.
"""
from __future__ import annotations

import base64
import json
import math
import re
import zlib
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).parent
ROOT = HERE.parents[1]
ASSETS = ROOT / "src/main/resources/assets/fatemagecraft"
NS = "fatemagecraft"

Vec = tuple[float, float, float]


# =============================================================================================
# Vector helpers
# =============================================================================================

def add(a, b): return (a[0] + b[0], a[1] + b[1], a[2] + b[2])
def sub(a, b): return (a[0] - b[0], a[1] - b[1], a[2] - b[2])
def mul(a, s): return (a[0] * s, a[1] * s, a[2] * s)
def dot(a, b): return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
def cross(a, b): return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
def length(a): return math.sqrt(dot(a, a))


def norm(a):
    n = length(a)
    return (a[0] / n, a[1] / n, a[2] / n) if n > 1e-9 else (0.0, 1.0, 0.0)


def face_normal(pts):
    n = (0.0, 0.0, 0.0)
    for i in range(len(pts)):  # Newell's method: robust for slightly non-planar quads
        a, b = pts[i], pts[(i + 1) % len(pts)]
        n = add(n, ((a[1] - b[1]) * (a[2] + b[2]), (a[2] - b[2]) * (a[0] + b[0]), (a[0] - b[0]) * (a[1] + b[1])))
    return norm(n)


def rot_y(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c)


# =============================================================================================
# Primitives. Each returns (vertices, faces, roles): faces are index lists (tri or quad) wound
# counter-clockwise seen from outside; roles name the material swatch per face.
# =============================================================================================

@dataclass
class Mesh:
    name: str
    vertices: list = field(default_factory=list)
    faces: list = field(default_factory=list)
    roles: list = field(default_factory=list)
    texture: str = "material"
    params: list = field(default_factory=list)   # per vertex (across 0..1 or None, along in units)

    def extend(self, verts, faces, roles, params=None):
        base = len(self.vertices)
        self.vertices += verts
        self.params += params or [(None, 0.0)] * len(verts)
        self.faces += [[i + base for i in f] for f in faces]
        self.roles += roles
        return self

    def transformed(self, fn):
        self.vertices = [fn(v) for v in self.vertices]
        return self

    def translate(self, d):
        return self.transformed(lambda v: add(v, d))


def lathe(profile, segments, role, center=(8.0, 0.0, 8.0), phase=0.0, scale_z=1.0, cap_role=None, roles_by_ring=None):
    """Profile [(radius, y), ...] from bottom to top spun around the vertical axis through center.
    A radius of 0 makes a point (apex). scale_z flattens the section into an ellipse."""
    verts, faces, roles, params = [], [], [], []
    rings = []
    along = 0.0
    for j, (r, y) in enumerate(profile):
        if j:
            along += math.dist(profile[j - 1], (r, y))
        if r <= 1e-6:
            verts.append((center[0], y + center[1], center[2]))
            params.append((None, along))
            rings.append([len(verts) - 1] * segments)
            continue
        ring = []
        for k in range(segments):
            a = phase + 2 * math.pi * k / segments
            verts.append((center[0] + r * math.cos(a), y + center[1], center[2] + r * math.sin(a) * scale_z))
            params.append((k / segments, along))
            ring.append(len(verts) - 1)
        rings.append(ring)
    for j in range(len(rings) - 1):
        lo, hi = rings[j], rings[j + 1]
        rr = roles_by_ring[j] if roles_by_ring else role
        for k in range(segments):
            k2 = (k + 1) % segments
            quad = [lo[k], hi[k], hi[k2], lo[k2]]
            uniq = []
            for q in quad:
                if q not in uniq: uniq.append(q)
            if len(uniq) >= 3:
                faces.append(uniq)
                roles.append(rr)
    # caps on open ends (non-apex)
    for idx, flip in ((0, True), (len(rings) - 1, False)):
        ring = rings[idx]
        if len(set(ring)) < segments or cap_role is None:
            continue
        cy = profile[idx][1] + center[1]
        verts.append((center[0], cy, center[2]))
        params.append((None, 0.0))
        c = len(verts) - 1
        for k in range(segments):
            k2 = (k + 1) % segments
            faces.append([c, ring[k2], ring[k]] if not flip else [c, ring[k], ring[k2]])
            roles.append(cap_role)
    return verts, faces, roles, params


def sweep(path, section, scales, role, up=(0, 1, 0), cap_role=None, twist=0.0, section_u=None):
    """Carries a closed 2D section [(x, y), ...] (counter-clockwise) along path points, scaled per
    station by scales[i] (a number or (sx, sy)). The section's x axis follows the frame's side
    vector, y its normal. Ends are capped with cap_role (None leaves them open)."""
    verts, faces, roles, params = [], [], [], []
    n = len(path)
    rings = []
    along = 0.0
    side = None
    for i, p in enumerate(path):
        if i:
            along += math.dist(path[i - 1], p)
        t = norm(sub(path[min(i + 1, n - 1)], path[max(i - 1, 0)]))
        if side is None:   # first frame from `up`
            side = cross(t, up)
            if length(side) < 1e-6:
                side = cross(t, (1, 0, 0))
        else:              # parallel transport: keep the previous side, minus its part along t
            side = sub(side, mul(t, dot(side, t)))
        side = norm(side)
        nrm = norm(cross(side, t))
        ax, ay = side, nrm
        ang = twist * i / max(1, n - 1)
        if ang:   # twist the section, not the transported frame
            c, s = math.cos(ang), math.sin(ang)
            ax, ay = add(mul(side, c), mul(nrm, s)), add(mul(nrm, c), mul(side, -s))
        sc = scales[i] if isinstance(scales[i], tuple) else (scales[i], scales[i])
        ring = []
        for k, (x, y) in enumerate(section):
            verts.append(add(p, add(mul(ax, x * sc[0]), mul(ay, y * sc[1]))))
            params.append((section_u[k] if section_u else k / len(section), along))
            ring.append(len(verts) - 1)
        rings.append(ring)
    m = len(section)
    for i in range(n - 1):
        for k in range(m):
            k2 = (k + 1) % m
            faces.append([rings[i][k], rings[i][k2], rings[i + 1][k2], rings[i + 1][k]])
            roles.append(role)
    if cap_role:
        for idx, rev in ((0, False), (n - 1, True)):
            ring = rings[idx]
            c = len(verts)
            verts.append(path[idx])
            params.append((None, 0.0))
            for k in range(m):
                k2 = (k + 1) % m
                faces.append([c, ring[k], ring[k2]] if rev else [c, ring[k2], ring[k]])
                roles.append(cap_role)
    return verts, faces, roles, params


def triangulate(poly):
    """Ear clipping for a simple counter-clockwise polygon: [(i, j, k), ...] index triangles."""
    idx = list(range(len(poly)))
    if sum(poly[i][0] * poly[(i + 1) % len(poly)][1] - poly[(i + 1) % len(poly)][0] * poly[i][1] for i in idx) < 0:
        idx.reverse()   # make it counter-clockwise
    def cross2(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
    def inside(p, a, b, c):
        return cross2(a, b, p) >= 0 and cross2(b, c, p) >= 0 and cross2(c, a, p) >= 0
    tris = []
    guard = 0
    while len(idx) > 3 and guard < 10000:
        guard += 1
        for n in range(len(idx)):
            i, j, k = idx[n - 1], idx[n], idx[(n + 1) % len(idx)]
            a, b, c = poly[i], poly[j], poly[k]
            if cross2(a, b, c) <= 1e-9:
                continue   # reflex corner
            if any(inside(poly[q], a, b, c) for q in idx if q not in (i, j, k)):
                continue
            tris.append((i, j, k))
            idx.pop(n)
            break
    tris.append(tuple(idx))
    return tris


def slab(poly, thickness, role, edge_role=None, origin=(0, 0, 0), axes=((1, 0, 0), (0, 0, 1)), normal=(0, 1, 0)):
    """A flat polygon [(a, b), ...] (counter-clockwise, any simple outline: notched feather
    edges are fine) in the plane spanned by axes, extruded by thickness along normal (centred)."""
    verts, faces, roles = [], [], []
    h = thickness / 2
    top, bot = [], []
    for (a, b) in poly:
        p = add(origin, add(mul(axes[0], a), mul(axes[1], b)))
        verts.append(add(p, mul(normal, h)))
        top.append(len(verts) - 1)
        verts.append(add(p, mul(normal, -h)))
        bot.append(len(verts) - 1)
    m = len(poly)
    for a, b, c in triangulate(poly):
        faces.append([top[a], top[c], top[b]])
        roles.append(role)
        faces.append([bot[a], bot[b], bot[c]])
        roles.append(role)
    for k in range(m):
        k2 = (k + 1) % m
        faces.append([top[k], top[k2], bot[k2], bot[k]])
        roles.append(edge_role or role)
    return verts, faces, roles


def orient_outward(mesh: Mesh, center=None):
    """Flips faces whose normal points toward the mesh centre (closed convex-ish shapes)."""
    if center is None:
        xs = [v[0] for v in mesh.vertices]; ys = [v[1] for v in mesh.vertices]; zs = [v[2] for v in mesh.vertices]
        center = ((min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2, (min(zs) + max(zs)) / 2)
    out = []
    for f in mesh.faces:
        pts = [mesh.vertices[i] for i in f]
        c = mul(add(add(pts[0], pts[1]), pts[2]), 1 / 3)
        out.append(f[::-1] if dot(face_normal(pts), sub(c, center)) < 0 else f)
    mesh.faces = out
    return mesh


# =============================================================================================
# UVs: flat unwrap per face at one density, placed inside its role's swatch
# =============================================================================================

def unwrap_upright(pts, density):
    """Face vertices -> 2D pixel coordinates with texture rows running down the model (v along -Y
    projected into the face), u to the right as seen from outside. Falls back to unwrap() on faces
    that look straight up or down."""
    n = face_normal(pts)
    up = sub((0.0, 1.0, 0.0), mul(n, n[1]))
    if length(up) < 0.3:
        return unwrap(pts, density)
    up = norm(up)
    right = norm(cross(up, n))
    coords = [(dot(p, right) * density, -dot(p, up) * density) for p in pts]
    mu, mv = min(c[0] for c in coords), min(c[1] for c in coords)
    return [(c[0] - mu, c[1] - mv) for c in coords]


def unwrap(pts, density):
    """Face vertices -> 2D pixel coordinates at density px/unit, u along the first edge."""
    n = face_normal(pts)
    u = norm(sub(pts[1], pts[0]))
    v = norm(cross(n, u))
    coords = [(dot(sub(p, pts[0]), u) * density, dot(sub(p, pts[0]), v) * density) for p in pts]
    mu, mv = min(c[0] for c in coords), min(c[1] for c in coords)
    return [(c[0] - mu, c[1] - mv) for c in coords]


@dataclass
class MeshModel:
    """Meshes plus their textures and swatches. swatches: role -> (texture key, (x0, y0, x1, y1)
    in image pixels). density: image pixels per model unit, the same on every face."""
    name: str
    textures: dict          # key -> (resource id, png path)
    swatches: dict
    density: float
    meshes: list = field(default_factory=list)

    def mesh(self, name, texture=None) -> Mesh:
        m = Mesh(name, texture=texture or next(iter(self.textures)))
        self.meshes.append(m)
        return m

    def face_uvs(self):
        """[(mesh, face index, [(u, v) px])] with each face fitted inside its swatch."""
        out = []
        for m in self.meshes:
            seed = zlib.crc32(m.name.encode())
            ys = [v[1] for v in m.vertices]
            ymin, ymax = min(ys), max(ys)
            for fi, (f, role) in enumerate(zip(m.faces, m.roles)):
                spec = self.swatches[role]
                tex, (x0, y0, x1, y1) = spec[0], spec[1]
                mode = spec[2] if len(spec) > 2 else "flat"
                if mode == "sphere":
                    # designed mapping: longitude across U, height down V (the swatch's rows run
                    # top to bottom of the sphere, as the painted gradient expects)
                    us = [m.params[i][0] for i in f]
                    known = [u for u in us if u is not None]
                    if known and max(known) - min(known) > 0.5:
                        us = [u + 1 if u is not None and u < 0.5 else u for u in us]
                    mid = sum(u for u in us if u is not None) / max(1, sum(u is not None for u in us))
                    us = [mid if u is None else u for u in us]   # poles take the face's middle longitude
                    out.append((m, fi, [(x0 + min(1.0, u) * (x1 - x0),
                                         y0 + (ymax - m.vertices[i][1]) / max(ymax - ymin, 1e-6) * (y1 - y0))
                                        for u, i in zip(us, f)]))
                    continue
                if mode == "across":
                    # designed mapping: the section's across-parameter spans the swatch width
                    # (edge, ridge, edge); along the path at the model density, wrapped
                    alongs = [m.params[i][1] for i in f]
                    a0 = min(alongs)
                    span = (max(alongs) - a0) * self.density
                    room = max(0.0, (y1 - y0) - span)
                    start = y0 + ((a0 * self.density) % room if room > 0 else 0)
                    out.append((m, fi, [(x0 + (m.params[i][0] if m.params[i][0] is not None else 0.5) * (x1 - x0),
                                         start + (m.params[i][1] - a0) * self.density) for i in f]))
                    continue
                if mode == "decal":
                    # designed mapping: a painted motif (eye, mouth) projected whole onto the
                    # feature: spec[3] = (centre, u axis, v axis, size in model units)
                    c0, ua, va, size = spec[3]
                    out.append((m, fi, [(x0 + (0.5 + dot(sub(m.vertices[i], c0), ua) / size) * (x1 - x0),
                                         y0 + (0.5 - dot(sub(m.vertices[i], c0), va) / size) * (y1 - y0)) for i in f]))
                    continue
                pts = [m.vertices[i] for i in f]
                flat = unwrap_upright(pts, self.density) if mode == "upright" else unwrap(pts, self.density)
                w = max(c[0] for c in flat); h = max(c[1] for c in flat)
                sw, sh = x1 - x0, y1 - y0
                if w > sw + 1e-6 or h > sh + 1e-6:
                    raise ValueError(f"{self.name}/{m.name} face {fi} ({w:.1f}x{h:.1f}px) does not fit swatch "
                                     f"'{role}' ({sw}x{sh}px) at {self.density} px/unit; lower the density")
                # vary the sampled spot inside the swatch so neighbouring faces do not repeat
                r = (seed * 2654435761 + fi * 40503) & 0xFFFFFFFF
                ox = x0 + (r % 997) / 997 * (sw - w)
                oy = y0 + ((r >> 10) % 991) / 991 * (sh - h)
                out.append((m, fi, [(ox + c[0], oy + c[1]) for c in flat]))
        return out

    # ---- Blockbench ---------------------------------------------------------------------------

    def build(self, bb, sizes):
        """Places every mesh in a Generic Model project, sets every face's UVs and exports OBJ.
        sizes: texture key -> bitmap width. Returns the OBJ text and {material: texture key}."""
        project = bb.call("create_project", name=self.name, format="free")
        uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
        tex_uuid = {}
        for key, (_, png) in self.textures.items():
            data = "data:image/png;base64," + base64.b64encode(Path(png).read_bytes()).decode()
            bb.call("create_texture", name=key, data=data)
        listing = json.loads(next(c["text"] for c in bb.call("list_textures")["content"] if c.get("type") == "text"))
        uv_size = {}
        for t in listing:
            tex_uuid[t["name"]] = t["uuid"]
            uv_size[t["name"]] = (t["uv_size"][0] / t["bitmap_size"][0], t["uv_size"][1] / t["bitmap_size"][1])
        placed = {}
        for m in self.meshes:
            r = bb.call("place_mesh", texture=m.texture, elements=[{
                "name": m.name, "position": [0, 0, 0], "vertices": [list(v) for v in m.vertices], "faces": m.faces}])
            placed[m.name] = json.loads(next(c["text"] for c in r["content"] if c.get("type") == "text"))["meshes"][0]
        for m, fi, uvs in self.face_uvs():
            info = placed[m.name]
            sx, sy = uv_size[m.texture]
            keys = [info["vertex_keys"][i] for i in m.faces[fi]]
            bb.call("set_mesh_uv", mesh_id=info["uuid"], face_key=info["face_keys"][fi],
                    uv_mapping={k: [u * sx, v * sy] for k, (u, v) in zip(keys, uvs)})
        exported = bb.call("export_model", codec_id="obj", max_content_length=2000000)
        meta = json.loads(next(c["text"] for c in exported["content"] if c.get("type") == "text"))
        try:
            (HERE / f"{self.name}.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
        except (KeyError, OSError) as e:
            print(f"  (could not save {self.name}.bbmodel: {e})")
        mats = {f"m_{uuid}": key for key, uuid in tex_uuid.items()}
        return meta["content"], mats

    def write(self, bb, folder: str, sizes=None, display=None, extra=None):
        """Builds, then writes models/<folder>/<name>.obj, .mtl and the .json that loads them."""
        obj, mats = self.build(bb, sizes or {})
        out = ASSETS / "models" / folder
        out.mkdir(parents=True, exist_ok=True)
        obj = re.sub(r"^mtllib .*$", f"mtllib {self.name}.mtl", obj, flags=re.M)
        for mat, key in mats.items():
            obj = obj.replace(f"usemtl {mat}", f"usemtl {key}")
        (out / f"{self.name}.obj").write_text(obj + "\n", encoding="utf-8")
        (out / f"{self.name}.mtl").write_text("".join(f"newmtl {k}\nmap_Kd #{k}\n\n" for k in self.textures), encoding="utf-8")
        model = {"loader": "neoforge:obj", "model": f"{NS}:models/{folder}/{self.name}.obj", "flip_v": True,
                 "automatic_culling": False,
                 "textures": {**{k: rid for k, (rid, _) in self.textures.items()}, "particle": next(iter(self.textures.values()))[0]}}
        if display:
            model["display"] = display
        if extra:
            model.update(extra)
        (out / f"{self.name}.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
        faces = sum(len(m.faces) for m in self.meshes)
        print(f"  {folder}/{self.name}: {len(self.meshes)} meshes, {faces} faces")
        return model
