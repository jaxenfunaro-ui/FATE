"""Pixel designs for Fate: Magecraft's item and block textures.

Each sprite is a 16x16 grid of palette letters ('.' = transparent, or "keep the base image" for
ores). tools/blockbench/paint_in_blockbench.py feeds these to Blockbench, which paints them with its
own brush and exports the PNGs.

References used (browsed, not traced): Rin Tohsaka's faceted jewels; the Azoth Dagger (slim pale
violet blade, gold guard, purple grip, red pommel); Kirei's Black Keys (needle-thin silver blade,
tiny guard, short red hilt); Kayneth's Volumen Hydrargyrum (polished mercury sphere with whip
tendrils); the Jeweled Sword Zelretch (jagged prismatic crystal blade); Fate magic circles and
crests; Rin's Gandr (glowing crimson sphere, hot core, black-red spiral).
"""
from __future__ import annotations

import math

# --------------------------------------------------------------------------------------------
# Gems: three cuts, seven palettes. Letters: O outline, D dark facet, M mid, L light, T table,
# H highlight, G girdle, S sparkle.
# --------------------------------------------------------------------------------------------
BRILLIANT = [  # side profile: table, crown, girdle, pavilion point
    "................",
    "............S...",
    "....OOOOOOOO.S..",
    "...OLHTTTTLMO...",
    "..OLHTTTTTTLMO..",
    ".OLLLTTTTTLMMMO.",
    "OGGGGGGGGGGGGGGO",
    "OLLMMLMMMDMMDDDO",
    ".OLMMLMMMDMDDDO.",
    "..OLMLMMMDMDDO..",
    "...OLLMMMDDDO...",
    "....OLMMMDDO....",
    ".....OLMDDO.....",
    "......OMDO......",
    ".......OO.......",
    "................",
]

OVAL = [  # faceted cushion, top view: table, kite facets (K lines), light upper-left
    "................",
    ".....OOOOOO.....",
    "...OOLHHLLMOO...",
    "..OLHLKLLKMMDO..",
    ".OLHLLLKKMMMDDO.",
    ".OLLKTTTTTTKMDO.",
    "OLLLKTHTTTTKMDDO",
    "OLKKTTTTTTTTKKDO",
    "OLKKTTTTTTTTKKDO",
    "OMLMKTTTTTTKMDDO",
    ".OMMKTTTTTTKDDO.",
    ".OMMMDDKKDDDDDO.",
    "..OMMKDDDDKDDO..",
    "...OODDDDDDOO...",
    ".....OOOOOO.....",
    "................",
]

PEAR = [  # teardrop, top view
    "................",
    ".......OO.......",
    "......OHLO......",
    ".....OLHTMO.....",
    ".....OLTTMO.....",
    "....OLTTTTMO....",
    "....OLHTTTMO....",
    "...OLLTTTTMMO...",
    "...OLTTTTTTMO...",
    "..OLLTTTTTTMDO..",
    "..OLTTTTTTTMDO..",
    "..OMLTTTTTTMDO..",
    "..OMMTTTTTMDDO..",
    "...OMMMMMDDDO...",
    "....OODDDDOO....",
    "......OOOO......",
]

STEP = [  # emerald (step) cut, top view
    "................",
    "..............S.",
    "...OOOOOOOOOO...",
    "..OHLLLLLLLLMO..",
    ".OLHMMMMMMMMMDO.",
    ".OLMTTTTTTTTMDO.",
    ".OLMTHTTTTTTMDO.",
    ".OLMTTTTTTTTMDO.",
    ".OLMTTTTTTTTMDO.",
    ".OLMTTTTTTTTMDO.",
    ".OLMTTTTTTTTMDO.",
    ".OLMMMMMMMMMMDO.",
    "..OMDDDDDDDDDO..",
    "...OOOOOOOOOO...",
    "................",
    "................",
]

