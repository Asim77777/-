// beatparasha fusion engine. Deterministic: every frame is a pure function of t.
// Motion language: player card + tilted lyric sheet (tsn), 3D stage + particle headline (whizz),
// waveform timeline + mesh blobs (Eleven Music), letter ring + stretch/iris cuts (RYSE).
// Colour: only the six palette swatches below, mixed with each other.
import * as THREE from './vendor/three.module.min.js';

const T = window.TIMING;
// per-song texts and choices, from data/project.json (copied into timing.js by align.py)
const P = T.project;
const THEME = new URLSearchParams(location.search).get('theme');
const MODE3D = THEME === 'fusion3d', PLUS = THEME === 'fusionplus';
const W = 1920, H = 1080;
const HEX = { deep: '#213A58', ocean: '#0C6478', teal: '#15919B', cyan: '#09D1C7', aqua: '#46DFB1', mint: '#80EE98' };
const RGB = Object.fromEntries(Object.entries(HEX).map(([k, h]) => [k, [1, 3, 5].map(i => parseInt(h.substr(i, 2), 16))]));
const rgba = (k, a = 1) => `rgba(${RGB[k][0]},${RGB[k][1]},${RGB[k][2]},${a})`;
const vec3 = k => new THREE.Vector3(...RGB[k].map(v => v / 255));

