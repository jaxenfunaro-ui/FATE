// Phase 11 mob rigs (the Association clerk, the Enforcer, the heretic magus), built in Blockbench through the
// blockbench-copilot `execute_script` tool with `params: {mob: 'association_clerk' | 'enforcer' | 'heretic_magus'}`.
// The anatomy and clothing helpers are Phase 10's (phase10_mobs.js), on the same humanoid skeleton; start
// from a copy of a Phase 10 rig project renamed to the mob, so its idle and walk animations carry over.
// Canon shows none of these roles, so every design here is a gap-fill.

const mine = ModelProject.all.find(p => p.name === params.mob);
if (!mine) return 'no project named ' + params.mob + ': create it (geckolib_model) and its rig first';
mine.select();
if (Project.name !== params.mob) return 'could not select ' + params.mob;
if (Group.all.length < 20) return 'rig missing: run create_rig {type:"humanoid", height:31} in ' + params.mob;

const G = n => Group.all.find(g => g.name === n);
const cube = (bone, name, f, t, o = {}) => {
  const c = new Cube({ name, from: f, to: t, rotation: o.r || [0, 0, 0],
    origin: o.o || [(f[0] + t[0]) / 2, (f[1] + t[1]) / 2, (f[2] + t[2]) / 2], inflate: o.i || 0, box_uv: true }).init();
  c.addTo(G(bone)); return c;
};
// The right-hand part is given (+x); its left twin is mirrored. sided: into <bone>_right / <bone>_left.
const pair = (bone, name, f, t, o = {}, sided = true) => {
  cube(sided ? bone + '_right' : bone, name + '_right', f, t, o);
  const m = { ...o };
  if (o.r) m.r = [o.r[0], -o.r[1], -o.r[2]];
  if (o.o) m.o = [-o.o[0], o.o[1], o.o[2]];
  cube(sided ? bone + '_left' : bone, name + '_left', [-t[0], f[1], f[2]], [-f[0], t[1], t[2]], m);
};
const drop = (...names) => names.forEach(n => { const c = Cube.all.find(c => c.name === n); if (c) c.remove(); });
const rename = map => Cube.all.forEach(c => { for (const k in map) if (c.name.startsWith(k)) c.name = c.name.replace(k, map[k]); });
// Blockbench signs: +x swings a hanging limb forward, and tips the trunk and head backward.
const pose = map => { for (const b in map) G(b).rotation = map[b]; };

// Shared anatomy: 3-segment limbs, hands with a thumb, feet with a toe cap. s thins the limbs and
// trunk in x and z only, so the segments still meet end to end.
function body(s = 0) {
  const thin = (f, t, k = 1) => [[f[0] + s * k, f[1], f[2] + s * k], [t[0] - s * k, t[1], t[2] - s * k]];
  const limb = (bone, name, f, t, k) => pair(bone, name, ...thin(f, t, k));
  cube('hips', 'pelvis', [-3.5 + s, 11.5, -2 + s * 0.5], [3.5 - s, 14, 2 - s * 0.5]);
  cube('spine', 'waist', [-3 + s, 13.5, -1.5 + s * 0.4], [3 - s, 18.5, 1.5 - s * 0.4]);
  cube('chest', 'ribcage', [-4, 18, -2], [4, 23, 2]);
  cube('neck', 'neck', [-1, 22.5, -1], [1, 24.5, 1]);
  cube('head', 'head', [-3.5, 24, -3.5], [3.5, 31, 3.5]);
  cube('head', 'jaw', [-2.5, 23.25, -3.25], [2.5, 24.25, 1.5]);
  cube('head', 'nose', [-0.5, 26.5, -4], [0.5, 28, -3.5]);
  pair('head', 'ear', [3.5, 26.5, -0.5], [4, 28.5, 0.5], {}, false);
  pair('arm_upper', 'shoulder', [3.5, 20.75, -1.75 + s * 0.5], [7 - s, 22.5, 1.75 - s * 0.5]);
  limb('arm_upper', 'bicep', [4.25, 16.5, -1.5], [6.75, 21, 1.5]);
  limb('arm_lower', 'elbow', [4.4, 15.75, -1.35], [6.6, 17, 1.35], 0.6);
  limb('arm_lower', 'forearm', [4.5, 12.5, -1.25], [6.5, 16, 1.25], 0.8);
  limb('hand', 'palm', [4.5, 10.75, -1.25], [6.5, 12.75, 0.75], 0.4);
  pair('hand', 'fingers', [4.6, 9.5, -1.15], [6.4, 10.9, 0.15]);
  pair('hand', 'thumb', [4.5, 10.25, -1.9], [5.25, 11.75, -1.15]);
  limb('leg_upper', 'thigh', [0.25, 6, -1.75], [3.75, 12, 1.75]);
  limb('leg_lower', 'knee', [0.7, 5.5, -1.8], [3.3, 7, 1.3], 0.6);
  limb('leg_lower', 'shin', [0.5, 1.4, -1.5], [3.5, 6, 1.5]);
  limb('foot', 'foot', [0.5, 0, -3], [3.5, 1.5, 1.5], 0.3);
  pair('foot', 'toes', [0.75, 0, -3.75], [3.25, 1, -3]);
}