GEM_PALETTES = {
    "cut_quartz":   dict(K="#B3AFBD", O="#5A5560", D="#9C98A6", M="#C9C6D2", L="#E6E4EE", T="#F4F3F8", H="#FFFFFF", G="#FFFFFF", S="#FFFFFF"),
    "cut_diamond":  dict(K="#5FC0CE", O="#1E5E6E", D="#3FA6B8", M="#78D8E4", L="#B5F2F6", T="#DFFCFD", H="#FFFFFF", G="#EAFFFF", S="#FFFFFF"),
    "cut_amethyst": dict(K="#7E48BE", O="#3A1D5C", D="#6A35A3", M="#9A5FD6", L="#C69AF2", T="#B583EC", H="#F3E6FF", G="#E2CCFF", S="#FFFFFF"),
    "cut_emerald":  dict(K="#1A9E56", O="#0B4A2A", D="#148A4B", M="#22B865", L="#5FE39A", T="#3ACF7D", H="#D9FFE9", G="#B8F5D2", S="#FFFFFF"),
    "ruby":         dict(K="#B5163A", O="#4E0614", D="#9A0F2A", M="#D21E44", L="#FF5C7A", T="#EE3557", H="#FFE0E6", G="#FFB3C1", S="#FFFFFF"),
    "sapphire":     dict(K="#244FBF", O="#0D1F5C", D="#1A3C9E", M="#2F62D6", L="#6E9BFF", T="#4A7EF0", H="#E4EDFF", G="#B9CEFF", S="#FFFFFF"),
    "topaz":        dict(K="#CF7F14", O="#6A3A05", D="#B5650C", M="#E89A1E", L="#FFC95C", T="#F7B43A", H="#FFF4D6", G="#FFE2A3", S="#FFFFFF"),
}
GEM_CUTS = {
    "cut_quartz": BRILLIANT, "cut_diamond": BRILLIANT, "cut_amethyst": PEAR, "cut_emerald": STEP,
    "ruby": OVAL, "sapphire": OVAL, "topaz": OVAL,
}

# --------------------------------------------------------------------------------------------
# Mystic Codes (handheld: tip top-right, pommel bottom-left, like vanilla swords)
# --------------------------------------------------------------------------------------------
AZOTH_DAGGER = ([
    "................",
    ".............OO.",
    "............OWAO",
    "...........OWACO",
    "..........OWACO.",
    ".........OWACO..",
    "........OWACO...",
    ".......OWACO....",
    "..OO..OWACO.....",
    "..OYYOWACO......",
    "...OYYACO.......",
    "....OPYYO.......",
    "...OPpOYYO......",
    "..OPpO..OO......",
    ".ORrO...........",
    ".OOO............",
], dict(O="#1C1028", W="#F6F0FF", A="#CDB8F2", C="#8A5CD0", Y="#E8C24A", P="#5A2E7A", p="#3A1A52", R="#E0284A", r="#8E0F2A"))

BLACK_KEY = ([
    "..............OO",
    ".............OSO",
    "............OSsO",
    "...........OSsO.",
    "..........OSsO..",
    ".........OSsO...",
    "........OSsO....",
    ".......OSsO.....",
    "......OSsO......",
    "..OO.OSsO.......",
    "..OGGSsO........",
    "...OGGO.........",
    "...OHGGO........",
    "..OHhO.OO.......",
    ".OHhO...........",
    ".OOO............",
], dict(O="#22262E", S="#F2F4F8", s="#9AA3B0", G="#C9CFD8", H="#8A1420", h="#4E0A12"))

ZELRETCH = ([
    "..............O.",
    ".............OXO",
    "............OXxO",
    "...........OXxcO",
    "..........OXxcRO",
    ".........OXxcO..",
    "........OXxcYO..",
    ".......OXxcO....",
    "......OXxcBO....",
    "..OO.OXxcO......",
    "..OGGXxcO.......",
    "...OGGcO........",
    "...ODGGO........",
    "..ODdO.OO.......",
    ".OKdO...........",
    ".OOO............",
], dict(O="#2A2438", X="#FFFFFF", x="#D8F4FF", c="#A9B8F0", R="#FF6A8A", Y="#FFE066", B="#6AC8FF",
        G="#E3B341", D="#2A2238", d="#15111F", K="#9FF3FF"))

VOLUMEN = ([  # mercury sphere: sky reflection, dark horizon band, ground glint, whip tendril + droplet
    "...........OO...",
    "..........OSSO..",
    "....OOOOO.OSO...",
    "..OOHHLLLOSO....",
    ".OHHHLLLLMSO....",
    ".OHHLLLLLMMO....",
    "OLLLLLLMMMMDO...",
    "OKKKKKKKKKKKO...",
    "OMMMMMMMMMDDO...",
    "OMRRMMMMMDDDO...",
    ".OMRRMMMDDDO....",
    ".OMMMMMDDDKO....",
    "..OOMDDDKOO..OO.",
    "....OOOOO...OSO.",
    ".............OO.",
    "................",
], dict(O="#262A31", H="#FFFFFF", L="#DDE6F0", M="#9AA4B0", D="#67707C", K="#3A404A", R="#C8D0DA", S="#D0D8E0"))

