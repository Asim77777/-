// beatparasha "sunset" engine: five mixes of three motion languages, one shared beat sync.
//   Big Titles  — giant cropped words, stacked rows filling the frame, offset shadow duplicates,
//                 echo copies, thin-outline vs heavy-fill contrast, split panels, word wall.
//   Gravel Pit  — torn paper labels and bands with fibre edges, crumpled texture, grain,
//                 rotated tags, ransom-style mixed labels.
//   Explosive   — words slam in from large with a ghost trail, palette split, debris shards,
//                 stacked overlapping lines, lines flying out sideways, shake on downbeats.
// Colour: only the five swatches of the project palette, mixed with each other. No white, no black.
// Deterministic: every frame is a pure function of t.
import { initTribes, drawTribe, tape } from './tribes.js';
const T = window.TIMING;
const P = T.project;
const THEME = new URLSearchParams(location.search).get('theme') || 'bold';
const W = 1920, H = 1080;
const canvas = document.getElementById('c');
const ctx = canvas.getContext('2d');

// ---------- palette ----------
const PAL = { blue: '#8A99B1', rose: '#C78997', peach: '#F5B297', sand: '#F5D6A2', cream: '#F5E4C4' };
const RGB = Object.fromEntries(Object.entries(PAL).map(([k, h]) => [k, [1, 3, 5].map(i => parseInt(h.substr(i, 2), 16))]));
const col = (k, a = 1) => `rgba(${RGB[k][0]},${RGB[k][1]},${RGB[k][2]},${a})`;
const mix = (a, b, f, al = 1) => { const A = RGB[a], B = RGB[b]; return `rgba(${A.map((v, i) => Math.round(v + (B[i] - v) * f)).join(',')},${al})`; };

