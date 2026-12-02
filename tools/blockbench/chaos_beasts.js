// Nrvnqsr Chaos's beasts, built in Blockbench through blockbench-copilot `execute_script`
// (params: {mob: 'chaos_hound' | 'chaos_wolf' | 'chaos_leopard' | 'chaos_crow' | 'chaos_unicorn' |
// 'chaos_wyrm' | 'chaos_crab_spider' | 'chaos_beast_999'}).
//
// Each is its own GeckoLib project on a fresh `create_rig {type:'quadruped', jaw:true}` (placeholder
// cubes on) at the height in HEIGHTS below; this script only ADDS the detail layer to those blocks,
// positioned from their bounds, so it runs once per fresh rig. Wings come after, from add_wing.
//
// Canon (TYPE-MOON wiki, "Nrvnqsr Chaos"): the beasts are "made up of the same chaos as Nrvnqsr",
// "most ... the same black color as Nrvnqsr, but the crows are notably blue"; "not one pair of eyes
// is the same". Hounds the size of "a German Shepherd or a Doberman"; leopards "larger than
// Nrvnqsr himself"; the Phantasmal Species include "a unicorn, and a large, winged lizard"; "three
// large, crab-like spiders" come out of his chest. Proportions are a gap-fill.
//
// HEIGHTS: hound 12, wolf 13, leopard 14, crow 4, unicorn 26, wyrm 12, crab_spider 12, beast_999 38.

const mine = ModelProject.all.find(p => p.name === params.mob);
if (!mine) return 'no project named ' + params.mob;
mine.select();
if (Project.name !== params.mob) return 'could not select ' + params.mob;
if (!Group.all.find(g => g.name === 'paw_front_right')) return 'rig missing: create_rig {type:"quadruped", jaw:true}';
// run again on a detailed rig: strip back to the 21 placeholder blocks first
const PLACEHOLDERS = ['body_rear', 'body_mid', 'body_chest', 'neck', 'head', 'snout', 'tail1', 'tail2', 'tail3'];
const placeholder = n => PLACEHOLDERS.includes(n) || /^(leg_upper|leg_lower|paw)_(front|back)_(right|left)$/.test(n);
Cube.all.filter(c => !placeholder(c.name)).forEach(c => c.remove());

const G = n => Group.all.find(g => g.name === n);
const B = n => { const c = Cube.all.find(c => c.name === n); return { f: c.from.slice(), t: c.to.slice() }; };
const cube = (bone, name, f, t, o = {}) => {
  const c = new Cube({ name, from: f, to: t, rotation: o.r || [0, 0, 0],
    origin: o.o || [(f[0] + t[0]) / 2, (f[1] + t[1]) / 2, (f[2] + t[2]) / 2], inflate: o.i || 0, box_uv: true }).init();
  c.addTo(G(bone)); return c;
};
// the right-hand part (+x); its left twin mirrored
const pair = (bone, name, f, t, o = {}, sided = true) => {
  cube(sided ? bone + '_right' : bone, name + '_right', f, t, o);
  const m = { ...o };
  if (o.r) m.r = [o.r[0], -o.r[1], -o.r[2]];
  if (o.o) m.o = [-o.o[0], o.o[1], o.o[2]];
  cube(sided ? bone + '_left' : bone, name + '_left', [-t[0], f[1], f[2]], [-f[0], t[1], t[2]], m);
};
const H = B('head'), S = B('snout'), body = [B('body_rear'), B('body_mid'), B('body_chest')];
const hw = (H.t[0] - H.f[0]) / 2, hh = H.t[1] - H.f[1], u = hh / 3.6;   // u: one unit at hound scale

