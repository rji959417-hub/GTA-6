// NS Arena - procedural multi-floor houses (original design, no third-party assets).
// Units: metres. House origin = centre of the footprint on the ground. +z is the FRONT of the house.
// The geometry part (buildHouse) has no dependencies. createHouseGroup() needs the THREE module.

export const FLOOR_H = 3.0;      // floor to floor
export const WALL_T = 0.2;       // outer wall thickness
export const INNER_T = 0.15;     // inner wall thickness
export const SLAB_T = 0.25;      // floor slab thickness
export const STEP_RISE = 0.2;    // stair step height (character step-up must be >= 0.3)
export const STEP_RUN = 0.28;    // stair step depth
export const STEPS_PER_FLIGHT = Math.round(FLOOR_H / STEP_RISE); // 15 steps = one floor
export const PARAPET_H = 1.0;
export const RAIL_H = 1.0;

const door = (t, w = 1.1, h = 2.2) => ({ kind: 'door', t, w, h, sill: 0 });
const win = (t, w = 1.4, h = 1.2, sill = 1.0) => ({ kind: 'window', t, w, h, sill });

// prop kind -> [sx, sy, sz, material]
const PROPS = {
  table: [1.4, 0.75, 0.8, 'wood'], desk: [1.4, 0.75, 0.7, 'wood'], bed: [2.0, 0.55, 1.5, 'fabric'],
  sofa: [2.0, 0.8, 0.9, 'fabric'], counter: [2.4, 0.95, 0.6, 'metal'], wardrobe: [1.0, 2.0, 0.6, 'wood'],
  shelf: [1.2, 1.9, 0.35, 'wood'], crate: [0.9, 0.9, 0.9, 'crate'], barrel: [0.7, 1.0, 0.7, 'metal'],
};

