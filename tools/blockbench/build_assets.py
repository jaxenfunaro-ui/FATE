#!/usr/bin/env python3
"""Builds every Fate: Magecraft asset in Blockbench and exports it into the mod.

Needs Blockbench running with its MCP plugin (http://localhost:3000/bb-mcp) and one Gradle build
done (vanilla base textures are read from the Minecraft jar it sets up).

    python tools/blockbench/build_assets.py            # everything
    python tools/blockbench/build_assets.py textures   # only textures
    python tools/blockbench/build_assets.py models     # only 3D models (+ item definitions)

Textures (designs in art.py) are painted pixel by pixel with Blockbench's own brush, exported,
and checked against the design. 3D models are built from cubes in Blockbench with per-face UVs
into each model's material atlas and exported with its Java block codec. Editable .bbmodel
sources are saved next to this script.
"""
from __future__ import annotations

import base64
import io
import json
import math
import sys
from collections import defaultdict
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402
from bb_client import Blockbench, export_png, vanilla_texture  # noqa: E402

HERE = Path(__file__).parent
ROOT = HERE.parents[1]
ASSETS = ROOT / "src/main/resources/assets/fatemagecraft"
NS = "fatemagecraft"


# =============================================================================================
# Painting
# =============================================================================================

def paint_canvas(bb: Blockbench, name: str, c: art.Canvas):
    bb.call("create_texture", name=name, width=c.w, height=c.h, fill_color=[0, 0, 0, 0])
    groups = defaultdict(list)
    for (x, y), (col, a) in c.px.items():
        groups[(col, a)].append({"x": x + 0.5, "y": y + 0.5})
    for (col, a), pts in groups.items():
        for i in range(0, len(pts), 512):
            bb.call("paint_with_brush", texture_id=name, coordinates=pts[i:i + 512], connect_strokes=False,
                    brush_settings={"color": col, "size": 1, "shape": "square", "opacity": a, "softness": 0,
                                    "blend_mode": "default"})


def verify(png: bytes, c: art.Canvas) -> int:
    im = Image.open(io.BytesIO(png)).convert("RGBA")
    if im.size != (c.w, c.h):
        return c.w * c.h
    bad = 0
    for y in range(c.h):
        for x in range(c.w):
            got = im.getpixel((x, y))
            want = c.px.get((x, y))
            if want is None:
                bad += got[3] != 0
            else:
                r, g, b = art.rgb(want[0])
                # Colour of nearly transparent pixels is stored premultiplied and drifts a little;
                # only alpha matters there.
                tol = 2 + 128 / want[1]  # premultiplied storage rounds harder as alpha falls
                colour_off = want[1] >= 32 and (abs(got[0] - r) > tol or abs(got[1] - g) > tol or abs(got[2] - b) > tol)
                bad += colour_off or abs(got[3] - want[1]) > 2
    return bad


def textures() -> dict[str, art.Canvas]:
    """resource path (under textures/) -> design."""
    stone = Image.open(io.BytesIO(vanilla_texture("stone")))
    deep = Image.open(io.BytesIO(vanilla_texture("deepslate")))
    planks = Image.open(io.BytesIO(vanilla_texture("dark_oak_planks")))
    log = Image.open(io.BytesIO(vanilla_texture("stripped_dark_oak_log")))
    t: dict[str, art.Canvas] = {}
    for g in art.GEMS:                                                 # 32x32 icons
        t[f"item/{g}"] = art.gem_icon(g)
        t[f"item/3d/gem_{g}"] = art.gem_material(g)                   # 64x64 model textures
    t["item/magic_crest"] = art.magic_crest()
    t["item/azoth_dagger"] = art.azoth_dagger()                       # 64x64 icons
    t["item/black_key"] = art.black_key()
    t["item/jeweled_sword_zelretch"] = art.zelretch()
    t["item/volumen_hydrargyrum"] = art.volumen()
    for k in ("azoth_dagger", "black_key", "jeweled_sword_zelretch", "volumen_hydrargyrum"):
        t[f"item/3d/{k}"] = art.code_material(k)
    t["item/3d/gandr_orb"] = art.gandr_material()
    for i, gem in enumerate(("ruby", "sapphire", "topaz")):           # 32x32 blocks
        t[f"block/{gem}_ore"] = art.ore(stone, gem, i)
        t[f"block/deepslate_{gem}_ore"] = art.ore(deep, gem, i)
    t["block/magecraft_table_top"] = art.table_top(planks)
    t["block/magecraft_table_side"] = art.table_side(log)
    t["block/magecraft_table_detail"] = art.table_detail()
    t["block/magecraft_table_jewel"] = art.gem_material("ruby")
    for i in range(4):                                                 # particles
        t[f"particle/prana_mote_{i}"] = art.prana_mote(i)
        t[f"particle/circuit_spark_{i}"] = art.circuit_spark(i)
        t[f"particle/gem_shard_{i}"] = art.gem_shard(i)
        t[f"particle/mercury_drop_{i}"] = art.mercury_drop(i)
        t[f"particle/curse_smoke_{i}"] = art.curse_smoke(i)
    for i in range(6):
        t[f"particle/aria_glyph_{i}"] = art.aria_glyph(i)
    t["vfx/magic_circle"] = art.magic_circle()                        # rendered VFX
    t["vfx/aria_ring"] = art.aria_ring()
    t["vfx/shockwave"] = art.shockwave()
    t["vfx/glow"] = art.glow()
    t["vfx/beam"] = art.beam()
    t["vfx/gandr_trail"] = art.gandr_trail()
    return t


