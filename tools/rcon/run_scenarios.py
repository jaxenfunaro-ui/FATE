#!/usr/bin/env python3
"""Headless scenario runner for Fate: Magecraft.

Starts the `headlessServer` Gradle run (game directory `run-server/`, a fresh flat world), waits
for RCON, plays the scenarios in scenarios.json against the live server, prints PASS/FAIL per
step, stops the server and exits non-zero on any failure.

No player is online, so scenarios exercise world behaviour: entities, projectiles, effects, item
components, loot and timing. Player-driven Magecraft is covered by `gradlew runGameTestServer`.

Usage (repo root, JAVA_HOME pointing at a JDK 25):
    python tools/rcon/run_scenarios.py                 # all scenarios
    python tools/rcon/run_scenarios.py gandr black_key # only scenarios whose name contains a filter
    python tools/rcon/run_scenarios.py --keep-world    # reuse run-server/world
    python tools/rcon/run_scenarios.py --attach        # use a server that is already running

Scenario step keys (scenarios.json):
    cmd      command to send (no leading slash). {name} / {name+N} / {name-N} insert captured ints.
    expect   regex the reply must match (search).        reject  regex the reply must NOT match.
    capture  {"name": "...", "regex": "..."}: store the first group as an int.
    wait     seconds to sleep after the step.
"""
from __future__ import annotations

import json
import os
import re
import secrets
import shutil
import socket
import struct
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from fate_paths import OUT  # noqa: E402
SERVER_DIR = OUT / "run-server"
SCENARIOS = Path(__file__).with_name("scenarios.json")
LOG = SERVER_DIR / "headless.log"
RCON_PORT = 25575
START_TIMEOUT = 900  # first run decompiles Minecraft


# --------------------------------------------------------------------------------------------
# RCON (https://minecraft.wiki/w/RCON): little-endian int32 length, id, type, body, two NULs
# --------------------------------------------------------------------------------------------
class Rcon:
    LOGIN, COMMAND = 3, 2

    def __init__(self, host: str, port: int, password: str):
        self.sock = socket.create_connection((host, port), timeout=15)
        self.next_id = 1
        if self._request(self.LOGIN, password)[0] == -1:
            raise RuntimeError("RCON login refused")

    def _request(self, kind: int, body: str) -> tuple[int, str]:
        rid = self.next_id
        self.next_id += 1
        payload = struct.pack("<ii", rid, kind) + body.encode("utf-8") + b"\x00\x00"
        self.sock.sendall(struct.pack("<i", len(payload)) + payload)
        size = struct.unpack("<i", self._read(4))[0]
        data = self._read(size)
        resp_id = struct.unpack("<i", data[:4])[0]
        return resp_id, data[8:-2].decode("utf-8", "replace")

    def _read(self, n: int) -> bytes:
        buf = b""
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                raise ConnectionError("RCON connection closed")
            buf += chunk
        return buf

    def command(self, cmd: str) -> str:
        return self._request(self.COMMAND, cmd)[1]

    def close(self):
        self.sock.close()


# --------------------------------------------------------------------------------------------
# Server lifecycle
# --------------------------------------------------------------------------------------------
def prepare_server_dir(password: str, keep_world: bool):
    SERVER_DIR.mkdir(exist_ok=True)
    (SERVER_DIR / "eula.txt").write_text("eula=true\n")
    level = "world"
    props_file = SERVER_DIR / "server.properties"
    if keep_world and props_file.exists():
        m = re.search(r"level-name=(.*)", props_file.read_text())
        level = m.group(1).strip() if m else level
    if not keep_world:
        # A fresh folder per run. Old ones are removed best-effort: OneDrive can briefly lock
        # files in a world that was just closed, so a failed delete must not stop the run.
        for old in SERVER_DIR.glob("world*"):
            shutil.rmtree(old, ignore_errors=True)
        level = f"world-{int(time.time())}"
    props = {
        "level-name": level,
        "enable-rcon": "true",
        "rcon.port": str(RCON_PORT),
        "rcon.password": password,
        "broadcast-rcon-to-ops": "false",
        "online-mode": "false",
        "level-type": "minecraft\\:flat",
        "generate-structures": "false",
        "spawn-protection": "0",
        "pause-when-empty-seconds": "0",   # otherwise the world freezes 60 s after start
        "difficulty": "normal",
        "spawn-monsters": "false",
        "spawn-animals": "false",
        "view-distance": "4",
        "simulation-distance": "4",
        "level-seed": "20261128",
        "motd": "Fate Magecraft headless test",
    }
    (SERVER_DIR / "server.properties").write_text("".join(f"{k}={v}\n" for k, v in props.items()))


