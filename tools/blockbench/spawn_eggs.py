#!/usr/bin/env python3
"""Spawn egg textures for every mob of the mod (16x16, like vanilla's): an egg in the mob's main
colour, lit from the upper left, with spots in its second colour. Painted in Blockbench and exported
into the mod, then the item model files are written beside them.

    python tools/blockbench/spawn_eggs.py            # paint in Blockbench, verify, export
    python tools/blockbench/spawn_eggs.py preview    # write spawn_eggs_preview.png only

The colours follow each mob's model (base, spots); the mob list matches ModItems.SPAWN_EGGS.
"""
from __future__ import annotations

import json
import random
import sys
import zlib
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402
from art import Canvas, mix, shade  # noqa: E402

HERE = Path(__file__).parent

EGGS = {
    "eye_merchant": ("#6A1E24", "#D8B04E"),
    "the_dead": ("#6A7480", "#3A4048"),
    "ghoul": ("#8A887A", "#141416"),
    "dead_apostle": ("#D8D0B8", "#8A1020"),
    "michael_roa": ("#26202E", "#E2C878"),
    "nrvnqsr_chaos": ("#17161C", "#E8C040"),
    "chaos_hound": ("#17151D", "#E8B030"),
    "chaos_wolf": ("#1A1820", "#D84A30"),
    "chaos_leopard": ("#15141A", "#7AE040"),
    "chaos_crow": ("#1C2E70", "#E8F0FF"),
    "chaos_unicorn": ("#141319", "#B070FF"),
    "chaos_wyrm": ("#131218", "#40E0C0"),
    "chaos_crab_spider": ("#16151C", "#FF4040"),
    "chaos_beast_999": ("#121117", "#CFC8B8"),
    "executor": ("#1F2130", "#DDE2EA"),
    "priest": ("#1A1A20", "#5A2F7A"),
    "narbareck": ("#16171F", "#D8B04E"),
    "ciel": ("#1D1F2E", "#2C4C9A"),
    "association_clerk": ("#5A4632", "#C8B48A"),
    "enforcer": ("#2A2C34", "#A02828"),
    "heretic_magus": ("#3A2A4A", "#6AC060"),
    "heartless": ("#1E4A8A", "#D8402A"),   # his sea-blue suit, his fiery red hair
    "npc_master": ("#2A2230", "#D81E2E"),   # a magus's dark coat, the Command Spells' red
    "souren_araya": ("#141418", "#8FA8C8"),   # his black coat, Rokudou Kyoukai's pale blue
}


def egg(name: str, size=16) -> Canvas:
    base, spot = EGGS[name]
    c = Canvas(size, size)
    body = c.mask(lambda d: d.ellipse([3, 1, 12, 15], fill=1))
    for (x, y) in body:
        t = 0.55 * (x - 3) / 9 + 0.45 * (y - 1) / 14      # light from the upper left
        c.set(x, y, shade(base, 1.35 - 0.6 * t))
    rnd = random.Random(zlib.crc32(name.encode()))
    cells = sorted(body)
    for _ in range(5):                                     # spots: small blobs in the second colour
        cx, cy = rnd.choice(cells)
        for (x, y) in ((cx, cy), (cx + 1, cy), (cx, cy + 1), (cx + 1, cy + 1)):
            if (x, y) in body and rnd.random() < 0.85:
                c.set(x, y, shade(spot, 1.1 - 0.25 * (y / size)))
    c.set(5, 3, mix(base, "#FFFFFF", 0.55))                # a glint
    c.set(5, 4, mix(base, "#FFFFFF", 0.35))
    c.outline(shade(base, 0.45) if art.rgb(base)[0] + art.rgb(base)[1] > 120 else "#06060A")
    return c


def to_image(c: Canvas, scale=1) -> Image.Image:
    im = Image.new("RGBA", (c.w, c.h), (0, 0, 0, 0))
    for (x, y), (col, a) in c.px.items():
        im.putpixel((x, y), (*art.rgb(col), a))
    return im.resize((c.w * scale, c.h * scale), Image.NEAREST) if scale > 1 else im


def preview(path: Path):
    sheet = Image.new("RGBA", (len(EGGS) * 100, 100), (70, 74, 84, 255))
    for i, name in enumerate(EGGS):
        sheet.alpha_composite(to_image(egg(name), 6), (i * 100 + 2, 2))
    sheet.save(path)
    print("wrote", path)


def build() -> int:
    import build_assets as ba
    from bb_client import Blockbench, export_png
    bb = Blockbench()
    failures = 0
    project = bb.call("create_project", name="textures_spawn_eggs", format="java_block")
    uri = next(x["uri"] for x in project["content"] if x.get("type") == "resource_link")
    for name in EGGS:
        c = egg(name)
        item = f"{name}_spawn_egg"
        ba.paint_canvas(bb, item, c)
        png = export_png(bb, item)
        bad = ba.verify(png, c)
        (ba.ASSETS / "textures" / "item" / f"{item}.png").write_bytes(png)
        (ba.ASSETS / "models" / "item" / f"{item}.json").write_text(json.dumps(
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"fatemagecraft:item/{item}"}}, indent=2) + "\n", encoding="utf-8")
        (ba.ASSETS / "items" / f"{item}.json").write_text(json.dumps(
            {"model": {"type": "minecraft:model", "model": f"fatemagecraft:item/{item}"}}, indent=2) + "\n", encoding="utf-8")
        failures += bad > 0
        print(f"  {item:32s} {'ok' if not bad else f'{bad} px differ'}")
    (HERE / "textures_spawn_eggs.bbmodel").write_text(bb.read_resource(uri), encoding="utf-8")
    return failures


if __name__ == "__main__":
    if sys.argv[1:] == ["preview"]:
        preview(HERE / "spawn_eggs_preview.png")
    else:
        sys.exit(1 if build() else 0)