export const HOUSES = {
  // ---------------------------------------------------------------- 1 floor, small
  cabin: {
    id: 'cabin', name: 'Cabin', width: 8, depth: 6, floors: 1, roof: 'gable',
    palette: { wall: '#a9794c', inner: '#d8c7a8', floor: '#7a5a3c', roof: '#5b3a2a', stairs: '#6b4f3a', rail: '#2f3a48', trim: '#8c6239' },
    outer: { 0: { front: [door(2.2), win(5.8)], back: [win(2.2), win(5.8)], left: [win(3)], right: [win(3)] } },
    inner: { 0: [{ a: [1, -3], b: [1, 3], open: [door(3, 1.0)] }] },
    stairs: [], balconies: [],
    props: [
      { kind: 'table', floor: 0, x: -1.2, z: -1.3 }, { kind: 'sofa', floor: 0, x: -3.4, z: -0.6, rot: true },
      { kind: 'counter', floor: 0, x: -2.6, z: -2.6 }, { kind: 'bed', floor: 0, x: 2.85, z: -2.0 },
      { kind: 'wardrobe', floor: 0, x: 3.3, z: 2.4 }, { kind: 'crate', floor: 0, x: -3.2, z: 2.3 },
    ],
    loot: [{ floor: 0, x: -1.2, z: -0.2, kind: 'weapon' }, { floor: 0, x: 2.8, z: 0.6, kind: 'ammo' }],
  },
  // ---------------------------------------------------------------- 1 floor, large (4 rooms)
  farmhouse: {
    id: 'farmhouse', name: 'Farmhouse', width: 12, depth: 8, floors: 1, roof: 'gable',
    palette: { wall: '#e6dccb', inner: '#f0eadf', floor: '#9a7a55', roof: '#a8412f', stairs: '#6b4f3a', rail: '#2f3a48', trim: '#b9a98e' },
    outer: { 0: {
      front: [door(2.5), win(7), win(10.2)], back: [win(2.5), win(6), door(9)],
      left: [win(2), win(6)], right: [win(2), win(6)] } },
    inner: { 0: [
      { a: [-1, -4], b: [-1, 4], open: [door(2, 1.0), door(6, 1.0)] },
      { a: [-1, 0], b: [6, 0], open: [door(4, 1.0)] } ] },
    stairs: [], balconies: [],
    props: [
      { kind: 'sofa', floor: 0, x: -5.4, z: 0.9, rot: true }, { kind: 'table', floor: 0, x: -3.2, z: -2.4 },
      { kind: 'shelf', floor: 0, x: -5.7, z: -1.0, rot: true }, { kind: 'counter', floor: 0, x: 3.8, z: 3.5 },
      { kind: 'table', floor: 0, x: 1.8, z: 1.8 }, { kind: 'bed', floor: 0, x: 4.4, z: -2.6 },
      { kind: 'wardrobe', floor: 0, x: 0.2, z: -3.4 }, { kind: 'crate', floor: 0, x: 5.2, z: -0.9 },
    ],
    loot: [{ floor: 0, x: -3.2, z: -1.0, kind: 'weapon' }, { floor: 0, x: 1.8, z: 0.7, kind: 'med' }, { floor: 0, x: 4.4, z: -0.8, kind: 'ammo' }],
  },
  // ---------------------------------------------------------------- 2 floors + balcony
  townhouse: {
    id: 'townhouse', name: 'Townhouse', width: 10, depth: 8, floors: 2, roof: 'flat',
    palette: { wall: '#9aa4ad', inner: '#d9dde1', floor: '#6f737a', roof: '#4a4f57', stairs: '#55606b', rail: '#22E6FF', trim: '#6c7680' },
    outer: {
      0: { front: [door(3.5), win(1.5), win(7.5)], back: [win(2), win(7)], left: [win(2), win(6)], right: [win(2), win(6)] },
      1: { front: [win(2), door(7.5, 1.2, 2.1)], back: [win(2), win(7)], left: [win(2), win(6)], right: [win(2), win(6)] },
    },
    inner: {
      0: [{ a: [-5, 0], b: [1.4, 0], open: [door(3, 1.0)] }, { a: [1.4, -4], b: [1.4, 0], open: [door(2, 1.0)] }],
      1: [{ a: [0, -4], b: [0, 4], open: [door(2.2, 1.0), door(4.7, 1.0)] },
          { a: [-5, 0], b: [0, 0], open: [] },
          { a: [0, 1.4], b: [5, 1.4], open: [door(1.5, 1.1)] }],
    },
    stairs: [{ level: 0, from: [4.1, -3.4], dir: 'z+', width: 1.2, exit: 'x-' }],
    balconies: [{ floor: 1, x0: 0.8, x1: 4.2, depth: 1.4 }],
    props: [
      { kind: 'sofa', floor: 0, x: -4.3, z: 2.0, rot: true }, { kind: 'table', floor: 0, x: 0.3, z: 1.6 },
      { kind: 'crate', floor: 0, x: 4.2, z: 3.2 },
      { kind: 'counter', floor: 0, x: -2.6, z: -3.4 }, { kind: 'table', floor: 0, x: -2.8, z: -1.4 },
      { kind: 'bed', floor: 1, x: -3.6, z: 2.8 }, { kind: 'wardrobe', floor: 1, x: -2.0, z: 3.4 },
      { kind: 'bed', floor: 1, x: -3.6, z: -2.8 }, { kind: 'desk', floor: 1, x: 4.0, z: 2.3 },
      { kind: 'shelf', floor: 1, x: 4.7, z: 3.3, rot: true }, { kind: 'crate', floor: 1, x: 1.5, z: -3.2 },
    ],
    loot: [
      { floor: 0, x: -0.5, z: -2.0, kind: 'ammo' }, { floor: 0, x: 2.0, z: 2.2, kind: 'med' },
      { floor: 1, x: -2.0, z: 1.5, kind: 'weapon' }, { floor: 1, x: 2.0, z: 2.2, kind: 'armor' }, { floor: 1, x: 1.5, z: -1.8, kind: 'ammo' },
    ],
  },
  // ---------------------------------------------------------------- 3 floors + roof access
  apartment: {
    id: 'apartment', name: 'Apartment Block', width: 12, depth: 10, floors: 3, roof: 'flat',
    palette: { wall: '#7f8b99', inner: '#dfe4ea', floor: '#5d636c', roof: '#3d434b', stairs: '#46515d', rail: '#FF2E9A', trim: '#5c6672' },
    outer: {
      0: { front: [win(2.5), door(6, 1.8, 2.3), win(9.5)], back: [win(2.5), win(6), win(9.5)], left: [win(2.5), win(7.5)], right: [win(2.5), win(7.5)] },
      1: { front: [win(2.5), win(6), win(9.5)], back: [win(2.5), win(6), win(9.5)], left: [win(2.5), win(7.5)], right: [win(2.5), win(7.5)] },
      2: { front: [win(2.5), win(6), win(9.5)], back: [win(2.5), win(6), win(9.5)], left: [win(2.5), win(7.5)], right: [win(2.5), win(7.5)] },
    },
    inner: (() => {
      const f = [
        { a: [-1, -5], b: [-1, 5], open: [door(2.5, 1.0), door(7.5, 1.0)] },
        { a: [1, -5], b: [1, 5], open: [door(2.5, 1.0), door(7.5, 1.0)] },
        { a: [-6, 0], b: [-1, 0], open: [] }, { a: [1, 0], b: [6, 0], open: [] },
      ];
      return { 0: f, 1: f, 2: f };
    })(),
    stairs: [
      { level: 0, from: [-5.2, -4.3], dir: 'z+', width: 1.2, exit: 'x+' },
      { level: 1, from: [5.2, -4.3], dir: 'z+', width: 1.2, exit: 'x-' },
      { level: 2, from: [-5.2, -4.3], dir: 'z+', width: 1.2, exit: 'x+' },
    ],
    balconies: [],
    props: [
      { kind: 'sofa', floor: 0, x: -3.5, z: 3.2 }, { kind: 'table', floor: 0, x: -3.5, z: 1.4 }, { kind: 'bed', floor: 0, x: 3.8, z: 3.5 }, { kind: 'counter', floor: 0, x: 3.6, z: -3.0 },
      { kind: 'bed', floor: 1, x: -3.6, z: 3.5 }, { kind: 'desk', floor: 1, x: 3.6, z: 2.2 }, { kind: 'bed', floor: 1, x: -3.2, z: -2.0 }, { kind: 'crate', floor: 1, x: 3.2, z: -2.0 },
      { kind: 'sofa', floor: 2, x: -3.5, z: 3.2 }, { kind: 'wardrobe', floor: 2, x: 3.4, z: 3.9 }, { kind: 'table', floor: 2, x: 3.0, z: -2.0 }, { kind: 'crate', floor: 2, x: -3.0, z: -2.0 },
      { kind: 'crate', floor: 3, x: 0, z: 2.0 }, { kind: 'barrel', floor: 3, x: 4.5, z: 3.5 }, { kind: 'crate', floor: 3, x: -2.5, z: -2.5 },
    ],
    loot: [
      { floor: 0, x: -2.0, z: 1.0, kind: 'ammo' }, { floor: 0, x: 2.0, z: -1.0, kind: 'med' },
      { floor: 1, x: 2.4, z: 0.8, kind: 'weapon' }, { floor: 1, x: -2.0, z: -1.0, kind: 'armor' },
      { floor: 2, x: 2.0, z: -1.0, kind: 'weapon' }, { floor: 2, x: -2.2, z: 1.0, kind: 'med' },
      { floor: 3, x: 0, z: 3.6, kind: 'weapon' },
    ],
  },
};

