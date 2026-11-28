#!/usr/bin/env python3
"""Paints the designs in sprites.py inside Blockbench and exports them into the mod.

Needs Blockbench running with the MCP plugin (http://localhost:3000/bb-mcp). Creates a project,
paints every texture with Blockbench's own brush, exports the PNGs into
src/main/resources/assets/fatemagecraft/textures/, verifies every pixel against the design, and
saves the editable project to tools/blockbench/<project>.bbmodel.

    python tools/blockbench/paint_in_blockbench.py
"""
from __future__ import annotations

import base64
import io
import json
import sys
import urllib.request
import zipfile
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import sprites  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
TEXTURES = ROOT / "src/main/resources/assets/fatemagecraft/textures"
URL = "http://localhost:3000/bb-mcp"


def vanilla_texture(name: str) -> bytes:
    """A vanilla block texture, read from the Minecraft jar the Gradle build already set up
    (Mojang's art is not redistributed in this repo). Run any gradlew task once first."""
    jars = sorted((ROOT / "build/moddev/artifacts").glob("minecraft-patched-*-merged.jar"))
    if not jars:
        raise FileNotFoundError("run ./gradlew build once so build/moddev/artifacts has the Minecraft jar")
    with zipfile.ZipFile(jars[-1]) as z:
        return z.read(f"assets/minecraft/textures/block/{name}.png")


class Blockbench:
    def __init__(self):
        self.session = None
        self.next_id = 1
        resp, headers = self._post({"jsonrpc": "2.0", "id": 0, "method": "initialize", "params": {
            "protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "fatemagecraft-painter", "version": "1"}}})
        self.session = headers.get("mcp-session-id")
        self._post({"jsonrpc": "2.0", "method": "notifications/initialized"})

    def _post(self, body):
        req = urllib.request.Request(URL, data=json.dumps(body).encode(), method="POST", headers={
            "Content-Type": "application/json", "Accept": "application/json, text/event-stream",
            **({"mcp-session-id": self.session} if self.session else {})})
        with urllib.request.urlopen(req, timeout=120) as r:
            raw = r.read().decode("utf-8")
            headers = {k.lower(): v for k, v in r.headers.items()}
        for line in raw.splitlines():
            if line.startswith("data: "):
                raw = line[6:]
                break
        return (json.loads(raw) if raw.strip().startswith("{") else None), headers

    def call(self, tool, **args):
        self.next_id += 1
        resp, _ = self._post({"jsonrpc": "2.0", "id": self.next_id, "method": "tools/call",
                              "params": {"name": tool, "arguments": args}})
        result = resp.get("result") or {}
        if result.get("isError") or "error" in resp:
            raise RuntimeError(f"{tool} failed: {json.dumps(resp)[:500]}")
        return result

    def read_resource(self, uri):
        self.next_id += 1
        resp, _ = self._post({"jsonrpc": "2.0", "id": self.next_id, "method": "resources/read", "params": {"uri": uri}})
        return resp["result"]["contents"][0]["text"]


def paint(bb: Blockbench, texture: str, pixels: dict[tuple[int, int], str]):
    by_color = defaultdict(list)
    for (x, y), c in pixels.items():
        by_color[c].append({"x": x + 0.5, "y": y + 0.5})
    for color, pts in by_color.items():
        bb.call("paint_with_brush", texture_id=texture, coordinates=pts, connect_strokes=False,
                brush_settings={"color": color, "size": 1, "shape": "square", "opacity": 255, "softness": 0,
                                "blend_mode": "default"})


def export_png(bb: Blockbench, texture: str) -> bytes:
    res = bb.call("get_texture", texture=texture)
    img = next(c for c in res["content"] if c.get("type") == "image")
    return base64.b64decode(img["data"])


def check(png: bytes, expected: dict[tuple[int, int], str], base: bytes | None) -> list:
    from PIL import Image
    im = Image.open(io.BytesIO(png)).convert("RGBA")
    ref = Image.open(io.BytesIO(base)).convert("RGBA") if base else None
    bad = []
    for y in range(16):
        for x in range(16):
            got = im.getpixel((x, y))
            if (x, y) in expected:
                h = expected[(x, y)]
                want = (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), 255)
            else:
                want = ref.getpixel((x, y)) if ref else None
            if want is None:
                if got[3] != 0: bad.append((x, y, got, "transparent"))
            elif got != want:
                bad.append((x, y, got, want))
    return bad


def main() -> int:
    bb = Blockbench()
    project = bb.call("create_project", name="fatemagecraft_textures", format="java_block")
    uri = next(c["uri"] for c in project["content"] if c.get("type") == "resource_link")

    jobs = []  # (texture name, out path, pixels, base png bytes or None)
    for name, px in sprites.item_sprites().items():
        bb.call("create_texture", name=name, width=16, height=16, fill_color=[0, 0, 0, 0])
        jobs.append((name, TEXTURES / "item" / f"{name}.png", px, None))
    for name, (base, px) in sprites.ore_overlays().items():
        base_png = vanilla_texture(base)
        data_url = "data:image/png;base64," + base64.b64encode(base_png).decode()
        bb.call("create_texture", name=name, data=data_url)
        jobs.append((name, TEXTURES / "block" / f"{name}.png", px, base_png))

    failures = 0
    for name, out, px, base in jobs:
        paint(bb, name, px)
        png = export_png(bb, name)
        bad = check(png, px, base)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(png)
        status = "ok" if not bad else f"{len(bad)} pixels differ, e.g. {bad[:3]}"
        failures += bool(bad)
        print(f"{name:26s} {status}")

    bbmodel = bb.read_resource(uri)
    (Path(__file__).parent / "fatemagecraft_textures.bbmodel").write_text(bbmodel, encoding="utf-8")
    print(f"\nsaved tools/blockbench/fatemagecraft_textures.bbmodel ({len(bbmodel)} bytes)")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