// ---------- math / timing ----------
const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
const lerp = (a, b, k) => a + (b - a) * k;
const prog = (t, a, d) => clamp((t - a) / d);
const eOut = x => (x >= 1 ? 1 : 1 - Math.pow(2, -10 * x));
const eIn = x => x * x * x;
const eBack = x => { const c = 1.9; x = clamp(x); return 1 + (c + 1) * Math.pow(x - 1, 3) + c * Math.pow(x - 1, 2); };
function rng(seed) { let a = (seed * 2654435761) >>> 0; return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
const beats = T.beats, accent = T.accent;
function beatIndex(t) { if (t < beats[0]) return -1; let lo = 0, hi = beats.length - 1; while (lo < hi) { const m = (lo + hi + 1) >> 1; if (beats[m] <= t) lo = m; else hi = m - 1; } return lo; }
function beatPulse(t, d = 0.14) { const i = beatIndex(t); return i < 0 ? 0 : Math.exp(-(t - beats[i]) / d) * (0.35 + 0.65 * accent[i]); }
function strongPulse(t, d = 0.12) { const i = beatIndex(t); return i < 0 || accent[i] < 0.55 ? 0 : Math.exp(-(t - beats[i]) / d) * accent[i]; }
const nearestBeat = t => { const i = Math.max(0, beatIndex(t)); return (i + 1 < beats.length && beats[i + 1] - t < t - beats[i]) ? beats[i + 1] : beats[i]; };
const series = (arr, t) => arr[clamp(Math.floor(t * 30), 0, arr.length - 1)] || 0;
const bass = t => series(T.bass, t);
function bestBeat(a, b, fallback) { let k = -1, best = -1; for (let i = Math.max(0, beatIndex(a)); i < beats.length && beats[i] <= b; i++) if (beats[i] >= a && accent[i] > best) { best = accent[i]; k = i; } return k < 0 ? fallback : beats[k]; }

// ---------- text helpers ----------
const NIQ = /[\u0591-\u05C7]/g;
const bare = s => s.replace(NIQ, '').replace(/[^א-ת]/g, '');
const clean = s => s.replace(/[״"]/g, '');
const KEYS = (P.keyWords || []).map(bare);
const TRIBES = (P.keyWords || []).slice(0, 12);
const TRIBE_BARE = TRIBES.map(bare);
function keyOf(text) {
  const b = bare(text);
  for (const k of KEYS) if (b === k || (b.length === k.length + 1 && b[0] === 'ו' && b.endsWith(k))) return k;
  return null;
}
const F = { heavy: "'Rubik'", sans: "'Heebo'", serif: "'Frank Ruhl Libre'", grunge: "'Secular One'", head: "'Suez One'" };
const mcache = new Map();
function measure(font, text) { const k = font + '|' + text; let v = mcache.get(k); if (v === undefined) { ctx.font = font; v = ctx.measureText(text).width; mcache.set(k, v); } return v; }
const fontStr = (w, s, f) => `${w} ${Math.round(s)}px ${f}`;
function txt(text, x, y, size, fam, weight, fill, opts = {}) {
  ctx.font = fontStr(weight, size, fam); ctx.textAlign = opts.align || 'center'; ctx.textBaseline = 'middle'; ctx.direction = 'rtl';
  if (opts.stroke) { ctx.lineWidth = opts.lw || 2; ctx.strokeStyle = opts.stroke; ctx.lineJoin = 'round'; ctx.strokeText(text, x, y); }
  if (fill) { ctx.fillStyle = fill; ctx.fillText(text, x, y); }
}

// lay out words right-to-left in balanced rows; each word gets x, y, size
function layout(words, { fam, weight, maxW, maxH, rows, cy = H / 2, uniform = true, gap = 0.28, lh = 1.32, maxSize = 260 }) {
  const n = words.length; rows = Math.min(rows, n);
  const L = words.map(w => Math.max(1, bare(w.text).length));
  const total = L.reduce((a, b) => a + b, 0); const R = [];
  let k = 0, acc = 0;
  for (let r = 0; r < rows; r++) {
    const row = [], target = total * (r + 1) / rows, rest = rows - r - 1;
    while (k < n && n - k > rest && (row.length === 0 || acc + L[k] / 2 <= target || r === rows - 1)) { row.push(k); acc += L[k]; k++; }
    R.push(row);
  }
  const at100 = R.map(row => { const ws = row.map(i => measure(fontStr(weight, 100, fam), words[i].text)); return { ws, tot: ws.reduce((a, b) => a + b, 0) + 100 * gap * (row.length - 1) }; });
  const hCap = maxH / (rows * lh);
  let sizes = at100.map(r => Math.min(maxSize, hCap, 100 * maxW / r.tot));
  if (uniform) { const m = Math.min(...sizes); sizes = sizes.map(() => m); }
  const totalH = sizes.reduce((a, s) => a + s * lh, 0); let y = cy - totalH / 2;
  const items = [];
  R.forEach((row, r) => {
    const s = sizes[r]; y += s * lh / 2; let xr = W / 2 + at100[r].tot * s / 100 / 2;
    row.forEach((i, j) => { const w = at100[r].ws[j] * s / 100; items.push({ i, word: words[i], x: xr - w / 2, y, size: s, w, row: r }); xr -= w + s * gap; });
    y += s * lh / 2;
  });
  return items;
}

// ---------- scenes ----------
const lineCut = T.lines.map(l => bestBeat(l.t0 - 0.22, l.t0 + 0.02, l.t0 - 0.03));
const kindOf = name => /Chorus|Outro/.test(name) ? 'chorus' : 'verse';
const scenes = [{ kind: 'intro', cut: 0 }];
T.sections.forEach((s, i) => {
  if (i > 0) {
    const prev = T.sections[i - 1]; const end = T.lines[prev.lines[prev.lines.length - 1]].sungEnd + 0.6;
    if (s.cut - end > 4) scenes.push({ kind: 'inter', cut: nearestBeat(end) });
  }
  s.lines.forEach((li, j) => { if (j === 0) lineCut[li] = Math.min(s.cut, lineCut[li]); });
  scenes.push({ kind: kindOf(s.name), name: s.name, cut: s.cut, sec: i, lines: s.lines });
});
{ const last = T.lines[T.lines.length - 1]; scenes.push({ kind: 'outro', cut: nearestBeat(last.sungEnd + 0.8) }); }
scenes.forEach((s, i) => { s.idx = i; s.end = i + 1 < scenes.length ? scenes[i + 1].cut : T.duration + 1; });
const sceneAt = t => { let s = scenes[0]; for (const x of scenes) if (x.cut <= t) s = x; return s; };
const introSlam = bestBeat(5.6, 7.2, 6.3);

// ---------- textures (built once, palette only) ----------
function mkCanvas(w, h) { const c = document.createElement('canvas'); c.width = w; c.height = h; return [c, c.getContext('2d')]; }
function grainCanvas(key, density, amax) {
  const [c, g] = mkCanvas(1024, 576); const r = rng(key.length * 97 + density * 1000);
  const img = g.createImageData(1024, 576); const [R, G, B] = RGB[key];
  for (let p = 0; p < img.data.length; p += 4) if (r() < density) { img.data[p] = R; img.data[p + 1] = G; img.data[p + 2] = B; img.data[p + 3] = Math.floor(r() * amax * 255); }
  g.putImageData(img, 0, 0); return c;
}
let GRAIN = {}, CRUMPLE;
function buildTextures() {
  GRAIN = { cream: grainCanvas('cream', 0.22, 0.22), blue: grainCanvas('blue', 0.22, 0.20), rose: grainCanvas('rose', 0.12, 0.25) };
  const [c, g] = mkCanvas(1024, 576); const r = rng(4242);
  for (let i = 0; i < 260; i++) {
    const x = r() * 1100 - 40, y = r() * 650 - 40, s = 60 + r() * 220;
    g.beginPath(); g.moveTo(x, y); g.lineTo(x + (r() - 0.5) * s * 2, y + (r() - 0.5) * s); g.lineTo(x + (r() - 0.5) * s, y + (r() - 0.5) * s * 2); g.closePath();
    g.fillStyle = r() < 0.5 ? col('blue', 0.05 + r() * 0.06) : col('cream', 0.10 + r() * 0.14); g.fill();
  }
  g.lineWidth = 1.2;
  for (let i = 0; i < 70; i++) { g.strokeStyle = col('blue', 0.08 + r() * 0.08); g.beginPath(); let x = r() * 1024, y = r() * 576; g.moveTo(x, y); for (let k = 0; k < 4; k++) { x += (r() - 0.5) * 260; y += (r() - 0.5) * 160; g.lineTo(x, y); } g.stroke(); }
  CRUMPLE = c;
}
function grain(key, t, alpha = 1) {
  const f = Math.floor(t * 12), r = rng(f + 7); ctx.save(); ctx.globalAlpha = alpha;
  ctx.drawImage(GRAIN[key], -r() * 120, -r() * 80, W + 240, H + 160); ctx.restore();
}
function scratches(t, key = 'cream', n = 7) {
  const f = Math.floor(t * 15), r = rng(f * 13 + 1);
  ctx.save(); ctx.lineWidth = 1.5;
  for (let i = 0; i < n; i++) { if (r() < 0.45) continue; const x = r() * W; ctx.strokeStyle = col(key, 0.05 + r() * 0.12); ctx.beginPath(); ctx.moveTo(x, r() * H * 0.3); ctx.lineTo(x + (r() - 0.5) * 30, H * (0.6 + r() * 0.4)); ctx.stroke(); }
  for (let i = 0; i < 18; i++) { ctx.fillStyle = col(key, 0.2 * r()); ctx.fillRect(r() * W, r() * H, 1 + r() * 3, 1 + r() * 3); }
  ctx.restore();
}

// torn paper path: jagged on all sides, fibre edge stroked lighter
function tornPath(seed, x0, y0, x1, y1, amp = 10, step = 22) {
  const r = rng(seed); const pts = [];
  const edge = (ax, ay, bx, by) => { const len = Math.hypot(bx - ax, by - ay), n = Math.max(2, Math.round(len / step)); const nx = -(by - ay) / len, ny = (bx - ax) / len; for (let i = 0; i < n; i++) { const f = i / n, j = (r() - 0.5) * 2 * amp; pts.push([ax + (bx - ax) * f + nx * j, ay + (by - ay) * f + ny * j]); } };
  edge(x0, y0, x1, y0); edge(x1, y0, x1, y1); edge(x1, y1, x0, y1); edge(x0, y1, x0, y0);
  ctx.beginPath(); pts.forEach(([x, y], i) => i ? ctx.lineTo(x, y) : ctx.moveTo(x, y)); ctx.closePath();
}
function paper(seed, x0, y0, x1, y1, fillKey, { amp = 9, fibre = 'cream', crumple = 1, shadow = null } = {}) {
  if (shadow) { ctx.save(); ctx.translate(10, 12); tornPath(seed, x0, y0, x1, y1, amp); ctx.fillStyle = shadow; ctx.fill(); ctx.restore(); }
  tornPath(seed, x0, y0, x1, y1, amp); ctx.fillStyle = col(fillKey); ctx.fill();
  if (crumple) { ctx.save(); ctx.clip(); ctx.globalAlpha = crumple; const r = rng(seed + 3); ctx.drawImage(CRUMPLE, -r() * 400 + x0 - 200, -r() * 200 + y0 - 100, 1400, 800); ctx.restore(); }
  if (fibre) { tornPath(seed, x0, y0, x1, y1, amp); ctx.lineWidth = 3.5; ctx.strokeStyle = col(fibre, 0.9); ctx.stroke(); }
}

// debris: triangular shards thrown out of an impact point
function debris(cx, cy, size, t0, t, seed, keys, n = 16, power = 1, life = 0.85) {
  const dt = t - t0; if (dt < 0 || dt > life) return;
  const r = rng(seed); const k = dt / life;
  for (let i = 0; i < n; i++) {
    const a = r() * Math.PI * 2, sp = (260 + r() * 820) * power, rot = r() * 6 + dt * (r() - 0.5) * 18;
    const x = cx + Math.cos(a) * sp * dt * (1 - dt * 0.5) + (r() - 0.5) * size * 0.6, y = cy + Math.sin(a) * sp * dt * 0.75 + 700 * dt * dt;
    const s = size * (0.05 + r() * 0.11) * (1 - k * 0.7);
    ctx.save(); ctx.translate(x, y); ctx.rotate(rot); ctx.globalAlpha = 1 - eIn(k);
    ctx.fillStyle = col(keys[i % keys.length]); ctx.beginPath(); ctx.moveTo(-s, -s * 0.4); ctx.lineTo(s * 0.8, -s * 0.7); ctx.lineTo(s * 0.2, s * 0.9); ctx.closePath(); ctx.fill(); ctx.restore();
  }
}

// ---------- word effects ----------
// Explosive slam: large → 1 with a ghost trail and a palette split that settles
function slam(item, t, o) {
  const w = item.word, p = prog(t, w.t - 0.04, o.dur || 0.2); if (p <= 0) return;
  const e = eOut(p), s = item.size * lerp(o.from || 2.2, 1, e), split = (1 - e) * item.size * 0.16 + (o.splitHold || 0) * beatPulse(t) * item.size * 0.05;
  ctx.save(); ctx.translate(item.x, item.y);
  if (p < 1) for (let g = 3; g >= 1; g--) { const sg = s * (1 + g * 0.18 * (1 - e)); txt(w.text, 0, 0, sg, o.fam, o.weight, col(o.trail || o.fill, 0.18 * (1 - e)), {}); }
  if (split > 0.5) { txt(w.text, -split, 0, s, o.fam, o.weight, col(o.splitA || 'rose', 0.85)); txt(w.text, split, split * 0.3, s, o.fam, o.weight, col(o.splitB || 'peach', 0.85)); }
  if (o.shadow) txt(w.text, item.size * 0.05 + (o.mis || 0), item.size * 0.06 - (o.mis || 0) * 0.4, s, o.fam, o.weight, col(o.shadow, o.shadowA || 1));
  txt(w.text, 0, 0, s, o.fam, o.weight, col(o.fill));
  ctx.restore();
}
// Big Titles wipe: outline preview, filled word wiped in from the right
function wipeIn(item, t, o) {
  const w = item.word, p = eOut(prog(t, w.t - 0.04, 0.16));
  ctx.save(); ctx.translate(item.x, item.y);
  if (p < 1 && o.outline) txt(w.text, 0, 0, item.size, o.fam, o.weight, null, { stroke: col(o.outline, o.outlineA || 0.45), lw: Math.max(1.5, item.size * 0.012) });
  if (p > 0) {
    ctx.save(); const ww = item.w + item.size * 0.4; ctx.beginPath(); ctx.rect(ww / 2 - ww * p, -item.size, ww * p + 4, item.size * 2); ctx.clip();
    const lift = (1 - p) * item.size * 0.12;
    if (o.shadow) txt(w.text, item.size * 0.055 + (o.mis || 0), item.size * 0.065 + lift - (o.mis || 0) * 0.4, item.size, o.fam, o.weight, col(o.shadow, o.shadowA || 1));
    txt(w.text, 0, lift, item.size, o.fam, o.weight, col(o.fill)); ctx.restore();
  }
  ctx.restore();
}
// extruded 3D letters: back-to-front copies, depth colour from blue to rose
function extrude(text, x, y, size, fam, weight, face, depth, dx = 0.55, dy = 0.8, dk = ['blue', 'rose']) {
  const n = Math.max(1, Math.round(depth));
  for (let i = n; i >= 1; i--) txt(text, x + i * dx, y + i * dy, size, fam, weight, mix(dk[0], dk[1], 1 - i / n));
  txt(text, x, y, size, fam, weight, col(face));
}

// ---------- current line in a scene ----------
function lineState(sc, t) {
  let i = 0; for (let j = 0; j < sc.lines.length; j++) if (lineCut[sc.lines[j]] <= t) i = j;
  const li = sc.lines[i]; const L = T.lines[li];
  return { i, li, L, cut: lineCut[li], words: L.words.map(k => ({ ...T.words[k], text: clean(T.words[k].text), k })) };
}
const lastTribe = (sc, t) => { let best = null; for (const li of sc.lines) for (const k of T.lines[li].words) { const w = T.words[k]; if (w.t - 0.04 <= t) { const key = keyOf(w.text); if (key && TRIBE_BARE.includes(key)) best = { text: clean(w.text).replace(/[,.!?]/g, ''), t: w.t, k }; } } return best; };
const plain = s => s.replace(/[,.!?;:]/g, '');

// ---------- theme definitions ----------
const TH = {
  bold:      { bg: 'blue',  ink: 'cream', acc: 'peach', alt: 'rose' },
  collage:   { bg: 'blue',  ink: 'blue',  acc: 'rose',  alt: 'peach' },
  explosive: { bg: 'blue',  ink: 'cream', acc: 'peach', alt: 'rose' },
  sunset3d:  { bg: 'sky',   ink: 'cream', acc: 'sand',  alt: 'rose' },
  minimal:   { bg: 'cream', ink: 'blue',  acc: 'rose',  alt: 'peach' },
  fusion12:  { bg: 'blue',  ink: 'cream', acc: 'peach', alt: 'rose' },
}[THEME] || null;

function shake(t, amt) { const p = strongPulse(t, 0.09); if (p < 0.02) return [0, 0]; const r = rng(Math.floor(t * 60)); return [(r() - 0.5) * amt * p, (r() - 0.5) * amt * p]; }

// ---------- backgrounds ----------
function sky(t) {
  const g = ctx.createLinearGradient(0, 0, 0, H * 0.64);
  g.addColorStop(0, col('blue')); g.addColorStop(0.45, col('rose')); g.addColorStop(0.8, col('peach')); g.addColorStop(1, col('sand'));
  ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  // sun with retro cut stripes
  const sy = H * 0.6 - 8 * bass(t), R = 250 + 14 * beatPulse(t, 0.2);
  ctx.save(); ctx.beginPath(); ctx.arc(W / 2, sy, R, Math.PI, 0); ctx.closePath(); ctx.clip();
  const sg = ctx.createLinearGradient(0, sy - R, 0, sy); sg.addColorStop(0, col('cream')); sg.addColorStop(1, col('sand')); ctx.fillStyle = sg; ctx.fillRect(W / 2 - R, sy - R, R * 2, R);
  ctx.fillStyle = col('peach'); for (let k = 0; k < 6; k++) { const yy = sy - 18 - k * 30 + (t * 22) % 30; ctx.fillRect(W / 2 - R, yy, R * 2, 4 + (6 - k) * 1.4); }
  ctx.restore();
  // torn paper hills (rose far, blue near) and the sea
  const r = rng(77);
  [['rose', H * 0.6, 40, 0.15], ['blue', H * 0.66, 26, 0.35]].forEach(([k, y0, amp, par], li) => {
    ctx.save(); ctx.translate(-((t * 14 * par) % 400), 0); ctx.beginPath(); ctx.moveTo(-50, H);
    for (let x = -50; x <= W + 450; x += 60) ctx.lineTo(x, y0 - Math.abs(Math.sin(x * 0.004 + li * 2)) * amp * 3 + (r() - 0.5) * 10);
    ctx.lineTo(W + 450, H); ctx.closePath(); ctx.fillStyle = col(k); ctx.fill(); ctx.lineWidth = 3; ctx.strokeStyle = col('cream', 0.7); ctx.stroke(); ctx.restore();
  });
  ctx.fillStyle = col('blue'); ctx.fillRect(0, H * 0.7, W, H * 0.3);
  ctx.fillStyle = col('sand', 0.5);
  for (let k = 0; k < 9; k++) { const yy = H * 0.72 + k * k * 4.2, ww = (R * 1.6) * (1 - k / 11); ctx.fillRect(W / 2 - ww / 2 + Math.sin(t * 2 + k) * 14, yy, ww, 3 + k * 0.6); }
  grain('cream', t, 0.5);
}
function background(t, sc) {
  if (TH.bg === 'sky') return sky(t);
  if (THEME === 'bold' && sc.kind === 'chorus') { ctx.fillStyle = col('cream'); ctx.fillRect(0, 0, W, H); grain('blue', t, 0.35); return; }
  ctx.fillStyle = col(TH.bg); ctx.fillRect(0, 0, W, H);
  if (THEME === 'explosive') {
    const g = ctx.createRadialGradient(W / 2, H / 2, 80, W / 2, H / 2, W * 0.7); g.addColorStop(0, mix('blue', 'cream', 0.16 + 0.1 * bass(t))); g.addColorStop(1, col('blue'));
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H); scratches(t); grain('cream', t, 0.45);
  } else if (THEME === 'collage') {
    grain('cream', t, 0.55);
    // two torn bands across the screen, drifting
    ctx.save(); ctx.translate(W / 2, H / 2); ctx.rotate(-0.08); paper(11, -W, -470 + Math.sin(t * 0.3) * 10, W, -330, 'rose', { amp: 12, fibre: 'cream', crumple: 0.8 }); ctx.restore();
    ctx.save(); ctx.translate(W / 2, H / 2); ctx.rotate(0.05); paper(12, -W, 360, W, 520 + Math.sin(t * 0.4) * 10, 'sand', { amp: 12, fibre: 'cream', crumple: 0.8 }); ctx.restore();
  } else if (THEME === 'minimal') {
    ctx.save(); ctx.globalAlpha = 0.28; ctx.drawImage(CRUMPLE, 0, 0, W, H); ctx.restore(); grain('blue', t, 0.4);
  } else grain('cream', t, 0.5);
}

// ---------- giant tribe word behind the verse (Big Titles: cropped word + offset duplicate + echoes) ----------
function giantTribe(sc, t) {
  const tr = lastTribe(sc, t); if (!tr) return;
  const p = eOut(prog(t, tr.t - 0.04, 0.35)), size = 560;
  if (THEME === 'bold' || THEME === 'explosive') {
    const x = W * 0.68 - (t - tr.t) * 22, y = H * 0.86;
    ctx.save(); ctx.globalAlpha = p;
    for (let e = 3; e >= 1; e--) txt(tr.text, x, y - e * size * 0.42, size, F.heavy, 900, null, { stroke: col('cream', 0.1 / e), lw: 2 });
    txt(tr.text, x + 26, y + 22, size, F.heavy, 900, col(THEME === 'bold' ? 'rose' : 'blue', 0.0));
    txt(tr.text, x + 24, y + 20, size, F.heavy, 900, mix('blue', 'rose', 0.55, 0.55));
    txt(tr.text, x, y, size, F.heavy, 900, mix('blue', 'cream', 0.22));
    ctx.restore();
  } else if (THEME === 'collage') {
    const r = rng(tr.k * 7 + 1); const w = measure(fontStr(400, 150, F.grunge), tr.text) + 120;
    ctx.save(); ctx.translate(W - 120 - w / 2, 170 + (1 - p) * -200); ctx.rotate(-0.06 + r() * 0.05);
    paper(tr.k + 500, -w / 2, -95, w / 2, 95, 'peach', { amp: 10, shadow: col('blue', 0.35) });
    txt(tr.text, 0, 4, 150, F.grunge, 400, col('blue')); ctx.restore();
  } else if (THEME === 'sunset3d') {
    ctx.save(); ctx.globalAlpha = p * 0.8; txt(tr.text, W / 2, H * 0.87, 300 * (0.9 + 0.1 * p), F.heavy, 900, null, { stroke: col('cream', 0.7), lw: 3 }); ctx.restore();
  } else if (THEME === 'minimal') {
    ctx.save(); ctx.globalAlpha = p * 0.6; txt(tr.text, W / 2, H * 0.5, 620, F.serif, 900, mix('cream', 'sand', 0.8)); ctx.restore();
  }
}

// ---------- verse lines ----------
function verse(sc, t) {
  const st = lineState(sc, t);
  giantTribe(sc, t);
  const n = st.words.length;
  if (THEME === 'bold') {
    // split panel: half the frame in cream, the text inverts inside it
    const side = st.li % 2 ? 1 : -1, pp = eOut(prog(t, st.cut - 0.02, 0.22));
    const pw = W * 0.5 * pp, px = side > 0 ? W - pw : 0;
    const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.84, maxH: H * 0.74, rows: n <= 2 ? n : n <= 4 ? 2 : 3, uniform: false, maxSize: 300 });
    const draw = (fill, shadow, outline) => items.forEach(it => {
      const k = keyOf(it.word.text);
      wipeIn(it, t, { fam: F.heavy, weight: 900, fill: k ? 'peach' : fill, shadow, shadowA: 0.9, outline });
      if (k) debris(it.x, it.y, it.size, it.word.t, t, it.word.k, ['peach', 'rose', 'cream'], 14, 1);
    });
    draw('cream', 'rose', 'cream');
    ctx.save(); ctx.beginPath(); ctx.rect(px, 0, pw, H); ctx.clip(); ctx.fillStyle = col('cream'); ctx.fillRect(px, 0, pw, H); grain('blue', t, 0.3);
    items.forEach(it => { const k = keyOf(it.word.text); wipeIn(it, t, { fam: F.heavy, weight: 900, fill: k ? 'rose' : 'blue', shadow: 'peach', outline: 'blue' }); });
    ctx.restore();
  } else if (THEME === 'collage') {
    const items = layout(st.words, { fam: F.grunge, weight: 400, maxW: W * 0.7, maxH: H * 0.5, rows: n <= 3 ? 1 : 2, gap: 0.8, lh: 1.7, maxSize: 150 });
    items.forEach(it => {
      const w = it.word, p = prog(t, w.t - 0.04, 0.18); if (p <= 0) return;
      const r = rng(w.k * 31 + 5), e = eBack(p), key = keyOf(w.text);
      const paperKey = key ? 'rose' : ['cream', 'sand', 'peach'][Math.floor(r() * 3)], ink = key ? 'cream' : 'blue';
      const rot = (r() - 0.5) * 0.12 + (1 - e) * 0.25, sc2 = lerp(1.35, 1, e);
      ctx.save(); ctx.translate(it.x, it.y + (1 - e) * -40); ctx.rotate(rot); ctx.scale(sc2, sc2);
      const hw = it.w / 2 + it.size * 0.3, hh = it.size * 0.62;
      paper(w.k * 17 + 3, -hw, -hh, hw, hh, paperKey, { amp: 7, shadow: col('blue', 0.4), fibre: 'cream' });
      txt(w.text, 0, it.size * 0.04, it.size, F.grunge, 400, col(ink));
      // worn print: paper-coloured specks over the letters
      ctx.fillStyle = col(paperKey); for (let q = 0; q < 70; q++) ctx.fillRect((r() - 0.5) * it.w, (r() - 0.5) * it.size * 0.8, 1 + r() * 3, 1 + r() * 2.5);
      ctx.restore();
      if (key) debris(it.x, it.y, it.size * 1.6, w.t, t, w.k, ['cream', 'sand', 'peach'], 12, 0.8);
    });
  } else if (THEME === 'explosive') {
    const [sx, sy] = shake(t, 26); ctx.save(); ctx.translate(sx, sy);
    // previous line flies out sideways
    if (st.i > 0) {
      const pl = sc.lines[st.i - 1], pw = T.lines[pl].words.map(k => ({ ...T.words[k], text: clean(T.words[k].text), k })), q = prog(t, st.cut, 0.2);
      if (q < 1) { const its = layout(pw, { fam: F.heavy, weight: 900, maxW: W * 0.8, maxH: H * 0.5, rows: pw.length <= 3 ? 1 : 2, maxSize: 210 }); const dir = st.li % 2 ? 1 : -1;
        ctx.save(); ctx.globalAlpha = 1 - q; its.forEach(it => { const dx = dir * eIn(q) * W * 1.1; txt(it.word.text, it.x + dx, it.y, it.size, F.heavy, 900, col('cream')); txt(it.word.text, it.x + dx * 0.9, it.y, it.size, F.heavy, 900, col('rose', 0.5)); }); ctx.restore(); }
    }
    const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.8, maxH: H * 0.5, rows: n <= 3 ? 1 : 2, maxSize: 210 });
    items.forEach(it => {
      const key = keyOf(it.word.text);
      if (key) { const q = prog(t, it.word.t, 1.1); if (q > 0 && q < 1) { ctx.save(); ctx.globalAlpha = 0.35 * (1 - q); txt(plain(it.word.text), W / 2, H / 2, 420 + 500 * eOut(q), F.heavy, 900, col('cream')); ctx.restore(); } }
      slam(it, t, { fam: F.heavy, weight: 900, fill: key ? 'peach' : 'cream', shadow: 'rose', shadowA: 0.8, from: key ? 3 : 2.2 });
      debris(it.x, it.y, it.size, it.word.t, t, it.word.k, key ? ['peach', 'cream', 'rose'] : ['cream', 'rose'], key ? 26 : 10, key ? 1.5 : 0.8);
    });
    ctx.restore();
  } else if (THEME === 'sunset3d') {
    const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.82, maxH: H * 0.42, rows: n <= 3 ? 1 : 2, maxSize: 200, cy: H * 0.27 });
    ctx.save(); ctx.translate(W / 2, H * 0.27); ctx.transform(1, -0.035, 0, 1, 0, 0); ctx.translate(-W / 2, -H * 0.27);
    items.forEach(it => {
      const w = it.word, p = prog(t, w.t - 0.04, 0.22); if (p <= 0) return;
      const e = eBack(p), key = keyOf(w.text), s = it.size * lerp(0.4, 1, e), d = 18 * eOut(p) * (it.size / 160);
      extrude(w.text, it.x, it.y - (1 - eOut(p)) * 60, s, F.heavy, 900, key ? 'sand' : 'cream', d, 0.55, 0.85);
      if (key) debris(it.x, it.y, it.size, w.t, t, w.k, ['cream', 'sand', 'peach'], 16, 1.1);
    });
    ctx.restore();
  } else if (THEME === 'minimal') {
    const items = layout(st.words, { fam: F.serif, weight: 900, maxW: W * 0.78, maxH: H * 0.44, rows: n <= 3 ? 1 : 2, maxSize: 170 });
    items.forEach(it => {
      const w = it.word, key = keyOf(w.text), p = prog(t, w.t - 0.04, 0.25);
      if (p <= 0) { txt(w.text, it.x, it.y, it.size, F.serif, 900, mix('cream', 'sand', 0.9)); return; }
      if (key) {
        const r = rng(w.k); ctx.save(); ctx.translate(it.x, it.y); ctx.rotate((r() - 0.5) * 0.08); const hw = it.w / 2 + 30;
        const pe = eOut(prog(t, w.t - 0.04, 0.15)); ctx.scale(pe, pe); paper(w.k + 9, -hw, -it.size * 0.6, hw, it.size * 0.6, 'peach', { amp: 7, crumple: 0.6 }); ctx.restore();
        slam(it, t, { fam: F.serif, weight: 900, fill: 'blue', from: 2.6, splitA: 'rose', splitB: 'sand', trail: 'rose' });
        debris(it.x, it.y, it.size * 1.2, w.t, t, w.k, ['rose', 'peach', 'blue'], 20, 1.2);
      } else {
        const e = eOut(p), now = clamp(1 - (t - w.t) / 0.5);
        txt(w.text, it.x, it.y + (1 - e) * 26, it.size, F.serif, 900, mix('blue', 'rose', now * 0.85, e));
      }
    });
    const L = st.L, u = prog(t, st.cut, Math.max(0.3, L.sungEnd - st.cut));
    ctx.fillStyle = col('rose'); ctx.fillRect(W / 2 + 160 - 320 * u, H * 0.5 + 170, 320 * u, 5);
  }
}

