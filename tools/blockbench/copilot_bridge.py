"""Builds meshes.py MeshModels through the blockbench-copilot bridge (127.0.0.1:8787) when the
original Blockbench MCP plugin (port 3000, used by MeshModel.build) is not running.

One execute_script per model: a Generic Model ("free") tab named after the model, its textures,
every mesh with its face UVs, then the OBJ and .bbmodel come back. The script selects its own tab
and checks Project.name before touching anything (Blockbench is one window shared by sessions).
"""
from __future__ import annotations

import base64
import json
import re
import urllib.request
from pathlib import Path

from PIL import Image

from meshes import ASSETS, NS, MeshModel

URL = "http://127.0.0.1:8787/command"
HERE = Path(__file__).parent

_BUILD_JS = r"""
const P = params;
let mine = ModelProject.all.find(p => p.name === P.name);
if (mine) mine.close(true);
newProject(Formats.free);
Project.name = P.name;
if (Project.name !== P.name) return {error: 'could not name the tab'};
const tex = {};
for (const t of P.textures) {
  const tx = new Texture({name: t.key}).fromDataURL(t.data).add(false);
  tx.uv_width = t.w; tx.uv_height = t.h;
  tex[t.key] = tx;
}
Project.texture_width = P.textures[0].w; Project.texture_height = P.textures[0].h;
for (const m of P.meshes) {
  const mesh = new Mesh({name: m.name, vertices: {}});
  const keys = mesh.addVertices(...m.vertices);
  for (const f of m.faces) {
    const face = new MeshFace(mesh, {vertices: f.v.map(i => keys[i]), texture: tex[m.texture].uuid});
    face.uv = {};
    f.v.forEach((i, k) => face.uv[keys[i]] = f.uv[k]);
    mesh.addFaces(face);
  }
  mesh.init();
}
Canvas.updateAll();
const ex = Codecs.obj.compile();
const obj = typeof ex === 'string' ? ex : (ex.obj || ex.model || JSON.stringify(Object.keys(ex)));
const ids = {}; for (const k in tex) ids[k] = tex[k].uuid;
return {obj, bbmodel: Codecs.project.compile(), tex: ids, faces: Mesh.all.reduce((s, m) => s + Object.keys(m.faces).length, 0)};
"""


def command(action: str, params: dict, timeout: float = 180):
    body = json.dumps({"id": "fate-bridge", "action": action, "params": params}).encode()
    req = urllib.request.Request(URL, data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        res = json.loads(r.read())
    if not res.get("ok"):
        raise RuntimeError(f"{action}: {res.get('error')}")
    return res.get("result")


def script(code: str, params: dict | None = None, timeout: float = 180):
    return command("execute_script", {"code": code, "params": params or {}}, timeout)


def _faces(model: MeshModel):
    """Per mesh: its faces with UVs; polygons over four corners are fanned (MeshFace takes 3 or 4)."""
    uvs = {(id(m), fi): uv for m, fi, uv in model.face_uvs()}
    out = []
    for m in model.meshes:
        faces = []
        for fi, f in enumerate(m.faces):
            uv = uvs[(id(m), fi)]
            if len(f) <= 4:
                faces.append({"v": f, "uv": [list(p) for p in uv]})
            else:
                for k in range(1, len(f) - 1):
                    faces.append({"v": [f[0], f[k], f[k + 1]], "uv": [list(uv[0]), list(uv[k]), list(uv[k + 1])]})
        out.append({"name": m.name, "texture": m.texture, "vertices": [list(v) for v in m.vertices], "faces": faces})
    return out


def build(model: MeshModel):
    textures = []
    for key, (_, png) in model.textures.items():
        w, h = Image.open(png).size
        textures.append({"key": key, "w": w, "h": h,
                         "data": "data:image/png;base64," + base64.b64encode(Path(png).read_bytes()).decode()})
    r = script(_BUILD_JS, {"name": model.name, "textures": textures, "meshes": _faces(model)})
    if "error" in r:
        raise RuntimeError(r["error"])
    (HERE / f"{model.name}.bbmodel").write_text(r["bbmodel"], encoding="utf-8")
    return r["obj"], {f"m_{uuid}": key for key, uuid in r["tex"].items()}, r["faces"]


def write(model: MeshModel, folder: str, display=None, extra=None):
    """As MeshModel.write, through the copilot bridge."""
    obj, mats, faces = build(model)
    out = ASSETS / "models" / folder
    out.mkdir(parents=True, exist_ok=True)
    obj = re.sub(r"^mtllib .*$", f"mtllib {model.name}.mtl", obj, flags=re.M)
    for mat, key in mats.items():
        obj = obj.replace(f"usemtl {mat}", f"usemtl {key}")
    (out / f"{model.name}.obj").write_text(obj + "\n", encoding="utf-8")
    (out / f"{model.name}.mtl").write_text("".join(f"newmtl {k}\nmap_Kd #{k}\n\n" for k in model.textures), encoding="utf-8")
    j = {"loader": "neoforge:obj", "model": f"{NS}:models/{folder}/{model.name}.obj", "flip_v": True, "automatic_culling": False,
         "textures": {**{k: rid for k, (rid, _) in model.textures.items()}, "particle": next(iter(model.textures.values()))[0]}}
    if display:
        j["display"] = display
    if extra:
        j.update(extra)
    (out / f"{model.name}.json").write_text(json.dumps(j, indent=2) + "\n", encoding="utf-8")
    print(f"  {folder}/{model.name}: {len(model.meshes)} meshes, {faces} faces")
    return j