// Long bony or clawed fingers in place of the finger block.
function claws(name, length) {
  drop('fingers_right', 'fingers_left');
  [0, 1, 2].forEach(k => pair('hand', name + k, [4.7 + k * 0.65, 10.9 - length - (k === 1 ? 0.4 : 0), -1.1], [5.15 + k * 0.65, 10.9, -0.6]));
}

// A face's hollows: sockets, brow, cheekbones, a slack mouth with teeth.
function gauntFace(teeth = 4) {
  pair('head', 'eye_socket', [0.8, 27.4, -3.62], [2.5, 28.7, -3.3], {}, false);
  cube('head', 'brow', [-3, 28.9, -3.85], [3, 29.6, -3.3]);
  pair('head', 'cheekbone', [1.6, 26, -3.75], [3.3, 26.7, -3.2], {}, false);
  cube('head', 'mouth_void', [-1.6, 24.5, -3.62], [1.6, 25.4, -3.3]);
  for (let i = 0; i < teeth; i++) cube('head', 'tooth' + i, [-1.3 + i * 0.8, 25.05, -3.75], [-0.9 + i * 0.8, 25.45, -3.5]);
}

// Short hair as layers: cap, back, sides, and a ragged or swept fringe.
function hair(fringe, back = 25.5) {
  cube('head', 'hair_cap', [-3.75, 30.5, -3.75], [3.75, 31.75, 3.75]);
  cube('head', 'hair_back', [-3.75, back, 3.2], [3.75, 30.6, 4]);
  pair('head', 'hair_side', [3.4, 27.5, -2], [4.1, 30.6, 3.4], {}, false);
  fringe.forEach((f, i) => cube('head', 'hair_fringe' + i, [f[0], 31 - f[2], -4.05 - (i % 2) * 0.1], [f[0] + f[1], 31.2, -3.4],
    { r: [0, 0, f[3] || 0], o: [f[0] + f[1] / 2, 31.2, -3.7] }));
}

// A two-piece suit: the limb volumes become cloth, with the proud pieces layered on top.
function suit(jacket, skirt) {
  rename({ ribcage: jacket + '_chest', waist: jacket + '_waist', shoulder: jacket + '_shoulder', bicep: jacket + '_sleeve_upper',
    elbow: jacket + '_sleeve_elbow', forearm: jacket + '_sleeve_lower', pelvis: 'trouser_seat', thigh: 'trouser_thigh', knee: 'trouser_knee',
    shin: 'trouser_shin', foot: 'shoe', toes: 'shoe_toe' });
  cube('chest', 'shirt_front', [-1.25, 18.5, -2.3], [1.25, 23, -1.9]);
  pair('chest', jacket + '_lapel', [0.9, 19.5, -2.5], [2.6, 23.1, -2.05], { r: [0, 0, -12], o: [1.75, 21.3, -2.3] }, false);
  pair('chest', 'shirt_collar', [0.3, 22.7, -1.9], [1.7, 23.6, -0.9], { r: [0, 0, 14] }, false);
  cube('chest', 'tie_knot', [-0.5, 22.2, -2.55], [0.5, 23, -2.2]);
  cube('chest', 'tie', [-0.45, 18.6, -2.5], [0.45, 22.3, -2.25]);
  cube('spine', jacket + '_front_right', [0.15, 13.2, -2], [3.4, 18.2, -1.45]);
  cube('spine', jacket + '_front_left', [-3.4, 13.2, -2], [-0.15, 18.2, -1.45]);
  [15.2, 16.8].forEach((y, i) => cube('spine', jacket + '_button' + i, [0.35, y, -2.2], [0.85, y + 0.5, -1.95]));
  pair('spine', jacket + '_pocket', [1.4, 14.2, -2.15], [3, 14.7, -1.9], {}, false);
  // the jacket's skirt, hanging to `skirt` below the waist
  cube('hips', jacket + '_tail_back', [-3.6, skirt, 1.55], [3.6, 13.6, 2.2]);
  pair('hips', jacket + '_tail_side', [3.1, skirt, -2.05], [3.75, 13.6, 2.1], {}, false);
  pair('hips', jacket + '_tail_front', [0.4, skirt + 0.4, -2.25], [3.5, 13.6, -1.6], { r: [0, 0, -3] }, false);
  cube('hips', 'belt', [-3.3, 12.9, -2.12], [3.3, 13.5, 2.05]);
  cube('hips', 'belt_buckle', [-0.5, 12.85, -2.3], [0.5, 13.55, -2.05]);
  pair('arm_lower', 'shirt_cuff', [4.4, 12.3, -1.35], [6.6, 13, 1.35]);
  pair('arm_upper', jacket + '_shoulder_seam', [3.9, 22.4, -1.9], [7.05, 22.8, 1.9]);
  pair('leg_lower', 'trouser_hem', [0.35, 1.3, -1.65], [3.65, 2, 1.65]);
  pair('leg_upper', 'trouser_crease', [1.75, 6.2, -1.95], [2.25, 11.5, -1.7]);
  pair('foot', 'shoe_sole', [0.4, -0.01, -3.85], [3.6, 0.35, 1.6]);
  pair('foot', 'shoe_heel', [0.6, 0, 0.6], [3.4, 0.7, 1.75]);
  pair('foot', 'shoe_lace', [1.4, 1.5, -2.6], [2.6, 1.75, -1]);
}