function eyes(color = '') {
  const y = H.t[1] - hh * 0.42;
  pair('head', 'eye_core' + color, [hw * 0.25, y, H.f[2] - 0.12], [hw * 0.25 + 0.55 * u, y + 0.4 * u, H.f[2] + 0.1], {}, false);
  cube('head', 'brow_ridge', [-hw * 0.9, y + 0.45 * u, H.f[2] - 0.2], [hw * 0.9, y + 0.8 * u, H.f[2] + 0.3]);
}
function ears(height, pointed = true) {
  pair('head', 'ear', [hw * 0.35, H.t[1] - 0.2, H.f[2] + 0.6 * u], [hw * 0.35 + 0.8 * u, H.t[1] + height, H.f[2] + 1.3 * u],
    { r: [pointed ? -8 : 0, 0, pointed ? -12 : 0], o: [hw * 0.5, H.t[1], H.f[2] + u] }, false);
}
function teeth(n = 4) {
  const w = (S.t[0] - S.f[0]) / n;
  for (let i = 0; i < n; i++) cube('jaw', 'tooth' + i, [S.f[0] + i * w + 0.1, S.f[1] - 0.35 * u, S.f[2] - 0.05], [S.f[0] + (i + 0.5) * w, S.f[1] + 0.05, S.f[2] + 0.35 * u]);
  cube('jaw', 'nose', [-0.35 * u, S.t[1] - 0.05, S.f[2] - 0.1], [0.35 * u, S.t[1] + 0.3 * u, S.f[2] + 0.5 * u]);
  cube('jaw', 'lower_jaw', [S.f[0] + 0.1, S.f[1] - 0.7 * u, S.f[2] + 0.3 * u], [S.t[0] - 0.1, S.f[1] - 0.05, S.t[2]]);
}
function claws(len = 0.6) {
  for (const side of ['right', 'left']) for (const end of ['front', 'back']) {
    const P = B('paw_' + end + '_' + side);
    const w = (P.t[0] - P.f[0]) / 3;
    for (let k = 0; k < 3; k++)
      cube('paw_' + end + '_' + side, 'claw_' + end + k + '_' + side, [P.f[0] + k * w + 0.1, 0, P.f[2] - len * u], [P.f[0] + (k + 0.6) * w, 0.35 * u, P.f[2] + 0.1]);
  }
}
// tufts of chaos fur along the back: a broken outline instead of a box
function ruff(n, height, bones = ['neck', 'chest', 'spine', 'hips']) {
  const top = Math.max(...body.map(b => b.t[1]));
  const z0 = B('neck').f[2], z1 = body[0].t[2];
  for (let i = 0; i < n; i++) {
    const z = z0 + (z1 - z0) * i / (n - 1), bone = bones[Math.min(bones.length - 1, Math.floor(i * bones.length / n))];
    const h = height * (1 - Math.abs(i - n * 0.3) / n) * u;
    cube(bone, 'ruff' + i, [-0.5 * u, top - 0.3, z - 0.5 * u], [0.5 * u, top + h, z + 0.5 * u], { r: [-25 + (i % 3) * 6, 0, (i % 2 ? 8 : -8)], o: [0, top, z] });
  }
}
// the tar of chaos dripping from the belly
function drips(n) {
  const bottom = Math.min(...body.map(b => b.f[1]));
  for (let i = 0; i < n; i++) {
    const z = body[2].f[2] + (body[0].t[2] - body[2].f[2]) * (i + 0.5) / n, x = (i % 2 ? 1 : -1) * 0.6 * u;
    cube(i < n / 2 ? 'chest' : 'hips', 'chaos_drip' + i, [x - 0.25 * u, bottom - (0.5 + (i % 3) * 0.4) * u, z - 0.25 * u], [x + 0.25 * u, bottom + 0.1, z + 0.25 * u]);
  }
}
function tailTuft(scale = 1) {
  const T = B('tail3');
  cube('tail3', 'tail_tuft', [T.f[0] - 0.4 * scale, T.f[1] - 0.4 * scale, T.t[2] - 0.6], [T.t[0] + 0.4 * scale, T.t[1] + 0.4 * scale, T.t[2] + 1.6 * scale]);
}
function spikes(n, height) {
  const top = Math.max(...body.map(b => b.t[1]));
  for (let i = 0; i < n; i++) {
    const z = body[2].f[2] + (body[0].t[2] - body[2].f[2]) * i / (n - 1);
    cube(i < n / 3 ? 'chest' : i < 2 * n / 3 ? 'spine' : 'hips', 'spike' + i, [-0.45 * u, top - 0.2, z - 0.45 * u], [0.45 * u, top + height * u * (1 - i / (2 * n)), z + 0.45 * u], { r: [-30, 0, 0], o: [0, top, z] });
  }
}
function horns(len) {
  pair('head', 'horn', [hw * 0.45, H.t[1] - 0.3, H.f[2] + 1.2 * u], [hw * 0.45 + 0.7 * u, H.t[1] + len * u, H.f[2] + 1.9 * u], { r: [-35, 0, -20], o: [hw * 0.5, H.t[1], H.f[2] + 1.5 * u] }, false);
}