def magic_crest() -> dict[tuple[int, int], str]:
    """A grafted crest as a sigil: dark crimson disc, glowing green outer ring, inner ring,
    four-point star with a bright core (the circuit pattern lighting up under the skin)."""
    O, d, G, g, H = "#12070A", "#3A0E18", "#3BE8A0", "#1C8A5E", "#CFFFEA"
    px: dict[tuple[int, int], str] = {}
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - cx, y - cy)
            if r > 7.6: continue
            if r > 6.8: c = O
            elif r > 5.6: c = G if (x + y) % 2 else g
            elif r > 5.0: c = O
            elif 2.6 < r < 3.4: c = g
            else: c = d
            px[(x, y)] = c
    # four-point star: arms along the axes, tapering, meeting in a bright core
    for t in range(1, 5):  # arms: up, down, left, right from the 2x2 centre
        for (x, y) in ((7, 7 - t), (8, 7 - t), (7, 8 + t), (8, 8 + t), (7 - t, 7), (7 - t, 8), (8 + t, 7), (8 + t, 8)):
            if t <= 2 or (x in (7, 8) and t == 3) or (y in (7, 8) and t == 3):
                px[(x, y)] = G
    for (x, y) in ((7, 3), (8, 3), (7, 12), (8, 12), (3, 7), (3, 8), (12, 7), (12, 8)):
        px[(x, y)] = g
    for (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)):
        px[(x, y)] = H
    return px


def gandr_orb() -> dict[tuple[int, int], str]:
    """Glowing crimson sphere, hot pale core, broken black-red spiral ring, trailing wisp."""
    px: dict[tuple[int, int], str] = {}
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            ang = math.atan2(y - cy, x - cx)
            if d < 1.6: c = "#FFF0F2"
            elif d < 2.7: c = "#FF8A9A"
            elif d < 3.9: c = "#F02848"
            elif d < 4.9: c = "#B5122E"
            elif d < 5.8: c = "#6E0716"
            elif d < 6.9:
                # spiral: the ring is only drawn where the swirl passes
                if math.sin(ang * 2 - d * 1.6) > -0.1: c = "#2A0508" if (x + y) % 3 else "#5A0A16"
                else: continue
            else: continue
            px[(x, y)] = c
    for (x, y) in [(5, 4), (4, 5)]: px[(x, y)] = "#FFFFFF"
    for (x, y), c in {(13, 12): "#5A0A16", (14, 13): "#2A0508", (12, 13): "#5A0A16", (13, 14): "#2A0508"}.items():
        px[(x, y)] = c
    return px


# --------------------------------------------------------------------------------------------
# Ores: gem clusters over the vanilla stone / deepslate base (letters from the gem palette)
# --------------------------------------------------------------------------------------------
ORE_CLUSTERS = [
    "................",
    "..DM............",
    ".DLHM......DM...",
    "..MD......DLHD..",
    "...........MD...",
    "................",
    "......DM........",
    ".....DLHM.......",
    "......MDD.....D.",
    ".............DLM",
    "..D...........M.",
    ".DLM............",
    "..MHD.....DMD...",
    "...D.....DLHMD..",
    "..........MDD...",
    "................",
]


def grid_pixels(grid: list[str], palette: dict[str, str]) -> dict[tuple[int, int], str]:
    assert len(grid) == 16 and all(len(r) == 16 for r in grid), "sprites are 16x16"
    out = {}
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            out[(x, y)] = palette[ch]
    return out


def item_sprites() -> dict[str, dict[tuple[int, int], str]]:
    s = {name: grid_pixels(GEM_CUTS[name], pal) for name, pal in GEM_PALETTES.items()}
    s["azoth_dagger"] = grid_pixels(*AZOTH_DAGGER)
    s["black_key"] = grid_pixels(*BLACK_KEY)
    s["jeweled_sword_zelretch"] = grid_pixels(*ZELRETCH)
    s["volumen_hydrargyrum"] = grid_pixels(*VOLUMEN)
    s["magic_crest"] = magic_crest()
    s["gandr_orb"] = gandr_orb()
    return s


def ore_overlays() -> dict[str, tuple[str, dict[tuple[int, int], str]]]:
    """name -> (vanilla base texture, overlay pixels)."""
    out = {}
    layouts = {
        "ruby": ORE_CLUSTERS,
        "sapphire": [row[::-1] for row in ORE_CLUSTERS],                               # mirrored
        "topaz": ["".join(ORE_CLUSTERS[15 - x][y] for x in range(16)) for y in range(16)],  # rotated
    }
    for gem in ("ruby", "sapphire", "topaz"):
        pal = GEM_PALETTES[gem]
        overlay = grid_pixels(layouts[gem], {k: pal[k] for k in "DMLH"})
        out[f"{gem}_ore"] = ("stone", overlay)
        out[f"deepslate_{gem}_ore"] = ("deepslate", overlay)
    return out