// ------------------------------------------------------------------------------------------------
function subtractRect(rects, hole) {
  const out = [];
  for (const r of rects) {
    if (hole.x1 <= r.x0 || hole.x0 >= r.x1 || hole.z1 <= r.z0 || hole.z0 >= r.z1) { out.push(r); continue; }
    if (hole.x0 > r.x0) out.push({ x0: r.x0, x1: hole.x0, z0: r.z0, z1: r.z1 });
    if (hole.x1 < r.x1) out.push({ x0: hole.x1, x1: r.x1, z0: r.z0, z1: r.z1 });
    const ox0 = Math.max(r.x0, hole.x0), ox1 = Math.min(r.x1, hole.x1);
    if (hole.z0 > r.z0) out.push({ x0: ox0, x1: ox1, z0: r.z0, z1: hole.z0 });
    if (hole.z1 < r.z1) out.push({ x0: ox0, x1: ox1, z0: hole.z1, z1: r.z1 });
  }
  return out;
}

export function stairGeometry(st) {
  const L = STEPS_PER_FLIGHT * STEP_RUN, w = st.width ?? 1.2, [fx, fz] = st.from;
  switch (st.dir) {
    case 'z+': return { rect: { x0: fx - w / 2, x1: fx + w / 2, z0: fz, z1: fz + L }, axis: 'z', sign: 1, w, L };
    case 'z-': return { rect: { x0: fx - w / 2, x1: fx + w / 2, z0: fz - L, z1: fz }, axis: 'z', sign: -1, w, L };
    case 'x+': return { rect: { x0: fx, x1: fx + L, z0: fz - w / 2, z1: fz + w / 2 }, axis: 'x', sign: 1, w, L };
    case 'x-': return { rect: { x0: fx - L, x1: fx, z0: fz - w / 2, z1: fz + w / 2 }, axis: 'x', sign: -1, w, L };
    default: throw new Error('bad stair dir ' + st.dir);
  }
}

