#!/usr/bin/env python3
"""Renders every art.py design to one enlarged preview sheet (no Blockbench needed), for quick
iteration on the look before build_assets.py paints them for real.

    python tools/blockbench/preview_art.py [out.png]
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import art  # noqa: E402
from bb_client import vanilla_texture  # noqa: E402
import io  # noqa: E402


def to_image(c: art.Canvas) -> Image.Image:
    im = Image.new("RGBA", (c.w, c.h), (0, 0, 0, 0))
    for (x, y), (col, a) in c.px.items():
        r, g, b = art.rgb(col)
        im.putpixel((x, y), (r, g, b, a))
    return im


def all_designs():
    stone = Image.open(io.BytesIO(vanilla_texture("stone")))
    deep = Image.open(io.BytesIO(vanilla_texture("deepslate")))
    planks = Image.open(io.BytesIO(vanilla_texture("dark_oak_planks")))
    log = Image.open(io.BytesIO(vanilla_texture("stripped_dark_oak_log")))
    d = {}
    for g in art.GEMS: d[g] = art.gem_icon(g)
    d["magic_crest"] = art.magic_crest()
    d["azoth_dagger"] = art.azoth_dagger()
    d["black_key"] = art.black_key()
    d["jeweled_sword_zelretch"] = art.zelretch()
    d["volumen_hydrargyrum"] = art.volumen()
    for i, gem in enumerate(("ruby", "sapphire", "topaz")):
        d[f"{gem}_ore"] = art.ore(stone, gem, i)
        d[f"deepslate_{gem}_ore"] = art.ore(deep, gem, i)
    d["table_top"] = art.table_top(planks)
    d["table_side"] = art.table_side(log)
    d["table_detail"] = art.table_detail()
    for i in range(4): d[f"prana_mote_{i}"] = art.prana_mote(i)
    for i in range(4): d[f"circuit_spark_{i}"] = art.circuit_spark(i)
    for i in range(4): d[f"gem_shard_{i}"] = art.gem_shard(i)
    for i in range(6): d[f"aria_glyph_{i}"] = art.aria_glyph(i)
    for i in range(4): d[f"mercury_drop_{i}"] = art.mercury_drop(i)
    for i in range(4): d[f"curse_smoke_{i}"] = art.curse_smoke(i)
    d["vfx_magic_circle"] = art.magic_circle()
    d["vfx_aria_ring"] = art.aria_ring()
    d["vfx_shockwave"] = art.shockwave()
    d["vfx_glow"] = art.glow()
    d["vfx_beam"] = art.beam()
    d["vfx_gandr_trail"] = art.gandr_trail()
    d["gandr_material"] = art.gandr_material()
    d["ruby_material"] = art.gem_material("ruby")
    for k in ("azoth_dagger", "black_key", "jeweled_sword_zelretch", "volumen_hydrargyrum"):
        d[f"{k}_material"] = art.code_material(k)
    return d


def main():
    out = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).parent / "preview.png")
    designs = all_designs()
    cell, cols = 136, 8
    rows = (len(designs) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * cell, rows * (cell + 14)), (44, 44, 52, 255))
    dr = ImageDraw.Draw(sheet)
    for i, (name, c) in enumerate(designs.items()):
        im = to_image(c)
        scale = max(1, 128 // max(c.w, c.h))
        im = im.resize((c.w * scale, c.h * scale), Image.NEAREST)
        x, y = (i % cols) * cell + 4, (i // cols) * (cell + 14) + 14
        if name.startswith(("prana", "circuit", "gem_shard", "aria", "vfx_magic", "vfx_shock", "vfx_glow")):
            bg = Image.new("RGBA", im.size, (20, 20, 28, 255)); sheet.alpha_composite(bg, (x, y))
        sheet.alpha_composite(im, (x, y))
        dr.text((x, y - 12), name[:21], fill="white")
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main()