def build_textures(bb: Blockbench) -> int:
    designs = textures()
    failures = 0
    # One Blockbench project per folder keeps each .bbmodel a manageable size.
    by_folder = defaultdict(dict)
    for path, c in designs.items():
        by_folder[path.split("/")[0] if not path.startswith("item/3d") else "item_3d"][path] = c
    for folder, group in by_folder.items():
        project = bb.call("create_project", name=f"textures_{folder}", format="java_block")
        uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
        for path, c in group.items():
            name = path.replace("/", "__")
            paint_canvas(bb, name, c)
            png = export_png(bb, name)
            bad = verify(png, c)
            out = ASSETS / "textures" / f"{path}.png"
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(png)
            failures += bad > 0
            print(f"  {path:42s} {c.w}x{c.h} {'ok' if not bad else f'{bad} px differ'}")
        (HERE / f"textures_{folder}.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    write_particle_definitions()
    return failures


def write_particle_definitions():
    frames = {"prana_mote": 4, "circuit_spark": 4, "gem_shard": 4, "mercury_drop": 4, "curse_smoke": 4, "aria_glyph": 6}
    out = ASSETS / "particles"
    out.mkdir(exist_ok=True)
    for name, n in frames.items():
        (out / f"{name}.json").write_text(json.dumps(
            {"textures": [f"{NS}:{name}_{i}" for i in range(n)]}, indent=2) + "\n", encoding="utf-8")


# =============================================================================================
# 3D models
# =============================================================================================

class Model:
    """Collects cubes with per-face material swatches, then builds them in Blockbench.

    swatches: name -> (u0, v0, u1, v1) in UV units (0..16) of the model's texture.
    Each face samples a sub-rectangle of its swatch sized to the face (1 UV unit per model unit,
    clamped to the swatch), so materials keep a consistent scale across differently sized faces.
    """

    def __init__(self, name, texture_id, swatches, texture_png: Path):
        self.name, self.texture_id, self.swatches, self.texture_png = name, texture_id, swatches, texture_png
        self.cubes = []

    def cube(self, name, frm, to, faces, rotation=None, origin=None):
        """faces: material name for all faces, or dict face -> material (missing faces use 'side')."""
        self.cubes.append((name, frm, to, faces, rotation, origin))
        return self

    def _uv(self, material, w, h, salt):
        u0, v0, u1, v1 = self.swatches[material]
        fw, fh = min(u1 - u0, max(0.25, w)), min(v1 - v0, max(0.25, h))
        # offset inside the swatch so neighbouring faces don't all sample the same corner
        ox = ((salt * 2.3) % max(0.001, (u1 - u0) - fw)) if (u1 - u0) > fw else 0
        oy = ((salt * 1.7) % max(0.001, (v1 - v0) - fh)) if (v1 - v0) > fh else 0
        return [round(u0 + ox, 3), round(v0 + oy, 3), round(u0 + ox + fw, 3), round(v0 + oy + fh, 3)]

    def build(self, bb: Blockbench):
        project = bb.call("create_project", name=self.name, format="java_block")
        uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
        data = "data:image/png;base64," + base64.b64encode(self.texture_png.read_bytes()).decode()
        bb.call("create_texture", name="material", data=data)
        for i, (name, frm, to, faces, rot, origin) in enumerate(self.cubes):
            dims = [abs(to[k] - frm[k]) for k in range(3)]
            size = {"north": (dims[0], dims[1]), "south": (dims[0], dims[1]), "east": (dims[2], dims[1]),
                    "west": (dims[2], dims[1]), "up": (dims[0], dims[2]), "down": (dims[0], dims[2])}
            face_list = []
            for f, (w, h) in size.items():
                mat = faces if isinstance(faces, str) else faces.get(f, faces.get("side"))
                if mat is None:
                    continue
                face_list.append({"face": f, "uv": self._uv(mat, w, h, i * 7 + len(face_list))})
            el = {"name": name, "from": list(frm), "to": list(to)}
            if rot is not None:
                el["rotation"] = list(rot)
                el["origin"] = list(origin)
            bb.call("place_cube", texture="material", elements=[el], faces=face_list)
        exported = bb.call("export_model", codec_id="java_block", max_content_length=400000)
        meta = json.loads(next(x["text"] for x in exported["content"] if x.get("type") == "text"))
        model = json.loads(meta["content"])
        (HERE / f"{self.name}.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
        for el in model["elements"]:
            el["faces"] = {f: v for f, v in el["faces"].items() if v.get("texture") != "#missing"}
        model["textures"] = {k: self.texture_id for k in model["textures"]}
        model["textures"]["particle"] = self.texture_id
        model.pop("credit", None)
        return model


Z45 = ([0, 0, -45], [8, 8, 8])  # held blades lie on the diagonal, like vanilla sword sprites

CODE_SWATCHES = {  # see art.code_material: 64x64 atlas, 4 px per UV unit
    "blade": (0, 0, 8, 8), "metal": (8, 0, 16, 4), "grip": (8, 4, 16, 8),
    "jewel": (0, 8, 4, 12), "accent": (4, 8, 8, 12), "dark": (8, 8, 12, 12), "glow": (12, 8, 16, 12),
}
GEM_SWATCHES = {"table": (0, 0, 8, 8), "light": (8, 0, 16, 8), "mid": (0, 8, 8, 16), "dark": (8, 8, 16, 16)}
GEM_FACES = {"up": "table", "north": "light", "west": "light", "south": "mid", "east": "mid", "down": "dark"}
TABLE_SWATCHES_SIDE = {"wood": (0, 4, 16, 16), "trim": (0, 0, 16, 3)}


def blade_segments(m: Model, y0, length, w0, w1, thick, n, mat="blade", x=8.0, z=8.0, rot=Z45, prefix="blade"):
    """A tapering blade along +Y from y0, as n stacked segments, plus a thin raised ridge."""
    for i in range(n):
        a, b = y0 + length * i / n, y0 + length * (i + 1) / n
        w = w0 + (w1 - w0) * (i + 0.5) / n
        m.cube(f"{prefix}_{i}", [x - w / 2, a, z - thick / 2], [x + w / 2, b, z + thick / 2], mat, *rot)
    m.cube(f"{prefix}_ridge", [x - 0.15, y0, z - thick / 2 - 0.1], [x + 0.15, y0 + length * 0.92, z + thick / 2 + 0.1], "glow", *rot)


def azoth_dagger() -> Model:
    m = Model("azoth_dagger_3d", f"{NS}:item/3d/azoth_dagger", CODE_SWATCHES, ASSETS / "textures/item/3d/azoth_dagger.png")
    # pommel ruby (two crossed cubes = octagonal gem), grip with wrap rings, guard, blade
    m.cube("pommel", [7.1, -1.6, 7.1], [8.9, 0.2, 8.9], "jewel", *Z45)
    m.cube("pommel_cap", [7.4, 0.2, 7.4], [8.6, 0.7, 8.6], "metal", *Z45)
    m.cube("grip", [7.35, 0.7, 7.35], [8.65, 5.2, 8.65], "grip", *Z45)
    for i, y in enumerate((1.3, 2.6, 3.9)):
        m.cube(f"wrap_{i}", [7.25, y, 7.25], [8.75, y + 0.35, 8.75], "dark", *Z45)
    m.cube("guard", [4.6, 5.2, 7.2], [11.4, 6.3, 8.8], "metal", *Z45)
    m.cube("guard_tip_l", [4.0, 5.0, 7.4], [4.8, 6.5, 8.6], "accent", *Z45)
    m.cube("guard_tip_r", [11.2, 5.0, 7.4], [12.0, 6.5, 8.6], "accent", *Z45)
    m.cube("guard_gem", [7.5, 5.0, 6.9], [8.5, 6.5, 9.1], "jewel", *Z45)
    m.cube("ricasso", [7.2, 6.3, 7.7], [8.8, 7.3, 8.3], "metal", *Z45)
    blade_segments(m, 7.3, 15.5, 1.9, 0.5, 0.5, 8)
    m.cube("tip", [7.75, 22.6, 7.8], [8.25, 23.6, 8.2], "glow", *Z45)
    return m


def black_key() -> Model:
    m = Model("black_key_3d", f"{NS}:item/3d/black_key", CODE_SWATCHES, ASSETS / "textures/item/3d/black_key.png")
    m.cube("pommel", [7.3, -1.2, 7.3], [8.7, 0.0, 8.7], "metal", *Z45)
    m.cube("hilt", [7.4, 0.0, 7.4], [8.6, 4.6, 8.6], "grip", *Z45)
    m.cube("guard", [5.6, 4.6, 7.5], [10.4, 5.4, 8.5], "metal", *Z45)
    m.cube("guard_cross", [7.5, 4.2, 5.6], [8.5, 5.8, 10.4], "accent", *Z45)
    blade_segments(m, 5.4, 24, 0.9, 0.35, 0.3, 6)
    m.cube("tip", [7.85, 29.2, 7.9], [8.15, 30.2, 8.1], "blade", *Z45)
    return m


def zelretch() -> Model:
    m = Model("jeweled_sword_zelretch_3d", f"{NS}:item/3d/jeweled_sword_zelretch", CODE_SWATCHES,
              ASSETS / "textures/item/3d/jeweled_sword_zelretch.png")
    m.cube("pommel", [7.0, -1.8, 7.0], [9.0, 0.2, 9.0], "jewel", *Z45)
    m.cube("grip", [7.35, 0.2, 7.35], [8.65, 4.6, 8.65], "grip", *Z45)
    for i, y in enumerate((1.0, 2.4, 3.8)):
        m.cube(f"band_{i}", [7.2, y, 7.2], [8.8, y + 0.4, 8.8], "metal", *Z45)
    # ornate guard: wings sweeping up, three jewels
    m.cube("guard", [4.4, 4.6, 7.2], [11.6, 5.8, 8.8], "metal", *Z45)
    m.cube("wing_l", [3.6, 5.2, 7.4], [4.8, 7.4, 8.6], "metal", *Z45)
    m.cube("wing_r", [11.2, 5.2, 7.4], [12.4, 7.4, 8.6], "metal", *Z45)
    for i, x in enumerate((5.4, 7.5, 9.6)):
        m.cube(f"guard_jewel_{i}", [x, 4.9, 6.9], [x + 1.0, 5.9, 9.1], "accent" if i != 1 else "jewel", *Z45)
    # crystal blade: a faceted spine with jagged shards on both edges
    blade_segments(m, 5.8, 15, 2.6, 0.8, 0.9, 6)
    shard_specs = [(7.5, -1, 2.0), (9.5, 1, 1.8), (11.5, -1, 1.6), (13.5, 1, 1.5), (15.5, -1, 1.3), (17.5, 1, 1.1)]
    for i, (y, side, s) in enumerate(shard_specs):
        x = 8 + side * 1.2
        m.cube(f"shard_{i}", [x - s / 2, y, 7.6], [x + s / 2, y + s * 1.3, 8.4], "blade" if i % 2 else "glow", *Z45)
    m.cube("tip", [7.6, 20.8, 7.7], [8.4, 22.4, 8.3], "glow", *Z45)
    return m


def volumen() -> Model:
    m = Model("volumen_hydrargyrum_3d", f"{NS}:item/3d/volumen_hydrargyrum", CODE_SWATCHES,
              ASSETS / "textures/item/3d/volumen_hydrargyrum.png")
    # sphere of radius 4.5 around (8, 7, 8): stacked discs, each an axis-aligned + a 45-degree cube
    cy, R, layers = 7.0, 4.5, 9
    for i in range(layers):
        y0 = cy - R + 2 * R * i / layers
        y1 = cy - R + 2 * R * (i + 1) / layers
        ym = (y0 + y1) / 2 - cy
        r = math.sqrt(max(0.2, R * R - ym * ym))
        half = r * 0.92
        m.cube(f"disc_{i}", [8 - half, y0, 8 - half], [8 + half, y1, 8 + half], "blade")
        h45 = r * 0.92
        m.cube(f"disc45_{i}", [8 - h45, y0, 8 - h45], [8 + h45, y1, 8 + h45], "blade", [0, 45, 0], [8, cy, 8])
    # whip tendrils rising and curling off the upper right, thinning, and a falling droplet
    path = [(10.5, 10.5, 8.0), (11.6, 12.0, 8.4), (12.4, 13.6, 8.8), (12.8, 15.2, 9.0), (12.6, 16.6, 9.2), (11.9, 17.6, 9.3)]
    for i, (x, y, z) in enumerate(path):
        s = 1.4 - i * 0.17
        m.cube(f"tendril_a_{i}", [x - s / 2, y - s / 2, z - s / 2], [x + s / 2, y + s / 2, z + s / 2], "grip")
    path2 = [(5.2, 10.2, 7.0), (4.2, 11.6, 6.6), (3.6, 13.0, 6.4), (3.6, 14.2, 6.6)]
    for i, (x, y, z) in enumerate(path2):
        s = 1.1 - i * 0.18
        m.cube(f"tendril_b_{i}", [x - s / 2, y - s / 2, z - s / 2], [x + s / 2, y + s / 2, z + s / 2], "grip")
    m.cube("droplet", [12.4, 1.0, 9.2], [13.4, 2.0, 10.2], "jewel")
    m.cube("highlight", [5.6, 9.2, 4.0], [7.4, 10.2, 4.6], "glow")
    return m


def gandr_orb() -> Model:
    m = Model("gandr_orb_3d", f"{NS}:item/3d/gandr_orb", {"all": (0, 0, 16, 16)}, ASSETS / "textures/item/3d/gandr_orb.png")
    cy, R, layers = 8.0, 4.0, 8
    for i in range(layers):
        y0 = cy - R + 2 * R * i / layers
        y1 = cy - R + 2 * R * (i + 1) / layers
        ym = (y0 + y1) / 2 - cy
        r = math.sqrt(max(0.2, R * R - ym * ym)) * 0.92
        m.cube(f"disc_{i}", [8 - r, y0, 8 - r], [8 + r, y1, 8 + r], "all")
        m.cube(f"disc45_{i}", [8 - r, y0, 8 - r], [8 + r, y1, 8 + r], "all", [0, 45, 0], [8, cy, 8])
    # curse thorns
    for i, (dx, dy, dz) in enumerate([(1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, 1, 0), (0, -1, 0)]):
        x, y, z = 8 + dx * 4.6, cy + dy * 4.6, 8 + dz * 4.6
        s = 1.0
        m.cube(f"thorn_{i}", [x - s / 2, y - s / 2, z - s / 2], [x + s / 2, y + s / 2, z + s / 2], "all", [0, 0, 45], [x, y, z])
    return m


def gem_model(cut: str) -> Model:
    """3D stones for the four cuts. Texture is a variable (#gem) so seven gems share four models."""
    m = Model(f"gem_{cut}_3d", "#gem", GEM_SWATCHES, ASSETS / "textures/item/3d/gem_ruby.png")
    oct_ = lambda name, x0, y0, z0, x1, y1, z1: (
        m.cube(name, [x0, y0, z0], [x1, y1, z1], GEM_FACES),
        m.cube(name + "_45", [x0, y0, z0], [x1, y1, z1], GEM_FACES, [0, 45, 0], [8, (y0 + y1) / 2, 8]))
    if cut == "brilliant":   # crown above a wide girdle, pavilion tapering to a point
        crown = [(3.4, 8.0, 8.8), (2.8, 8.8, 9.6), (2.0, 9.6, 10.2)]
        for i, (h, a, b) in enumerate([(4.4, 7.0, 7.8)] + crown):
            oct_(f"crown_{i}", 8 - h, a, 8 - h, 8 + h, b, 8 + h)
        for i in range(6):
            h = 4.2 * (1 - (i + 1) / 7)
            oct_(f"pavilion_{i}", 8 - h, 7.0 - (i + 1) * 0.85, 8 - h, 8 + h, 7.0 - i * 0.85, 8 + h)
    elif cut == "cushion":   # flatter, rounder top-view stone
        for i, (rx, rz, a, b) in enumerate([(4.6, 3.8, 5.2, 6.4), (4.2, 3.5, 6.4, 7.6), (3.2, 2.6, 7.6, 8.4), (2.0, 1.6, 8.4, 8.9),
                                            (3.8, 3.1, 4.4, 5.2), (2.6, 2.1, 3.8, 4.4)]):
            m.cube(f"layer_{i}", [8 - rx, a, 8 - rz], [8 + rx, b, 8 + rz], GEM_FACES)
            m.cube(f"layer45_{i}", [8 - rx * 0.86, a, 8 - rz * 0.86], [8 + rx * 0.86, b, 8 + rz * 0.86], GEM_FACES, [0, 45, 0], [8, (a + b) / 2, 8])
    elif cut == "pear":      # a rounded body drawing to a point
        for i, (cz, r) in enumerate([(9.6, 3.2), (8.0, 3.0), (6.6, 2.4), (5.4, 1.6), (4.5, 0.9)]):
            m.cube(f"body_{i}", [8 - r, 5.4, cz - r * 0.8], [8 + r, 8.0, cz + r * 0.8], GEM_FACES)
            m.cube(f"top_{i}", [8 - r * 0.7, 8.0, cz - r * 0.55], [8 + r * 0.7, 8.8, cz + r * 0.55], GEM_FACES)
        m.cube("base", [6.0, 4.6, 7.0], [10.0, 5.4, 11.0], GEM_FACES)
    else:                    # step cut: stacked chamfered rectangles
        for i, (rx, rz, a, b) in enumerate([(4.8, 3.4, 5.0, 6.2), (4.4, 3.0, 6.2, 7.2), (3.6, 2.3, 7.2, 8.0), (2.6, 1.5, 8.0, 8.6),
                                            (4.0, 2.7, 4.2, 5.0), (3.0, 1.9, 3.6, 4.2)]):
            m.cube(f"step_{i}", [8 - rx, a, 8 - rz], [8 + rx, b, 8 + rz], GEM_FACES)
            c = min(rx, rz) * 0.5
            for j, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
                x, z = 8 + sx * (rx - c * 0.35), 8 + sz * (rz - c * 0.35)
                m.cube(f"chamfer_{i}_{j}", [x - c * 0.5, a, z - c * 0.5], [x + c * 0.5, b, z + c * 0.5], GEM_FACES, [0, 45, 0], [x, (a + b) / 2, z])
    return m


GEM_CUT = {"cut_quartz": "brilliant", "cut_diamond": "brilliant", "cut_amethyst": "pear", "cut_emerald": "step",
           "ruby": "cushion", "sapphire": "cushion", "topaz": "cushion"}


def magecraft_table() -> Model:
    side = f"{NS}:block/magecraft_table_side"
    m = Model("magecraft_table", side, {"wood": (0, 6, 16, 16), "trim": (0, 0, 16, 3), "top": (0, 0, 16, 16),
                                        "book": (0, 0, 8, 8), "pages": (8, 0, 16, 8), "wax": (0, 8, 8, 16),
                                        "flame": (8, 8, 16, 16), "jewel": (0, 0, 8, 8)},
              ASSETS / "textures/block/magecraft_table_side.png")
    m.multi = True  # several textures; see build_table
    return m


def build_table(bb: Blockbench) -> dict:
    """The table uses four textures, so it is built here rather than through Model.build."""
    project = bb.call("create_project", name="magecraft_table", format="java_block")
    uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
    texs = {"top": "magecraft_table_top", "side": "magecraft_table_side", "detail": "magecraft_table_detail", "jewel": "magecraft_table_jewel"}
    for key, name in texs.items():
        data = "data:image/png;base64," + base64.b64encode((ASSETS / f"textures/block/{name}.png").read_bytes()).decode()
        bb.call("create_texture", name=name, data=data)

    def cube(name, frm, to, tex, faces, rot=None, origin=None):
        el = {"name": name, "from": frm, "to": to}
        if rot: el["rotation"], el["origin"] = rot, origin
        bb.call("place_cube", texture=texs[tex], elements=[el], faces=faces)

    def all_faces(uv):
        return [{"face": f, "uv": uv} for f in ("north", "south", "east", "west", "up", "down")]

    def sides(uv, up=None, down=None):
        f = [{"face": s, "uv": uv} for s in ("north", "south", "east", "west")]
        if up: f.append({"face": "up", "uv": up})
        if down: f.append({"face": "down", "uv": down})
        return f

    # desk top with a trimmed, overhanging edge
    cube("top", [0, 13, 0], [16, 15, 16], "top", [{"face": "up", "uv": [0, 0, 16, 16]}, {"face": "down", "uv": [0, 0, 16, 16]}])
    bb.call("set_cube_uv", id="top", faces={f: {"uv": [0, 0, 16, 2], "texture": texs["side"]} for f in ("north", "south", "east", "west")})
    cube("apron", [1, 11.5, 1], [15, 13, 15], "side", sides([0, 2, 16, 3.5], down=[1, 6, 15, 16]))
    # turned legs: foot, shaft, collar
    for i, (x, z) in enumerate([(1.5, 1.5), (12.5, 1.5), (1.5, 12.5), (12.5, 12.5)]):
        cube(f"foot_{i}", [x - 0.3, 0, z - 0.3], [x + 2.3, 1.2, z + 2.3], "side", sides([2, 10, 4.6, 11.2], up=[2, 10, 4.6, 12.6]))
        cube(f"leg_{i}", [x, 1.2, z], [x + 2, 10.6, z + 2], "side", sides([4, 6, 6, 15.4]))
        cube(f"collar_{i}", [x - 0.2, 10.6, z - 0.2], [x + 2.2, 11.5, z + 2.2], "side", sides([0, 2, 2.4, 2.9]))
    # stretchers and a lower shelf
    cube("stretcher_n", [3.5, 3.0, 2.0], [12.5, 3.8, 3.0], "side", sides([3, 7, 12, 7.8], up=[3, 7, 12, 8], down=[3, 7, 12, 8]))
    cube("stretcher_s", [3.5, 3.0, 13.0], [12.5, 3.8, 14.0], "side", sides([3, 7, 12, 7.8], up=[3, 7, 12, 8], down=[3, 7, 12, 8]))
    cube("shelf", [3.0, 3.8, 3.0], [13.0, 4.4, 13.0], "side", sides([3, 8, 13, 8.6], up=[3, 6, 13, 16], down=[3, 6, 13, 16]))
    # drawer front under the top, with a gold pull
    cube("drawer", [4.0, 11.6, 0.6], [12.0, 12.9, 1.0], "side", sides([4, 9, 12, 10.3]))
    cube("drawer_pull", [7.4, 12.0, 0.2], [8.6, 12.5, 0.6], "side", sides([0, 1, 1.2, 1.5], up=[0, 1, 1.2, 1.4], down=[0, 1, 1.2, 1.4]))
    # props: open grimoire, candle, ruby on a gold stand
    cube("book_cover", [8.6, 15.0, 2.6], [14.4, 15.4, 8.4], "detail", all_faces([0, 0, 8, 8]), [0, -22.5, 0], [11.5, 15, 5.5])
    cube("book_pages_l", [8.9, 15.4, 2.9], [11.4, 15.9, 8.1], "detail", all_faces([8, 0, 16, 8]), [0, -22.5, 0], [11.5, 15, 5.5])
    cube("book_pages_r", [11.6, 15.4, 2.9], [14.1, 15.9, 8.1], "detail", all_faces([8, 0, 16, 8]), [0, -22.5, 0], [11.5, 15, 5.5])
    cube("candle", [12.2, 15.0, 11.2], [13.8, 17.8, 12.8], "detail", sides([0, 8, 4, 16], up=[0, 8, 3, 11]))
    cube("flame", [12.7, 17.8, 11.7], [13.3, 18.9, 12.3], "detail", all_faces([8, 8, 16, 16]))
    cube("stand_base", [2.0, 15.0, 10.5], [5.6, 15.5, 14.1], "side", sides([0, 1, 3.6, 1.5], up=[0, 1, 3.6, 2.8]))
    cube("stand_post", [3.4, 15.5, 11.9], [4.2, 16.4, 12.7], "side", sides([0, 2, 0.8, 2.9]))
    cube("jewel", [2.9, 16.4, 11.4], [4.7, 18.2, 13.2], "jewel", all_faces([0, 0, 8, 8]), [0, 45, 0], [3.8, 17.3, 12.3])
    cube("jewel_top", [3.3, 18.2, 11.8], [4.3, 18.7, 12.8], "jewel", all_faces([0, 0, 4, 4]), [0, 45, 0], [3.8, 18.4, 12.3])

    exported = bb.call("export_model", codec_id="java_block", max_content_length=400000)
    meta = json.loads(next(x["text"] for x in exported["content"] if x.get("type") == "text"))
    model = json.loads(meta["content"])
    ids = {name: f"{NS}:block/{name}" for name in texs.values()}
    model["textures"] = {k: next((rid for n, rid in ids.items() if v.endswith(n)), v) for k, v in model["textures"].items()}
    model["textures"]["particle"] = ids["magecraft_table_side"]
    model.pop("credit", None)
    # Faces left untextured on purpose (hidden inside other parts) export as "#missing": drop them.
    for el in model["elements"]:
        el["faces"] = {f: v for f, v in el["faces"].items() if v.get("texture") != "#missing"}
    model = {"parent": "minecraft:block/block", **model}
    (HERE / "magecraft_table.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    return model


# ---- display transforms --------------------------------------------------------------------

BLADE_PARENT = "minecraft:item/handheld"  # 3D blades are authored on the sprite diagonal
# Vanilla handheld transforms, scaled down: the 3D blades are longer and thicker than a sprite.
BLADE_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [0.62, 0.62, 0.62]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [0.62, 0.62, 0.62]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 2.6, 1.13], "scale": [0.48, 0.48, 0.48]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 2.6, 1.13], "scale": [0.48, 0.48, 0.48]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.38, 0.38, 0.38]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [0.8, 0.8, 0.8]},
}