// A long robe from the waist: the legs move under a ring of panels that hang from the hips.
function robe(name, hem, open) {
  rename({ ribcage: name + '_chest', waist: name + '_waist', shoulder: name + '_shoulder', bicep: name + '_sleeve_upper',
    elbow: name + '_sleeve_elbow', forearm: name + '_sleeve_lower', pelvis: name + '_hips', thigh: 'trouser_thigh', knee: 'trouser_knee',
    shin: 'trouser_shin', foot: 'shoe', toes: 'shoe_toe' });
  const top = 13.8, w = 0.65;
  // back, sides, and two front panels that part down the middle when `open`
  cube('hips', name + '_skirt_back', [-4, hem, 1.7], [4, top, 1.7 + w], { r: [-3, 0, 0], o: [0, top, 2] });
  pair('hips', name + '_skirt_side', [3.55, hem, -2.3], [3.55 + w, top, 2.3], { r: [0, 0, 3], o: [3.9, top, 0] }, false);
  pair('hips', name + '_skirt_front', [open ? 0.35 : 0, hem + (open ? 0.5 : 0), -2.35], [4, top, -2.35 + w], { r: [3, 0, open ? -2 : 0], o: [2, top, -2] }, false);
  pair('hips', name + '_skirt_corner_front', [3.3, hem + 0.3, -2.5], [4.1, top, -1.8], {}, false);
  pair('hips', name + '_skirt_corner_back', [3.3, hem + 0.3, 1.6], [4.1, top, 2.45], {}, false);
  // the hem breaks into uneven lengths so the outline is not a box
  [-3.2, -1.6, 0.2, 1.8].forEach((x, i) => cube('hips', name + '_hem_back' + i, [x, hem - 0.5 - (i % 2) * 0.3, 1.85], [x + 1.4, hem + 0.4, 2.5]));
  pair('arm_lower', name + '_cuff', [4.25, 12.2, -1.5], [6.75, 13.2, 1.5]);
  pair('arm_upper', name + '_shoulder_seam', [3.9, 22.4, -1.9], [7.05, 22.8, 1.9]);
  pair('foot', 'shoe_sole', [0.4, -0.01, -3.85], [3.6, 0.35, 1.6]);
  pair('foot', 'shoe_heel', [0.6, 0, 0.6], [3.4, 0.7, 1.75]);
  [15, 17, 19, 21].forEach((y, i) => cube(y < 18.5 ? 'spine' : 'chest', name + '_button' + i, [-0.3, y, y < 18.5 ? -1.75 : -2.25], [0.3, y + 0.5, y < 18.5 ? -1.45 : -1.95]));
}

// A cross on a chain around the neck.
function pendant(name, y) {
  pair('chest', name + '_chain', [0.3, y + 1.6, -2.45], [0.6, 23, -2.1], { r: [0, 0, 16], o: [0.45, 23, -2.3] }, false);
  cube('chest', name + '_upright', [-0.3, y - 1.2, -2.65], [0.3, y + 1.6, -2.35]);
  cube('chest', name + '_bar', [-1, y + 0.4, -2.65], [1, y + 1, -2.35]);
}