def start_server() -> subprocess.Popen:
    gradlew = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    if OUT == ROOT:  # building inside OneDrive: clear outputs it may have turned into placeholders
        for d in ("build/classes", "build/resources"):
            shutil.rmtree(ROOT / d, ignore_errors=True)
    log = open(LOG, "w", encoding="utf-8", errors="replace")
    flags = subprocess.CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0
    return subprocess.Popen([str(gradlew), "runHeadlessServer", "--console=plain"], cwd=ROOT,
                            stdout=log, stderr=subprocess.STDOUT, creationflags=flags)


def wait_for_rcon(proc: subprocess.Popen | None, password: str) -> Rcon:
    deadline = time.time() + START_TIMEOUT
    while time.time() < deadline:
        if proc is not None and proc.poll() is not None:
            raise RuntimeError(f"server exited early (code {proc.returncode}); see {LOG}")
        try:
            return Rcon("127.0.0.1", RCON_PORT, password)
        except OSError:
            time.sleep(2)
    raise TimeoutError(f"RCON did not come up within {START_TIMEOUT}s; see {LOG}")


def stop_server(proc: subprocess.Popen | None, rcon: Rcon | None):
    if rcon is not None:
        try:
            rcon.command("stop")
        except OSError:
            pass
        rcon.close()
    if proc is None:
        return
    try:
        proc.wait(timeout=60)
    except subprocess.TimeoutExpired:
        if os.name == "nt":
            subprocess.run(["taskkill", "/T", "/F", "/PID", str(proc.pid)], capture_output=True)
        else:
            proc.kill()


# --------------------------------------------------------------------------------------------
# Scenarios
# --------------------------------------------------------------------------------------------
TEMPLATE = re.compile(r"\{(\w+)([+-]\d+)?\}")


def fill(text: str, vars: dict[str, int]) -> str:
    def sub(m):
        if m.group(1) not in vars:
            return m.group(0)
        return str(vars[m.group(1)] + int(m.group(2) or 0))
    return TEMPLATE.sub(sub, text)


def run_scenario(rcon: Rcon, scenario: dict) -> bool:
    vars: dict[str, int] = {}
    ok = True
    for i, step in enumerate(scenario["steps"], 1):
        cmd = fill(step["cmd"], vars)
        reply = rcon.command(cmd)
        problems = []
        if "expect" in step and not re.search(step["expect"], reply):
            problems.append(f"expected /{step['expect']}/")
        if "reject" in step and re.search(step["reject"], reply):
            problems.append(f"rejected /{step['reject']}/")
        if "capture" in step:
            m = re.search(step["capture"]["regex"], reply)
            if m:
                vars[step["capture"]["name"]] = int(m.group(1))
            else:
                problems.append(f"could not capture {step['capture']['name']}")
        if problems:
            ok = False
            print(f"    FAIL step {i}: /{cmd}\n         reply: {reply.strip()[:300]!r}\n         {'; '.join(problems)}")
        elif "expect" in step or "reject" in step:
            print(f"    ok   step {i}: /{cmd[:90]}")
        if step.get("wait"):
            time.sleep(step["wait"])
    return ok


def main(argv: list[str]) -> int:
    keep_world = "--keep-world" in argv
    attach = "--attach" in argv
    filters = [a for a in argv if not a.startswith("--")]
    scenarios = json.loads(SCENARIOS.read_text(encoding="utf-8"))["scenarios"]
    if filters:
        scenarios = [s for s in scenarios if any(f in s["name"] for f in filters)]

    if attach:
        password = re.search(r"rcon\.password=(.*)", (SERVER_DIR / "server.properties").read_text()).group(1).strip()
        proc = None
    else:
        password = secrets.token_hex(12)
        prepare_server_dir(password, keep_world)
        print(f"Starting headless server (log: {LOG}) ...")
        proc = start_server()

    rcon = None
    failed = []
    try:
        rcon = wait_for_rcon(proc, password)
        print("RCON connected.")
        # Midnight, frozen: undead test mobs must not burn in daylight.
        for setup in ("gamerule send_command_feedback true", "time set midnight", "gamerule advance_time false",
                      "weather clear", "forceload add -16 -16 32 32"):
            rcon.command(setup)
        time.sleep(1)
        for s in scenarios:
            print(f"[{s['name']}] {s.get('description', '')}")
            if run_scenario(rcon, s):
                print(f"  PASS {s['name']}")
            else:
                print(f"  FAIL {s['name']}")
                failed.append(s["name"])
    finally:
        if not attach:
            stop_server(proc, rcon)
        elif rcon is not None:
            rcon.close()

    print(f"\n{len(scenarios) - len(failed)}/{len(scenarios)} scenarios passed" + (f"; failed: {', '.join(failed)}" if failed else ""))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
