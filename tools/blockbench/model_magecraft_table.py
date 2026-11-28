#!/usr/bin/env python3
"""Builds the Magecraft Table block model in Blockbench and exports it into the mod.

A dark-oak workshop desk: a thick top inlaid with a crimson magic circle (pentagram in a double
ring, after the circles in Rin's workshop), four legs, a lower shelf, and a ruby on a gold stand.
Textures are painted in Blockbench over vanilla dark-oak bases; the model is exported with
Blockbench's Java block codec.

    python tools/blockbench/model_magecraft_table.py
"""
from __future__ import annotations

import base64
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from paint_in_blockbench import Blockbench, paint, export_png, vanilla_texture  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/fatemagecraft"


def line(p0, p1):
    (x0, y0), (x1, y1) = p0, p1
    n = max(abs(x1 - x0), abs(y1 - y0))
    return {(round(x0 + (x1 - x0) * t / n), round(y0 + (y1 - y0) * t / n)) for t in range(n + 1)}


def top_overlay() -> dict:
    """Crimson magic circle: outer and inner ring, pentagram, glowing nodes, gold corners."""
    px = {}
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - cx, y - cy)
            if 6.0 <= r < 7.0: px[(x, y)] = "#C21F35"
            elif 4.6 <= r < 5.3: px[(x, y)] = "#8E1426"
    pts = [(round(cx + 5.6 * math.sin(a)), round(cy - 5.6 * math.cos(a)))
           for a in (math.radians(72 * i) for i in range(5))]
    for i in range(5):
        for p in line(pts[i], pts[(i + 2) % 5]):
            px[p] = "#E2364C"
    for p in pts:
        px[p] = "#FF8A96"
    for p in ((7, 7), (8, 7), (7, 8), (8, 8)):
        px[p] = "#FFD0D6"
    for p in ((0, 0), (15, 0), (0, 15), (15, 15)):
        px[p] = "#D9A53A"
    return px


def side_overlay() -> dict:
    """Rows 0-2 are the desk-top edge: dark trim, gold inlay with small rubies."""
    px = {}
    for x in range(16):
        px[(x, 0)] = "#1E140C"
        px[(x, 1)] = "#D9A53A" if x % 5 else "#E0284A"
        px[(x, 2)] = "#1E140C"
    return px


def data_url(png: bytes) -> str:
    return "data:image/png;base64," + base64.b64encode(png).decode()


def main() -> int:
    bb = Blockbench()
    project = bb.call("create_project", name="magecraft_table", format="java_block")
    uri = next(c["uri"] for c in project["content"] if c.get("type") == "resource_link")

    bb.call("create_texture", name="magecraft_table_top", data=data_url(vanilla_texture("dark_oak_planks")))
    bb.call("create_texture", name="magecraft_table_side", data=data_url(vanilla_texture("stripped_dark_oak_log")))
    paint(bb, "magecraft_table_top", top_overlay())
    paint(bb, "magecraft_table_side", side_overlay())

    side, top = "magecraft_table_side", "magecraft_table_top"
    # Desk top: magic circle on top, gold-inlaid edge (rows 0-2 of the side texture) around it.
    bb.call("place_cube", texture=top, elements=[{"name": "desk_top", "from": [0, 12, 0], "to": [16, 15, 16]}],
            faces=[{"face": "up", "uv": [0, 0, 16, 16]}, {"face": "down", "uv": [0, 0, 16, 16]}])
    bb.call("set_cube_uv", id="desk_top", faces={f: {"uv": [0, 0, 16, 3], "texture": side} for f in ("north", "south", "east", "west")})
    # Legs and shelf: plain dark wood from the lower part of the side texture.
    legs = [{"name": f"leg_{i}", "from": [x, 0, z], "to": [x + 2, 12, z + 2]}
            for i, (x, z) in enumerate([(1, 1), (13, 1), (1, 13), (13, 13)])]
    bb.call("place_cube", texture=side, elements=legs,
            faces=[{"face": f, "uv": [4, 3, 6, 15]} for f in ("north", "south", "east", "west")]
                  + [{"face": f, "uv": [4, 4, 6, 6]} for f in ("up", "down")])
    bb.call("place_cube", texture=side, elements=[{"name": "shelf", "from": [3, 3, 3], "to": [13, 4, 13]}],
            faces=[{"face": f, "uv": [3, 4, 13, 14]} for f in ("up", "down")]
                  + [{"face": f, "uv": [3, 6, 13, 7]} for f in ("north", "south", "east", "west")])
    # Ruby on a gold stand, back corner of the desk, clear of the circle.
    # Block models may only use block-atlas sprites (26.3 rejects item textures), so the jewel
    # gets its own block texture, painted from the ruby design.
    bb.call("create_texture", name="magecraft_table_jewel", data=data_url((ASSETS / "textures/item/ruby.png").read_bytes()))
    bb.call("place_cube", texture=side, elements=[{"name": "stand", "from": [2, 15, 2], "to": [5, 16, 5]}],
            faces=[{"face": f, "uv": [0, 1, 3, 2]} for f in ("north", "south", "east", "west", "up", "down")])
    bb.call("place_cube", texture="magecraft_table_jewel", elements=[{"name": "jewel", "from": [2.5, 16, 2.5], "to": [4.5, 18, 4.5],
                                                     "rotation": [0, 45, 0], "origin": [3.5, 17, 3.5]}],
            faces=[{"face": f, "uv": [5, 5, 10, 10]} for f in ("north", "south", "east", "west", "up", "down")])

    # Textures out, then the model through Blockbench's Java block codec.
    for name in (top, side, "magecraft_table_jewel"):
        (ASSETS / f"textures/block/{name}.png").write_bytes(export_png(bb, name))
    exported = bb.call("export_model", codec_id="java_block", max_content_length=200000)
    meta = json.loads(next(c["text"] for c in exported["content"] if c.get("type") == "text"))
    model = json.loads(meta["content"])
    # Point texture slots at our resource ids (Blockbench names them after the texture files).
    ids = {"magecraft_table_top": "fatemagecraft:block/magecraft_table_top",
           "magecraft_table_side": "fatemagecraft:block/magecraft_table_side",
           "magecraft_table_jewel": "fatemagecraft:block/magecraft_table_jewel"}
    model["textures"] = {k: next((rid for n, rid in ids.items() if v.endswith(n)), v) for k, v in model["textures"].items()}
    model["textures"]["particle"] = ids["magecraft_table_side"]
    model.pop("credit", None)
    model["parent"] = "minecraft:block/block"  # standard GUI / hand / ground display transforms
    model = {"parent": model.pop("parent"), **model}
    (ASSETS / "models/block/magecraft_table.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    print("textures:", model["textures"])
    print("elements:", len(model["elements"]))

    (Path(__file__).parent / "magecraft_table.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    print("saved tools/blockbench/magecraft_table.bbmodel")
    return 0


if __name__ == "__main__":
    sys.exit(main())