export function buildHouse(spec) {
  const boxes = [];
  const W = spec.width, D = spec.depth, N = spec.floors;
  const box = (type, mat, floor, cx, cy, cz, sx, sy, sz, collider = true) =>
    boxes.push({ type, mat, floor, x: +cx.toFixed(3), y: +cy.toFixed(3), z: +cz.toFixed(3), sx: +sx.toFixed(3), sy: +sy.toFixed(3), sz: +sz.toFixed(3), collider });

  // wall along an axis with openings; base = coordinate that opening offsets t are measured from
  function wall(axis, fixed, from, to, base, y0, H, T, openings, mat, floor) {
    const piece = (a, b, ya, yb, type, m, collider = true, thick = T) => {
      if (b - a < 0.01 || yb - ya < 0.01) return;
      const c = (a + b) / 2, len = b - a, cy = (ya + yb) / 2, sy = yb - ya;
      if (axis === 'x') box(type, m, floor, c, cy, fixed, len, sy, thick, collider);
      else box(type, m, floor, fixed, cy, c, thick, sy, len, collider);
    };
    const ops = openings.map((o) => ({ ...o, c: base + o.t })).sort((p, q) => p.c - q.c);
    let cur = from;
    for (const o of ops) {
      const lo = Math.max(from, o.c - o.w / 2), hi = Math.min(to, o.c + o.w / 2);
      piece(cur, lo, y0, y0 + H, 'wall', mat);
      if (o.sill > 0) piece(lo, hi, y0, y0 + o.sill, 'wall', mat);
      piece(lo, hi, y0 + o.sill + o.h, y0 + H, 'wall', mat);
      if (o.kind === 'window') piece(lo, hi, y0 + o.sill, y0 + o.sill + o.h, 'glass', 'glass', false, 0.04);
      cur = hi;
    }
    piece(cur, to, y0, y0 + H, 'wall', mat);
  }

  // floors / ceilings (slabs with stair holes)
  for (let L = 0; L <= N; L++) {
    let rects = [{ x0: -W / 2, x1: W / 2, z0: -D / 2, z1: D / 2 }];
    for (const st of spec.stairs) if (st.level + 1 === L) rects = subtractRect(rects, stairGeometry(st).rect);
    for (const r of rects) {
      const y = L * FLOOR_H;
      box(L < N ? 'floor' : 'roofSlab', L < N ? 'floor' : 'roof', Math.min(L, N - 1), (r.x0 + r.x1) / 2, y - SLAB_T / 2, (r.z0 + r.z1) / 2, r.x1 - r.x0, SLAB_T, r.z1 - r.z0);
    }
  }

  // walls
  for (let f = 0; f < N; f++) {
    const y0 = f * FLOOR_H, o = spec.outer[f] || {};
    wall('x', D / 2 - WALL_T / 2, -W / 2, W / 2, -W / 2, y0, FLOOR_H, WALL_T, o.front || [], 'wall', f);
    wall('x', -D / 2 + WALL_T / 2, -W / 2, W / 2, -W / 2, y0, FLOOR_H, WALL_T, o.back || [], 'wall', f);
    wall('z', -W / 2 + WALL_T / 2, -D / 2 + WALL_T, D / 2 - WALL_T, -D / 2, y0, FLOOR_H, WALL_T, o.left || [], 'wall', f);
    wall('z', W / 2 - WALL_T / 2, -D / 2 + WALL_T, D / 2 - WALL_T, -D / 2, y0, FLOOR_H, WALL_T, o.right || [], 'wall', f);
    for (const w of spec.inner[f] || []) {
      if (w.a[0] === w.b[0]) { const lo = Math.min(w.a[1], w.b[1]), hi = Math.max(w.a[1], w.b[1]); wall('z', w.a[0], lo, hi, lo, y0, FLOOR_H, INNER_T, w.open, 'inner', f); }
      else { const lo = Math.min(w.a[0], w.b[0]), hi = Math.max(w.a[0], w.b[0]); wall('x', w.a[1], lo, hi, lo, y0, FLOOR_H, INNER_T, w.open, 'inner', f); }
    }
  }

  // stairs + hole railings
  const rail = (floor, cx, cz, sx, sz, y) => box('rail', 'rail', floor, cx, y + RAIL_H / 2, cz, sx, RAIL_H, sz);
  for (const st of spec.stairs) {
    const g = stairGeometry(st), y0 = st.level * FLOOR_H, [fx, fz] = st.from;
    for (let i = 0; i < STEPS_PER_FLIGHT; i++) {
      const top = y0 + (i + 1) * STEP_RISE, along = (g.axis === 'z' ? fz : fx) + g.sign * (i + 0.5) * STEP_RUN;
      if (g.axis === 'z') box('stairs', 'stairs', st.level, fx, (y0 + top) / 2, along, g.w, top - y0, STEP_RUN);
      else box('stairs', 'stairs', st.level, along, (y0 + top) / 2, fz, STEP_RUN, top - y0, g.w);
    }
    const top = (st.level + 1) * FLOOR_H, r = g.rect, t = 0.06;
    const topEnd = { 'z+': 'z+', 'z-': 'z-', 'x+': 'x+', 'x-': 'x-' }[st.dir];
    const edges = {
      'x-': () => rail(st.level + 1, r.x0 - t / 2, (r.z0 + r.z1) / 2, t, r.z1 - r.z0, top),
      'x+': () => rail(st.level + 1, r.x1 + t / 2, (r.z0 + r.z1) / 2, t, r.z1 - r.z0, top),
      'z-': () => rail(st.level + 1, (r.x0 + r.x1) / 2, r.z0 - t / 2, r.x1 - r.x0, t, top),
      'z+': () => rail(st.level + 1, (r.x0 + r.x1) / 2, r.z1 + t / 2, r.x1 - r.x0, t, top),
    };
    for (const e of Object.keys(edges)) if (e !== st.exit && e !== topEnd) edges[e]();
  }

  // balconies
  for (const b of spec.balconies || []) {
    const y = b.floor * FLOOR_H, z0 = D / 2, z1 = D / 2 + b.depth, t = 0.08;
    box('floor', 'floor', b.floor, (b.x0 + b.x1) / 2, y - SLAB_T / 2, (z0 + z1) / 2 - WALL_T / 2, b.x1 - b.x0, SLAB_T, b.depth + WALL_T);
    box('rail', 'rail', b.floor, (b.x0 + b.x1) / 2, y + RAIL_H / 2, z1 - t / 2, b.x1 - b.x0, RAIL_H, t);
    box('rail', 'rail', b.floor, b.x0 + t / 2, y + RAIL_H / 2, (z0 + z1) / 2, t, RAIL_H, b.depth);
    box('rail', 'rail', b.floor, b.x1 - t / 2, y + RAIL_H / 2, (z0 + z1) / 2, t, RAIL_H, b.depth);
  }

  // roof
  const top = N * FLOOR_H;
  if (spec.roof === 'gable') {
    boxes.push({ type: 'roofGable', mat: 'roof', floor: N, x: 0, y: top, z: 0, sx: W + 0.8, sy: Math.min(W, D) * 0.32, sz: D + 0.8, ridge: W >= D ? 'x' : 'z', collider: false });
  } else {
    const pt = WALL_T;
    box('parapet', 'trim', N, 0, top + PARAPET_H / 2, D / 2 - pt / 2, W, PARAPET_H, pt);
    box('parapet', 'trim', N, 0, top + PARAPET_H / 2, -D / 2 + pt / 2, W, PARAPET_H, pt);
    box('parapet', 'trim', N, -W / 2 + pt / 2, top + PARAPET_H / 2, 0, pt, PARAPET_H, D - 2 * pt);
    box('parapet', 'trim', N, W / 2 - pt / 2, top + PARAPET_H / 2, 0, pt, PARAPET_H, D - 2 * pt);
  }

  // props
  for (const p of spec.props || []) {
    const [sx, sy, sz, mat] = PROPS[p.kind];
    const [ax, az] = p.rot ? [sz, sx] : [sx, sz], y = p.floor * FLOOR_H;
    box('prop', mat, Math.min(p.floor, N - 1), p.x, y + sy / 2, p.z, ax, sy, az);
  }

  const loot = (spec.loot || []).map((l) => ({ ...l, y: l.floor * FLOOR_H + 0.1 }));
  return { id: spec.id, name: spec.name, width: W, depth: D, floors: N, height: top + (spec.roof === 'gable' ? Math.min(W, D) * 0.32 : PARAPET_H), palette: spec.palette, boxes, loot };
}

