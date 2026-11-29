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
    t["item/grimoire_blank"] = art.grimoire(False)                    # 32x32 tomes
    t["item/grimoire_written"] = art.grimoire(True)
    t["mob_effect/shadow_pinned"] = art.effect_shadow_pinned()        # 18x18 effect icons
    t["mob_effect/crest_rejection"] = art.effect_crest_rejection()
    t["mob_effect/severed"] = art.effect_severed()
    t["mob_effect/taboo"] = art.effect_taboo()
    t["item/azoth_dagger"] = art.azoth_dagger()                       # 64x64 icons
    t["item/black_key"] = art.black_key()
    t["item/jeweled_sword_zelretch"] = art.zelretch()
    t["item/volumen_hydrargyrum"] = art.volumen()
    for k in ("azoth_dagger", "black_key", "jeweled_sword_zelretch", "volumen_hydrargyrum"):
        t[f"item/3d/{k}"] = art.code_material(k)
    t["item/3d/gandr_orb"] = art.gandr_material()
    for i, gem in enumerate(("ruby", "sapphire", "topaz", "jade")):           # 32x32 blocks
        t[f"block/{gem}_ore"] = art.ore(stone, gem, i)
        t[f"block/deepslate_{gem}_ore"] = art.ore(deep, gem, i)
    t["block/magecraft_table_top"] = art.table_top(planks)
    t["block/magecraft_table_side"] = art.table_side(log)
    t["block/magecraft_table_detail"] = art.table_detail()
    t["block/magecraft_table_jewel"] = art.gem_material("ruby")
    t["block/bounded_field_stone"] = art.field_stone(Image.open(io.BytesIO(vanilla_texture("chiseled_stone_bricks"))),
                                                     Image.open(io.BytesIO(vanilla_texture("stone_bricks"))))
    for mode in art.FIELD_GEMS:                                        # 16x16 gem per field mode
        t[f"block/field_gem_{mode}"] = art.field_gem(mode)
    slate = Image.open(io.BytesIO(vanilla_texture("polished_deepslate")))
    t["block/workshop_core_top"] = art.workshop_top(slate)
    t["block/workshop_core_side"] = art.workshop_side(slate)
    t["block/workshop_crystal"] = art.workshop_crystal()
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


