"""Generates placeholder pixel-art textures for Fate: Magecraft. Run from the repo root."""
import os, random
from PIL import Image

OUT = "src/main/resources/assets/fatemagecraft/textures"
VANILLA = os.environ.get("VANILLA_ASSETS", "/tmp/src/assets/minecraft/textures")
os.makedirs(f"{OUT}/item", exist_ok=True)
os.makedirs(f"{OUT}/block", exist_ok=True)

def hexc(h, a=255): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)
def shade(c, f): return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)

GEMS = {"cut_quartz": 0xE8E2D8, "cut_amethyst": 0xA46BE0, "topaz": 0xE8A83A, "cut_emerald": 0x3ACF72,
        "sapphire": 0x3A63E0, "ruby": 0xE0304A, "cut_diamond": 0xBFF4F2}

# Brilliant-cut silhouette: 0 = empty, 1 = outline, 2 = dark facet, 3 = mid, 4 = light, 5 = highlight
GEM = [
 "0000000000000000",
 "0000000000000000",
 "0000111111110000",
 "0001554444331000",
 "0015444443333100",
 "0154444433333310",
 "1111111111111111",
 "0133344443332210",
 "0013334443322100",
 "0001333442221000",
 "0000133432210000",
 "0000013322100000",
 "0000001321000000",
 "0000000110000000",
 "0000000000000000",
 "0000000000000000"]

def gem(name, color):
    base = hexc(color)
    pal = {"1": shade(base, 0.35), "2": shade(base, 0.6), "3": shade(base, 0.85), "4": base,
           "5": (255, 255, 255, 255)}
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(GEM):
        for x, ch in enumerate(row):
            if ch != "0": img.putpixel((x, y), pal[ch])
    img.save(f"{OUT}/item/{name}.png")

for n, c in GEMS.items(): gem(n, c)

def ore(name, base_tex, color, seed):
    img = Image.open(f"{VANILLA}/block/{base_tex}.png").convert("RGBA")
    rnd = random.Random(seed)
    base = hexc(color)
    for _ in range(6):
        x, y = rnd.randint(1, 13), rnd.randint(1, 13)
        img.putpixel((x, y), shade(base, 0.6)); img.putpixel((x + 1, y), base)
        img.putpixel((x, y + 1), base); img.putpixel((x + 1, y + 1), shade(base, 1.3))
    img.save(f"{OUT}/block/{name}.png")

for gemname, color, seed in (("ruby", 0xE0304A, 1), ("sapphire", 0x3A63E0, 2), ("topaz", 0xE8A83A, 3)):
    ore(f"{gemname}_ore", "stone", color, seed)
    ore(f"deepslate_{gemname}_ore", "deepslate", color, seed + 10)

def sprite(name, rows, pal):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal: img.putpixel((x, y), pal[ch])
    img.save(f"{OUT}/item/{name}.png")

# Azoth dagger: short silver blade, red-gold hilt with a small gem.
sprite("azoth_dagger", [
 "................",
 "..............W.",
 ".............WS.",
 "............WSd.",
 "...........WSd..",
 "..........WSd...",
 ".........WSd....",
 "........WSd.....",
 "....G..WSd......",
 ".....GRSd.......",
 "......RRG.......",
 ".....RrR........",
 "....RrR.G.......",
 "...RrR..........",
 "..GrR...........",
 "................"],
 {"W": (240, 244, 250, 255), "S": (186, 194, 206, 255), "d": (110, 118, 132, 255),
  "G": (232, 196, 80, 255), "R": (150, 30, 40, 255), "r": (210, 60, 70, 255)})

# Jeweled Sword Zelretch: blade of prismatic jewel segments.
sprite("jeweled_sword_zelretch", [
 "..............A.",
 ".............AB.",
 "............ACB.",
 "...........ADC..",
 "..........AED...",
 ".........AFE....",
 "........AAF.....",
 ".......ABA......",
 "...G..ACB.......",
 "....GACB........",
 ".....GG.........",
 "....KGKG........",
 "...KK..G........",
 "..KK............",
 ".GK.............",
 "................"],
 {"A": (255, 255, 255, 255), "B": (255, 120, 160, 255), "C": (140, 170, 255, 255), "D": (120, 240, 200, 255),
  "E": (250, 220, 110, 255), "F": (200, 140, 255, 255), "G": (220, 180, 70, 255), "K": (60, 40, 70, 255)})

# Black Key: long thin silver blade, cross-shaped black hilt.
sprite("black_key", [
 "...............W",
 "..............WS",
 ".............WS.",
 "............WS..",
 "...........WS...",
 "..........WS....",
 ".........WS.....",
 "........WS......",
 ".......WS.......",
 "...B..WS........",
 "....BWS.........",
 ".....BB.........",
 "....BbB.B.......",
 "...Bb...........",
 "..Bb............",
 ".B.............."],
 {"W": (236, 240, 246, 255), "S": (150, 158, 172, 255), "B": (24, 22, 30, 255), "b": (70, 64, 84, 255)})

# Volumen Hydrargyrum: a sphere of mercury in a glass flask.
sprite("volumen_hydrargyrum", [
 "................",
 "......GGGG......",
 "......G..G......",
 "......GccG......",
 ".....GG..GG.....",
 "....G......G....",
 "...G.MMMMMM.G...",
 "..G.MWWMMMMm.G..",
 "..G.MWMMMMMm.G..",
 "..G.MMMMMMmm.G..",
 "..G.MMMMMmmm.G..",
 "...G.MmmmmmG....",
 "....GG....GG....",
 "......GGGG......",
 "................",
 "................"],
 {"G": (200, 225, 235, 160), "c": (120, 80, 50, 255), "M": (196, 204, 214, 255), "m": (130, 138, 150, 255),
  "W": (255, 255, 255, 255)})
print("textures written")
