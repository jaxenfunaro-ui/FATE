#!/usr/bin/env python3
"""UV audit for the exported Java models (blockbench-texturing's UV scale guidance).

For every face: surface lengths L_u, L_v (model units), the sampled pixel span, and the density
(pixels per model unit) along U and V. Reports per model:
  - distortion: density_u / density_v far from 1 (stretched or squashed texels)
  - inconsistency: faces whose density differs a lot from the model's median
  - collapsed / zero-area UVs
Java block models use 0..16 UV units regardless of bitmap size.

    python tools/blockbench/audit_models.py [model ...]
"""
from __future__ import annotations

import json
import statistics
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/fatemagecraft"

FACE_AXES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}


def texture_size(model: dict, ref: str, fallback=64) -> tuple[int, int]:
    """(width, height) in pixels of the texture a face names; textures need not be square."""
    rid = model["textures"].get(ref.lstrip("#"), "")
    for _ in range(4):  # follow texture variables such as "#gem" to the texture they name
        if not rid.startswith("#"):
            break
        rid = model["textures"].get(rid[1:], "")
    if rid.startswith("#") or ":" not in rid:
        return fallback, fallback
    ns, path = rid.split(":")
    p = ASSETS / "textures" / f"{path}.png"
    return Image.open(p).size if p.exists() else (fallback, fallback)


def audit(path: Path, gem_texture_px=64):
    model = json.loads(path.read_text(encoding="utf-8"))
    rows = []
    for el in model.get("elements", []):
        dims = [abs(el["to"][i] - el["from"][i]) for i in range(3)]
        for face, f in el.get("faces", {}).items():
            uv = f.get("uv")
            if not uv:
                continue
            rot = f.get("rotation", 0)
            a, b = FACE_AXES[face]
            lu, lv = dims[a], dims[b]
            if rot in (90, 270):
                lu, lv = lv, lu
            pw, ph = texture_size(model, f.get("texture", "#0"), gem_texture_px)
            if rot in (90, 270):
                pw, ph = ph, pw
            su, sv = abs(uv[2] - uv[0]) * pw / 16, abs(uv[3] - uv[1]) * ph / 16
            if lu <= 0 or lv <= 0:
                continue
            du, dv = su / lu, sv / lv
            rows.append((el.get("name", "?"), face, round(lu, 2), round(lv, 2), round(du, 2), round(dv, 2)))
    return model, rows


# Deliberate mappings (blockbench-texturing: "designed directional trim/gradients" are allowed
# when declared): name regex, faces, reason.
import re
EXCEPTIONS = [
    (r"^blade_(ridge_)?\d+$", {"north", "south", "east", "west", "up", "down"},
     "blade cross-section gradient: edge-ridge-edge spans each segment's full width; uniform along the length"),
    (r"^(ball|orb)(45)?_\d+$", {"up", "down", "north", "south", "east", "west"},
     "sphere slice samples its own height band of a vertical gradient; uniform horizontally"),
    (r"^(jewel_core|jewel_glow|rune_\w+)$", {"north", "south", "east", "west", "up", "down"},
     "a field anchor's #gem: a fixed swatch of the 16 px mode-gem texture"),
    (r"^circle_glow$", {"up"}, "the sealing circle is drawn at 8 px per unit so its thin lines stay crisp"),
    (r"^mercury_neck$", {"north", "south", "east", "west", "up", "down"},  # noqa
     "short quicksilver column samples the horizon band of the reflection gradient"),
]


def exception_for(cube: str, face: str):
    for pattern, faces, reason in EXCEPTIONS:
        if re.match(pattern, cube) and face in faces:
            return reason
    return None


def thin(r) -> bool:
    """A face under two model units across: the copilot's packer gives every face whole pixels, rounded
    up (0.3 units -> 1 px, 1.1 units -> 2 px), so its density reads high along that side without any
    texel being stretched."""
    return min(r[2], r[3]) < 2


def report(name: str, rows):
    excepted = [r for r in rows if exception_for(r[0], r[1]) or thin(r)]
    rows = [r for r in rows if not (exception_for(r[0], r[1]) or thin(r))]
    dens = [r[4] for r in rows] + [r[5] for r in rows]
    med = statistics.median(dens) if dens else 0
    distorted = [r for r in rows if r[4] > 0 and r[5] > 0 and max(r[4], r[5]) / min(r[4], r[5]) > 1.6]
    collapsed = [r for r in rows if r[4] == 0 or r[5] == 0]
    off = [r for r in rows if med and (max(r[4], r[5]) > med * 2.5 or min(r[4], r[5]) < med / 2.5)]
    print(f"\n== {name}: {len(rows)} faces, median density {med:.2f} px/unit")
    print(f"   distorted (u/v ratio > 1.6): {len(distorted)}   off-scale (>2.5x from median): {len(off)}   collapsed: {len(collapsed)}"
          f"   (declared exceptions: {len(excepted)} faces)")
    for r in sorted(distorted, key=lambda r: -max(r[4], r[5]) / max(0.01, min(r[4], r[5])))[:6]:
        print(f"     distorted  {r[0]:18s} {r[1]:5s} face {r[2]}x{r[3]}  density u={r[4]} v={r[5]}")
    for r in off[:4]:
        print(f"     off-scale  {r[0]:18s} {r[1]:5s} face {r[2]}x{r[3]}  density u={r[4]} v={r[5]}")
    return len(distorted), len(off), len(collapsed)


def main(names):
    models = names or ["azoth_dagger_3d", "black_key_3d", "jeweled_sword_zelretch_3d", "volumen_hydrargyrum_3d",
                       "gandr_orb", "gem_brilliant_3d", "gem_cushion_3d", "gem_pear_3d", "gem_step_3d", "block:magecraft_table",
                       "block:workshop_core", "block:bounded_field_stone", "block:jewel_barrier"]
    totals = [0, 0, 0]
    for n in models:
        p = ASSETS / ("models/block/" + n.split(":")[1] if n.startswith("block:") else "models/item/" + n)
        _, rows = audit(Path(str(p) + ".json"))
        d, o, c = report(n, rows)
        totals = [totals[0] + d, totals[1] + o, totals[2] + c]
    print(f"\nTOTAL distorted={totals[0]} off-scale={totals[1]} collapsed={totals[2]}")


if __name__ == "__main__":
    main(sys.argv[1:])
