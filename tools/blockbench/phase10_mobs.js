// Phase 10 mob rigs (the Dead, Ghoul, Dead Apostle, Executor, priest, Ciel, Narbareck, Michael Roa), built in Blockbench through
// the blockbench-copilot `execute_script` tool. Paste this whole file as the script body with
// `params: {mob: 'the_dead' | 'ghoul' | 'dead_apostle' | 'executor' | 'priest'}`.
//
// Each mob is its own GeckoLib project named after the mob, standing on the humanoid skeleton that
// `create_rig {type:'humanoid', height:31}` makes (20 bones, right side at +x). The script first
// selects that project and refuses to run anywhere else: Blockbench is shared between sessions,
// and a script that runs in the wrong tab edits someone else's model.
//
// Canon references (TYPE-MOON wiki files):
//   the_dead      "The Dead (Remake 1).png": emaciated, hairless, grey-blue corpses, bare but for rags
//   ghoul         "Lines and Points in a ghoul.jpg": a man in a business suit, his face cracked black
//   dead_apostle  "A Dead Apostle denying a Noble Phantasm.png": a fair-haired gentleman in a pale suit and tie
//   executor      "Executor.jpg" (Fate/Zero): a hooded long dark coat, a silver cross on the chest
//   priest        "Kotomine risei.png": grey hair swept back, black cassock, purple stole with white
//                 crosses, a gold cross, a book in the left hand
// After building: audit_complexity, check_model, check_sides, check_rig, pack_uv, detail_cubes,
// paint_face, generate_animation (idle, walk), request_review, export.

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
  // Rank I. Emaciated, hairless and bare but for the rags of what it wore, carried slack like a puppet.
  the_dead() {
    body(0.45);
    drop('toes_right', 'toes_left');
    [18.75, 19.75, 20.75, 21.75].forEach((y, i) => pair('chest', 'rib' + i, [0.6, y, -2.35], [3.6 - i * 0.15, y + 0.5, -1.9], {}, false));
    cube('chest', 'sternum', [-0.5, 18.5, -2.45], [0.5, 22.5, -2]);
    pair('chest', 'collarbone', [0.4, 22.3, -2.3], [4, 22.8, -1.7], { r: [0, 0, 6], o: [0.4, 22.5, -2] }, false);
    pair('chest', 'shoulder_blade', [0.9, 19.5, 1.9], [3.4, 22, 2.4], { r: [0, 0, -8] }, false);
    pair('hips', 'hip_bone', [2.1, 12.9, -2.2], [3.6, 14.2, -1.6], {}, false);
    [14.25, 15.75, 17.25].forEach((y, i) => cube('spine', 'vertebra' + i, [-0.5, y, 1.1], [0.5, y + 0.9, 1.7]));
    [18.75, 20.25, 21.75].forEach((y, i) => cube('chest', 'vertebra' + (i + 3), [-0.5, y, 1.8], [0.5, y + 0.9, 2.4]));
    cube('neck', 'vertebra_neck', [-0.4, 23, 0.8], [0.4, 24.2, 1.3]);
    pair('neck', 'neck_tendon', [0.45, 22.7, -1.3], [0.95, 24.3, -0.85], {}, false);
    cube('hips', 'rag_waist', [-3.6, 10.9, -2.1], [3.6, 13.4, 2.1], { i: 0.05 });
    pair('leg_upper', 'rag_leg', [0.2, 8.5, -1.7], [3.8, 11.6, 1.7], { i: 0.1 });
    [[0.3, -1.85, 2.2], [1.5, -1.9, 1.4], [2.7, -1.85, 2.6], [0.6, 1.45, 1.8], [2.2, 1.5, 2.4]].forEach((t, i) =>
      pair('leg_upper', 'rag_tatter' + i, [t[0], 8.6 - t[2], t[1]], [t[0] + 0.9, 8.7, t[1] + 0.4],
        { r: [i < 3 ? -4 : 5, 0, i % 2 ? 3 : -3], o: [t[0] + 0.45, 8.7, t[1] + 0.2] }));
    gauntFace(4);
    cube('head', 'cranium', [-3, 31, -3], [3, 31.5, 3]);
    pair('head', 'temple', [3.5, 28.5, -2.5], [3.75, 30, 1.5], {}, false);
    claws('finger', 2.3);
    [0, 1, 2].forEach(k => pair('foot', 'toe' + k, [0.8 + k * 0.85, 0, -3.9 + (k === 1 ? -0.2 : 0)], [1.4 + k * 0.85, 0.7, -2.8]));
    pair('arm_lower', 'elbow_knob', [5, 15.9, 0.9], [6, 16.9, 1.5]);
    pair('hand', 'wrist_bone', [6.1, 12.3, -0.5], [6.6, 13, 0.3]);
    pair('leg_lower', 'kneecap', [1.3, 5.75, -2.2], [2.7, 6.75, -1.6]);
    pair('foot', 'ankle', [3.1, 1.3, -0.4], [3.5, 2.1, 0.5]);
    pose({ chest: [-7, 0, 0], neck: [-6, 0, 0], head: [-10, 0, 6], arm_upper_right: [6, 0, 3], arm_upper_left: [-4, 0, -3] });
  },

  // Rank II. Still dressed as the man it was, a suit gone to ruin; its face split by black cracks,
  // stooped and reaching like a beast.
  ghoul() {
    body(0.15);
    suit('jacket', 10.4);
    drop('tie');   // the tie hangs loose and askew instead
    cube('chest', 'tie', [-0.45, 18.2, -2.55], [0.45, 22.3, -2.3], { r: [0, 0, 14], o: [0, 22.3, -2.4] });
    hair([[-3.4, 1.5, 2.2, -6], [-1.7, 1.3, 2.9, 4], [-0.2, 1.4, 2.4, -3], [1.4, 1.5, 3.1, 7], [2.7, 0.9, 2, -5]]);
    gauntFace(5);
    // the black cracks across the face, neck and hands
    cube('head', 'vein_brow', [2.7, 26.9, -3.7], [3.1, 28.9, -3.45], { r: [0, 0, -14] });
    cube('head', 'vein_cheek', [-2.9, 25.2, -3.7], [-2.5, 27.6, -3.45], { r: [0, 0, -22] });
    cube('head', 'vein_jaw', [1.2, 24.2, -3.7], [1.6, 26.2, -3.45], { r: [0, 0, 30] });
    cube('head', 'vein_temple', [3.45, 26.8, -2.6], [3.7, 29.6, -2.2], { r: [20, 0, 0] });
    cube('neck', 'vein_neck', [-1.15, 22.6, -0.6], [-0.9, 24.4, -0.2], { r: [0, 0, 8] });
    pair('hand', 'vein_hand', [6.45, 10.9, -0.9], [6.7, 12.6, -0.5], { r: [12, 0, 0] });
    claws('claw', 2);
    // what is left of the suit
    [[4.3, -1.6, 1.6], [5.6, -1.55, 2.3], [5, 1.2, 1.9]].forEach((t, i) =>
      pair('arm_lower', 'jacket_tatter' + i, [t[0], 12.9 - t[2], t[1]], [t[0] + 0.8, 13.1, t[1] + 0.4], { r: [0, 0, i % 2 ? 5 : -5], o: [t[0] + 0.4, 13.1, t[1] + 0.2] }));
    [[-3, 1.2], [-0.9, 2], [1.4, 1.5]].forEach((t, i) => cube('hips', 'jacket_tail_tatter' + i, [t[0], 10.4 - t[1], 1.7], [t[0] + 1.3, 10.6, 2.25], { r: [-4, 0, i === 1 ? 4 : -4], o: [t[0] + 0.65, 10.6, 2] }));
    pose({ spine: [-8, 0, 0], chest: [-14, 0, 0], neck: [6, 0, 0], head: [8, 0, -5],
      arm_upper_right: [38, 0, 4], arm_lower_right: [24, 0, 0], arm_upper_left: [30, 0, -4], arm_lower_left: [30, 0, 0] });
  },

  // Rank VI. A gentleman: pale suit and dark tie, fair hair, the fangs and claws of what he is.
  dead_apostle() {
    body(0);
    suit('coat', 8.2);
    hair([[-3.6, 2.2, 1.6, -4], [-1.5, 1.8, 2.1, 3], [0.2, 2, 1.7, -2], [2.1, 1.6, 2.4, 6]], 24.6);
    pair('head', 'hair_lock', [3.3, 25.6, -3.3], [4.05, 28, -2.2], { r: [6, 0, 0] }, false);
    cube('head', 'brow', [-3, 28.9, -3.75], [3, 29.4, -3.4]);
    pair('head', 'eye_core', [1, 27.6, -3.6], [2.4, 28.3, -3.42], {}, false);
    cube('head', 'mouth_line', [-1.3, 24.9, -3.6], [1.3, 25.2, -3.42]);
    pair('head', 'fang', [0.6, 24.3, -3.7], [0.95, 25, -3.45], {}, false);
    claws('claw', 1.6);
    cube('chest', 'waistcoat', [-2.4, 18.3, -2.2], [2.4, 20.4, -1.95]);
    [18.6, 19.5].forEach((y, i) => cube('chest', 'waistcoat_button' + i, [-0.25, y, -2.35], [0.25, y + 0.5, -2.15], { i: 0.1 }));
    cube('chest', 'pocket_square', [-3.2, 20.9, -2.4], [-2, 21.6, -2.15]);
    pair('arm_lower', 'cufflink', [5.3, 12.4, -1.5], [5.8, 12.9, -1.3]);
    pair('arm_upper', 'coat_shoulder_pad', [4.2, 22.6, -1.7], [7.2, 23.1, 1.7]);
    pair('chest', 'coat_collar', [1.6, 22.4, -1.4], [3.4, 23.4, 2.2], { r: [0, 0, 10] }, false);
    cube('chest', 'coat_collar_back', [-3, 22.6, 1.7], [3, 23.7, 2.3]);
    // the long coat's vent and its swept tails
    cube('hips', 'coat_vent', [-0.3, 8.2, 2.05], [0.3, 12.5, 2.3]);
    pair('hips', 'coat_tail_tip', [0.6, 7.3, 1.6], [3.4, 8.4, 2.2], { r: [-6, 0, -4] }, false);
    pose({ head: [3, 0, 0], arm_upper_right: [0, 0, 4], arm_upper_left: [0, 0, -4], arm_lower_right: [12, 0, 0], arm_lower_left: [12, 0, 0] });
  },

  // An Executor: a hooded long black coat, a silver cross on the chest, Black Keys fanned between the fingers.
  executor() {
    body(0);
    robe('coat', 3.2, true);
    // the hood: walls round the head with the face left open, and a peak
    cube('head', 'hood_top', [-4.25, 31, -4.1], [4.25, 32, 4.25]);
    cube('head', 'hood_back', [-4.25, 23.4, 3.5], [4.25, 31.2, 4.4]);
    pair('head', 'hood_side', [3.5, 23.8, -3.9], [4.3, 31.2, 3.7], {}, false);
    cube('head', 'hood_rim', [-4.1, 30.2, -4.45], [4.1, 31.4, -3.6], { r: [8, 0, 0] });
    pair('head', 'hood_cheek', [2.6, 24.2, -4.2], [4.2, 30.4, -3.5], { r: [0, 8, 0] }, false);
    cube('head', 'hood_peak', [-1.5, 31.8, 0.5], [1.5, 32.6, 4.2], { r: [-14, 0, 0], o: [0, 32, 2] });
    cube('head', 'hood_shadow', [-2.7, 28.6, -3.62], [2.7, 30.3, -3.4]);
    cube('head', 'mouth_line', [-1.1, 24.9, -3.6], [1.1, 25.15, -3.42]);
    // a short mantle over the shoulders
    cube('chest', 'coat_mantle_back', [-4.6, 20.3, 1.7], [4.6, 23.3, 2.6]);
    pair('chest', 'coat_mantle_front', [1.2, 20.6, -2.6], [4.6, 23.3, -1.9], { r: [0, 0, -4] }, false);
    pair('arm_upper', 'coat_mantle_shoulder', [3.8, 20.2, -2.1], [7.3, 22.9, 2.1], { i: 0.1 });
    cube('chest', 'coat_collar_back', [-2.6, 22.9, 1.2], [2.6, 24.2, 2]);
    pendant('cross', 19.4);
    cube('spine', 'coat_sash', [-3.2, 14.2, -1.75], [3.2, 15.2, 1.75], { i: 0.12 });
    cube('spine', 'coat_sash_knot', [1.6, 13.9, -2.05], [2.6, 15.4, -1.75]);
    pair('hand', 'glove_cuff', [4.35, 12.2, -1.4], [6.65, 12.9, 0.9]);
    pair('leg_lower', 'boot_cuff', [0.35, 4.2, -1.65], [3.65, 5, 1.65]);
    pair('foot', 'boot_strap', [0.4, 1.2, -2.2], [3.6, 1.7, 1.6]);
    // three Black Keys held between the fingers of the right hand: a short hilt and a long blade of light
    [-22, 0, 22].forEach((a, i) => {
      const x = 5.5 + (i - 1) * 0.7;
      cube('hand_right', 'key_hilt' + i, [x - 0.2, 9.6, -2.3], [x + 0.2, 10.4, -1.2], { r: [0, a * 0.5, 0], o: [x, 10, -1.2] });
      cube('hand_right', 'key_guard' + i, [x - 0.45, 9.75, -2.55], [x + 0.45, 10.25, -2.3], { r: [0, a * 0.5, 0], o: [x, 10, -1.2] });
      cube('hand_right', 'key_blade_core' + i, [x - 0.15, 9.85, -10.5], [x + 0.15, 10.15, -2.5], { r: [0, a * 0.5, 0], o: [x, 10, -1.2] });
    });
    drop('coat_shoulder_seam_right', 'coat_shoulder_seam_left');   // under the mantle
    pose({ arm_upper_right: [18, 0, 6], arm_lower_right: [40, 0, 0], arm_upper_left: [0, 0, -4] });
  },

  // A priest, after Risei Kotomine: grey hair swept back, black cassock, purple stole with white crosses,
  // a gold cross and a book.
  priest() {
    body(0);
    robe('cassock', 1.6, false);
    hair([[-3.6, 7.2, 0.8, 0]], 24.4);
    cube('head', 'hair_swept', [-3, 31.5, -2.5], [3, 32.1, 3.6], { r: [-6, 0, 0] });
    pair('head', 'hair_sideburn', [3.3, 25.8, -1.6], [3.8, 27.6, -0.6], {}, false);
    pair('head', 'brow', [0.7, 28.8, -3.75], [2.8, 29.3, -3.45], { r: [0, 0, -6] }, false);
    pair('head', 'eye_line', [0.9, 27.9, -3.6], [2.4, 28.2, -3.42], {}, false);
    cube('head', 'mouth_line', [-1.2, 24.9, -3.6], [1.2, 25.15, -3.42]);
    pair('head', 'wrinkle', [1.5, 25.6, -3.6], [1.75, 26.8, -3.42], { r: [0, 0, 14] }, false);
    cube('neck', 'collar_white', [-1.25, 23.2, -1.25], [1.25, 24, 1.25]);
    cube('chest', 'cassock_collar', [-1.6, 22.6, -1.6], [1.6, 23.5, 1.6], { i: 0.05 });
    // the stole: round the neck and down both sides of the chest to the knees, a white cross near each end
    cube('chest', 'stole_neck', [-2.6, 22.6, 1.3], [2.6, 23.5, 2.4]);
    pair('chest', 'stole_shoulder', [1.3, 22.3, -2.5], [2.9, 23.3, 2.2], {}, false);
    pair('chest', 'stole_chest', [1.3, 17.6, -2.6], [2.9, 22.6, -2.2], {}, false);
    pair('hips', 'stole_fall', [1.3, 7.2, -2.95], [2.9, 17.8, -2.5], {}, false);
    pair('hips', 'stole_fringe', [1.2, 6.5, -2.95], [3, 7.3, -2.5], {}, false);
    pair('hips', 'stole_cross_upright', [1.95, 8.2, -3.1], [2.25, 10.6, -2.9], {}, false);
    pair('hips', 'stole_cross_bar', [1.5, 9.6, -3.1], [2.7, 9.9, -2.9], {}, false);
    pendant('gold_cross', 19.8);
    cube('spine', 'cassock_sash', [-3.2, 13.6, -1.75], [3.2, 14.6, 1.75], { i: 0.12 });
    // the book held closed in the left hand
    cube('hand_left', 'book_cover', [-7.3, 9.4, -2.6], [-6.5, 12.6, -0.2], { r: [0, 0, 8] });
    cube('hand_left', 'book_pages', [-7.15, 9.6, -2.5], [-6.65, 12.4, -0.3], { r: [0, 0, 8], i: 0.08 });
    cube('hand_left', 'book_spine', [-7.35, 9.4, -0.35], [-6.45, 12.6, -0.1], { r: [0, 0, 8] });
    cube('hand_left', 'book_clasp', [-7.4, 10.7, -2.7], [-6.4, 11.2, -2.5], { r: [0, 0, 8] });
    pose({ arm_upper_right: [24, 0, 8], arm_lower_right: [50, 0, 0], hand_right: [0, 0, 20], arm_upper_left: [0, 0, -5], arm_lower_left: [8, 0, 0] });
  },

  // Ciel, seventh seat of the Burial Agency: blue hair in a pixie cut, the Agency's dark habit split
  // for running, white collar and silver cross, Black Keys fanned in the right hand.
  ciel() {
    body(0.2);
    robe('habit', 3.0, true);
    hair([[-3.7, 1.6, 1.5, -5], [-2.2, 1.5, 1.9, 3], [-0.7, 1.6, 1.6, -4], [0.9, 1.5, 2.0, 5], [2.4, 1.4, 1.5, -3]], 25.2);
    pair('head', 'hair_tuft', [3.3, 26, -2.8], [4.15, 28.2, -1.4], { r: [0, 0, -8] }, false);
    cube('head', 'hair_nape', [-3.2, 24.4, 3.1], [3.2, 25.6, 3.95]);
    pair('head', 'eye_core', [0.9, 27.5, -3.6], [2.5, 28.4, -3.42], {}, false);
    pair('head', 'brow', [0.8, 28.8, -3.75], [2.6, 29.2, -3.45], {}, false);
    cube('head', 'mouth_line', [-0.9, 24.9, -3.6], [0.9, 25.15, -3.42]);
    cube('neck', 'collar_white', [-1.3, 23, -1.3], [1.3, 24, 1.3]);
    cube('chest', 'habit_collar', [-1.7, 22.5, -1.7], [1.7, 23.4, 1.7], { i: 0.05 });
    cube('chest', 'habit_yoke', [-3.3, 21.2, -2.35], [3.3, 22.7, -1.95]);
    pendant('cross', 19.2);
    cube('spine', 'habit_belt', [-3.1, 13.5, -1.7], [3.1, 14.3, 1.7], { i: 0.12 });
    cube('spine', 'habit_belt_buckle', [-0.5, 13.4, -1.95], [0.5, 14.4, -1.75]);
    pair('hand', 'glove_cuff', [4.35, 12.2, -1.4], [6.65, 12.9, 0.9]);
    pair('leg_lower', 'stocking_top', [0.35, 5.2, -1.65], [3.65, 5.8, 1.65]);
    pair('foot', 'boot_strap', [0.4, 1.2, -2.2], [3.6, 1.7, 1.6]);
    [-22, 0, 22].forEach((a, i) => {
      const x = 5.5 + (i - 1) * 0.7;
      cube('hand_right', 'key_hilt' + i, [x - 0.2, 9.6, -2.3], [x + 0.2, 10.4, -1.2], { r: [0, a * 0.5, 0], o: [x, 10, -1.2] });
      cube('hand_right', 'key_guard' + i, [x - 0.45, 9.75, -2.55], [x + 0.45, 10.25, -2.3], { r: [0, a * 0.5, 0], o: [x, 10, -1.2] });
      cube('hand_right', 'key_blade_core' + i, [x - 0.15, 9.85, -10.5], [x + 0.15, 10.15, -2.5], { r: [0, a * 0.5, 0], o: [x, 10, -1.2] });
    });
    pose({ arm_upper_right: [18, 0, 6], arm_lower_right: [40, 0, 0], arm_upper_left: [0, 0, -4], head: [0, 0, 3] });
  },

  // Narbareck, head of the Burial Agency. Canon shows her only in the Lunar Legend manga: a young
  // woman. Gap-fill: long dark hair, a floor-length black habit with a purple stole and a gold cross.
  narbareck() {
    body(0.2);
    robe('habit', 0.6, false);
    hair([[-3.7, 2.4, 1.4, 0], [-1.2, 2.4, 1.1, 0], [1.3, 2.4, 1.4, 0]], 23);
    cube('chest', 'hair_long_back', [-3.6, 15.5, 2.05], [3.6, 23.2, 2.85]);
    pair('chest', 'hair_long_side', [2.4, 18.6, -1.6], [3.6, 23.6, -0.6], { r: [0, 0, 4] }, false);
    pair('head', 'eye_line', [0.9, 27.9, -3.6], [2.4, 28.2, -3.42], {}, false);
    pair('head', 'brow', [0.8, 28.8, -3.75], [2.6, 29.2, -3.45], { r: [0, 0, 6] }, false);
    cube('head', 'mouth_line', [-0.9, 24.9, -3.6], [0.9, 25.15, -3.42]);
    cube('neck', 'collar_white', [-1.3, 23, -1.3], [1.3, 24, 1.3]);
    cube('chest', 'habit_collar', [-1.7, 22.5, -1.7], [1.7, 23.4, 1.7], { i: 0.05 });
    cube('chest', 'stole_neck', [-2.6, 22.6, 1.3], [2.6, 23.5, 2.4], { i: 0.04 });
    pair('chest', 'stole_chest', [1.3, 17.6, -2.6], [2.9, 22.6, -2.2], {}, false);
    pair('hips', 'stole_fall', [1.3, 5.6, -2.95], [2.9, 17.8, -2.5], {}, false);
    pair('hips', 'stole_cross_upright', [1.95, 6.6, -3.1], [2.25, 9, -2.9], {}, false);
    pair('hips', 'stole_cross_bar', [1.5, 8, -3.1], [2.7, 8.3, -2.9], {}, false);
    pendant('gold_cross', 19.8);
    cube('spine', 'habit_sash', [-3.2, 13.6, -1.75], [3.2, 14.6, 1.75], { i: 0.12 });
    pair('hand', 'glove_cuff', [4.35, 12.2, -1.4], [6.65, 12.9, 0.9]);
    pose({ arm_upper_right: [10, 0, 4], arm_lower_right: [30, 0, 0], arm_upper_left: [10, 0, -4], arm_lower_left: [30, 0, 0] });
  },

  // Michael Roa Valdamjong as he first was: "Roa originally had blonde hair". Gap-fill for the rest:
  // a once-priest's long dark coat worn open, long fair hair tied back, red eyes, fangs and claws.
  michael_roa() {
    body(0);
    suit('coat', 4.2);
    drop('tie', 'tie_knot');
    hair([[-3.6, 2.2, 1.4, -3], [-1.5, 1.8, 1.9, 4], [0.3, 2, 1.5, -2], [2.1, 1.6, 2.2, 5]], 24.2);
    // the tail of hair tied at the nape, hanging down the back
    cube('head', 'hair_tie', [-0.7, 24.6, 3.9], [0.7, 25.6, 4.6]);
    cube('chest', 'hair_tail', [-0.9, 15.5, 2.15], [0.9, 23.2, 2.9], { r: [4, 0, 0], o: [0, 23, 2.5] });
    cube('chest', 'hair_tail_tip', [-0.6, 14.3, 2.4], [0.6, 15.6, 3.0], { r: [6, 0, 0], o: [0, 15.5, 2.7] });
    pair('head', 'eye_core', [1, 27.6, -3.6], [2.4, 28.3, -3.42], {}, false);
    cube('head', 'brow', [-3, 28.9, -3.75], [3, 29.4, -3.4]);
    cube('head', 'mouth_line', [-1.3, 24.9, -3.6], [1.3, 25.2, -3.42]);
    pair('head', 'fang', [0.6, 24.3, -3.7], [0.95, 25, -3.45], {}, false);
    claws('claw', 1.8);
    // a high clerical collar, standing open, and the coat's long tails
    cube('chest', 'coat_collar_back', [-3, 22.6, 1.5], [3, 24.6, 2.3]);
    pair('chest', 'coat_collar', [1.8, 22.4, -1.6], [3.5, 24.4, 2.2], { r: [0, 0, 12] }, false);
    cube('chest', 'shirt_black', [-1.6, 18.5, -2.4], [1.6, 22.6, -2.05]);
    cube('hips', 'coat_vent', [-0.3, 4.2, 2.05], [0.3, 12.5, 2.3]);
    pair('hips', 'coat_tail_tip', [0.6, 3.3, 1.6], [3.4, 4.4, 2.2], { r: [-6, 0, -4] }, false);
    pair('arm_upper', 'coat_shoulder_pad', [4.2, 22.6, -1.7], [7.2, 23.1, 1.7]);
    pair('arm_lower', 'coat_cuff', [4.25, 12.2, -1.5], [6.75, 13.4, 1.5]);
    drop('shirt_cuff_right', 'shirt_cuff_left');   // inside the coat's cuffs
    pose({ head: [4, 0, -4], arm_upper_right: [8, 0, 10], arm_lower_right: [20, 0, 0], arm_upper_left: [0, 0, -6], arm_lower_left: [10, 0, 0] });
  },

  // Nrvnqsr Chaos: a tall man in a black trench coat that "fully covers his body"; "only his head and
  // hands still retain their original form. Under his trench coat is a pure darkness". Short dark
  // hair; the eyes of his beasts glint in the dark of the coat's opening.
  nrvnqsr_chaos() {
    body(0);
    robe('coat', 0.8, true);
    hair([[-3.6, 2.2, 1.0, 0], [-1.4, 2.4, 1.2, 0], [1.0, 2.4, 1.0, 0]], 24.6);
    cube('head', 'hair_swept', [-3.3, 31.5, -2.8], [3.3, 32.1, 3.6], { r: [-5, 0, 0] });
    pair('head', 'brow', [0.7, 28.7, -3.75], [2.8, 29.25, -3.45], { r: [0, 0, -10] }, false);
    pair('head', 'eye_line', [0.9, 27.9, -3.6], [2.4, 28.2, -3.42], {}, false);
    cube('head', 'mouth_line', [-1.2, 24.9, -3.6], [1.2, 25.15, -3.42]);
    pair('head', 'cheek_shadow', [2.2, 25.6, -3.6], [3.0, 27.2, -3.42], {}, false);
    // the coat: high turned-up collar, wide lapels, long skirts, and the void where a body should be
    cube('chest', 'coat_collar_back', [-3.4, 22.6, 1.4], [3.4, 26.2, 2.4], { r: [-6, 0, 0], o: [0, 22.6, 2] });
    pair('chest', 'coat_collar', [2.2, 22.4, -2.2], [3.8, 25.8, 2.2], { r: [0, 0, 10] }, false);
    pair('chest', 'coat_lapel', [0.6, 17.5, -2.65], [3.2, 22.6, -2.15], { r: [0, 0, -10], o: [1.9, 20, -2.4] }, false);
    cube('chest', 'void_chest', [-1.2, 17.2, -2.35], [1.2, 22.4, -2.05]);
    cube('spine', 'void_waist', [-1.0, 12.6, -1.95], [1.0, 17.6, -1.65]);
    [[-0.5, 20.6], [0.4, 19.1], [-0.3, 17.6], [0.5, 15.3], [-0.4, 13.6]].forEach(([x, y], i) =>
      cube(y > 17.2 ? 'chest' : 'spine', 'beast_eye_core' + i, [x, y, y > 17.2 ? -2.45 : -2.05], [x + 0.4, y + 0.3, y > 17.2 ? -2.3 : -1.9]));
    pair('arm_upper', 'coat_shoulder_pad', [4.0, 22.4, -1.9], [7.3, 23.0, 1.9]);
    cube('spine', 'coat_belt', [-3.3, 13.4, -1.85], [3.3, 14.2, 1.85], { i: 0.1 });
    // the skirts swing a little open: tar drips off the hem
    [[-3.4, 1.2], [-1.1, 0.8], [1.6, 1.4], [3.0, 0.9]].forEach(([x, l], i) =>
      cube('hips', 'chaos_drip' + i, [x, 0.8 - l, 1.9], [x + 0.5, 0.9, 2.4]));
    pose({ head: [-4, 0, 0], arm_upper_right: [0, 0, 6], arm_upper_left: [0, 0, -6], arm_lower_right: [6, 0, 0], arm_lower_left: [6, 0, 0] });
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
