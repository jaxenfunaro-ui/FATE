#!/usr/bin/env python3
"""Silhouette match for an OBJ mesh model against a reference image: the copilot's
compare_reference for meshes (it only scores cubes).

The model is projected straight on (looking down -Z, as the item is seen in the hand and on the
sprite diagonal), the reference's alpha (or non-white) mask is taken, both are cropped to their
bounding boxes and scaled to the same box, and the overlap is scored as IoU. A composite is written
[reference | model | overlay]: white = match, red = reference only (missing mass), blue = model only.

    python tools/blockbench/silhouette.py model.obj reference.png out.png
"""
from __future__ import annotations

import sys

from PIL import Image, ImageDraw

N = 512


def model_mask(obj_path):
    verts, faces = [], []
    for line in open(obj_path, encoding="utf-8"):
        p = line.split()
        if not p:
            continue
        if p[0] == "v":
            verts.append((float(p[1]), float(p[2])))
        elif p[0] == "f":
            faces.append([int(q.split("/")[0]) - 1 for q in p[1:]])
    xs = [v[0] for v in verts]; ys = [v[1] for v in verts]
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    k = (N - 1) / max(x1 - x0, y1 - y0)
    im = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(im)
    for f in faces:
        d.polygon([((verts[i][0] - x0) * k, (y1 - verts[i][1]) * k) for i in f], fill=255)
    return im.crop(im.getbbox())


def ref_mask(path):
    im = Image.open(path).convert("RGBA")
    a = im.getchannel("A")
    if a.getextrema()[0] == 255:   # opaque: take what is not near-white
        g = im.convert("L")
        a = g.point(lambda v: 255 if v < 235 else 0)
    else:
        a = a.point(lambda v: 255 if v > 128 else 0)
    return a.crop(a.getbbox())


def fit(m):
    w, h = m.size
    k = (N - 1) / max(w, h)
    out = Image.new("L", (N, N), 0)
    out.paste(m.resize((max(1, round(w * k)), max(1, round(h * k)))), (0, 0))
    return out


def main(obj, ref, out):
    a, b = fit(ref_mask(ref)), fit(model_mask(obj))
    pa, pb = a.load(), b.load()
    inter = union = ref_only = model_only = 0
    comp = Image.new("RGB", (N * 3, N), (24, 24, 28))
    pc = comp.load()
    for y in range(N):
        for x in range(N):
            r, m = pa[x, y] > 0, pb[x, y] > 0
            if r: pc[x, y] = (220, 220, 220)
            if m: pc[N + x, y] = (220, 220, 220)
            if r and m: inter += 1; pc[2 * N + x, y] = (240, 240, 240)
            elif r: ref_only += 1; pc[2 * N + x, y] = (220, 40, 40)
            elif m: model_only += 1; pc[2 * N + x, y] = (60, 100, 240)
            union += r or m
    comp.save(out)
    print(f"match {100 * inter / union:.1f}%  reference-only {100 * ref_only / union:.1f}%  model-only {100 * model_only / union:.1f}%")


if __name__ == "__main__":
    main(*sys.argv[1:4])