// ---------- chorus ----------
function chorus(sc, t) {
  const st = lineState(sc, t), n = st.words.length;
  if (THEME === 'bold') {
    // explosive chorus on cream: lines slam in, previous lines stack above and fade (overlapping stack)
    const [sx, sy] = shake(t, 18); ctx.save(); ctx.translate(sx, sy);
    for (let b = Math.max(0, st.i - 2); b <= st.i; b++) {
      const li = sc.lines[b], ws = T.lines[li].words.map(k => ({ ...T.words[k], text: clean(T.words[k].text), k }));
      const age = st.i - b, mv = b < st.i ? eOut(prog(t, lineCut[sc.lines[b + 1]], 0.25)) + age - 1 : 0;
      const items = layout(ws, { fam: F.heavy, weight: 900, maxW: W * 0.86, maxH: H * 0.44, rows: ws.length <= 3 ? 1 : 2, maxSize: 230, cy: H * 0.56 - mv * 250 });
      ctx.save(); ctx.globalAlpha = b === st.i ? 1 : clamp(0.5 - 0.25 * (mv - 1)) * 0.6;
      items.forEach(it => { const key = keyOf(it.word.text); slam(it, t, { fam: F.heavy, weight: 900, fill: key ? 'rose' : 'blue', shadow: 'peach', from: 2.4, splitA: 'rose', splitB: 'sand', trail: 'blue' }); if (b === st.i) debris(it.x, it.y, it.size, it.word.t, t, it.word.k, ['rose', 'peach', 'blue'], key ? 24 : 9, key ? 1.4 : 0.8); });
      ctx.restore();
    }
    ctx.restore();
  } else if (THEME === 'collage') {
    // Big Titles stack on a torn cream sheet
    const sp = eBack(prog(t, sc.cut - 0.02, 0.3)), r = rng(sc.idx);
    ctx.save(); ctx.translate(W / 2, H / 2 + (1 - sp) * H); ctx.rotate(-0.025 + r() * 0.02);
    paper(sc.idx * 3 + 1, -W * 0.42, -H * 0.38, W * 0.42, H * 0.38, 'cream', { amp: 14, shadow: col('blue', 0.45), fibre: 'sand', crumple: 0.45 }); ctx.restore();
    if (sp > 0.9) {
      const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.72, maxH: H * 0.6, rows: n <= 2 ? n : n <= 4 ? 2 : 3, uniform: false, maxSize: 240 });
      items.forEach(it => { const key = keyOf(it.word.text); wipeIn(it, t, { fam: F.heavy, weight: 900, fill: key ? 'rose' : 'blue', shadow: 'peach', outline: 'blue', outlineA: 0.3 }); if (key) debris(it.x, it.y, it.size, it.word.t, t, it.word.k, ['rose', 'peach'], 16); });
    }
    // rotated tag (Gravel Pit subtext)
    ctx.save(); ctx.translate(W * 0.83, H * 0.13); ctx.rotate(0.12); paper(91, -190, -44, 190, 44, 'rose', { amp: 6 }); txt(P.title, 0, 2, 58, F.grunge, 400, col('cream')); ctx.restore();
  } else if (THEME === 'explosive') {
    const [sx, sy] = shake(t, 34); ctx.save(); ctx.translate(sx, sy);
    for (let b = Math.max(0, st.i - 2); b <= st.i; b++) {
      const li = sc.lines[b], ws = T.lines[li].words.map(k => ({ ...T.words[k], text: clean(T.words[k].text), k }));
      const mv = b < st.i ? eOut(prog(t, lineCut[sc.lines[b + 1]], 0.22)) + (st.i - b - 1) : 0;
      const items = layout(ws, { fam: F.heavy, weight: 900, maxW: W * 0.86, maxH: H * 0.5, rows: ws.length <= 3 ? 1 : 2, maxSize: 250, cy: H * 0.55 - mv * 230 });
      ctx.save(); ctx.globalAlpha = b === st.i ? 1 : clamp(0.55 - 0.3 * (mv - 1)) * 0.55;
      items.forEach(it => { const key = keyOf(it.word.text); slam(it, t, { fam: F.heavy, weight: 900, fill: key ? 'peach' : 'cream', shadow: 'rose', from: 3, splitHold: 1 }); if (b === st.i) debris(it.x, it.y, it.size, it.word.t, t, it.word.k, ['cream', 'peach', 'rose'], key ? 30 : 14, key ? 1.6 : 1); });
      ctx.restore();
    }
    ctx.restore();
  } else if (THEME === 'sunset3d') {
    const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.84, maxH: H * 0.56, rows: n <= 2 ? n : 2, uniform: false, maxSize: 240, cy: H * 0.3 });
    items.forEach(it => {
      const w = it.word, p = prog(t, w.t - 0.04, 0.24); if (p <= 0) return;
      const key = keyOf(w.text), e = eOut(p), s = it.size * lerp(2.2, 1, e), d = 24 * (it.size / 200) * e;
      ctx.save(); ctx.globalAlpha = clamp(p * 3); extrude(w.text, it.x, it.y, s, F.heavy, 900, key ? 'sand' : 'cream', d, 0.6, 0.9); ctx.restore();
      debris(it.x, it.y, it.size, w.t, t, w.k, ['cream', 'sand', 'rose'], key ? 22 : 8, key ? 1.4 : 0.8);
    });
  } else if (THEME === 'minimal') {
    const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.8, maxH: H * 0.6, rows: n <= 2 ? n : 2, uniform: false, maxSize: 230 });
    items.forEach(it => { const key = keyOf(it.word.text); wipeIn(it, t, { fam: F.heavy, weight: 900, fill: key ? 'rose' : 'blue', shadow: 'sand', outline: 'blue', outlineA: 0.18 }); if (key) debris(it.x, it.y, it.size, it.word.t, t, it.word.k, ['rose', 'peach'], 16); });
    const b = beatPulse(t, 0.2); ctx.fillStyle = col('rose'); ctx.fillRect(W / 2 - 80 - 120 * b, H * 0.88, 160 + 240 * b, 6);
  }
}