ORB_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, -25, 0], "translation": [1.5, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, -25, 0], "translation": [1.5, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 10, 0], "scale": [0.8, 0.8, 0.8]},
    "gui": {"rotation": [25, 45, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
}
GEM_DISPLAY = {k: {"rotation": v["rotation"], "translation": v["translation"], "scale": [s * 0.8 for s in v["scale"]]}
               for k, v in ORB_DISPLAY.items()}


def write_json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def item_definition(name: str, flat: str, model3d: str):
    """Flat icon in inventories (gui), the 3D model everywhere else (hands, ground, frames)."""
    write_json(ASSETS / f"items/{name}.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": ["gui"], "model": {"type": "minecraft:model", "model": flat}}],
        "fallback": {"type": "minecraft:model", "model": model3d}}})


def build_models(bb: Blockbench):
    for builder, name in ((azoth_dagger, "azoth_dagger"), (black_key, "black_key"),
                          (zelretch, "jeweled_sword_zelretch")):
        model = builder().build(bb)
        model = {"parent": BLADE_PARENT, **model, "display": BLADE_DISPLAY}
        write_json(ASSETS / f"models/item/{name}_3d.json", model)
        item_definition(name, f"{NS}:item/{name}", f"{NS}:item/{name}_3d")
        print(f"  {name}_3d: {len(model['elements'])} cubes")
    model = volumen().build(bb)
    model["display"] = ORB_DISPLAY
    write_json(ASSETS / "models/item/volumen_hydrargyrum_3d.json", model)
    item_definition("volumen_hydrargyrum", f"{NS}:item/volumen_hydrargyrum", f"{NS}:item/volumen_hydrargyrum_3d")
    print(f"  volumen_hydrargyrum_3d: {len(model['elements'])} cubes")
    model = gandr_orb().build(bb)
    model["display"] = ORB_DISPLAY
    write_json(ASSETS / "models/item/gandr_orb.json", model)  # the bolt is only ever seen in 3D
    write_json(ASSETS / "items/gandr_orb.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/gandr_orb"}})
    print(f"  gandr_orb: {len(model['elements'])} cubes")
    for cut in ("brilliant", "cushion", "pear", "step"):
        model = gem_model(cut).build(bb)
        model["textures"] = {k: "#gem" for k in model["textures"]}
        model["display"] = GEM_DISPLAY
        write_json(ASSETS / f"models/item/gem_{cut}_3d.json", model)
        print(f"  gem_{cut}_3d: {len(model['elements'])} cubes")
    for gem, cut in GEM_CUT.items():
        write_json(ASSETS / f"models/item/{gem}_3d.json", {
            "parent": f"{NS}:item/gem_{cut}_3d",
            "textures": {"gem": f"{NS}:item/3d/gem_{gem}", "particle": f"{NS}:item/3d/gem_{gem}"}})
        item_definition(gem, f"{NS}:item/{gem}", f"{NS}:item/{gem}_3d")
    model = build_table(bb)
    write_json(ASSETS / "models/block/magecraft_table.json", model)
    print(f"  magecraft_table: {len(model['elements'])} cubes")


def main(argv):
    bb = Blockbench()
    what = argv[0] if argv else "all"
    failures = 0
    if what in ("all", "textures"):
        print("textures:")
        failures += build_textures(bb)
    if what in ("all", "models"):
        print("models:")
        build_models(bb)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
