#!/usr/bin/env python3
"""Einzbern wire filigree textures for the copilot-built wire familiars (Storch Ritter, Zähre, Irisviel's eagle).

    python tools/blockbench/wire_filigree.py <uv_layout.json> <out.png> [px_per_unit] [glow #rrggbb] [core #rrggbb]

Default colours are the Storch Ritter's cyan; Zähre passes its pale blue-white, the eagle #6e9cff / #e6f0ff.

The layout JSON is dumped from the Blockbench project ({uv: [w, h], cubes: [{name, faces: {face: [u0, v0, u1, v1]}}]}).
Canon (TYPE-MOON wiki: "Storch Ritter.png", "Storch Rider guide.gif", "Deactivated Storch Ritter.png"):
Illya's familiars are glowing cyan-white wire, each feather a pointed wire outline filled with spiral
filigree, see-through between the wires. So every face is transparent except the wires:
- feather plates (up/down faces): a pointed feather outline, its shaft, and spirals along it;
- body cages: a rounded outline per face with spirals inside;
- beaks, shanks and talons: solid wire; the thin edges of the plates stay empty, so a feather's outline is its silhouette.
Also writes <out>_glowmask.png (the same wires), so GeckoLib's glow layer renders them full-bright.
"""
from __future__ import annotations

import json
import math
import sys

from PIL import Image, ImageDraw

SOLID = ("beak", "shank", "talon")   # thin parts drawn as solid wire
CORE = (236, 255, 252, 255)   # white-hot wire core
GLOW = (110, 236, 226, 255)   # cyan wire edge


def wire(d: ImageDraw.ImageDraw, pts, w: int):
    """A glowing wire: a cyan stroke with a white core."""
    if len(pts) < 2:
        return
    d.line(pts, fill=GLOW, width=w + 1, joint="curve")
    if w > 1:
        d.line(pts, fill=CORE, width=max(1, w - 1), joint="curve")


def spiral(cx, cy, r, turns=1.6, flip=False, n=28):
    pts = []
    for i in range(n + 1):
        t = i / n
        a = t * turns * 2 * math.pi * (-1 if flip else 1)
        rr = r * (1 - 0.8 * t)
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return pts


def feather(d, x0, y0, x1, y1, w):
    """Pointed feather along the longer side of the rect: outline, shaft and spirals."""
    W, H = x1 - x0, y1 - y0
    along_x = W >= H
    L, B = (W, H) if along_x else (H, W)

    def P(s, t):  # s along the feather 0..1, t across -1..1
        u = s * (L - 1)
        v = (t * 0.5 + 0.5) * (B - 1)
        return (x0 + u, y0 + v) if along_x else (x0 + v, y0 + u)

    outline = [P(s, math.sin(math.pi * min(1, s * 1.15)) ** 0.7) for s in (i / 24 for i in range(25))]
    outline += [P(s, -math.sin(math.pi * min(1, s * 1.15)) ** 0.7) for s in (1 - i / 24 for i in range(25))]
    wire(d, outline, w)
    wire(d, [P(0.04, 0), P(0.96, 0)], max(1, w - 1))
    r = max(2.0, B * 0.2)
    k = max(1, int(L / (B * 0.9)))
    for i in range(k):
        s = (i + 0.6) / (k + 0.4)
        for side in (-1, 1):
            cx, cy = P(s, side * 0.42)
            wire(d, spiral(cx, cy, r, flip=side < 0), 1)


def cage(d, x0, y0, x1, y1, w):
    """A body-cage face: rounded outline and a pair of spirals."""
    W, H = x1 - x0, y1 - y0
    rad = min(W, H) * 0.3
    d.rounded_rectangle([x0, y0, x1 - 1, y1 - 1], radius=rad, outline=GLOW, width=w + 1)
    d.rounded_rectangle([x0 + 1, y0 + 1, x1 - 2, y1 - 2], radius=max(1, rad - 1), outline=CORE, width=max(1, w - 1))
    r = min(W, H) * 0.22
    wire(d, spiral(x0 + W * 0.33, y0 + H * 0.5, r), 1)
    wire(d, spiral(x0 + W * 0.67, y0 + H * 0.5, r, flip=True), 1)


def build(layout: dict, ppu: int) -> Image.Image:
    uw, uh = layout["uv"]
    img = Image.new("RGBA", (uw * ppu, uh * ppu), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    w = max(2, ppu // 3)
    for c in layout["cubes"]:
        name = c["name"]
        for face, uv in c["faces"].items():
            u0, v0, u1, v1 = (min(uv[0], uv[2]), min(uv[1], uv[3]), max(uv[0], uv[2]), max(uv[1], uv[3]))
            x0, y0, x1, y1 = round(u0 * ppu), round(v0 * ppu), round(u1 * ppu), round(v1 * ppu)
            if x1 - x0 < 2 or y1 - y0 < 2:
                continue
            flat = face in ("up", "down")
            if "cage" in name:
                cage(d, x0, y0, x1, y1, w)
            elif name.startswith(SOLID):
                d.rectangle([x0, y0, x1 - 1, y1 - 1], fill=GLOW)
            elif flat:
                feather(d, x0, y0, x1, y1, w)
            # plate edges stay transparent
    return img


def self_check():
    img = build({"uv": [8, 4], "cubes": [{"name": "primary", "faces": {"up": [0, 0, 6, 2]}},
                                         {"name": "body_cage", "faces": {"north": [6, 0, 8, 2]}}]}, 8)
    a = img.getchannel("A")
    assert a.getpixel((24, 8)) == 255, "feather shaft drawn"
    assert a.getpixel((1, 1)) == 0, "outside the feather is transparent"
    assert 0 < sum(1 for p in a.get_flattened_data() if p) < a.width * a.height * 0.6, "wires, not a filled plate"


if __name__ == "__main__":
    self_check()
    layout = json.load(open(sys.argv[1], encoding="utf-8"))
    ppu = int(sys.argv[3]) if len(sys.argv) > 3 else 8
    out = sys.argv[2]
    hexc = lambda h: tuple(int(h.lstrip("#")[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    if len(sys.argv) > 4:
        GLOW = hexc(sys.argv[4])
    if len(sys.argv) > 5:
        CORE = hexc(sys.argv[5])
    img = build(layout, ppu)
    img.save(out)
    img.save(out.replace(".png", "_glowmask.png"))
    print(out, img.size)