// ---------- tribe word wall (intro, interludes, outro) ----------
function wall(t, t0, alpha = 1) {
  const cols = 4, rows = 3, cw = W * 0.84 / cols, ch = H * 0.7 / rows, x0 = W * 0.08, y0 = H * 0.15;
  const b0 = Math.max(0, beatIndex(t0)); const lit = beatIndex(t) - b0;
  TRIBES.forEach((name, i) => {
    const c = i % cols, r = Math.floor(i / cols), x = W - x0 - cw * (c + 0.5), y = y0 + ch * (r + 0.5);
    const on = lit >= i, p = on ? eOut(prog(t, beats[b0 + i] - 0.03, 0.18)) : 0, flash = lit === i ? beatPulse(t, 0.2) : 0;
    const nm = name;
    ctx.save(); ctx.globalAlpha = alpha;
    if (THEME === 'collage') {
      const rr = rng(i + 40); ctx.translate(x, y); ctx.rotate((rr() - 0.5) * 0.2);
      const w = measure(fontStr(400, 74, F.grunge), nm) + 60; const s = on ? lerp(1.4, 1, eBack(prog(t, beats[b0 + i] - 0.03, 0.2))) : 0;
      if (s > 0) { ctx.scale(s, s); paper(i + 60, -w / 2, -56, w / 2, 56, ['cream', 'sand', 'peach'][i % 3], { amp: 6, shadow: col('blue', 0.35) }); txt(nm, 0, 3, 74, F.grunge, 400, col('blue')); }
    } else if (THEME === 'sunset3d') {
      if (p > 0) extrude(nm, x, y - 40, 82 * lerp(1.6, 1, p), F.heavy, 900, flash > 0.2 ? 'sand' : 'cream', 10 * p, 0.5, 0.8);
    } else {
      const ink = THEME === 'minimal' ? 'blue' : 'cream';
      txt(nm, x, y, 86, F.heavy, 900, null, { stroke: col(ink, 0.35), lw: 2 });
      if (p > 0) { ctx.save(); ctx.translate(x, y); ctx.scale(lerp(1.7, 1, p), lerp(1.7, 1, p)); txt(nm, 6, 7, 86, F.heavy, 900, col('rose', 0.8 * p)); txt(nm, 0, 0, 86, F.heavy, 900, col(flash > 0.25 ? 'peach' : ink, p)); ctx.restore(); }
    }
    ctx.restore();
  });
}

