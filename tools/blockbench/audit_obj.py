#!/usr/bin/env python3
"""UV audit for the OBJ mesh models (blockbench-texturing's UV-scale guidance).

For every face: image pixels per model unit along each edge (3D length in model units, 16 per block;
UV length in image pixels of the face's texture). Reports per model the median density, faces whose
edges disagree (distortion: max/min edge density > 1.35, which a flat unwrap never needs), faces far
off the model's median (> 1.6x), and collapsed UVs.

Declared exceptions (designed mappings, see mesh_assets.py) are skipped by object name: blades (and the Azoth's blade plate) span
their gradient across the face width, spheres map longitude and height onto a painted reflection,
eyes and the worm's mouth project their painted motif whole (decals), and Kanshou and Bakuya's
pommels carry their carved flutes continuously round the cap, so the grooves bunch together where
the cap rounds in at its foot (as the canon art's flutes converge). Caladbolg's drill maps across
by the position within each turn of its spiral, so its painted line follows the helix, and its
guard faces carry a decal.

    python tools/blockbench/audit_obj.py [model.obj ...]     # default: every OBJ under models/
"""
from __future__ import annotations

import json
import math
import statistics
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/fatemagecraft"
EXCEPTIONS = {"blade", "plate", "mercury", "orb", "eye", "mouth", "pommel", "drill", "guard"}


def texture_px(obj_path: Path) -> int:
    model = json.loads(obj_path.with_suffix(".json").read_text())
    rid = next(v for k, v in model["textures"].items() if k != "particle" and not v.startswith("#"))
    ns, path = rid.split(":")
    return Image.open(ASSETS / "textures" / f"{path}.png").size[0]


def resolved_texture(obj_path: Path) -> int:
    try:
        return texture_px(obj_path)
    except StopIteration:   # a base model whose texture is a variable (#gem): the gems are all 64 px
        return 64


def audit(obj_path: Path):
    px = resolved_texture(obj_path)
    V, T, rows = [], [], []
    skipped, obj = 0, ""
    for line in obj_path.read_text().splitlines():
        p = line.split()
        if not p:
            continue
        if p[0] in ("o", "g"):
            obj = p[1] if len(p) > 1 else ""
        elif p[0] == "f" and obj in EXCEPTIONS:
            skipped += 1
        elif p[0] == "v":
            V.append(tuple(float(x) * 16 for x in p[1:4]))
        elif p[0] == "vt":
            T.append((float(p[1]) * px, (1 - float(p[2])) * px))
        elif p[0] == "f":
            idx = [tuple(int(x) - 1 for x in q.split("/")[:2]) for q in p[1:]]
            dens = []
            for i in range(len(idx)):
                a, b = idx[i], idx[(i + 1) % len(idx)]
                l3 = math.dist(V[a[0]], V[b[0]])
                l2 = math.dist(T[a[1]], T[b[1]])
                if l3 > 1e-6:
                    dens.append(l2 / l3)
            rows.append(dens)
    if skipped:
        print(f"   ({skipped} faces of declared exceptions skipped)")
    return rows


def report(name, rows):
    med = statistics.median(d for r in rows for d in r if d > 0) if rows else 0
    distorted = [r for r in rows if min(r) > 0 and max(r) / min(r) > 1.35]
    collapsed = [r for r in rows if min(r) <= 1e-6]
    off = [r for r in rows if med and r and (statistics.mean(r) > med * 1.6 or statistics.mean(r) < med / 1.6)]
    print(f"== {name}: {len(rows)} faces, median {med:.2f} px/unit; distorted {len(distorted)}, "
          f"off-scale {len(off)}, collapsed {len(collapsed)}")
    return len(distorted), len(off), len(collapsed)


def main(args):
    paths = [Path(a) for a in args] or sorted((ASSETS / "models").rglob("*.obj"))
    tot = [0, 0, 0]
    for p in paths:
        d, o, c = report(p.relative_to(ASSETS / "models").as_posix(), audit(p))
        tot = [tot[0] + d, tot[1] + o, tot[2] + c]
    print(f"TOTAL distorted={tot[0]} off-scale={tot[1]} collapsed={tot[2]}")
    return 1 if any(tot) else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
