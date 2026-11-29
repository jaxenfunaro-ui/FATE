"""Minimal MCP client for Blockbench's MCP plugin (http://localhost:3000/bb-mcp), plus helpers
shared by the asset scripts. Blockbench must be running with the plugin enabled."""
from __future__ import annotations

import base64
import sys
import json
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from fate_paths import OUT  # noqa: E402
URL = "http://localhost:3000/bb-mcp"


def vanilla_texture(name: str) -> bytes:
    """A vanilla block texture, read from the Minecraft jar the Gradle build already set up
    (Mojang's art is not redistributed in this repo). Run any gradlew task once first."""
    jars = sorted((OUT / "build/moddev/artifacts").glob("minecraft-patched-*-merged.jar"))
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


def export_png(bb: Blockbench, texture: str) -> bytes:
    res = bb.call("get_texture", texture=texture)
    img = next(c for c in res["content"] if c.get("type") == "image")
    return base64.b64decode(img["data"])