// ---------- title card (intro + outro) ----------
function title(t, tIn, tOut, { exit = true } = {}) {
  const p = prog(t, tIn - 0.03, 0.26); if (p <= 0) return;
  const q = exit ? prog(t, tOut - 0.35, 0.35) : 0;
  const e = eOut(p), big = 400 * lerp(2.6, 1, e) * (1 + 0.5 * eIn(q)), cy = H * 0.56;
  ctx.save(); ctx.globalAlpha = 1 - eIn(q);
  const ink = THEME === 'minimal' ? 'blue' : 'cream';
  // Big Titles echoes above and below
  if (THEME !== 'sunset3d') for (let k = 1; k <= 2; k++) { const a = 0.16 * e / k; txt(P.title, W / 2, cy - k * 300, 400, F.heavy, 900, null, { stroke: col(ink, a), lw: 2.5 }); txt(P.title, W / 2, cy + k * 300, 400, F.heavy, 900, null, { stroke: col(ink, a), lw: 2.5 }); }
  if (THEME === 'sunset3d') extrude(P.title, W / 2, cy - 60, big, F.heavy, 900, 'cream', 30 * e, 0.6, 0.9);
  else {
    if (p < 1) for (let g = 3; g >= 1; g--) txt(P.title, W / 2, cy, big * (1 + g * 0.15 * (1 - e)), F.heavy, 900, col(ink, 0.15 * (1 - e)));
    const split = (1 - e) * 60 + 8 * beatPulse(t);
    txt(P.title, W / 2 - split, cy, big, F.heavy, 900, col('rose', 0.85)); txt(P.title, W / 2 + split, cy, big, F.heavy, 900, col('peach', 0.85));
    txt(P.title, W / 2 + 18, cy + 22, big, F.heavy, 900, col(THEME === 'minimal' ? 'sand' : 'rose'));
    txt(P.title, W / 2, cy, big, F.heavy, 900, col(ink));
  }
  // parasha caption on a torn label, one beat later
  const b1 = beats[Math.min(beats.length - 1, beatIndex(tIn) + 1)], c = eBack(prog(t, b1 - 0.03, 0.22));
  if (c > 0) {
    const cap = P.parasha + '  –', cw = measure(fontStr(400, 84, F.grunge), cap) + 90;
    ctx.save(); ctx.translate(W / 2 + 330, cy - 290 - (THEME === 'sunset3d' ? 60 : 0)); ctx.rotate(-0.05); ctx.scale(lerp(1.5, 1, c), lerp(1.5, 1, c));
    paper(808, -cw / 2, -64, cw / 2, 64, THEME === 'collage' ? 'peach' : 'rose', { amp: 7, shadow: col('blue', 0.35) });
    txt(cap, 0, 4, 84, F.grunge, 400, col('cream')); ctx.restore();
  }
  ctx.restore();
  debris(W / 2, cy, 420, tIn, t, 5, ['cream', 'peach', 'rose', 'sand'], 40, 1.9, 1.1);
  if (exit) debris(W / 2, cy, 420, tOut - 0.1, t, 9, ['cream', 'peach', 'rose', 'sand'], 46, 2.2, 1.0);
}