def build_textures(bb: Blockbench, only: list[str] | None = None) -> int:
    designs = textures()
    if only:
        designs = {k: v for k, v in designs.items() if any(k.startswith(o) for o in only)}
    failures = 0
    # One Blockbench project per folder keeps each .bbmodel a manageable size.
    by_folder = defaultdict(dict)
    for path, c in designs.items():
        by_folder[path.split("/")[0] if not path.startswith("item/3d") else "item_3d"][path] = c
    tag = "" if not only else "_" + "_".join(o.replace("/", "-") for o in only)  # partial builds keep full projects intact
    for folder, group in by_folder.items():
        project = bb.call("create_project", name=f"textures_{folder}{tag}", format="java_block")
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
        (HERE / f"textures_{folder}{tag}.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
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
    """Collects cubes with per-face material mapping, then builds them in Blockbench.

    swatches: material -> (u0, v0, u1, v1) in UV units (0..16), or (texture_key, rect) for
    multi-texture models. By default each face samples a sub-rectangle sized to the face
    (1 UV unit per model unit, clamped to the swatch, always from the swatch origin so neighbouring
    parts line up). A cube may pass `uv` = {face: [u0, v0, u1, v1]} to map faces explicitly; the
    blade and sphere helpers below use that for gradients that must run continuously across parts.
    """

    def __init__(self, name, texture_id, swatches, texture_png: Path, textures=None):
        self.name, self.texture_id, self.swatches, self.texture_png = name, texture_id, swatches, texture_png
        self.textures = textures  # {key: (resource id, png path)} for multi-texture models
        self.cubes = []

    def cube(self, name, frm, to, faces, rotation=None, origin=None, uv=None):
        self.cubes.append((name, frm, to, faces, rotation, origin, uv or {}))
        return self

    def _rect(self, material):
        sw = self.swatches[material]
        return (sw[0], sw[1]) if isinstance(sw[0], str) else ("material", sw)

    def _uv(self, material, w, h):
        _, (u0, v0, u1, v1) = self._rect(material)
        return [u0, v0, round(u0 + min(u1 - u0, max(0.25, w)), 3), round(v0 + min(v1 - v0, max(0.25, h)), 3)]

    def build(self, bb: Blockbench):
        project = bb.call("create_project", name=self.name, format="java_block")
        uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
        tex_files = self.textures or {"material": (self.texture_id, self.texture_png)}
        for key, (_, png) in tex_files.items():
            data = "data:image/png;base64," + base64.b64encode(Path(png).read_bytes()).decode()
            bb.call("create_texture", name=key, data=data)
        for name, frm, to, faces, rot, origin, uv in self.cubes:
            dims = [abs(to[k] - frm[k]) for k in range(3)]
            size = {"north": (dims[0], dims[1]), "south": (dims[0], dims[1]), "east": (dims[2], dims[1]),
                    "west": (dims[2], dims[1]), "up": (dims[0], dims[2]), "down": (dims[0], dims[2])}
            per_tex = defaultdict(list)
            for f, (w, h) in size.items():
                # a face mapped to None is dropped on purpose (hidden inside another part)
                mat = faces if isinstance(faces, str) else (faces[f] if f in faces else faces.get("side"))
                if mat is None:
                    continue
                tex, _ = self._rect(mat)
                per_tex[tex].append({"face": f, "uv": uv.get(f) or self._uv(mat, w, h)})
            el = {"name": name, "from": list(frm), "to": list(to)}
            if rot is not None:
                el["rotation"], el["origin"] = list(rot), list(origin)
            first, *rest = per_tex.items()
            bb.call("place_cube", texture=first[0], elements=[el], faces=first[1])
            for tex, fl in rest:
                bb.call("set_cube_uv", id=name, faces={f["face"]: {"uv": f["uv"], "texture": tex} for f in fl})
        exported = bb.call("export_model", codec_id="java_block", max_content_length=400000)
        meta = json.loads(next(x["text"] for x in exported["content"] if x.get("type") == "text"))
        model = json.loads(meta["content"])
        try:
            (HERE / f"{self.name}.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
        except (KeyError, OSError) as e:   # the editable source is a convenience; the export above is what ships
            print(f"  (could not save {self.name}.bbmodel: {e})")
        for el in model["elements"]:  # faces left untextured on purpose (hidden) export as #missing
            el["faces"] = {f: v for f, v in el["faces"].items() if v.get("texture") != "#missing"}
        if self.textures:
            ids = {k: rid for k, (rid, _) in self.textures.items()}
            model["textures"] = {k: next((rid for n, rid in ids.items() if v.endswith(n)), v)
                                 for k, v in model["textures"].items()}
            model["textures"]["particle"] = next(iter(ids.values()))
        else:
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


# ---- mapping helpers -----------------------------------------------------------------------

def blade_uv(pos, length, swatch=(0, 0, 8, 8)):
    """Faces of one blade segment. The swatch's gradient runs across U (edge, ridge, edge), so the
    broad faces map the full swatch width whatever the segment's width (a deliberate directional
    gradient). Along V each segment takes its own length at 1 UV unit per model unit, continuing
    from the previous one, so segments join without seams. Edges sample the dark edge column."""
    u0, v0, u1, v1 = swatch
    span = min(length, v1 - v0)
    start = v0 + (pos % max(0.001, (v1 - v0) - span))
    face = [u0, round(start, 3), u1, round(start + span, 3)]
    edge = [u1 - 0.5, round(start, 3), u1, round(start + span, 3)]
    cap = [u0 + 3.6, v0, u0 + 4.4, v0 + 0.5]
    return {"north": face, "south": face, "east": edge, "west": edge, "up": cap, "down": cap}


def sphere_uv(y0, y1, ymin, ymax, width, swatch):
    """Faces of one horizontal slice of a sphere. The swatch's rows run top to bottom of the
    sphere, so every slice samples the band at its own height and the gradient stays continuous."""
    u0, v0, u1, v1 = swatch
    H = v1 - v0
    top = v0 + (ymax - y1) / (ymax - ymin) * H
    bot = v0 + (ymax - y0) / (ymax - ymin) * H
    w = min(u1 - u0, width)
    side = [u0, round(top, 3), round(u0 + w, 3), round(bot, 3)]
    up = [u0, round(top, 3), round(u0 + w, 3), round(min(v1, top + 0.4), 3)]
    down = [u0, round(max(v0, bot - 0.4), 3), round(u0 + w, 3), round(bot, 3)]
    return {"north": side, "south": side, "east": side, "west": side, "up": up, "down": down}


def blade(m: Model, y0, profile, thick, mat_rect=(0, 0, 8, 8), x=8.0, z=8.0, rot=Z45, prefix="blade",
          ridge=True):
    """A blade along +Y from y0. `profile` lists (length, width) segments from base to tip; a
    raised ridge runs along each segment, mapped the same way so it continues too."""
    pos = 0.0
    for i, (length, w) in enumerate(profile):
        a, b = y0 + pos, y0 + pos + length
        uv = blade_uv(pos, length, mat_rect)
        m.cube(f"{prefix}_{i}", [x - w / 2, a, z - thick / 2], [x + w / 2, b, z + thick / 2], "blade", *rot, uv=uv)
        if ridge and w > 0.7:
            r = [mat_rect[0] + 3.6, uv["north"][1], mat_rect[0] + 4.4, uv["north"][3]]
            m.cube(f"{prefix}_ridge_{i}", [x - 0.15, a, z - thick / 2 - 0.08], [x + 0.15, b, z + thick / 2 + 0.08], "blade", *rot,
                   uv={"north": r, "south": r, "east": r, "west": r, "up": r, "down": r})
        pos += length
    return y0 + pos


def sphere(m: Model, cx, cy, cz, R, layers, mat, rect, prefix):
    """A sphere of stacked discs (each an axis-aligned plus a 45-degree cube for an octagonal
    outline), with height-continuous UVs."""
    for i in range(layers):
        y0 = cy - R + 2 * R * i / layers
        y1 = cy - R + 2 * R * (i + 1) / layers
        ym = (y0 + y1) / 2 - cy
        r = math.sqrt(max(0.15, R * R - ym * ym)) * 0.92
        uv = sphere_uv(y0, y1, cy - R, cy + R, 2 * r, rect)
        m.cube(f"{prefix}_{i}", [cx - r, y0, cz - r], [cx + r, y1, cz + r], mat, uv=uv)
        m.cube(f"{prefix}45_{i}", [cx - r, y0, cz - r], [cx + r, y1, cz + r], mat, [0, 45, 0], [cx, cy, cz], uv=uv)


def chain(m: Model, pts, s0, s1, mat, prefix):
    """A tendril: overlapping cubes along a polyline, thinning from s0 to s1 (each cube reaches
    the next point, so there are no gaps)."""
    for i in range(len(pts) - 1):
        (x0, y0, z0), (x1, y1, z1) = pts[i], pts[i + 1]
        s = s0 + (s1 - s0) * i / max(1, len(pts) - 2)
        lo = [min(x0, x1) - s / 2, min(y0, y1) - s / 2, min(z0, z1) - s / 2]
        hi = [max(x0, x1) + s / 2, max(y0, y1) + s / 2, max(z0, z1) + s / 2]
        m.cube(f"{prefix}_{i}", lo, hi, mat)


# ---- the models ----------------------------------------------------------------------------

def azoth_dagger() -> Model:
    """Canon (TYPE-MOON wiki, Fate/stay night weapon art): broad double-edged blade with a violet
    sheen, dark bronze cross guard drooping slightly at the tips, dark wrapped grip, bronze pommel
    set with the red jewel carved "AZOTH"."""
    m = Model("azoth_dagger_3d", f"{NS}:item/3d/azoth_dagger", CODE_SWATCHES, ASSETS / "textures/item/3d/azoth_dagger.png")
    m.cube("pommel_jewel", [7.05, -2.0, 7.05], [8.95, -0.1, 8.95], "jewel", *Z45)
    m.cube("pommel_cup", [7.25, -0.5, 7.25], [8.75, 0.5, 8.75], "accent", *Z45)
    m.cube("grip", [7.4, 0.5, 7.4], [8.6, 5.0, 8.6], "grip", *Z45)
    for i, y in enumerate((1.4, 2.8, 4.2)):
        m.cube(f"grip_band_{i}", [7.3, y, 7.3], [8.7, y + 0.3, 8.7], "metal", *Z45)
    m.cube("guard", [5.0, 5.0, 7.25], [11.0, 6.1, 8.75], "metal", *Z45)
    m.cube("quillon_l", [3.9, 4.5, 7.4], [5.1, 5.7, 8.6], "accent", *Z45)
    m.cube("quillon_r", [10.9, 4.5, 7.4], [12.1, 5.7, 8.6], "accent", *Z45)
    m.cube("ricasso", [7.0, 6.1, 7.6], [9.0, 6.9, 8.4], "metal", *Z45)
    tip = blade(m, 6.9, [(2.4, 2.8), (2.4, 2.6), (2.4, 2.3), (2.2, 1.9), (2.0, 1.5), (1.6, 1.0), (1.2, 0.6)], 0.5)
    m.cube("tip", [7.85, tip, 7.85], [8.15, tip + 0.7, 8.15], "glow", *Z45)
    return m


def black_key() -> Model:
    """Canon: a rapier-like needle blade over a metre long, an extremely short crimson hilt with a
    small cross (the hilt is a hardened scripture page)."""
    m = Model("black_key_3d", f"{NS}:item/3d/black_key", CODE_SWATCHES, ASSETS / "textures/item/3d/black_key.png")
    m.cube("pommel", [7.3, -1.2, 7.3], [8.7, 0.0, 8.7], "metal", *Z45)
    m.cube("hilt", [7.4, 0.0, 7.4], [8.6, 4.6, 8.6], "grip", *Z45)
    m.cube("guard", [5.6, 4.6, 7.5], [10.4, 5.4, 8.5], "metal", *Z45)
    m.cube("guard_cross", [7.5, 4.2, 5.6], [8.5, 5.8, 10.4], "accent", *Z45)
    tip = blade(m, 5.4, [(4.0, 0.95), (4.0, 0.9), (4.0, 0.85), (4.0, 0.75), (4.0, 0.6), (3.0, 0.45)], 0.3, ridge=True)
    m.cube("tip", [7.88, tip, 7.9], [8.12, tip + 1.0, 8.1], "blade", *Z45)
    return m


def zelretch() -> Model:
    """Canon: a broad leaf-shaped faceted crystal blade, widest near the middle, rising from a
    petal-like crystal collar on a slender silver shaft ("its true form is that of a staff").
    No cross guard."""
    m = Model("jeweled_sword_zelretch_3d", f"{NS}:item/3d/jeweled_sword_zelretch", CODE_SWATCHES,
              ASSETS / "textures/item/3d/jeweled_sword_zelretch.png")
    m.cube("end_knob", [7.2, -2.4, 7.2], [8.8, -0.8, 8.8], "metal", *Z45)
    m.cube("shaft_lo", [7.55, -0.8, 7.55], [8.45, 2.8, 8.45], "grip", *Z45)  # two pieces: each fits the 4-unit swatch
    m.cube("shaft_hi", [7.55, 2.8, 7.55], [8.45, 6.4, 8.45], "grip", *Z45)
    m.cube("shaft_ring", [7.35, 2.4, 7.35], [8.65, 2.8, 8.65], "metal", *Z45)
    # petal collar: overlapping crystal petals around the top of the shaft
    m.cube("collar_core", [6.9, 6.2, 6.9], [9.1, 7.6, 9.1], "jewel", *Z45)
    for i, (dx, dz) in enumerate(((-1, 0), (1, 0), (0, -1), (0, 1))):
        x, z = 8 + dx * 1.2, 8 + dz * 1.2
        m.cube(f"petal_{i}", [x - 0.55, 6.6, z - 0.55], [x + 0.55, 8.4, z + 0.55], "accent", *Z45)
    # leaf blade: narrow at the collar, widest about 40% up, then to a point; thick crystal
    profile = [(1.4, 1.8), (1.6, 3.0), (1.8, 3.8), (1.8, 4.2), (1.8, 4.0), (1.8, 3.5), (1.6, 2.8), (1.4, 2.0), (1.2, 1.2), (0.9, 0.6)]
    tip = blade(m, 7.6, profile, 0.9)
    m.cube("tip", [7.8, tip, 7.75], [8.2, tip + 0.8, 8.25], "glow", *Z45)
    return m


def volumen() -> Model:
    """Canon: Kayneth keeps the mercury in a large porcelain vase; it wells from the mouth and forms
    a mirror-sheened ball with tentacles. Brass is his image colour (the vase's band)."""
    m = Model("volumen_hydrargyrum_3d", f"{NS}:item/3d/volumen_hydrargyrum", CODE_SWATCHES,
              ASSETS / "textures/item/3d/volumen_hydrargyrum.png")
    porcelain = {"side": "grip", "up": "accent", "down": "accent"}
    # vase: foot, round belly (two discs + 45-degree pairs), brass shoulder band, neck, lip
    for name, (r, a, b) in {"foot": (2.6, 0.0, 0.8), "belly_low": (3.6, 0.8, 2.6), "belly": (4.0, 2.6, 4.6),
                            "shoulder": (3.4, 4.6, 5.6), "neck": (1.7, 5.6, 6.8), "lip": (2.3, 6.8, 7.4)}.items():
        mat = {"side": "metal", "up": "accent", "down": "accent"} if name == "shoulder" else porcelain  # brass band on the sides
        m.cube(f"vase_{name}", [8 - r, a, 8 - r], [8 + r, b, 8 + r], mat)
        m.cube(f"vase_{name}45", [8 - r * 0.95, a, 8 - r * 0.95], [8 + r * 0.95, b, 8 + r * 0.95], mat, [0, 45, 0], [8, (a + b) / 2, 8])
    m.cube("vase_mouth", [6.4, 7.3, 6.4], [9.6, 7.42, 9.6], {"up": "dark", "side": None, "down": None})
    # mercury welling from the mouth into a mirror ball
    m.cube("mercury_neck", [7.0, 7.2, 7.0], [9.0, 9.4, 9.0], "blade",
           uv={f: [0, 5.5, 2, 7.5] for f in ("north", "south", "east", "west", "up", "down")})
    sphere(m, 8, 12.4, 8, 3.6, 8, "blade", CODE_SWATCHES["blade"], "ball")
    # tentacles curling up and out, overlapping so they read as continuous
    chain(m, [(10.6, 13.6, 8.0), (11.8, 14.8, 8.4), (12.8, 16.2, 8.8), (13.2, 17.6, 9.0), (12.8, 18.8, 9.2)], 1.1, 0.5, "grip", "tendril_a")
    chain(m, [(5.4, 13.2, 7.4), (4.3, 14.4, 7.0), (3.7, 15.8, 6.8), (3.8, 17.0, 7.0)], 0.9, 0.4, "grip", "tendril_b")
    m.cube("highlight", [6.0, 14.2, 4.6], [7.4, 15.0, 5.0], "glow")
    return m


def gandr_orb() -> Model:
    """Canon: "a hazy black orb". Black body with crimson curse veins, height-continuous mapping;
    the renderer adds the crimson haze and trail. No thorns."""
    m = Model("gandr_orb_3d", f"{NS}:item/3d/gandr_orb", {"all": (0, 0, 16, 16)}, ASSETS / "textures/item/3d/gandr_orb.png")
    sphere(m, 8, 8, 8, 4.2, 10, "all", (0, 0, 16, 16), "orb")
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
    elif cut == "pear":      # a teardrop: round body tapering to a point along +Z, domed on top
        slices = [(10.6, 3.0), (9.4, 3.4), (8.2, 3.2), (7.0, 2.7), (5.8, 2.0), (4.8, 1.3), (4.0, 0.7)]
        for i, (cz, r) in enumerate(slices):
            m.cube(f"body_{i}", [8 - r, 5.0, cz - 0.7], [8 + r, 7.4, cz + 0.7], GEM_FACES)
            m.cube(f"dome_{i}", [8 - r * 0.7, 7.4, cz - 0.6], [8 + r * 0.7, 8.4, cz + 0.6], GEM_FACES)
            m.cube(f"base_{i}", [8 - r * 0.6, 4.2, cz - 0.6], [8 + r * 0.6, 5.0, cz + 0.6], GEM_FACES)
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
           "ruby": "cushion", "sapphire": "cushion", "topaz": "cushion", "jade": "cushion"}


def magecraft_table() -> Model:
    """Dark-oak workshop desk: crimson magic circle top, gold-and-ruby trim, turned legs, drawer,
    shelf, open grimoire, candle, ruby on a stand. Four 32x32/64x64 textures, proportional UVs
    (32 px textures give 2 px per model unit, 1 UV unit per unit)."""
    tex = {k: (f"{NS}:block/magecraft_table_{k}", ASSETS / f"textures/block/magecraft_table_{k}.png")
           for k in ("top", "side", "detail", "jewel")}
    sw = {"top": ("top", (0, 0, 16, 16)), "trim": ("side", (0, 0, 16, 3)), "wood": ("side", (0, 3, 16, 16)),
          "book": ("detail", (0, 0, 8, 8)), "pages": ("detail", (8, 0, 16, 8)), "wax": ("detail", (0, 8, 8, 16)),
          "flame": ("detail", (8, 8, 16, 16)), "jewel": ("jewel", (0, 0, 8, 8))}
    m = Model("magecraft_table", None, sw, None, textures=tex)
    m.cube("top", [0, 13, 0], [16, 15, 16], {"up": "top", "down": "top", "side": "trim"})
    m.cube("apron", [1, 11.5, 1], [15, 13, 15], {"side": "trim", "down": "wood", "up": None})
    for i, (x, z) in enumerate([(1.5, 1.5), (12.5, 1.5), (1.5, 12.5), (12.5, 12.5)]):
        m.cube(f"foot_{i}", [x - 0.3, 0, z - 0.3], [x + 2.3, 1.2, z + 2.3], {"side": "wood", "up": "wood"})
        m.cube(f"leg_{i}", [x, 1.2, z], [x + 2, 10.6, z + 2], {"side": "wood"})
        m.cube(f"collar_{i}", [x - 0.2, 10.6, z - 0.2], [x + 2.2, 11.5, z + 2.2], {"side": "trim"})
    m.cube("stretcher_n", [3.5, 3.0, 2.0], [12.5, 3.8, 3.0], "wood")
    m.cube("stretcher_s", [3.5, 3.0, 13.0], [12.5, 3.8, 14.0], "wood")
    m.cube("shelf", [3.0, 3.8, 3.0], [13.0, 4.4, 13.0], "wood")
    m.cube("drawer", [4.0, 11.6, 0.6], [12.0, 12.9, 1.0], {"north": "wood", "east": "wood", "west": "wood", "down": "wood"})
    m.cube("drawer_pull", [7.4, 12.0, 0.2], [8.6, 12.5, 0.6], "trim")
    book_rot = ([0, -22.5, 0], [11.5, 15, 5.5])
    m.cube("book_cover", [8.6, 15.0, 2.6], [14.4, 15.4, 8.4], "book", *book_rot)
    m.cube("book_pages_l", [8.9, 15.4, 2.9], [11.4, 15.9, 8.1], "pages", *book_rot)
    m.cube("book_pages_r", [11.6, 15.4, 2.9], [14.1, 15.9, 8.1], "pages", *book_rot)
    m.cube("candle", [12.2, 15.0, 11.2], [13.8, 17.8, 12.8], {"side": "wax", "up": "wax"})
    m.cube("flame", [12.7, 17.8, 11.7], [13.3, 18.9, 12.3], "flame")
    m.cube("stand_base", [2.0, 15.0, 10.5], [5.6, 15.5, 14.1], {"side": "trim", "up": "trim"})
    m.cube("stand_post", [3.4, 15.5, 11.9], [4.2, 16.4, 12.7], {"side": "trim"})
    m.cube("jewel", [2.9, 16.4, 11.4], [4.7, 18.2, 13.2], "jewel", [0, 45, 0], [3.8, 17.3, 12.3])
    m.cube("jewel_top", [3.3, 18.2, 11.8], [4.3, 18.7, 12.8], "jewel", [0, 45, 0], [3.8, 18.4, 12.3])
    return m


FIELD_MODES = ("off", "alarm", "repel", "conceal")


def bounded_field_stone() -> Model:
    """Boundary stone (結界の基点): a waist-high carved post on a plinth, a capstone, and a small
    gem that takes the field's colour; thin rune inlays on all four shaft faces glow with it.
    The gem texture is a variable (#gem) so the four modes share one model."""
    tex = {"stone": (f"{NS}:block/bounded_field_stone", ASSETS / "textures/block/bounded_field_stone.png"),
           "gem": (f"{NS}:block/field_gem_alarm", ASSETS / "textures/block/field_gem_alarm.png")}
    sw = {"shaft": ("stone", (0, 0, 8, 16)), "cap": ("stone", (8, 0, 16, 8)), "plinth": ("stone", (8, 8, 16, 16)),
          "gem": ("gem", (0, 0, 16, 16))}
    m = Model("bounded_field_stone", None, sw, None, textures=tex)
    m.cube("plinth", [3, 0, 3], [13, 2, 13], "plinth")
    m.cube("shaft", [5, 2, 5], [11, 13, 11], {"side": "shaft", "up": None, "down": None})
    m.cube("cap", [4, 13, 4], [12, 15, 12], "cap")
    m.cube("gem", [6.5, 15, 6.5], [9.5, 18, 9.5], "gem", [0, 45, 0], [8, 16.5, 8],
           uv={f: [2, 2, 8, 8] for f in ("north", "south", "east", "west", "up", "down")})
    # rune inlays: 1 x 7 strips standing 0.05 proud of each shaft face
    for name, frm, to, face in (("inlay_n", [7.5, 4, 4.95], [8.5, 11, 5], "north"), ("inlay_s", [7.5, 4, 11], [8.5, 11, 11.05], "south"),
                                ("inlay_w", [4.95, 4, 7.5], [5, 11, 8.5], "west"), ("inlay_e", [11, 4, 7.5], [11.05, 11, 8.5], "east")):
        m.cube(name, frm, to, {face: "gem"}, uv={face: [6, 2, 7, 9]})
    return m


def workshop_core() -> Model:
    """Workshop core (工房): a slab base, a brass-banded pedestal, a plate engraved with the
    Workshop's magic circle, four brass posts, and a focus crystal hovering over the centre."""
    tex = {k: (f"{NS}:block/workshop_{k}", ASSETS / f"textures/block/workshop_{k}.png")
           for k in ("core_top", "core_side", "crystal")}
    sw = {"top": ("core_top", (0, 0, 16, 16)), "band": ("core_side", (0, 0, 16, 3)), "stone": ("core_side", (0, 3, 16, 16)),
          "crystal": ("crystal", (0, 0, 16, 16))}
    m = Model("workshop_core", None, sw, None, textures=tex)
    m.cube("base", [1, 0, 1], [15, 2, 15], {"side": "band", "up": "stone", "down": "stone"})
    m.cube("pedestal", [4, 2, 4], [12, 10, 12], {"side": "stone", "up": None, "down": None})
    m.cube("plate", [2, 10, 2], [14, 12, 14], {"up": "top", "down": "stone", "side": "band"}, uv={"up": [0, 0, 16, 16]})  # whole circle
    for i, (x, z) in enumerate(((2.5, 2.5), (12.5, 2.5), (2.5, 12.5), (12.5, 12.5))):
        m.cube(f"post_{i}", [x, 12, z], [x + 1, 14, z + 1], {"side": "band", "up": "band"})
    m.cube("crystal", [6.75, 14, 6.75], [9.25, 19, 9.25], "crystal", [0, 45, 0], [8, 16.5, 8],
           uv={f: [2, 2, 7, 12] if f not in ("up", "down") else [2, 2, 7, 7] for f in ("north", "south", "east", "west", "up", "down")})
    return m


def build_field_blocks(bb: Blockbench):
    model = bounded_field_stone().build(bb)
    gem_key = next(k for k, v in model["textures"].items() if v.endswith("field_gem_alarm") and k != "particle")
    model["textures"][gem_key] = "#gem"
    model["textures"]["gem"] = f"{NS}:block/field_gem_off"
    model["textures"]["particle"] = f"{NS}:block/bounded_field_stone"
    write_json(ASSETS / "models/block/bounded_field_stone.json", {"parent": "minecraft:block/block", **model})
    for mode in FIELD_MODES:
        write_json(ASSETS / f"models/block/bounded_field_stone_{mode}.json", {
            "parent": f"{NS}:block/bounded_field_stone", "textures": {"gem": f"{NS}:block/field_gem_{mode}"}})
    write_json(ASSETS / "blockstates/bounded_field_stone.json", {"variants": {
        f"mode={mode}": {"model": f"{NS}:block/bounded_field_stone_{mode}"} for mode in FIELD_MODES}})
    write_json(ASSETS / "items/bounded_field_stone.json", {"model": {"type": "minecraft:model",
                                                                     "model": f"{NS}:block/bounded_field_stone_alarm"}})
    print(f"  bounded_field_stone: {len(model['elements'])} cubes, 4 mode variants")
    model = workshop_core().build(bb)
    model["textures"]["particle"] = f"{NS}:block/workshop_core_side"
    write_json(ASSETS / "models/block/workshop_core.json", {"parent": "minecraft:block/block", **model})
    write_json(ASSETS / "blockstates/workshop_core.json", {"variants": {"": {"model": f"{NS}:block/workshop_core"}}})
    write_json(ASSETS / "items/workshop_core.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/workshop_core"}})
    print(f"  workshop_core: {len(model['elements'])} cubes")


def build_table(bb: Blockbench) -> dict:
    model = magecraft_table().build(bb)
    model["textures"]["particle"] = f"{NS}:block/magecraft_table_side"
    return {"parent": "minecraft:block/block", **model}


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
    build_field_blocks(bb)


def main(argv):
    bb = Blockbench()
    what = argv[0] if argv else "all"
    failures = 0
    if what in ("all", "textures") or what.startswith("textures:"):
        print("textures:")  # textures:<prefix>,<prefix> builds only matching paths
        failures += build_textures(bb, what.split(":", 1)[1].split(",") if ":" in what else None)
    if what == "fields":  # Phase 5 blocks only
        build_field_blocks(bb)
    if what in ("all", "models"):
        print("models:")
        build_models(bb)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