const mobs = {
  // A clerk of the Mage's Association (gap-fill: canon names clerks but shows none): a grey three-piece
  // suit, neat parted hair, round spectacles, a ledger under the left arm.
  association_clerk() {
    body(0.1);
    suit('jacket', 11.2);
    hair([[-3.5, 3.4, 1.1, 0], [0.1, 3.3, 1.6, 0]], 25.2);
    cube('head', 'hair_part', [-0.1, 31, -3.8], [0.3, 31.8, 3.8]);
    cube('head', 'brow', [-3, 28.9, -3.72], [3, 29.3, -3.4]);
    pair('head', 'spectacle_lens', [0.6, 27.2, -3.95], [2.6, 28.6, -3.7], {}, false);
    cube('head', 'spectacle_bridge', [-0.6, 27.9, -3.95], [0.6, 28.2, -3.75]);
    pair('head', 'spectacle_arm', [3.5, 27.9, -3.7], [3.8, 28.2, 0.5], {}, false);
    cube('head', 'mouth_line', [-1, 24.9, -3.6], [1, 25.15, -3.42]);
    cube('chest', 'waistcoat', [-2.4, 18.3, -2.2], [2.4, 20.6, -1.95]);
    [18.6, 19.6].forEach((y, i) => cube('chest', 'waistcoat_button' + i, [-0.25, y, -2.35], [0.25, y + 0.5, -2.15], { i: 0.1 }));
    pair('chest', 'watch_chain', [0.4, 18.9, -2.4], [2.2, 19.2, -2.2], { r: [0, 0, -10] }, false);
    // the ledger, clasped against the left side
    cube('arm_lower_left', 'ledger', [-7.4, 12.2, -2.6], [-6.6, 16.4, 1.8]);
    cube('arm_lower_left', 'ledger_pages', [-7.55, 12.5, -2.4], [-7.4, 16.1, 1.6]);
    cube('arm_lower_left', 'ledger_clasp', [-7.6, 14, -2.75], [-6.5, 14.6, -2.45]);
    pose({ arm_upper_left: [0, 0, -6], arm_lower_left: [-30, 0, 0], head: [2, 0, 0] });
  },

  // A Sealing Designation Enforcer (gap-fill after Bazett Fraga McRemitz's dress): a dark suit and tie
  // under a long black coat, black leather gloves, short cropped hair, rune stones at the belt.
  enforcer() {
    body(0);
    suit('coat', 6.2);
    hair([[-3.6, 2.4, 0.9, -2], [-1.2, 2.6, 1.1, 3], [1.4, 2.2, 0.8, -3]], 26.5);
    cube('head', 'brow', [-3, 28.9, -3.75], [3, 29.5, -3.4]);
    cube('head', 'mouth_line', [-1.2, 24.9, -3.6], [1.2, 25.15, -3.42]);
    pair('head', 'earring', [3.75, 26.2, -0.4], [4.05, 26.8, 0], {}, false);
    pair('arm_upper', 'coat_shoulder_pad', [4.2, 22.6, -1.7], [7.2, 23.1, 1.7]);
    pair('chest', 'coat_collar', [1.6, 22.4, -1.4], [3.4, 23.6, 2.2], { r: [0, 0, 10] }, false);
    cube('chest', 'coat_collar_back', [-3, 22.6, 1.7], [3, 24, 2.3]);
    cube('hips', 'coat_vent', [-0.3, 6.2, 2.05], [0.3, 12.5, 2.3]);
    // leather gloves over the hands, and three rune stones on the belt
    pair('hand', 'glove_palm', [4.35, 10.6, -1.4], [6.65, 12.9, 0.9], { i: 0.1 });
    pair('hand', 'glove_knuckle', [4.4, 10.2, -1.6], [6.6, 10.8, -0.9]);
    [-2.4, -1.2, 0].forEach((x, i) => cube('hips', 'rune_stone' + i + '_core', [x, 12.3, -2.6], [x + 0.8, 13, -2.2]));
    pose({ arm_upper_right: [10, 0, 6], arm_lower_right: [30, 0, 0], arm_upper_left: [10, 0, -6], arm_lower_left: [30, 0, 0] });
  },

  // A heretic magus (gap-fill: canon describes none): a stained, open robe over plain clothes, long
  // unkempt hair, a satchel of reagents, and Magic Circuits burning along the bare right arm.
  heretic_magus() {
    body(0.2);
    robe('robe', 4.2, true);
    hair([[-3.7, 1.4, 3, -8], [-2.2, 1.5, 3.8, 5], [-0.6, 1.2, 2.6, -4], [0.8, 1.6, 3.6, 9], [2.4, 1.3, 3.1, -6]], 22.5);
    pair('head', 'hair_hang', [3.3, 22.8, -2.4], [4.2, 28, 1], { r: [0, 0, 4] }, false);
    cube('head', 'brow', [-3, 28.8, -3.75], [3, 29.3, -3.4]);
    pair('head', 'eye_shadow', [0.8, 27.3, -3.62], [2.6, 28.5, -3.4], {}, false);
    cube('head', 'mouth_line', [-1.2, 24.9, -3.6], [1.2, 25.15, -3.42]);
    cube('head', 'stubble', [-2.4, 23.4, -3.5], [2.4, 24.8, -3.3]);
    // the right sleeve torn away: the bare arm shows its circuits
    drop('robe_sleeve_upper_right', 'robe_sleeve_elbow_right', 'robe_sleeve_lower_right', 'robe_cuff_right');
    cube('arm_upper_right', 'arm_skin_upper', [4.35, 16.6, -1.4], [6.65, 21, 1.4]);
    cube('arm_lower_right', 'arm_skin_lower', [4.5, 12.5, -1.25], [6.5, 17, 1.25]);
    [[17, 20.6], [13, 16.4]].forEach((r, i) => cube(i ? 'arm_lower_right' : 'arm_upper_right', 'circuit' + i + '_core',
      [5.3, r[0], -1.55], [5.7, r[1], -1.3]));
    cube('arm_lower_right', 'circuit_branch_core', [5.6, 14.2, -1.55], [6.3, 14.5, -1.3]);
    cube('arm_upper_right', 'circuit_shoulder_core', [4.9, 19.6, -1.55], [6.1, 19.9, -1.3]);
    // a satchel on a strap across the chest
    cube('chest', 'satchel_strap', [-3.6, 15, -2.5], [-2.9, 23, -2.2], { r: [0, 0, -38], o: [0, 19, -2.3] });
    cube('hips', 'satchel', [-4.6, 10.6, -1.2], [-3.6, 13.4, 1.8]);
    cube('hips', 'satchel_flap', [-4.8, 12.4, -1.3], [-3.5, 13.6, 1.9]);
    pose({ head: [-6, 0, 0], arm_upper_right: [24, 0, 8], arm_lower_right: [30, 0, 0], arm_upper_left: [0, 0, -4] });
  },

  // Doctor Heartless (TYPE-MOON wiki: "tall and sleek, with a combination of fiery red hair and pale
  // white skin, and usually wearing a suit as blue as the sea"; "always shows a congenial smile").
  // The cut of the suit, the tie and the hair's length are gap-fills.
  heartless() {
    body(0.2);
    suit('jacket', 11.4);
    hair([[-3.7, 1.8, 2.2, -10], [-2.0, 1.9, 2.8, -6], [-0.2, 1.8, 2.4, 4], [1.5, 2.2, 3.0, 9]], 23.8);
    pair('head', 'hair_hang', [3.35, 24.2, -1.8], [4.15, 28.5, 2.6], { r: [0, 0, 3] }, false);
    cube('head', 'hair_crest', [-2.5, 31.5, -3.2], [2.5, 32.3, 2.6], { r: [-8, 0, 0] });
    cube('head', 'brow', [-3, 28.9, -3.72], [3, 29.3, -3.4]);
    // the congenial smile: a mouth line whose corners lift
    cube('head', 'mouth_line', [-1, 24.85, -3.6], [1, 25.1, -3.42]);
    pair('head', 'mouth_corner', [0.9, 25.0, -3.6], [1.4, 25.35, -3.42], {}, false);
    pose({ head: [-2, 0, 0], arm_upper_right: [4, 0, 4], arm_upper_left: [4, 0, -4] });
  },
};

if (!mobs[params.mob]) return 'unknown mob ' + params.mob;
Undo.initEdit({ elements: Cube.all, outliner: true });
Cube.all.slice().forEach(c => c.remove());
Group.all.forEach(g => { g.rotation = [0, 0, 0]; });
mobs[params.mob]();
Undo.finishEdit('build ' + params.mob);
Canvas.updateAll();
return { project: Project.name, cubes: Cube.all.length };