// ---------- math / timing ----------
const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
const lerp = (a, b, k) => a + (b - a) * k;
const prog = (t, a, d) => clamp((t - a) / d);
const eOut = x => (x >= 1 ? 1 : 1 - Math.pow(2, -10 * x));       // expo-out: every entrance
const eIn = x => x * x * x;                                        // cubic-in: every exit
const eInOut = x => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2);
function rng(seed) { let a = seed >>> 0; return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
const beats = T.beats, accent = T.accent;
function beatIndex(t) { if (t < beats[0]) return -1; let lo = 0, hi = beats.length - 1; while (lo < hi) { const m = (lo + hi + 1) >> 1; if (beats[m] <= t) lo = m; else hi = m - 1; } return lo; }
function beatPulse(t, d = 0.15) { const i = beatIndex(t); return i < 0 ? 0 : Math.exp(-(t - beats[i]) / d) * (0.35 + 0.65 * accent[i]); }
const nearestBeat = t => { const i = Math.max(0, beatIndex(t)); return (i + 1 < beats.length && beats[i + 1] - t < t - beats[i]) ? beats[i + 1] : beats[i]; };
const series = (arr, t) => arr[clamp(Math.floor(t * 30), 0, arr.length - 1)] || 0;
const energy = t => { let s = 0; for (let k = -5; k <= 5; k++) s += series(T.energy, t + k / 30); return s / 11; };
const bass = t => series(T.bass, t);
const fmtTime = s => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`;

// ---------- scenes ----------
const HEB_NUM = ['', 'א׳', 'ב׳', 'ג׳', 'ד׳', 'ה׳', 'ו׳', 'ז׳', 'ח׳'];
function sectionLabel(name) {
  const m = name.match(/^Verse (\d)/); if (m) return 'בַּיִת ' + HEB_NUM[+m[1]];
  return { 'Chorus': 'פִּזְמוֹן', 'Final Chorus': 'פִּזְמוֹן אַחֲרוֹן', 'Post-Chorus': 'מַעֲבָר', 'Outro': 'סִיּוּם' }[name] || name;
}
const kindOf = name => /Chorus/.test(name) && !/Post/.test(name) ? 'chorus' : (name === 'Post-Chorus' || name === 'Outro' ? 'ring' : 'verse');
const scenes = [{ kind: 'intro', cut: 0, label: 'פְּתִיחָה' }];
T.sections.forEach((s, i) => {
  if (i > 0) {
    const prev = T.sections[i - 1]; const end = T.lines[prev.lines[prev.lines.length - 1]].t1;
    if (s.cut - end > 4) scenes.push({ kind: 'inter', cut: nearestBeat(end + 0.25), label: 'קֶטַע נְגִינָה', next: sectionLabel(s.name) });
  }
  scenes.push({ kind: kindOf(s.name), cut: s.cut, sec: i, label: sectionLabel(s.name), lines: s.lines });
});
{ const last = T.lines[T.lines.length - 1]; scenes.push({ kind: 'outro', cut: nearestBeat(last.t1 + 0.3), label: 'סִיּוּם' }); }
scenes.forEach((s, i) => { s.idx = i; s.end = i + 1 < scenes.length ? scenes[i + 1].cut : T.duration + 1; });
const sceneAt = t => { let s = scenes[0]; for (const x of scenes) if (x.cut <= t) s = x; return s; };

// ---------- renderer ----------
THREE.ColorManagement.enabled = false;               // pass palette values through untouched
const canvas = document.getElementById('c');
const renderer = new THREE.WebGLRenderer({ canvas, antialias: true, preserveDrawingBuffer: true });
renderer.setPixelRatio(1); renderer.setSize(W, H, false); renderer.outputColorSpace = THREE.LinearSRGBColorSpace;
const rt = new THREE.WebGLRenderTarget(W, H, { samples: 2 });
const scene = new THREE.Scene();
const camera = new THREE.PerspectiveCamera(35, W / H, 0.1, 200);
const DIST = 14.27;                                     // a 16x9 plane at z=0 fills the frame
const tex = c => { const x = new THREE.CanvasTexture(c); x.colorSpace = THREE.NoColorSpace; x.anisotropy = 8; return x; };
const mk2d = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; return [c, c.getContext('2d')]; };

// (a) mesh-gradient background (Eleven Music)
const bgMat = new THREE.ShaderMaterial({
  depthWrite: false, depthTest: false,
  uniforms: { t: { value: 0 }, bass: { value: 0 }, mood: { value: 0 }, cDeep: { value: vec3('deep') }, cOcean: { value: vec3('ocean') }, cTeal: { value: vec3('teal') }, cCyan: { value: vec3('cyan') }, cAqua: { value: vec3('aqua') } },
  vertexShader: 'varying vec2 v; void main(){ v = uv; gl_Position = vec4(position.xy * 2.0, 0.9999, 1.0); }',
  fragmentShader: `
    uniform float t, bass, mood; uniform vec3 cDeep, cOcean, cTeal, cCyan, cAqua; varying vec2 v;
    float blob(vec2 p, vec2 c, float r){ vec2 d = p - c; d.x *= 1.777; return exp(-dot(d, d) / (r * r)); }
    void main(){
      vec2 p = v; float s = t * 0.06;
      float b1 = blob(p, vec2(0.30 + 0.18 * sin(s * 1.3), 0.62 + 0.14 * cos(s * 1.1)), 0.42 + 0.05 * bass);
      float b2 = blob(p, vec2(0.72 + 0.16 * cos(s * 0.9 + 1.7), 0.38 + 0.18 * sin(s * 1.4 + 0.4)), 0.36 + 0.06 * bass);
      float b3 = blob(p, vec2(0.52 + 0.24 * sin(s * 0.7 + 3.1), 0.22 + 0.10 * cos(s * 1.7 + 2.2)), 0.30);
      float b4 = blob(p, vec2(0.15 + 0.10 * cos(s * 1.9 + 0.9), 0.20 + 0.12 * sin(s * 1.2 + 4.0)), 0.26);
      vec3 col = cDeep;
      col = mix(col, cOcean, clamp(b1 * 0.95, 0.0, 1.0));
      col = mix(col, cTeal, clamp(b2 * (0.55 + 0.25 * mood), 0.0, 1.0));
      col = mix(col, cCyan, clamp(b3 * (0.18 + 0.30 * mood) * (0.7 + 0.6 * bass), 0.0, 1.0));
      col = mix(col, cAqua, clamp(b4 * 0.22 * mood, 0.0, 1.0));
      float vig = smoothstep(1.15, 0.35, length((v - 0.5) * vec2(1.6, 1.25)));
      col = mix(cDeep, col, 0.35 + 0.65 * vig);
      gl_FragColor = vec4(col, 1.0);
    }`,
});
const bgQuad = new THREE.Mesh(new THREE.PlaneGeometry(1, 1), bgMat); bgQuad.frustumCulled = false; bgQuad.renderOrder = -10; scene.add(bgQuad);

// (b) lyric sheet: a 2D canvas on a gently curved, tilted plane (tsn)
const [lyrC, lyrX] = mk2d(2048, 1152); const lyrTex = tex(lyrC);
const sheetGeo = new THREE.PlaneGeometry(16, 9, 64, 1);
{ const pos = sheetGeo.attributes.position; for (let i = 0; i < pos.count; i++) { const x = pos.getX(i); pos.setZ(i, -(x * x) / (2 * 24)); } pos.needsUpdate = true; }
const sheet = new THREE.Mesh(sheetGeo, new THREE.MeshBasicMaterial({ map: lyrTex, transparent: true, depthWrite: false }));
scene.add(sheet);
// 3D mode: real-looking extrusion = stacked copies of the text plane behind the face, shaded deep→teal
const extrudeMat = (map, col) => new THREE.ShaderMaterial({
  transparent: true, depthWrite: false, uniforms: { map: { value: map }, col: { value: col }, op: { value: 1 } },
  vertexShader: 'varying vec2 v; void main(){ v = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }',
  fragmentShader: 'uniform sampler2D map; uniform vec3 col; uniform float op; varying vec2 v; void main(){ float a = texture2D(map, v).a; if (a < 0.02) discard; gl_FragColor = vec4(col, a * op); }',
});
const EXN = 22, EXD = 0.42;
function extrude(mesh, map) {
  if (!MODE3D) return;
  const c0 = vec3('teal'), c1 = vec3('ocean'), c2 = vec3('deep');
  for (let i = EXN; i >= 1; i--) {
    const u = i / EXN; const col = u < 0.5 ? c0.clone().lerp(c1, u * 2) : c1.clone().lerp(c2, (u - 0.5) * 2);
    const m = new THREE.Mesh(mesh.geometry, extrudeMat(map, col)); m.position.z = -EXD * u; m.renderOrder = -1 - i; mesh.add(m);
  }
  // a thin teal rim right behind the face reads as a bevel
  mesh.renderOrder = 1;
}
extrude(sheet, lyrTex);

// (c) chorus stage (whizz): floor, volumetric beam, headline plane, particle headline, dust
const stage = new THREE.Group(); scene.add(stage);
const floorMat = new THREE.ShaderMaterial({
  transparent: true, depthWrite: false,
  uniforms: { glow: { value: 0 }, cDeep: { value: vec3('deep') }, cOcean: { value: vec3('ocean') }, cCyan: { value: vec3('cyan') }, cAqua: { value: vec3('aqua') } },
  vertexShader: 'varying vec2 v; void main(){ v = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }',
  fragmentShader: `uniform float glow; uniform vec3 cDeep, cOcean, cCyan, cAqua; varying vec2 v;
    void main(){
      float horizon = smoothstep(0.80, 1.0, v.y);               // far edge of the floor
      float pool = exp(-pow(length((v - vec2(0.5, 0.82)) * vec2(1.4, 3.2)), 2.0) * 2.2);
      vec3 c = mix(cDeep, cOcean, horizon * 0.9);
      c = mix(c, cCyan, horizon * horizon * (0.55 + 0.3 * glow));
      c = mix(c, cAqua, pool * (0.25 + 0.35 * glow));
      gl_FragColor = vec4(c, 1.0);
    }`,
});
const floor = new THREE.Mesh(new THREE.PlaneGeometry(60, 30), floorMat); floor.rotation.x = -Math.PI / 2; floor.position.set(0, -3.4, -10); stage.add(floor);
const beamMat = new THREE.ShaderMaterial({
  transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, side: THREE.DoubleSide,
  uniforms: { k: { value: 0 }, cCyan: { value: vec3('cyan') } },
  vertexShader: 'varying vec2 v; varying vec3 n; varying vec3 vp; void main(){ v = uv; n = normalize(normalMatrix * normal); vec4 mv = modelViewMatrix * vec4(position, 1.0); vp = mv.xyz; gl_Position = projectionMatrix * mv; }',
  fragmentShader: `uniform float k; uniform vec3 cCyan; varying vec2 v; varying vec3 n; varying vec3 vp;
    void main(){ float edge = pow(abs(dot(normalize(-vp), n)), 1.6); float fall = smoothstep(0.0, 0.9, v.y) * (0.55 + 0.45 * (1.0 - v.y));
      gl_FragColor = vec4(cCyan * edge * fall * k, 1.0); }`,
});
const beam = new THREE.Mesh(new THREE.ConeGeometry(5.2, 13, 64, 1, true), beamMat); beam.position.set(0, 3.1, -3); stage.add(beam);
const [hdC, hdX] = mk2d(2048, 1152); const hdTex = tex(hdC);
const headline = new THREE.Mesh(new THREE.PlaneGeometry(16, 9), new THREE.MeshBasicMaterial({ map: hdTex, transparent: true, depthWrite: false }));
stage.add(headline);
extrude(headline, hdTex);
const PMAX = 26000;
const pGeo = new THREE.BufferGeometry(); const pPos = new Float32Array(PMAX * 3); pGeo.setAttribute('position', new THREE.BufferAttribute(pPos, 3)); pGeo.setDrawRange(0, 0);
const pMat = new THREE.PointsMaterial({ size: 0.052, color: new THREE.Color(...RGB.mint.map(v => v / 255)), transparent: true, opacity: 1, depthWrite: false });
const pts = new THREE.Points(pGeo, pMat); pts.frustumCulled = false; stage.add(pts);
const DUSTN = 900; const dGeo = new THREE.BufferGeometry(); const dPos = new Float32Array(DUSTN * 3); dGeo.setAttribute('position', new THREE.BufferAttribute(dPos, 3));
const dust = new THREE.Points(dGeo, new THREE.PointsMaterial({ size: 0.03, color: new THREE.Color(...RGB.aqua.map(v => v / 255)), transparent: true, opacity: 0.55, depthWrite: false, blending: THREE.AdditiveBlending }));
dust.frustumCulled = false; stage.add(dust);
const dustSeed = (() => { const r = rng(42); return Array.from({ length: DUSTN }, () => [r(), r(), r(), r()]); })();

// (d) screen-space UI layer (player card, timeline, letter ring)
const [uiC, uiX] = mk2d(W, H); const uiTex = tex(uiC);
const uiScene = new THREE.Scene(); const uiCam = new THREE.OrthographicCamera(-0.5, 0.5, 0.5, -0.5, 0, 1);
uiScene.add(new THREE.Mesh(new THREE.PlaneGeometry(1, 1), new THREE.MeshBasicMaterial({ map: uiTex, transparent: true, depthTest: false })));

// (e) post: vertical stretch + iris ring on cuts (RYSE), fade, dither
const postMat = new THREE.ShaderMaterial({
  uniforms: { tScene: { value: rt.texture }, tUI: { value: uiTex }, stretch: { value: 0 }, iris: { value: -1 }, fade: { value: 1 }, seed: { value: 0 }, cDeep: { value: vec3('deep') }, cAqua: { value: vec3('aqua') } },
  vertexShader: 'varying vec2 v; void main(){ v = uv; gl_Position = vec4(position.xy * 2.0, 0.0, 1.0); }',
  fragmentShader: `uniform sampler2D tScene, tUI; uniform float stretch, iris, fade, seed; uniform vec3 cDeep, cAqua; varying vec2 v;
    float h(vec2 p){ return fract(sin(dot(p, vec2(12.9898, 78.233)) + seed) * 43758.5453); }
    void main(){
      vec3 c = vec3(0.0); float wsum = 0.0;
      if (stretch < 0.002) { vec4 s = texture2D(tScene, v); vec4 u = texture2D(tUI, v); c = mix(s.rgb, u.rgb, u.a); wsum = 1.0; }
      else for (int i = -7; i <= 7; i++) { float f = float(i) / 7.0; float w = 1.0 - abs(f) * 0.6; vec2 uv = v + vec2(0.0, f * stretch * 0.09);
        vec4 s = texture2D(tScene, uv); vec4 u = texture2D(tUI, uv); c += mix(s.rgb, u.rgb, u.a) * w; wsum += w; }
      c /= wsum;
      if (iris >= 0.0) { vec2 d = (v - 0.5) * vec2(1.7778, 1.0); float r = length(d); float ring = smoothstep(0.026, 0.0, abs(r - iris)); c = mix(c, cAqua, ring); }
      c = mix(cDeep, c, fade);
      c += (h(v * 1000.0) - 0.5) / 255.0;                  // dither against gradient banding
      gl_FragColor = vec4(c, 1.0);
    }`,
});
const postScene = new THREE.Scene(); const postQuad = new THREE.Mesh(new THREE.PlaneGeometry(1, 1), postMat); postQuad.frustumCulled = false; postScene.add(postQuad);

// ---------- text helpers (RTL, niqqud) ----------
const F_LYR = "'Heebo'", F_HEAD = "'Suez One'";
const mcache = new Map();
function mw(x, text, font) { const k = font + text; let v = mcache.get(k); if (v === undefined) { x.font = font; x.direction = 'rtl'; v = x.measureText(text).width; mcache.set(k, v); } return v; }
function txt(x, s, px, py, font, fill, align = 'center') { x.font = font; x.direction = 'rtl'; x.textAlign = align; x.textBaseline = 'middle'; x.fillStyle = fill; x.fillText(s, px, py); }
// layout one lyric line into rows of words: [{id, x (right edge), y, w}]
function layWords(x, ids, size, font, maxW, cx, cy) {
  const f = `${font.w} ${size}px ${font.f}`; const sp = size * 0.27;
  const ws = ids.map(id => mw(x, T.words[id].text, f)); const total = ws.reduce((a, b) => a + b, 0) + sp * (ids.length - 1);
  const rows = []; let nr = total > maxW ? 2 : 1; if (total > maxW * 1.9) nr = 3;
  const target = total / nr; let cur = [], acc = 0;
  ids.forEach((id, i) => { if (cur.length && acc + ws[i] > target * 1.06 && rows.length < nr - 1) { rows.push(cur); cur = []; acc = 0; } cur.push(i); acc += ws[i] + sp; });
  rows.push(cur);
  const lh = size * 1.28, out = []; const y0 = cy - (rows.length - 1) * lh / 2;
  rows.forEach((r, ri) => { const rw = r.reduce((a, i) => a + ws[i], 0) + sp * (r.length - 1); let xx = cx + rw / 2; r.forEach(i => { out.push({ id: ids[i], x: xx, y: y0 + ri * lh, w: ws[i] }); xx -= ws[i] + sp; }); });
  return { items: out, height: rows.length * lh, font: f };
}
const fitSize = (x, ids, base, font, maxW) => { let s = base; for (let k = 0; k < 12; k++) { const f = `${font.w} ${s}px ${font.f}`; const tw = ids.reduce((a, id) => a + mw(x, T.words[id].text, f), 0) + s * 0.27 * (ids.length - 1); if (tw <= maxW * 1.9) break; s *= 0.93; } return s; };
function wordState(t, line, k) {
  const ids = line.words; const wt = T.words[ids[k]].t; const next = k + 1 < ids.length ? T.words[ids[k + 1]].t : line.sungEnd;
  return { sung: t >= wt, active: t >= wt && t < Math.max(next, wt + 0.25), p: prog(t, wt - 0.06, 0.32), wt };
}
function underlineQuote(x, it, w, y, k) { x.fillStyle = rgba('aqua', k); x.fillRect(it.x - w, y, w, Math.max(3, it.h || 6)); }


// ---------- PLUS: story line art behind the verses + particle figures for the two embraces ----------
const [motC, motX] = mk2d(2048, 1152); const motTex = tex(motC);
const MOT_Z = -3, MOT_S = (DIST - MOT_Z) / DIST * 1.08;
const motif = new THREE.Mesh(new THREE.PlaneGeometry(16 * MOT_S, 9 * MOT_S), new THREE.MeshBasicMaterial({ map: motTex, transparent: true, depthWrite: false }));
motif.position.z = MOT_Z; motif.renderOrder = -5; motif.visible = false; scene.add(motif);
const arcP = (cx, cy, rx, ry, a0, a1, n = 40) => Array.from({ length: n + 1 }, (_, i) => { const a = a0 + (a1 - a0) * i / n; return [cx + Math.cos(a) * rx, cy + Math.sin(a) * ry]; });
const bezP = (p0, p1, p2, p3, n = 30) => Array.from({ length: n + 1 }, (_, i) => { const u = i / n, v = 1 - u; return [0, 1].map(k => v * v * v * p0[k] + 3 * v * v * u * p1[k] + 3 * v * u * u * p2[k] + u * u * u * p3[k]); });
const horizon = (y = 1000) => [[180, y], [1868, y]];
function star(cx, cy, r) { return [[[cx - r, cy], [cx + r, cy]], [[cx, cy - r], [cx, cy + r]]]; }
function wheel(cx, cy, r) { const o = [arcP(cx, cy, r, r, 0, Math.PI * 2)]; for (let k = 0; k < 4; k++) { const a = k * Math.PI / 4; o.push([[cx - Math.cos(a) * r, cy - Math.sin(a) * r], [cx + Math.cos(a) * r, cy + Math.sin(a) * r]]); } return o; }
function wagon(x0, x1, y) { const h = (x1 - x0) * 0.32, r = (x1 - x0) * 0.15; return [[[x0, y - r - h], [x1, y - r - h], [x1, y - r], [x0, y - r], [x0, y - r - h]], [[x1, y - r - h * 0.5], [x1 + (x1 - x0) * 0.35, y - r - h * 0.2]], ...wheel(x0 + r * 1.3, y - r, r), ...wheel(x1 - r * 1.3, y - r, r)]; }
function column(x, top, bot, w = 46) { return [[[x - w / 2, bot], [x - w / 2, top]], [[x + w / 2, bot], [x + w / 2, top]], [[x - w * 0.8, top], [x + w * 0.8, top], [x + w * 0.8, top - 22], [x - w * 0.8, top - 22], [x - w * 0.8, top]]]; }
function sprout(x, y, s) { return [bezP([x, y], [x - 10 * s, y - 50 * s], [x + 12 * s, y - 90 * s], [x, y - 130 * s]), bezP([x, y - 80 * s], [x + 30 * s, y - 120 * s], [x + 80 * s, y - 110 * s], [x + 90 * s, y - 70 * s]), bezP([x, y - 80 * s], [x + 30 * s, y - 50 * s], [x + 70 * s, y - 50 * s], [x + 90 * s, y - 70 * s]), bezP([x, y - 110 * s], [x - 30 * s, y - 150 * s], [x - 75 * s, y - 140 * s], [x - 80 * s, y - 105 * s]), bezP([x, y - 110 * s], [x - 30 * s, y - 80 * s], [x - 65 * s, y - 80 * s], [x - 80 * s, y - 105 * s])]; }
function tear(cx, cy, s) { return [[[cx, cy - 60 * s], ...arcP(cx, cy + 10 * s, 38 * s, 42 * s, -Math.PI * 0.18, Math.PI * 1.18, 30), [cx, cy - 60 * s]]]; }
function wheat(x, y, h, lean) { const tip = [x + lean, y - h]; const o = [bezP([x, y], [x, y - h * 0.5], [x + lean * 0.5, y - h * 0.8], tip, 24)];
  for (let k = 0; k < 6; k++) { const u = 0.62 + k * 0.06; const px = x + lean * u * u, py = y - h * u; o.push([[px, py], [px - 26, py - 30]], [[px, py], [px + 26, py - 30]]); } return o; }
const r9 = rng(99); const STARS = Array.from({ length: 34 }, () => [200 + r9() * 1650, 70 + r9() * 200, 6 + r9() * 9]);
// motif library: drawn behind a verse when project.json maps the section name to one of these keys
const MOTIFS = {
  pyramids: () => [horizon(), [[1340, 1000], [1580, 690], [1820, 1000]], [[1150, 1000], [1310, 800], [1470, 1000]], [[1580, 690], [1650, 1000]], [[240, 1000], [390, 840], [540, 1000]], arcP(560, 620, 72, 72, 0, Math.PI * 2), arcP(560, 620, 112, 112, Math.PI * 1.1, Math.PI * 1.9)],
  sackCup: () => [horizon(), [[260, 1000], ...bezP([260, 1000], [190, 900], [250, 800], [320, 770]).slice(1), [380, 770], ...bezP([380, 770], [450, 800], [510, 900], [440, 1000]).slice(1), [260, 1000]], [[300, 770], [400, 770]], [[320, 770], [300, 720]], [[380, 770], [400, 720]],
    arcP(1660, 790, 95, 95, 0, Math.PI), [[1565, 790], [1755, 790]], [[1660, 885], [1660, 965]], [[1600, 990], [1720, 990], [1700, 965], [1620, 965], [1600, 990]]],
  columns: () => [horizon(), ...column(250, 600, 1000), ...column(400, 600, 1000), ...column(1650, 600, 1000), ...column(1800, 600, 1000), [[190, 556], [460, 556]], [[1590, 556], [1860, 556]], [[190, 556], [325, 470], [460, 556]], [[1590, 556], [1725, 470], [1860, 556]]],
  tearSprout: () => [horizon(), ...tear(1640, 600, 1.3), [[1640, 690], [1640, 700]], [[1640, 740], [1640, 750]], [[1640, 790], [1640, 800]], ...sprout(1640, 1000, 1.5), ...tear(400, 690, 0.8), ...sprout(400, 1000, 1)],
  wagons: () => [horizon(), [[320, 1150], [960, 820]], [[1730, 1150], [1090, 820]], [[1025, 1150], [1025, 1120]], [[1025, 1060], [1025, 1030]], [[1025, 980], [1025, 960]], ...wagon(1470, 1730, 1000), ...wagon(260, 430, 1000)],
  wellStars: () => [horizon(), arcP(380, 820, 130, 32, 0, Math.PI * 2), [[250, 820], [250, 990]], [[510, 820], [510, 990]], arcP(380, 990, 130, 32, 0, Math.PI), [[270, 820], [270, 650]], [[490, 820], [490, 650]], [[240, 650], [520, 650]], [[380, 650], [380, 760]], arcP(380, 775, 18, 14, 0, Math.PI * 2, 16),
    ...STARS.flatMap(([x, y, r]) => star(x, y, r))],
  road: () => [horizon(), bezP([180, 1080], [700, 960], [1300, 1100], [1868, 960], 50)],
  wheat: () => [horizon(), ...[0, 1, 2, 3, 4].flatMap(k => wheat(1560 + k * 55, 1000, 300 + (k % 2) * 40, -40 + k * 22)), [[1540, 880], [1820, 880]], ...[0, 1, 2].flatMap(k => wheat(300 + k * 60, 1000, 260 + (k % 2) * 30, -20 + k * 20))],
};
const motifCache = new Map();
function motifPaths(name) { if (!motifCache.has(name)) { const p = (MOTIFS[name] || (() => []))(); motifCache.set(name, p.map(pts => ({ pts, len: pts.reduce((a, q, i) => i ? a + Math.hypot(q[0] - pts[i - 1][0], q[1] - pts[i - 1][1]) : 0, 0) }))); } return motifCache.get(name); }
function drawMotif(t, sc) {
  const x = motX; x.clearRect(0, 0, 2048, 1152);
  const paths = motifPaths((P.motifs || {})[T.sections[sc.sec].name]);
  const out = 1 - eIn(prog(t, sc.end - 0.3, 0.3)); const pulse = beatPulse(t, 0.25);
  x.lineCap = 'round'; x.lineJoin = 'round'; x.lineWidth = 2.5;
  paths.forEach((p, i) => {
    const k = eOut(prog(t, sc.cut + 0.15 + i * Math.min(0.09, 2.2 / paths.length), 1.8)); if (k <= 0 || p.len < 1) return;
    x.setLineDash([p.len, p.len]); x.lineDashOffset = p.len * (1 - k);
    x.strokeStyle = i % 5 === 4 ? rgba('aqua', (0.4 + 0.12 * pulse) * out) : rgba('teal', (0.42 + 0.12 * pulse) * out);
    x.beginPath(); p.pts.forEach((q, j) => j ? x.lineTo(q[0], q[1]) : x.moveTo(q[0], q[1])); x.stroke();
  });
  x.setLineDash([]); motTex.needsUpdate = true;
}
// two figures embracing, sampled to points
const FIGN = 7000;
const figGeo = new THREE.BufferGeometry(); const figPos = new Float32Array(FIGN * 3); figGeo.setAttribute('position', new THREE.BufferAttribute(figPos, 3)); figGeo.setDrawRange(0, 0);
const figMat = new THREE.PointsMaterial({ size: 0.05, color: new THREE.Color(...RGB.aqua.map(v => v / 255)), transparent: true, opacity: 0.6, depthWrite: false });
const figPts = new THREE.Points(figGeo, figMat); figPts.frustumCulled = false; figPts.position.set(0, -0.3, -4); figPts.renderOrder = -4; scene.add(figPts);
const FIG = (() => {
  const [c, x] = mk2d(1024, 1152); x.fillStyle = '#fff';
  // two robed figures; the right one leans in, head on the other's shoulder; arms cross each other's backs
  const robe = (cx, sh, w0, w1, bot, tilt) => { x.beginPath(); x.moveTo(cx - w0 / 2, sh); x.quadraticCurveTo(cx - w0 / 2 - 14, sh + 60, cx - w0 / 2 + 6 + tilt * 0.3, sh + 230);
    x.lineTo(cx - w1 / 2 + tilt, bot); x.lineTo(cx + w1 / 2 + tilt, bot); x.lineTo(cx + w0 / 2 - 6 + tilt * 0.3, sh + 230); x.quadraticCurveTo(cx + w0 / 2 + 14, sh + 60, cx + w0 / 2, sh); x.closePath(); x.fill(); };
  robe(420, 420, 190, 250, 1060, -10); robe(625, 440, 180, 240, 1060, 18);
  x.beginPath(); x.arc(420, 330, 52, 0, 7); x.fill(); x.fillRect(402, 360, 36, 70);            // standing figure: head + neck
  x.beginPath(); x.arc(535, 372, 50, 0, 7); x.fill();                                         // leaning head resting on the shoulder
  x.beginPath(); x.moveTo(560, 400); x.lineTo(620, 450); x.lineTo(590, 470); x.lineTo(535, 420); x.closePath(); x.fill();
  x.lineCap = 'round'; x.strokeStyle = '#fff'; x.lineWidth = 40;
  x.beginPath(); x.moveTo(690, 470); x.bezierCurveTo(600, 520, 420, 500, 330, 540); x.stroke();   // arm across the back
  x.beginPath(); x.moveTo(350, 470); x.bezierCurveTo(470, 560, 640, 560, 725, 610); x.stroke();
  x.beginPath(); x.arc(322, 545, 24, 0, 7); x.fill(); x.beginPath(); x.arc(733, 612, 24, 0, 7); x.fill();  // hands
  x.globalCompositeOperation = 'destination-out'; x.fillRect(515, 760, 14, 300); x.globalCompositeOperation = 'source-over';  // gap between robes
  const d = x.getImageData(0, 0, 1024, 1152).data; const tg = [];
  for (let y = 0; y < 1152; y += 4) for (let xx = (y / 4) % 2 ? 2 : 0; xx < 1024; xx += 4) if (d[(y * 1024 + xx) * 4 + 3] > 128) tg.push([(xx / 1024 - 0.5) * 7.2, -(y / 1152 - 0.5) * 8.1]);
  const r = rng(11); for (let i = tg.length - 1; i > 0; i--) { const j = Math.floor(r() * (i + 1)); [tg[i], tg[j]] = [tg[j], tg[i]]; }
  return tg.slice(0, FIGN).map(p => [p[0], p[1], (r() - 0.5) * 20, (r() - 0.5) * 12, -6 - r() * 8, r()]);
})();
const FIG_LINES = T.lines.map((l, i) => i).filter(i => (P.embraceWords || []).some(w => T.lines[i].text.includes(w)));
function drawFigures(t, sc) {
  figGeo.setDrawRange(0, 0);
  const li = FIG_LINES.find(i => sc.lines.includes(i)); if (li === undefined) return;
  const L0 = T.lines[li], L1 = T.lines[Math.min(li + 1, sc.lines[sc.lines.length - 1])];
  const t0 = T.words[L0.words[0]].t - 0.35, t1 = L1.t1, sceneOut = 1 - eIn(prog(t, sc.end - 0.3, 0.3));
  if (t < t0 || t > t1 + 1.2) return;
  const gone = eIn(prog(t, t1 - 0.2, 1.2)); const breathe = 1 + 0.02 * bass(t);
  for (let i = 0; i < FIG.length; i++) {
    const p = FIG[i]; const k = eOut(prog(t, t0 + p[5] * 0.6, 0.9)); const dr = Math.sin(t * 1.7 + i) * 0.015;
    figPos[i * 3] = lerp(p[2], p[0] * breathe, k) + dr; figPos[i * 3 + 1] = lerp(p[3], p[1] * breathe, k) + dr + gone * (1 + p[5] * 3);
    figPos[i * 3 + 2] = lerp(p[4], 0, k) + gone * (p[5] - 0.5) * 3;
  }
  figGeo.attributes.position.needsUpdate = true; figGeo.setDrawRange(0, FIG.length); figMat.opacity = 0.6 * (1 - gone) * sceneOut;
}
// key words: wipe-in, bigger pop, a short glow and a beat-length underline
const KEYS = new Set((P.keyWords || []).map(w => w.replace(/[֑-ׇ]/g, '').replace(/[^א-ת]/g, '')));
const bareW = s => s.replace(/[֑-ׇ]/g, '').replace(/[^א-ת]/g, '');
const isKey = id => PLUS && KEYS.has(bareW(T.words[id].text));
function nextBeatAfter(tt) { const i = beatIndex(tt); return i + 1 < beats.length ? beats[i + 1] : tt + 0.45; }

// ---------- verse: teleprompter sheet ----------
const LYR = { w: 900, f: F_LYR };
function currentLine(t, sc) { let cur = sc.lines[0]; for (const li of sc.lines) if (T.lines[li].t0 - 0.18 <= t) cur = li; return cur; }
function drawLyricLine(x, t, li, cx, cy, size, mode) {
  const line = T.lines[li]; const L = layWords(x, line.words, size, LYR, 1760, cx, cy);
  L.items.forEach((it, k) => {
    const w = T.words[it.id]; const s = wordState(t, line, k);
    let fill, a;
    if (mode === 'cur') { fill = s.sung ? 'mint' : 'teal'; a = s.sung ? 1 : 0.62; }
    else if (mode === 'prev') { fill = 'aqua'; a = 0.34; }
    else { fill = 'teal'; a = 0.30; }
    x.save(); x.globalAlpha = a;
    let sc = 1, dy = 0;
    if (mode === 'cur' && s.sung) { const pk = eOut(s.p); sc = lerp(1.12, 1, pk) * (s.active ? 1.035 : 1); dy = (1 - pk) * -10; }
    const key = mode === 'cur' && s.sung && isKey(it.id);
    if (key) { const pk = eOut(prog(t, s.wt - 0.04, 0.3)); sc = lerp(1.22, 1, pk) * (s.active ? 1.04 : 1); }
    x.translate(it.x - it.w / 2, it.y + dy); x.scale(sc, sc);
    if (key) {
      const rev = eOut(prog(t, s.wt - 0.06, 0.22)), glow = 1 - prog(t, s.wt, 0.6);
      x.save(); x.beginPath(); x.rect(it.w / 2 + 12 - (it.w + 24) * rev, -size * 1.2, (it.w + 24) * rev, size * 2.4); x.clip();
      x.shadowColor = rgba('aqua', 0.9); x.shadowBlur = 22 * glow; txt(x, w.text, 0, 0, L.font, rgba(fill)); x.restore();
      if (!w.quote) { const nb = nextBeatAfter(s.wt); const u = eOut(prog(t, s.wt, Math.max(0.2, nb - s.wt))); x.fillStyle = rgba('mint', 0.9); x.fillRect(it.w / 2 - it.w * u, size * 0.6, it.w * u, 4); }
    } else
    txt(x, w.text, 0, 0, L.font, rgba(fill));
    if (w.quote && mode !== 'next') { x.fillStyle = rgba('aqua', mode === 'cur' ? 1 : 0.5); x.fillRect(-it.w / 2, size * 0.58, it.w * (mode === 'cur' ? eOut(prog(t, s.wt, 0.4)) : 1), 5); }
    x.restore();
  });
  return L.height;
}
function drawVerseSheet(t, sc) {
  const x = lyrX; x.clearRect(0, 0, 2048, 1152);
  const ci = currentLine(t, sc); const pos = sc.lines.indexOf(ci);
  const line = T.lines[ci]; const k = eOut(prog(t, line.t0 - 0.18, 0.45)); // scroll into place
  const size = fitSize(x, line.words, 112, LYR, 1760), gap = 230;
  const off = (1 - k) * gap;
  const sceneIn = eOut(prog(t, sc.cut, 0.5)), sceneOut = 1 - eIn(prog(t, sc.end - 0.25, 0.25));
  x.globalAlpha = sceneIn * sceneOut;
  if (pos > 0) drawLyricLine(x, t, sc.lines[pos - 1], 1024, 576 - gap + off - (1 - k) * 0, size * 0.78, 'prev');
  drawLyricLine(x, t, ci, 1024, 576 + off, size, 'cur');
  if (pos + 1 < sc.lines.length) drawLyricLine(x, t, sc.lines[pos + 1], 1024, 576 + gap + off, size * 0.78, 'next');
  x.globalAlpha = 1; lyrTex.needsUpdate = true;
}

// ---------- chorus: caption + slammed headline, hook built from particles ----------
const HEAD = { w: 400, f: F_HEAD };
function chunksOf(line) { const out = []; let cur = []; line.words.forEach(id => { cur.push(id); if (/[,.!?]$/.test(T.words[id].text)) { out.push(cur); cur = []; } }); if (cur.length) out.push(cur); return out; }
const bareTxt = ids => ids.map(id => T.words[id].text).join(' ').replace(/[֑-ׇ]/g, '').replace(/[^א-ת ]/g, '').trim();
const particleCache = new Map();
function particleTargets(ids, size) {
  const key = ids.join(','); if (particleCache.has(key)) return particleCache.get(key);
  const [c, x] = mk2d(2048, 1152); const L = layWords(x, ids, size, HEAD, 1700, 1024, 640);
  L.items.forEach(it => txt(x, T.words[it.id].text.replace(/[,.!?]/g, ''), it.x - it.w / 2, it.y, L.font, '#fff'));
  const d = x.getImageData(0, 0, 2048, 1152).data; const tg = [];
  for (let y = 0; y < 1152; y += 3) for (let xx = (y / 3) % 2 ? 1 : 0; xx < 2048; xx += 3) if (d[(y * 2048 + xx) * 4 + 3] > 128) tg.push([(xx / 2048 - 0.5) * 16, -(y / 1152 - 0.5) * 9]);
  const r = rng(7); for (let i = tg.length - 1; i > 0; i--) { const j = Math.floor(r() * (i + 1)); [tg[i], tg[j]] = [tg[j], tg[i]]; }
  const res = tg.slice(0, PMAX).map(p => [p[0], p[1], (r() - 0.5) * 22, (r() - 0.3) * 12, -4 - r() * 10, r()]);
  particleCache.set(key, res); return res;
}
function drawChorus(t, sc) {
  const x = hdX; x.clearRect(0, 0, 2048, 1152);
  const ci = currentLine(t, sc); const line = T.lines[ci];
  const sceneIn = eOut(prog(t, sc.cut, 0.45)), sceneOut = 1 - eIn(prog(t, sc.end - 0.25, 0.25)); const A = sceneIn * sceneOut;
  // caption: the whole line, small, sung words lit (whizz lead-in)
  const capF = `400 54px ${F_LYR}`; const capIn = eOut(prog(t, line.t0 - 0.25, 0.4));
  x.globalAlpha = A * capIn;
  { const L = layWords(x, line.words, 54, { w: 400, f: F_LYR }, 1800, 1024, 330); L.items.forEach((it, k) => { const s = wordState(t, line, k); txt(x, T.words[it.id].text, it.x - it.w / 2, it.y, capF, rgba(s.sung ? 'mint' : 'aqua', s.sung ? 1 : 0.55)); }); }
  // headline: the chunk being sung, each word slamming on its own time
  const chunks = chunksOf(line); let chunk = chunks[0];
  for (const c of chunks) if (T.words[c[0]].t - 0.12 <= t) chunk = c;
  const isHook = bareTxt(chunk) === P.hook.replace(/[֑-ׇ]/g, '').replace(/[^א-ת ]/g, '').trim();
  const size = fitSize(x, chunk, 200, HEAD, 1700);
  const chunkEnd = chunk === chunks[chunks.length - 1] ? line.t1 : T.words[chunks[chunks.indexOf(chunk) + 1][0]].t - 0.12;
  const out = eIn(prog(t, chunkEnd - 0.16, 0.16));
  const L = layWords(x, chunk, size, HEAD, 1700, 1024, 640 - out * 60);
  const idx0 = line.words.indexOf(chunk[0]);
  if (!isHook) {
    L.items.forEach((it, k) => {
      const s = wordState(t, line, idx0 + k); if (t < s.wt - 0.05) return;
      const pk = eOut(prog(t, s.wt - 0.05, 0.28));
      x.save(); x.globalAlpha = A * pk * (1 - out); x.translate(it.x - it.w / 2, it.y - (1 - pk) * 40); const scl = lerp(1.28, 1, pk); x.scale(scl, scl);
      if (isKey(it.id)) { x.shadowColor = rgba('aqua', 0.9); x.shadowBlur = 30 * (1 - prog(t, s.wt, 0.7)); }
      txt(x, T.words[it.id].text, 0, 0, L.font, rgba('mint')); x.shadowBlur = 0;
      if (isKey(it.id) && !T.words[it.id].quote) { const u = eOut(prog(t, s.wt, Math.max(0.2, nextBeatAfter(s.wt) - s.wt))); x.fillStyle = rgba('mint', 0.9); x.fillRect(it.w / 2 - it.w * u, size * 0.62, it.w * u, 6); }
      if (T.words[it.id].quote) { x.fillStyle = rgba('aqua'); x.fillRect(-it.w / 2, size * 0.62, it.w, 7); }
      x.restore();
    });
    pGeo.setDrawRange(0, 0);
  } else {
    // particles fly in from depth and lock onto the glyphs by the first word's downbeat
    const tg = particleTargets(chunk, size); const t0 = T.words[chunk[0]].t;
    const n = tg.length; const yo = out * 0.5;
    for (let i = 0; i < n; i++) {
      const p = tg[i]; const k = eOut(prog(t, t0 - 0.55 + p[5] * 0.35, 0.6));
      const drift = Math.sin(t * 2 + i) * 0.012 * k;
      pPos[i * 3] = lerp(p[2], p[0], k) + drift; pPos[i * 3 + 1] = lerp(p[3], p[1], k) + yo + drift; pPos[i * 3 + 2] = lerp(p[4], MODE3D ? -(p[5]) * EXD : 0, k) + out * (p[5] - 0.5) * 4;
    }
    pGeo.attributes.position.needsUpdate = true; pGeo.setDrawRange(0, n); pMat.opacity = A * (1 - out * 0.9);
  }
  x.globalAlpha = 1; hdTex.needsUpdate = true;
}

// ---------- ring: words tiled inside a rotating circle (RYSE) + the sung line ----------
function drawRing(t, sc) {
  const x = uiX; const cx = W / 2, cy = H / 2 - 150; const R = 240 + 12 * beatPulse(t, 0.2);
  const k = eOut(prog(t, sc.cut, 0.6)) * (1 - eIn(prog(t, sc.end - 0.3, 0.3)));
  x.save(); x.globalAlpha = k; x.beginPath(); x.arc(cx, cy, R * lerp(0.2, 1, k), 0, Math.PI * 2); x.fillStyle = rgba('ocean'); x.fill(); x.clip();
  x.translate(cx, cy); x.rotate(t * 0.12);
  const f = `900 62px ${F_LYR}`; const word = P.ringWord;
  for (let r = -6; r <= 6; r++) {
    const dir = r % 2 ? 1 : -1; const off = ((t * 90 * dir) % 300 + 300) % 300; const s = (word + '  ·  ').repeat(8);
    txt(x, s, -1200 + off, r * 74, f, rgba(r % 3 === 0 ? 'cyan' : 'teal', r % 3 === 0 ? 0.9 : 0.55), 'left');
  }
  x.restore();
  // the sung line sits over the ring, on the lyric sheet canvas
  const lx = lyrX; lx.clearRect(0, 0, 2048, 1152);
  const ci = currentLine(t, sc); const line = T.lines[ci]; const ink = eOut(prog(t, line.t0 - 0.18, 0.4));
  lx.globalAlpha = k * ink; drawLyricLine(lx, t, ci, 1024, 576 + (1 - ink) * 40, fitSize(lx, line.words, 120, LYR, 1700), 'cur'); lx.globalAlpha = 1; lyrTex.needsUpdate = true;
}

// ---------- waveform timeline (Eleven Music) ----------
function drawTimeline(t, alpha, yC, h, x0, x1, labels = true) {
  const x = uiX; const N = T.wave.length; const ph = t / T.duration;
  x.save(); x.globalAlpha = alpha;
  const bw = (x1 - x0) / N;
  for (let i = 0; i < N; i += 2) {
    const v = T.wave[i]; const hh = 4 + v * h; const px = x0 + i * bw; const played = i / N <= ph;
    x.fillStyle = rgba(played ? 'aqua' : 'teal', played ? 0.95 : 0.45); x.fillRect(px, yC - hh / 2, Math.max(1.5, bw * 1.2), hh);
  }
  const px = x0 + ph * (x1 - x0); x.fillStyle = rgba('mint'); x.fillRect(px - 1.5, yC - h * 0.7, 3, h * 1.4);
  x.direction = 'ltr'; x.font = `300 20px ${F_LYR}`; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillStyle = rgba('aqua', 0.85);
  x.fillText(fmtTime(t), px, yC - h * 0.7 - 22);
  if (labels) {
    // curved baseline with section labels under their start times
    x.strokeStyle = rgba('teal', 0.7); x.lineWidth = 1.5; x.beginPath();
    for (let i = 0; i <= 100; i++) { const u = i / 100; const xx = x0 + u * (x1 - x0); const yy = yC + h * 0.95 + Math.sin(u * Math.PI) * 26; i ? x.lineTo(xx, yy) : x.moveTo(xx, yy); } x.stroke();
    x.font = `400 22px ${F_LYR}`; x.direction = 'rtl';
    scenes.filter(s => s.kind !== 'intro' && s.kind !== 'outro' && s.kind !== 'inter').forEach(s => {
      const u = s.cut / T.duration; const xx = x0 + u * (x1 - x0); const yy = yC + h * 0.95 + Math.sin(u * Math.PI) * 26;
      const near = Math.abs(s.cut - t) < 20; x.fillStyle = rgba(s.cut <= t ? 'aqua' : 'teal', near ? 1 : 0.55);
      x.beginPath(); x.arc(xx, yy, 3, 0, 7); x.fill(); x.fillText(s.label, xx, yy + 26);
    });
  }
  x.restore();
}

// ---------- player card (tsn) ----------
const TRACK = `${P.parasha} – ${P.title}`;
function rr(x, px, py, w, h, r) { x.beginPath(); x.moveTo(px + r, py); x.arcTo(px + w, py, px + w, py + h, r); x.arcTo(px + w, py + h, px, py + h, r); x.arcTo(px, py + h, px, py, r); x.arcTo(px, py, px + w, py, r); x.closePath(); }
function drawCard(t, cx, cy, open, scale, alpha) {
  // open: 0 = pill, 1 = full card
  const x = uiX; x.save(); x.globalAlpha = alpha; x.translate(cx, cy); x.scale(scale, scale);
  const w = lerp(340, 600, open), h = lerp(120, 840, open), r = lerp(60, 44, open);
  rr(x, -w / 2, -h / 2, w, h, r); x.fillStyle = rgba('deep'); x.fill(); x.strokeStyle = rgba('teal', 0.8); x.lineWidth = 2; x.stroke();
  // cover art
  const cs = lerp(80, 520, open), cxp = lerp(w / 2 - 60 - 40, 0, open) , cyp = lerp(0, -h / 2 + 40 + cs / 2, open);
  x.save(); rr(x, cxp - cs / 2, cyp - cs / 2, cs, cs, lerp(18, 26, open)); x.clip();
  const g = x.createLinearGradient(0, cyp - cs / 2, 0, cyp + cs / 2); g.addColorStop(0, HEX.mint); g.addColorStop(0.55, HEX.aqua); g.addColorStop(1, HEX.cyan);
  x.fillStyle = g; x.fillRect(cxp - cs / 2, cyp - cs / 2, cs, cs);
  const fs = cs * 0.2; txt(x, P.cover[0], cxp, cyp - fs * 1.05, `400 ${fs}px ${F_HEAD}`, rgba('deep')); txt(x, P.cover[1], cxp, cyp + fs * 0.15, `400 ${fs}px ${F_HEAD}`, rgba('deep'));
  txt(x, P.parasha, cxp, cyp + fs * 1.35, `300 ${cs * 0.065}px ${F_LYR}`, rgba('ocean'));
  x.restore();
  // pill: mini waveform glyph
  if (open < 0.5) { const a = 1 - open * 2; for (let i = 0; i < 9; i++) { const v = 0.3 + 0.7 * Math.abs(Math.sin(t * 6 + i * 1.3)) * (0.4 + energy(t)); x.fillStyle = rgba('aqua', a); x.fillRect(-w / 2 + 50 + i * 12, -v * 22, 6, v * 44); } }
  if (open > 0.4) {
    const a = eOut((open - 0.4) / 0.6); x.globalAlpha = alpha * a;
    const by = -h / 2 + 40 + cs + 70;
    txt(x, TRACK, w / 2 - 40, by, `700 32px ${F_LYR}`, rgba('mint'), 'right');
    // progress (real time)
    const ph = clamp(t / T.duration); const px0 = -w / 2 + 40, px1 = w / 2 - 40; const py = by + 74;
    x.fillStyle = rgba('teal', 0.6); x.fillRect(px0, py, px1 - px0, 4); x.fillStyle = rgba('aqua'); x.fillRect(px1 - (px1 - px0) * ph, py, (px1 - px0) * ph, 4);
    x.beginPath(); x.arc(px1 - (px1 - px0) * ph, py + 2, 8, 0, 7); x.fillStyle = rgba('mint'); x.fill();
    x.direction = 'ltr'; x.font = `300 22px ${F_LYR}`; x.fillStyle = rgba('aqua', 0.85); x.textBaseline = 'middle';
    x.textAlign = 'right'; x.fillText(fmtTime(t), px1, py + 32); x.textAlign = 'left'; x.fillText('-' + fmtTime(T.duration - t), px0, py + 32);
    // controls (RTL player: next on the left)
    const cyy = py + 110; x.fillStyle = rgba('mint');
    x.fillRect(-14, cyy - 22, 9, 44); x.fillRect(5, cyy - 22, 9, 44);              // pause
    const tri = (ox, dir) => { x.beginPath(); x.moveTo(ox, cyy - 16); x.lineTo(ox, cyy + 16); x.lineTo(ox + dir * 22, cyy); x.closePath(); x.fill(); };
    tri(-110, -1); tri(-132, -1); tri(110, 1); tri(132, 1);
  }
  x.restore();
}

// ---------- frame ----------
function setCam(px, py, pz, lx, ly, lz) { camera.position.set(px, py, pz); camera.lookAt(lx, ly, lz); }
function renderFrame(t) {
  const sc = sceneAt(t); const e = energy(t), bp = beatPulse(t);
  uiX.clearRect(0, 0, W, H);
  bgMat.uniforms.t.value = t; bgMat.uniforms.bass.value = bass(t);
  bgMat.uniforms.mood.value = sc.kind === 'chorus' ? 1 : sc.kind === 'inter' ? 0.8 : sc.kind === 'ring' ? 0.55 : 0.3;
  sheet.visible = sc.kind === 'verse' || sc.kind === 'ring'; stage.visible = sc.kind === 'chorus';
  if (sc.kind !== 'chorus') pGeo.setDrawRange(0, 0);
  motif.visible = PLUS && sc.kind === 'verse'; figGeo.setDrawRange(0, 0);
  if (PLUS && sc.kind === 'verse') { drawMotif(t, sc); drawFigures(t, sc); }
  const since = t - sc.cut;
  if (sc.kind === 'verse') {
    drawVerseSheet(t, sc);
    // the sheet leans back and turns slowly; a small push on each accented beat
    const sway = Math.sin(since * 0.35 + sc.idx) * (MODE3D ? 0.3 : 0.16);
    sheet.rotation.set(-0.2 + 0.03 * Math.sin(since * 0.5), sway, 0.02 * Math.sin(since * 0.3)); sheet.position.set(0, 0.25, 0);
    setCam(Math.sin(since * 0.2) * 0.6, 0.4, DIST - 1.2 - 0.25 * bp, 0, 0, 0);
  } else if (sc.kind === 'ring') {
    drawRing(t, sc); sheet.position.set(0, -2.35, 0.5);
    if (MODE3D) sheet.rotation.set(-0.32 + 0.04 * Math.sin(since * 0.4), 0.22 * Math.sin(since * 0.3 + sc.idx), 0); else sheet.rotation.set(0, 0, 0);
    setCam(0, 0, DIST - 0.15 * bp, 0, 0, 0);
  } else if (sc.kind === 'chorus') {
    drawChorus(t, sc);
    headline.position.set(0, 0.4, 0); pts.position.copy(headline.position);
    headline.rotation.set(MODE3D ? -0.12 : 0, MODE3D ? 0.24 * Math.sin(since * 0.33) : 0, 0); pts.rotation.copy(headline.rotation);
    beamMat.uniforms.k.value = (0.16 + 0.10 * bp + 0.08 * e) * eOut(prog(t, sc.cut, 0.6));
    floorMat.uniforms.glow.value = 0.5 * e + 0.5 * bp;
    for (let i = 0; i < DUSTN; i++) { const s = dustSeed[i]; const a = s[0] * Math.PI * 2, rad = Math.sqrt(s[1]) * 4.2; const yy = ((s[2] * 13 + t * (0.2 + s[3] * 0.4)) % 13) - 3.4; const widen = (9.6 - yy) / 13;
      dPos[i * 3] = Math.cos(a) * rad * widen; dPos[i * 3 + 1] = yy; dPos[i * 3 + 2] = -3 + Math.sin(a) * rad * widen; }
    dGeo.attributes.position.needsUpdate = true;
    // low camera, slow push-in through the section, small lift on downbeats
    const push = prog(t, sc.cut, sc.end - sc.cut);
    setCam(Math.sin(since * 0.15) * 1.2, -0.6 + 0.12 * bp, DIST + 1.5 - push * 2.8, 0, 0.6, -2);
  } else {
    setCam(0, 0, DIST, 0, 0, 0);
  }
  // UI scenes
  if (sc.kind === 'intro') {
    const b1 = nearestBeat(2.45), bz = nearestBeat(T.sections[0].cut - 1.72);
    const appear = eOut(prog(t, 0.6, 0.9)); const open = eOut(prog(t, b1, 0.9));
    const zoom = eInOut(prog(t, bz, sc.end - bz));
    // dive into the cover: scale around the cover centre
    const scale = lerp(lerp(0.85, 1, appear), 7.5, zoom * zoom);
    const coverY = -840 / 2 + 40 + 520 / 2;
    drawCard(t, W / 2, H / 2 - coverY * scale * eInOut(prog(t, bz, 0.6)), open, scale, appear);
  } else if (sc.kind === 'inter') {
    const k = eOut(prog(t, sc.cut, 0.8)) * (1 - eIn(prog(t, sc.end - 0.35, 0.35)));
    drawTimeline(t, k, H / 2 + 40, 150, 160, W - 160, false);
    uiX.globalAlpha = k * 0.8; txt(uiX, TRACK, W - 90, H - 70, `400 24px ${F_LYR}`, rgba('aqua'), 'right'); uiX.globalAlpha = 1;
  } else if (sc.kind === 'outro') {
    const back = eOut(prog(t, sc.cut, 1.1));                 // card returns from the cover
    const close = eInOut(prog(t, T.duration - 8.5, 1.2)), gone = eIn(prog(t, T.duration - 6.9, 0.6));
    const scale = lerp(5, 1, back) * lerp(1, 0.9, close);
    drawCard(t, W / 2, H / 2, 1 - close, scale, back * (1 - gone));
    const end = eOut(prog(t, T.duration - 6.2, 1.4));
    txt(uiX, P.parasha, W / 2, H / 2 - 120, `300 60px ${F_LYR}`, rgba('aqua', end));
    uiX.save(); uiX.globalAlpha = end; uiX.translate(W / 2, H / 2 + 40); const s = lerp(0.92, 1, end); uiX.scale(s, s);
    txt(uiX, P.title, 0, 0, `400 190px ${F_HEAD}`, rgba('mint')); uiX.restore();
  }
  uiTex.needsUpdate = true;
  // cut transitions: stretch peaks on the cut, iris ring opens right after
  let stretch = 0, iris = -1;
  for (const s of scenes) {
    if (s.cut <= 0) continue; const d = t - s.cut;
    if (d > -0.16 && d < 0.3) stretch = Math.max(stretch, d < 0 ? eIn(1 + d / 0.16) : 1 - eOut(d / 0.3));
    if (d >= 0 && d < 0.42) iris = eOut(d / 0.42) * 1.15;
  }
  postMat.uniforms.stretch.value = stretch; postMat.uniforms.iris.value = iris;
  postMat.uniforms.fade.value = Math.min(prog(t, 0, 0.7), 1 - prog(t, T.duration - 1.6, 1.5));
  postMat.uniforms.seed.value = (t * 30) % 97;
  renderer.setRenderTarget(rt); renderer.setClearColor(new THREE.Color(...RGB.deep.map(v => v / 255)), 1); renderer.clear();
  renderer.render(scene, camera);
  renderer.setRenderTarget(null); renderer.render(postScene, uiCam);
}

window.renderFrame = renderFrame;
window.engineReady = (async () => {
  await Promise.all([document.fonts.load(`900 100px ${F_LYR}`, 'אב'), document.fonts.load(`300 100px ${F_LYR}`, 'אב'), document.fonts.load(`700 100px ${F_LYR}`, 'אב'), document.fonts.load(`400 100px ${F_HEAD}`, 'אב')]);
  await document.fonts.ready; mcache.clear();
  renderFrame(parseFloat(new URLSearchParams(location.search).get('t') || '0'));
  return true;
})();
