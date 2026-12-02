"""Thin faces of the Phase 10 mob rigs: Blockbench's UV packer gives every face at least one whole
UV pixel, which stretches the rims of parts thinner than one unit to twice the texel density of
everything else. The textures are painted at 2 px per UV unit, so a rim can take just the part of
its island that matches its real size. Run after exporting from Blockbench (idempotent).

    python tools/blockbench/phase10_fix_thin_uv.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/fatemagecraft/geckolib/models/entity"
AXES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}

for mob in ("the_dead", "ghoul", "dead_apostle", "executor", "priest", "ciel", "narbareck", "michael_roa",
            "association_clerk", "enforcer", "heretic_magus", "nrvnqsr_chaos", "chaos_hound", "chaos_wolf", "chaos_leopard",
            "chaos_crow", "chaos_unicorn", "chaos_wyrm", "chaos_crab_spider", "chaos_beast_999"):
    path = ROOT / f"{mob}.geo.json"
    geo = json.loads(path.read_text(encoding="utf-8"))
    fixed = 0
    for bone in geo["minecraft:geometry"][0]["bones"]:
        for cube in bone.get("cubes", []):
            if isinstance(cube["uv"], list):
                continue   # box UV: whole-unit cubes
            for face, axes in AXES.items():
                uv = cube["uv"].get(face)
                if not uv:
                    continue
                for k, axis in enumerate(axes):
                    size = cube["size"][axis]
                    if 0 < size < 1 and abs(uv["uv_size"][k]) > size + 1e-6:
                        uv["uv_size"][k] = size if uv["uv_size"][k] > 0 else -size
                        fixed += 1
    path.write_text(json.dumps(geo, indent=1), encoding="utf-8")
    print(mob, "thin faces fitted:", fixed)