// ---------- transitions on section cuts ----------
function transition(t) {
  for (const sc of scenes) {
    if (sc.idx === 0) continue; const c = sc.cut; if (t < c - 0.16 || t > c + 0.24) continue;
    if (THEME === 'bold' || THEME === 'minimal') {
      const k = t < c ? eIn(prog(t, c - 0.16, 0.16)) : 1 - eOut(prog(t, c, 0.22));
      const x = t < c ? W - W * k : 0, w = W * k;
      ctx.fillStyle = col(THEME === 'minimal' ? 'blue' : (sc.kind === 'chorus' ? 'blue' : 'cream')); ctx.fillRect(t < c ? x : W - w - 0 * x, 0, w, H);
      if (THEME === 'bold') { ctx.fillStyle = col('rose'); ctx.fillRect(t < c ? x - 40 : W - w - 40, 0, 40, H); }
    } else if (THEME === 'collage' || THEME === 'sunset3d' || THEME === 'fusion12') {
      const k = t < c ? eIn(prog(t, c - 0.16, 0.16)) : 1 - eOut(prog(t, c, 0.22));
      if (THEME === 'fusion12') { ctx.fillStyle = col('rose'); ctx.fillRect(W - W * 1.1 * k - 46, 0, 26, H); }
      if (THEME === 'collage' || THEME === 'fusion12') paper(sc.idx * 5 + 2, W - W * 1.1 * k, -40, W + 60, H + 40, 'sand', { amp: 22, fibre: 'cream' });
      else paper(sc.idx * 5 + 2, -40, -60, W + 40, H * 1.1 * k, 'blue', { amp: 24, fibre: 'cream' });
    } else if (THEME === 'explosive') {
      const f = 1 - prog(t, c, 0.16); if (t >= c) { ctx.fillStyle = col('cream', 0.75 * f); ctx.fillRect(0, 0, W, H); }
      debris(W / 2, H / 2, 500, c, t, sc.idx * 3, ['cream', 'peach', 'rose'], 30, 2.4, 0.6);
    }
  }
}

