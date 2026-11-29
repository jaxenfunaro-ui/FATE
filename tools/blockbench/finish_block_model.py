#!/usr/bin/env python3
"""Turns a copilot-built block model into the mod's files.

    python tools/blockbench/finish_block_model.py <export.json> <source.bbmodel> <model> [--gem REGEX] [--glow REGEX]

- <export.json>: the Java block export of the Blockbench project (export_model codec java_block);
- <source.bbmodel>: the saved project; its main texture (the one named <model>, else the first) is
  written to textures/block/<model>.png, any others to textures/block/<their name>.png;
- writes models/block/<model>.json, textured with fatemagecraft:block/<model>;
- --cutout: render_type minecraft:cutout (for see-through texels);
- --gem REGEX: elements whose name matches take the #gem texture variable instead (a Bounded Field
  anchor's mode colour, set by the per-mode child models), sampled from the middle of the gem swatch;
- --glow REGEX: elements whose name matches are drawn full-bright (light_emission 15).
"""
from __future__ import annotations

import base64
import json
import re
import sys
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/fatemagecraft"
NS = "fatemagecraft"
GEM_UV = [6, 6, 10, 10]


def tex_name(name: str) -> str:
    return name.removesuffix(".png")


def main_texture(names: list[str], model: str) -> str:
    """The texture saved as <model>.png: the one named after the model, else the first."""
    names = [tex_name(n) for n in names]
    return model if model in names else names[0]


def finish(export: dict, model: str, gem: str | None = None, glow: str | None = None, cutout: bool = False) -> dict:
    tex = f"{NS}:block/{model}"
    out = {"parent": "minecraft:block/block", "format_version": export.get("format_version"),
           "textures": {"particle": tex}, "elements": []}
    if cutout:
        out["render_type"] = "minecraft:cutout"
    named = export.get("textures", {})
    main = main_texture(list(named.values()), model) if named else model
    for key, name in named.items():
        out["textures"][key] = tex if tex_name(name) == main else f"{NS}:block/{tex_name(name)}"
    if gem:
        out["textures"]["gem"] = f"{NS}:block/field_gem_off"
    for e in export["elements"]:
        e = json.loads(json.dumps(e))
        if gem and re.search(gem, e.get("name", "")):
            for f in e["faces"].values():
                f["texture"] = "#gem"
                f["uv"] = list(GEM_UV)
        if glow and re.search(glow, e.get("name", "")):
            e["light_emission"] = 15
        out["elements"].append(e)
    if "display" in export:
        out["display"] = export["display"]
    return out


def self_check():
    assert main_texture(["workshop_circle.png", "workshop_core"], "workshop_core") == "workshop_core"
    assert main_texture(["runestone"], "bounded_field_stone") == "runestone"
    ex = {"textures": {"0": "runestone"}, "elements": [{"name": "stone_1", "faces": {"up": {"uv": [0, 0, 1, 1], "texture": "#0"}}},
                       {"name": "rune_stem", "faces": {"up": {"uv": [0, 0, 1, 1], "texture": "#0"}}}]}
    m = finish(ex, "x", gem="^rune", glow="^rune")
    assert m["elements"][0]["faces"]["up"]["texture"] == "#0"
    assert m["elements"][1]["faces"]["up"] == {"uv": GEM_UV, "texture": "#gem"}
    assert m["elements"][1]["light_emission"] == 15 and "light_emission" not in m["elements"][0]
    assert m["textures"]["gem"].endswith("field_gem_off") and m["textures"]["0"] == "fatemagecraft:block/x"


if __name__ == "__main__":
    self_check()
    args = sys.argv[1:]
    opt = lambda k: args[args.index(k) + 1] if k in args else None
    export = json.loads(Path(args[0]).read_text(encoding="utf-8"))
    bb = json.loads(Path(args[1]).read_text(encoding="utf-8"))
    model = args[2]
    m = finish(export, model, opt("--gem"), opt("--glow"), "--cutout" in args)
    (ASSETS / f"models/block/{model}.json").write_text(json.dumps(m, indent=2) + "\n", encoding="utf-8")
    main = main_texture([t["name"] for t in bb["textures"]], model)
    for t in bb["textures"]:
        name = model if tex_name(t["name"]) == main else tex_name(t["name"])
        (ASSETS / f"textures/block/{name}.png").write_bytes(base64.b64decode(t["source"].split(",", 1)[1]))
    print(f"models/block/{model}.json: {len(m['elements'])} elements; textures/block/{model}.png")
