#!/usr/bin/env python3
"""Visual audit in Blockbench: rebuilds each model, renders it from four angles with its real
material and again with a checker texture swapped in (same UVs), and writes one contact sheet
per model to tools/blockbench/audit/ for review.

    python tools/blockbench/audit_visual.py [model ...]
"""
from __future__ import annotations

import base64
import io
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import build_assets as ba  # noqa: E402
from bb_client import Blockbench  # noqa: E402

OUT = Path(__file__).parent / "audit"
VIEWS = {  # name -> (position, target, projection, locked)
    "persp": ([22, 20, 30], [8, 10, 8], "perspective", None),
    "north": ([8, 10, -40], [8, 10, 8], "orthographic", "north"),
    "east": ([40, 10, 8], [8, 10, 8], "orthographic", "east"),
    "top": ([8, 50, 8], [8, 10, 8], "orthographic", "top"),
}


def checker_png(size=64) -> bytes:
    im = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            on = ((x // 4) + (y // 4)) % 2
            # quadrant tint shows orientation: red top-left, green top-right, blue bottom-left
            q = (x >= size // 2) + 2 * (y >= size // 2)
            base = [(220, 90, 90), (90, 200, 90), (90, 120, 230), (200, 200, 90)][q]
            im.putpixel((x, y), tuple(int(c * (0.55 if on else 1)) for c in base) + (255,))
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def capture(bb: Blockbench, view) -> Image.Image:
    pos, target, proj, locked = view
    args = {"position": pos, "target": target, "projection": proj, "max_size": 420}
    if locked:
        args["locked_angle"] = locked
        args["zoom"] = 0.9
    res = bb.call("set_camera_angle", **args)
    img = next(c for c in res["content"] if c.get("type") == "image")
    return Image.open(io.BytesIO(base64.b64decode(img["data"]))).convert("RGBA")


def models():
    return {
        **mesh_models(),
        "magecraft_table": ba.magecraft_table,
        "bounded_field_stone": ba.bounded_field_stone, "workshop_core": ba.workshop_core,
        **familiar_models(),
    }


def mesh_models():
    """The OBJ mesh models (mesh_assets.py)."""
    import mesh_assets as ma
    return {"azoth_dagger_3d": ma.azoth_dagger, "black_key_3d": ma.black_key, "jeweled_sword_zelretch_3d": ma.zelretch,
            "volumen_hydrargyrum_3d": ma.volumen, "gandr_orb": ma.gandr_orb,
            **{f"gem_{c}_3d": (lambda c=c: ma.gem(c)) for c in ("brilliant", "cushion", "pear", "step")}}


def familiar_models():
    """Every familiar part: the meshes (familiar_meshes.py) and Trimmau's cube parts."""
    import familiar_meshes as fm
    import familiars as fam
    out = {}
    for kind, (parts_fn, _, _) in fm.KINDS.items():
        for i, p in enumerate(parts_fn()):
            out[p.model.name] = (lambda f=parts_fn, j=i: f()[j].model)
    for i, m in enumerate(fam.trimmau_models()):
        out[m.name] = (lambda j=i: fam.trimmau_models()[j])
    return out


def audit_model(bb: Blockbench, name: str, builder):
    m = builder()
    is_mesh = hasattr(m, "meshes")
    m.build(bb, {}) if is_mesh else m.build(bb)   # leaves the project open in Blockbench
    elements = [x.name for x in m.meshes] if is_mesh else [c[0] for c in m.cubes]
    shots = {f"material {v}": capture(bb, VIEWS[v]) for v in VIEWS}
    checker = "data:image/png;base64," + base64.b64encode(checker_png()).decode()
    bb.call("create_texture", name="checker", data=checker)
    for el in elements:
        bb.call("apply_texture", id=el, texture="checker", applyTo="all")
    shots.update({f"checker {v}": capture(bb, VIEWS[v]) for v in ("persp", "north", "east")})
    w = 420
    sheet = Image.new("RGBA", (4 * w, 2 * (w + 18)), (40, 40, 48, 255))
    d = ImageDraw.Draw(sheet)
    for i, (label, im) in enumerate(shots.items()):
        im.thumbnail((w, w))
        x, y = (i % 4) * w, (i // 4) * (w + 18)
        sheet.alpha_composite(im, (x, y + 18))
        d.text((x + 4, y + 3), f"{name}: {label}", fill="white")
    OUT.mkdir(exist_ok=True)
    sheet.save(OUT / f"{name}.png")
    print(OUT / f"{name}.png", f"({len(elements)} {'meshes' if is_mesh else 'cubes'})")


def main(names):
    bb = Blockbench()
    all_models = models()
    for n in names or all_models:
        audit_model(bb, n, all_models[n])


if __name__ == "__main__":
    main(sys.argv[1:])