// ---------- fusion12: Bold (1) x Collage (2), with a cut-paper picture for every tribe ----------
// Verse: torn cream half-panel (side flips per tribe, re-pasted per line), heavy titles wiped in and
// inverted inside the panel, the tribe's cut-paper card pasted on the other half with a taped label.
// Chorus: a torn cream sheet over a border of small tribe cards; lines slam in and stack.
// Intro / interludes: a wall of the twelve cards lit beat by beat; outro: the cards gather into one collage.
const tribeIdx = text => { const k = keyOf(text); return k ? TRIBE_BARE.indexOf(k) : -1; };
// per line: the tribes named in it (with their sung times)
const lineTribes = T.lines.map(l => l.words.map(k => ({ idx: tribeIdx(T.words[k].text), t: T.words[k].t })).filter((x, i, arr) => x.idx >= 0 && arr.findIndex(y => y.idx === x.idx) === i));
// per scene: groups of tribes, each starting at the cut of the line that names them
let groupCount = 0;
for (const sc of scenes) {
  if (!sc.lines) continue;
  sc.groups = [];
  for (const li of sc.lines) if (lineTribes[li].length) sc.groups.push({ cut: lineCut[li], li, items: lineTribes[li], side: (groupCount++ % 2) ? 1 : -1 });
  sc.groups.forEach((g, i) => { g.end = i + 1 < sc.groups.length ? sc.groups[i + 1].cut : sc.end; });
}
const groupAt = (sc, t) => { let g = null; for (const x of sc.groups || []) if (x.cut <= t) g = x; return g; };

function labelPaper(text, s = 1) {
  const fs = 62, w = measure(fontStr(400, fs, F.grunge), text) + 64;
  ctx.save(); ctx.scale(Math.max(0.7, s), Math.max(0.7, s));
  paper(text.length * 17 + 3, -w / 2, -46, w / 2, 46, 'rose', { amp: 6, shadow: col('blue', 0.35), crumple: 0.5 });
  txt(text, 0, 3, fs, F.grunge, 400, col('cream'));
  ctx.restore(); tape(w / 2 * Math.max(0.7, s) - 8, -30, 0.5, 90, 26);
}
function regMarks() {
  ctx.save(); ctx.strokeStyle = col('cream', 0.5); ctx.lineWidth = 1.6;
  for (const [x, y] of [[54, 54], [W - 54, 54], [54, H - 54], [W - 54, H - 54]]) {
    ctx.beginPath(); ctx.arc(x, y, 13, 0, Math.PI * 2); ctx.moveTo(x - 24, y); ctx.lineTo(x + 24, y); ctx.moveTo(x, y - 24); ctx.lineTo(x, y + 24); ctx.stroke();
  }
  ['blue', 'rose', 'peach', 'sand', 'cream'].forEach((k, i) => { ctx.fillStyle = col(k); ctx.fillRect(W - 300 + i * 30, 44, 24, 18); });
  ctx.strokeStyle = col('cream', 0.5); ctx.strokeRect(W - 300, 44, 144, 18);
  ctx.restore();
}
function bg12(t) {
  ctx.fillStyle = col('blue'); ctx.fillRect(0, 0, W, H);
  ctx.save(); ctx.globalAlpha = 0.2; ctx.drawImage(CRUMPLE, 0, 0, W, H); ctx.restore();
  grain('cream', t, 0.5); regMarks();
}
const mis = t => strongPulse(t, 0.12) * 6;     // misregistration kick on strong downbeats only

// torn-paper bits thrown out of a key word
function paperBits(cx, cy, size, t0, t, seed, keys, n = 14, power = 1, life = 0.8) {
  const dt = t - t0; if (dt < 0 || dt > life) return;
  const r = rng(seed + 77), k = dt / life;
  for (let i = 0; i < n; i++) {
    const a = r() * Math.PI * 2, sp = (240 + r() * 700) * power, spin = (r() - 0.5) * 9;
    const x = cx + Math.cos(a) * sp * dt * (1 - dt * 0.5), y = cy + Math.sin(a) * sp * dt * 0.7 + 650 * dt * dt, s = size * (0.06 + r() * 0.08);
    ctx.save(); ctx.translate(x, y); ctx.rotate(r() * 6 + spin * dt); ctx.globalAlpha = 1 - eIn(k);
    ctx.beginPath(); for (let v = 0; v < 6; v++) { const ang = v / 6 * Math.PI * 2, rr = s * (0.6 + r() * 0.5); v ? ctx.lineTo(Math.cos(ang) * rr, Math.sin(ang) * rr * 0.7) : ctx.moveTo(Math.cos(ang) * rr, Math.sin(ang) * rr * 0.7); }
    ctx.closePath(); ctx.fillStyle = col(keys[i % keys.length]); ctx.fill(); ctx.lineWidth = 1.5; ctx.strokeStyle = col('cream', 0.8); ctx.stroke(); ctx.restore();
  }
}

function verse12(sc, t) {
  bg12(t);
  const st = lineState(sc, t), g = groupAt(sc, t), side = g ? g.side : (sc.groups && sc.groups.length ? -sc.groups[0].side : -1);
  const n = st.words.length;
  // which side the panel is on, and when it last flipped
  const flipAt = g ? g.cut : sc.cut;
  const slide = eOut(prog(t, flipAt - 0.02, 0.28)), nudge = (1 - eOut(prog(t, st.cut - 0.02, 0.2))) * 34;
  const edge = W / 2 + side * (nudge - (1 - slide) * W * 0.55);
  const px0 = side > 0 ? edge : -60, px1 = side > 0 ? W + 60 : edge;
  // cards: previous group tearing off, current group pasting on
  const cardX = side > 0 ? W * 0.25 : W * 0.75;
  for (const gg of sc.groups || []) {
    if (t < gg.items[0].t - 0.1 || t > gg.end + 0.2) continue;
    const cx = gg.side > 0 ? W * 0.25 : W * 0.75, two = gg.items.length > 1;
    gg.items.forEach((it, j) => {
      const r = rng(gg.li * 11 + j), ang = (r() - 0.5) * 0.06 + (two ? (j ? 0.07 : -0.06) : 0);
      drawTribe(it.idx, cx + (two ? (j ? 120 : -120) : 0), H * 0.55 + (two ? (j ? 90 : -60) : 0), two ? 1.12 : 1.5, t, it.t - 0.04,
        { tOut: gg.end - 0.02, angle: ang, label: TRIBES[it.idx], sway: 1 });
    });
  }
  // before any tribe: the twelve sons gathered, fanned like a hand of cards
  if (!g && sc.groups) {
    const b0 = Math.max(0, beatIndex(sc.cut));
    for (let i = 0; i < 12; i++) { const ti = beats[b0 + i] ?? sc.cut; const a = (i - 5.5) * 0.085;
      ctx.save(); ctx.translate(cardX, H * 0.62 + 420); ctx.rotate(a); drawTribe(i, 0, -440, 0.82, t, ti, { tOut: (sc.groups[0] ? sc.groups[0].cut : sc.end) - 0.02, angle: 0 }); ctx.restore(); }
  }
  // the panel
  ctx.save(); tornPath(st.li * 7 + 1, px0, -60, px1, H + 60, 16, 26); ctx.fillStyle = col('blue', 0.35); ctx.translate(side > 0 ? -10 : 10, 0); ctx.fill(); ctx.restore();
  paper(st.li * 7 + 1, px0, -60, px1, H + 60, 'cream', { amp: 16, crumple: 0.4, fibre: 'sand' });
  // the words: heavy blue titles set inside the cream panel
  const items = layout(st.words, { fam: F.heavy, weight: 900, maxW: W * 0.4, maxH: H * 0.7, rows: n <= 2 ? n : n <= 4 ? 2 : 3, uniform: false, maxSize: 220 });
  const dx = side * W * 0.25 + side * nudge; items.forEach(it => it.x += dx);
  const m = mis(t);
  items.forEach(it => { const key = keyOf(it.word.text); wipeIn(it, t, { fam: F.heavy, weight: 900, fill: key ? 'rose' : 'blue', shadow: 'peach', outline: 'blue', outlineA: 0.22, mis: m }); });
  items.forEach(it => { if (keyOf(it.word.text)) paperBits(it.x, it.y, it.size * 1.3, it.word.t, t, it.word.k, ['peach', 'rose', 'sand'], 14, 1); });
}