// AABB colliders in world space for a house placed at (px, pz) rotated by quarter turns (0..3)
export function worldColliders(built, px, pz, quarters = 0, py = 0) {
  const out = [];
  for (const b of built.boxes) {
    if (!b.collider) continue;
    let x = b.x, z = b.z, sx = b.sx, sz = b.sz;
    for (let i = 0; i < quarters % 4; i++) { [x, z] = [-z, x]; [sx, sz] = [sz, sx]; }
    out.push({ minX: px + x - sx / 2, maxX: px + x + sx / 2, minY: py + b.y - b.sy / 2, maxY: py + b.y + b.sy / 2, minZ: pz + z - sz / 2, maxZ: pz + z + sz / 2, type: b.type });
  }
  return out;
}

// Three.js group (one InstancedMesh per material = few draw calls). Pass the THREE module.
export function createHouseGroup(THREE, built, opts = {}) {
  const pal = { glass: '#7fd8ff', wood: '#7b5a3a', fabric: '#4b5d73', metal: '#59626b', crate: '#8a6a3b', ...built.palette };
  const group = new THREE.Group(); group.name = 'house_' + built.id;
  const byMat = {};
  for (const b of built.boxes) if (b.type !== 'roofGable') (byMat[b.mat] ||= []).push(b);
  const unit = new THREE.BoxGeometry(1, 1, 1), m4 = new THREE.Matrix4(), q = new THREE.Quaternion();
  for (const [mat, list] of Object.entries(byMat)) {
    const material = mat === 'glass'
      ? new THREE.MeshStandardMaterial({ color: pal.glass, transparent: true, opacity: 0.35, roughness: 0.1 })
      : (opts.materials?.[mat] ?? new THREE.MeshStandardMaterial({ color: pal[mat] ?? '#999999', roughness: 0.85 }));
    const mesh = new THREE.InstancedMesh(unit, material, list.length);
    list.forEach((b, i) => { m4.compose(new THREE.Vector3(b.x, b.y, b.z), q, new THREE.Vector3(b.sx, b.sy, b.sz)); mesh.setMatrixAt(i, m4); });
    mesh.castShadow = mat !== 'glass'; mesh.receiveShadow = true; mesh.name = mat; group.add(mesh);
  }
  for (const b of built.boxes) {
    if (b.type !== 'roofGable') continue;
    const alongX = b.ridge === 'x', span = alongX ? b.sz : b.sx, len = alongX ? b.sx : b.sz;
    const shape = new THREE.Shape(); shape.moveTo(-span / 2, 0); shape.lineTo(span / 2, 0); shape.lineTo(0, b.sy); shape.closePath();
    const geo = new THREE.ExtrudeGeometry(shape, { depth: len, bevelEnabled: false }); geo.translate(0, 0, -len / 2);
    if (alongX) geo.rotateY(Math.PI / 2);
    const roof = new THREE.Mesh(geo, opts.materials?.roof ?? new THREE.MeshStandardMaterial({ color: pal.roof, roughness: 0.9 }));
    roof.position.set(b.x, b.y, b.z); roof.castShadow = true; roof.name = 'roofGable'; group.add(roof);
  }
  group.userData.house = built;
  return group;
}