const beasts = {
  chaos_hound() { eyes(); ears(1.1 * u); teeth(4); claws(0.5); ruff(7, 0.9); drips(4); },
  chaos_wolf() { eyes(); ears(1.3 * u); teeth(5); claws(0.6); ruff(10, 1.6); drips(5); tailTuft(1.3); },
  chaos_leopard() { eyes(); ears(0.6 * u, false); teeth(5); claws(0.9); ruff(6, 0.6); drips(5); tailTuft(0.7); },
  chaos_crow() {
    eyes();
    cube('jaw', 'beak_tip', [-0.3 * u, S.f[1] + 0.2 * u, S.f[2] - 1.2 * u], [0.3 * u, S.t[1] - 0.2 * u, S.f[2] + 0.1], { r: [10, 0, 0] });
    for (let i = 0; i < 3; i++) cube('tail3', 'tail_feather' + i, [(-1 + i) * 0.6 * u - 0.25 * u, B('tail3').f[1], B('tail3').t[2] - 0.5],
      [(-1 + i) * 0.6 * u + 0.25 * u, B('tail3').f[1] + 0.2 * u, B('tail3').t[2] + 1.4 * u], { r: [0, (-1 + i) * 14, 0], o: [0, B('tail3').f[1], B('tail3').t[2]] });
    ruff(5, 0.5);
  },
  chaos_unicorn() {
    eyes(); ears(1.2 * u); claws(0.3); drips(6); tailTuft(1.8);
    // the horn: one long spike from the brow, tapering in four lengths along a single axis tipped forward
    const base = [0, H.t[1] - 0.4 * u, H.f[2] + 0.8 * u], L = 1.5 * u;
    [1.0, 0.8, 0.6, 0.4].forEach((w, i) => cube('head', 'horn_seg' + i,
      [-w * u / 2, base[1] + i * L, base[2] - w * u / 2], [w * u / 2, base[1] + (i + 1) * L + 0.05, base[2] + w * u / 2],
      { r: [-42, 0, 0], o: base }));
    ruff(12, 1.4, ['head', 'neck', 'neck', 'chest']);   // the mane
    cube('head', 'forelock', [-0.8 * u, H.t[1] - 1.2 * u, H.f[2] - 0.2], [0.8 * u, H.t[1] + 0.2, H.f[2] + 0.6 * u]);
  },
  chaos_wyrm() { eyes(); horns(1.6); teeth(6); claws(0.8); spikes(9, 1.0); drips(4); },
  chaos_crab_spider() {
    eyes(); teeth(6); drips(6);
    // four more legs, two on each side, splayed out and down from the body
    const mid = body[1];
    [[body[2], 'chest', -0.3], [mid, 'spine', 0.0]].forEach(([b, bone, dz], i) => {
      const z = (b.f[2] + b.t[2]) / 2 + dz * u;
      pair(bone, 'spider_leg_upper' + i, [b.t[0] - 0.2, b.t[1] - 1.2 * u, z - 0.45 * u], [b.t[0] + 4.2 * u, b.t[1] - 0.3 * u, z + 0.45 * u],
        { r: [0, (i ? 18 : -18), 28], o: [b.t[0], b.t[1] - 0.75 * u, z] }, false);
      pair(bone, 'spider_leg_lower' + i, [b.t[0] + 3.4 * u, -0.2, z - 0.4 * u], [b.t[0] + 4.2 * u, b.t[1] + 1.6 * u, z + 0.4 * u],
        { r: [0, (i ? 18 : -18), -10], o: [b.t[0] + 3.8 * u, b.t[1], z] }, false);
    });
    // pincers from the front of the head
    pair('head', 'pincer_arm', [hw * 0.5, H.f[1] + 0.2 * u, H.f[2] - 2.6 * u], [hw * 0.5 + 0.9 * u, H.f[1] + 1.1 * u, H.f[2] + 0.2], { r: [0, -20, 0], o: [hw * 0.6, H.f[1], H.f[2]] }, false);
    pair('head', 'pincer_claw', [hw * 0.2, H.f[1] - 0.2 * u, H.f[2] - 4.4 * u], [hw * 0.2 + 1.3 * u, H.f[1] + 1.4 * u, H.f[2] - 2.4 * u], { r: [0, -35, 0], o: [hw * 0.4, H.f[1], H.f[2] - 2.6 * u] }, false);
    for (let i = 0; i < 4; i++) cube('head', 'eye_cluster_core' + i, [(-1.5 + i) * 0.7 * u - 0.2 * u, H.t[1] - 0.6 * u, H.f[2] - 0.15], [(-1.5 + i) * 0.7 * u + 0.2 * u, H.t[1] - 0.2 * u, H.f[2] + 0.1]);
  },
  chaos_beast_999() { eyes(); horns(2.6); ears(0.9 * u); teeth(7); claws(1.4); spikes(12, 2.2); ruff(8, 1.2, ['neck', 'chest']); drips(8); tailTuft(2); },
};

if (!beasts[params.mob]) return 'unknown beast ' + params.mob;
Undo.initEdit({ elements: Cube.all, outliner: true });
beasts[params.mob]();
Undo.finishEdit('detail ' + params.mob);
Canvas.updateAll();
return { project: Project.name, cubes: Cube.all.length };