// chorus border: small two-tone cards peeking from under the sheet
const BORDER = (() => { const r = rng(5150), out = []; for (let i = 0; i < 12; i++) { const top = i < 6, k = i % 6; out.push({ i, x: W * (0.1 + k * 0.16) + (r() - 0.5) * 50, y: top ? 96 + r() * 20 : H - 96 - r() * 20, a: (r() - 0.5) * 0.3 }); } return out; })();
function chorus12(sc, t) {
  bg12(t);
  const st = lineState(sc, t);
  BORDER.forEach((c, j) => drawTribe(c.i, c.x, c.y, 0.42, t, sc.cut + 0.05 + j * 0.045 + (j % 3) * 0.015, { angle: c.a, mono: c.i % 2 ? 'blue' : 'rose', label: null }));
  const sp = eOut(prog(t, sc.cut - 0.02, 0.32)), r = rng(sc.idx);
  ctx.save(); ctx.translate(W / 2, H / 2 + (1 - sp) * H * 0.9); ctx.rotate(-0.018 + r() * 0.02 + (1 - sp) * 0.06);
  paper(sc.idx * 3 + 1, -W * 0.4, -H * 0.36, W * 0.4, H * 0.36, 'cream', { amp: 14, shadow: col('blue', 0.45), fibre: 'sand', crumple: 0.4 });
  ctx.restore();
  tape(W * 0.12, H * 0.15, -0.6); tape(W * 0.88, H * 0.85, -0.6);
  ctx.save(); ctx.translate(W * 0.81, H * 0.17); ctx.rotate(0.1); paper(91, -150, -40, 150, 40, 'rose', { amp: 6, crumple: 0.5 }); txt(P.title, 0, 2, 54, F.grunge, 400, col('cream')); ctx.restore();
  if (sp < 0.85) return;
  const m = mis(t);
  for (let b = Math.max(0, st.i - 2); b <= st.i; b++) {
    const li = sc.lines[b], ws = T.lines[li].words.map(k => ({ ...T.words[k], text: clean(T.words[k].text), k }));
    const mv = b < st.i ? eOut(prog(t, lineCut[sc.lines[b + 1]], 0.24)) + (st.i - b - 1) : 0;
    const items = layout(ws, { fam: F.heavy, weight: 900, maxW: W * 0.7, maxH: H * 0.42, rows: ws.length <= 3 ? 1 : 2, maxSize: 200, cy: H * 0.54 - mv * 210 });
    if (b < st.i && mv > 1.6) continue;
    ctx.save(); ctx.globalAlpha = b === st.i ? 1 : clamp(0.5 - 0.3 * (mv - 1)) * 0.55;
    items.forEach(it => { const key = keyOf(it.word.text); slam(it, t, { fam: F.heavy, weight: 900, fill: key ? 'rose' : 'blue', shadow: 'peach', from: 2.2, splitA: 'rose', splitB: 'sand', trail: 'blue', mis: m });
      if (b === st.i && key) paperBits(it.x, it.y, it.size * 1.4, it.word.t, t, it.word.k, ['rose', 'peach', 'blue'], 18, 1.2); });
    ctx.restore();
  }
}

// the twelve cards as a wall (lit one per beat) or gathered into a collage
const WALL = TRIBES.map((_, i) => { const c = i % 4, rr = Math.floor(i / 4), r = rng(i + 303); return { x: W - W * 0.1 - (W * 0.8 / 4) * (c + 0.5), y: H * 0.2 + (H * 0.64 / 3) * (rr + 0.5) + 10, a: (r() - 0.5) * 0.1 }; });
const PILE = TRIBES.map((_, i) => { const r = rng(i + 808), a = i / 12 * Math.PI * 2 + 0.3; return { x: W / 2 + Math.cos(a) * (560 + r() * 120), y: H / 2 + Math.sin(a) * (300 + r() * 60), a: (r() - 0.5) * 0.5 }; });
function wall12(t, t0, { gather = null, stagger = 0 } = {}) {
  const b0 = Math.max(0, beatIndex(t0));
  WALL.forEach((w, i) => {
    let x = w.x, y = w.y, a = w.a, s = 0.56;
    if (gather != null) { const k = (x => x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2)(prog(t, gather + i * 0.03, 0.7)); x = lerp(x, PILE[i].x, k); y = lerp(y, PILE[i].y, k); a = lerp(a, PILE[i].a, k); s = lerp(0.56, 0.64, k); }
    drawTribe(i, x, y, s, t, stagger ? t0 + i * stagger + (i % 3) * 0.012 : (beats[b0 + i] ?? t0), { angle: a, label: TRIBES[i] });
  });
}
function dim(a) { if (a > 0) { ctx.fillStyle = col('blue', a); ctx.fillRect(0, 0, W, H); } }

function frame12(sc, t) {
  if (sc.kind === 'verse') return verse12(sc, t);
  if (sc.kind === 'chorus') return chorus12(sc, t);
  bg12(t);
  if (sc.kind === 'intro') { wall12(t, 0.1); dim(0.62 * eOut(prog(t, introSlam, 0.3))); title(t, introSlam, sc.end); }
  else if (sc.kind === 'inter') wall12(t, sc.cut);
  else if (sc.kind === 'outro') {
    const tIn = beats[Math.min(beats.length - 1, beatIndex(sc.cut) + 4)];
    wall12(t, sc.cut, { gather: sc.cut + 1.0, stagger: 0.05 }); dim(0.45 * eOut(prog(t, tIn, 0.3)));
    title(t, tIn, T.duration, { exit: false });
    const f = prog(t, T.duration - 1.6, 1.4); if (f > 0) { ctx.fillStyle = col('blue', eIn(f)); ctx.fillRect(0, 0, W, H); }
  }
}

// ---------- frame ----------
function renderFrame(t) {
  const sc = sceneAt(t);
  ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.globalAlpha = 1; ctx.globalCompositeOperation = 'source-over';
  if (THEME === 'fusion12') { frame12(sc, t); transition(t); return; }
  background(t, sc);
  if (sc.kind === 'intro') {
    wall(t, 0.1, 1 - 0.75 * eOut(prog(t, introSlam, 0.3)));
    title(t, introSlam, sc.end);
  } else if (sc.kind === 'inter') {
    wall(t, sc.cut, 0.9);
  } else if (sc.kind === 'outro') {
    const tIn = beats[Math.min(beats.length - 1, beatIndex(sc.cut) + 2)];
    wall(t, sc.cut, 1 - 0.75 * eOut(prog(t, tIn, 0.3)));
    title(t, tIn, T.duration, { exit: false });
    const f = prog(t, T.duration - 1.6, 1.4); if (f > 0) { ctx.fillStyle = col(TH.bg === 'cream' ? 'cream' : 'blue', eIn(f)); ctx.fillRect(0, 0, W, H); }
  } else if (sc.kind === 'verse') verse(sc, t);
  else chorus(sc, t);
  transition(t);
}

window.renderFrame = renderFrame;
window.SCENES = scenes;
window.engineReady = (async () => {
  await Promise.all([[900, F.heavy], [400, F.grunge], [900, F.serif], [900, F.sans], [400, F.head]].map(([w, f]) => document.fonts.load(`${w} 100px ${f}`, 'אבגד')));
  await document.fonts.ready; mcache.clear(); buildTextures();
  initTribes({ ctx, rng, col, clamp, eOut, crumple: CRUMPLE, labelPaper });
  renderFrame(parseFloat(new URLSearchParams(location.search).get('t') || '0'));
  return true;
})();
