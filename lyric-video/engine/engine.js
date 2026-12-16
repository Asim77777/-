// Deterministic kinetic-typography lyric engine. Every pixel is a pure function of t.
'use strict';
const T = window.TIMING;
const W = 1920, H = 1080, CX = W / 2, CY = H / 2;
const cv = document.getElementById('c');
const ctx = cv.getContext('2d');
const params = new URLSearchParams(location.search);
const THEME_ID = params.get('theme') || 'gold';

// ---------- math ----------
const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
const lerp = (a, b, k) => a + (b - a) * k;
const prog = (t, a, d) => clamp((t - a) / d);
const eOutExpo = x => (x >= 1 ? 1 : 1 - Math.pow(2, -10 * x));
const eOutBack = x => { const c = 1.9; return 1 + (c + 1) * Math.pow(x - 1, 3) + c * Math.pow(x - 1, 2); };
const eOutCubic = x => 1 - Math.pow(1 - x, 3);
const eInCubic = x => x * x * x;
const eInOut = x => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2);
function rng(seed) { let a = seed >>> 0; return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
const hash = (n) => rng(n * 9301 + 49297)();

// ---------- timeline helpers ----------
const beats = T.beats, accent = T.accent;
function beatIndex(t) { let lo = 0, hi = beats.length - 1; if (t < beats[0]) return -1; while (lo < hi) { const m = (lo + hi + 1) >> 1; if (beats[m] <= t) lo = m; else hi = m - 1; } return lo; }
function beatPulse(t, decay = 0.14) { const i = beatIndex(t); if (i < 0) return 0; const dt = t - beats[i]; return Math.exp(-dt / decay) * (0.35 + 0.65 * accent[i]); }
function accentHit(t, thr = 0.75, decay = 0.2) { const i = beatIndex(t); if (i < 0) return 0; let v = 0; for (let k = i; k >= Math.max(0, i - 2); k--) { if (accent[k] >= thr) v = Math.max(v, Math.exp(-(t - beats[k]) / decay)); } return v; }
function energy(t) { const i = Math.floor(t * 30); return T.energy[clamp(i, 0, T.energy.length - 1)] || 0; }
function energySmooth(t) { let s = 0; for (let k = -6; k <= 6; k++) s += energy(t + k / 30); return s / 13; }
function bass(t) { const i = Math.floor(t * 30); return T.bass[clamp(i, 0, T.bass.length - 1)] || 0; }
function nextBeatAfter(t) { const i = beatIndex(t); return beats[Math.min(beats.length - 1, i + 1)]; }

// Scenes: sections + instrumental scenes (intro, interludes, outro), each with a cut time.
const scenes = [];
(function buildScenes() {
  const S = T.sections;
  scenes.push({ kind: 'intro', name: 'Intro', cut: 0, idx: 0 });
  S.forEach((s, i) => {
    if (i > 0) {
      const prevEnd = T.lines[S[i - 1].lines[S[i - 1].lines.length - 1]].t1;
      if (s.cut - prevEnd > 4) {
        // interlude: cut on the first strong beat after the last line ends
        let b = beatIndex(prevEnd) + 1; let best = b;
        for (let k = b; k < b + 4 && k < beats.length; k++) if (accent[k] > accent[best] + 0.1) best = k;
        scenes.push({ kind: 'inter', name: 'Interlude', cut: beats[best], idx: scenes.length });
      }
    }
    scenes.push({ kind: 'sec', name: s.name, cut: s.cut, sec: i, idx: scenes.length });
  });
  const last = T.lines[T.lines.length - 1];
  let b = beatIndex(last.t1) + 1;
  scenes.push({ kind: 'outro', name: 'Outro', cut: beats[Math.min(b, beats.length - 1)], idx: scenes.length });
  for (let i = 0; i < scenes.length; i++) scenes[i].end = i + 1 < scenes.length ? scenes[i + 1].cut : T.duration + 1;
})();
function sceneAt(t) { let s = scenes[0]; for (const x of scenes) if (x.cut <= t) s = x; return s; }
const isChorus = sc => sc.kind === 'sec' && /Chorus/.test(sc.name) && !/Post/.test(sc.name);

// ---------- text layout ----------
const measureCache = new Map();
function measure(text, font) { const k = font + '|' + text; let v = measureCache.get(k); if (v === undefined) { ctx.font = font; ctx.direction = 'rtl'; v = ctx.measureText(text).width; measureCache.set(k, v); } return v; }
// Split words into rows; returns [{ids, y}] with per-word x (right edge), size
function layoutLine(line, th, mode, sc) {
  const ids = line.words; const n = ids.length;
  const maxW = mode === 'stack' ? 1350 : 1600;
  let size = mode === 'stack' ? th.stackSize : th.lineSize;
  const font = s => `${th.weight} ${s}px ${th.font}`;
  const sp = s => s * 0.28;
  const widths = s => ids.map(id => measure(T.words[id].text, font(s)));
  let rows;
  const breakRows = (ws, s, nr) => { // balanced breaking into nr rows
    const total = ws.reduce((a, b) => a + b, 0) + sp(s) * (n - 1); const target = total / nr; const out = []; let cur = [], acc = 0;
    ws.forEach((w, i) => { if (cur.length && acc + w > target * 1.08 && out.length < nr - 1) { out.push(cur); cur = []; acc = 0; } cur.push(i); acc += w + sp(s); });
    out.push(cur); return out;
  };
  let nr = mode === 'stack' ? (n > 5 ? 3 : 2) : 1;
  for (let iter = 0; iter < 30; iter++) {
    const ws = widths(size); rows = breakRows(ws, size, Math.min(nr, n));
    const rw = rows.map(r => r.reduce((a, i) => a + ws[i], 0) + sp(size) * (r.length - 1));
    if (Math.max(...rw) <= maxW) break;
    if (mode !== 'stack' && nr < 2 && size < th.lineSize * 0.8) { nr = 2; size = th.lineSize; continue; }
    size *= 0.94;
  }
  const ws = widths(size); const lh = size * 1.32;
  const out = []; const y0 = (th.textY || CY) - (rows.length - 1) * lh / 2;
  rows.forEach((r, ri) => {
    // stack mode: rows get varied scale for kinetic hierarchy
    let rs = 1; if (mode === 'stack') rs = rows.length === 1 ? 1 : (ri === rows.length - 1 ? 1.18 : 0.86);
    const rws = r.map(i => ws[i] * rs); const rw = rws.reduce((a, b) => a + b, 0) + sp(size * rs) * (r.length - 1);
    let x = CX + rw / 2 + (th.align === 'right' ? 0 : 0);
    r.forEach((i, k) => { out.push({ id: ids[i], x: x, w: rws[k], size: size * rs, row: ri, y: y0 + ri * lh + (rs - 1) * size * 0.3 * (ri ? 1 : -1) }); x -= rws[k] + sp(size * rs); });
  });
  return { items: out, size, rows: rows.length };
}
const layoutCache = new Map();
function getLayout(li, th, mode, sc) { const k = li + mode; let v = layoutCache.get(k); if (!v) { v = layoutLine(T.lines[li], th, mode, sc); layoutCache.set(k, v); } return v; }

// ---------- shared drawing ----------
function drawWordText(text, x, y, size, th, fill, opts = {}) {
  ctx.font = `${th.weight} ${size}px ${th.font}`; ctx.direction = 'rtl'; ctx.textAlign = opts.align || 'right'; ctx.textBaseline = 'middle';
  if (opts.stroke) { ctx.lineWidth = opts.stroke; ctx.strokeStyle = fill; ctx.strokeText(text, x, y); return; }
  ctx.fillStyle = fill; ctx.fillText(text, x, y);
}
function wordTimes(line) { return line.words.map(id => T.words[id].t); }

// Generic line renderer with theme hooks
function renderLine(li, t, th, sc, mode, alpha = 1, yOff = 0) {
  const line = T.lines[li]; const L = getLayout(li, th, mode, sc);
  const enter0 = line.t0 - th.lead; const exitD = 0.22;
  const exitK = eInCubic(prog(t, line.t1 - exitD, exitD));
  if (t < enter0 || t > line.t1 + 0.02) return;
  const times = wordTimes(line);
  L.items.forEach((it, k) => {
    const w = T.words[it.id];
    const wt = w.t; const next = k + 1 < times.length ? times[k + 1] : line.sungEnd;
    const pIn = prog(t, wt - th.lead, th.inDur);
    const active = t >= wt && t < Math.max(next, wt + 0.25);
    const sung = t >= wt;
    th.word(ctx, { text: w.text, x: it.x, y: it.y + yOff, w: it.w, size: it.size, row: it.row, k, n: L.items.length,
      pIn, active, sung, wt, t, quote: !!w.quote, qs: w.qs, qe: w.qe, exitK, alpha, mode, li, sc, line });
  });
}

// ---------- particles ----------
function particles(seed, n, t, fn) { const r = rng(seed); for (let i = 0; i < n; i++) fn(r(), r(), r(), r(), i, t); }

// ---------- THEMES ----------
const THEMES = {};

// 1 ── GOLD OF EGYPT ─────────────────────────────────────────────
THEMES.gold = {
  font: "'Frank Ruhl Libre'", weight: 900, lineSize: 136, stackSize: 172, lead: 0.12, inDur: 0.42,
  bg(t, sc) {
    const e = energySmooth(t), b = bass(t);
    const g = ctx.createRadialGradient(CX, CY * 1.1, 50, CX, CY, 1300);
    const warm = isChorus(sc) ? 1 : 0.6;
    g.addColorStop(0, `rgb(${70 + 60 * e * warm},${42 + 30 * e * warm},${14})`); g.addColorStop(0.55, '#1a0f06'); g.addColorStop(1, '#070402');
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
    // sun disc
    const sr = 190 + 40 * b + 30 * beatPulse(t);
    const sg = ctx.createRadialGradient(CX, CY, 0, CX, CY, sr * 2.2);
    sg.addColorStop(0, 'rgba(255,200,90,0.20)'); sg.addColorStop(0.45, 'rgba(255,170,60,0.07)'); sg.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = sg; ctx.fillRect(0, 0, W, H);
    // rotating ring of glyph-like marks
    ctx.save(); ctx.translate(CX, CY); ctx.rotate(t * 0.04 + sc.idx * 0.7);
    ctx.strokeStyle = `rgba(214,170,90,${0.10 + 0.15 * beatPulse(t)})`; ctx.lineWidth = 2;
    for (let r = 0; r < 3; r++) { ctx.beginPath(); ctx.arc(0, 0, 360 + r * 70, 0, Math.PI * 2); ctx.setLineDash([4 + r * 6, 18 + r * 10]); ctx.stroke(); }
    ctx.setLineDash([]); ctx.restore();
    // pyramids (parallax)
    const drift = t * 6;
    [[0.18, 520, 0.10], [0.80, 420, 0.07], [0.52, 300, 0.05]].forEach(([fx, s, a], i) => {
      const x = ((fx * W - drift * (i + 1) * 0.5) % (W + 600) + W + 600) % (W + 600) - 300;
      ctx.strokeStyle = `rgba(230,180,90,${a + 0.05 * e})`; ctx.lineWidth = 2;
      ctx.beginPath(); ctx.moveTo(x - s, H - 60); ctx.lineTo(x, H - 60 - s * 0.9); ctx.lineTo(x + s, H - 60); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(x, H - 60 - s * 0.9); ctx.lineTo(x + s * 0.25, H - 60); ctx.stroke();
    });
    // sand dust
    particles(11, 160, t, (a, b2, c, d) => {
      const x = (a * W + t * (20 + 60 * c)) % W, y = (b2 * H - t * (8 + 25 * d) + H * 10) % H;
      ctx.fillStyle = `rgba(240,200,120,${0.15 + 0.5 * c * (0.4 + e)})`; ctx.fillRect(x, y, 1.5 + 2.5 * d, 1.5 + 2.5 * d);
    });
  },
  word(c, o) {
    const p = eOutBack(o.pIn), pe = eOutExpo(o.pIn);
    if (o.pIn <= 0) return;
    const a = clamp(o.pIn * 3) * (1 - o.exitK) * o.alpha;
    c.save(); c.globalAlpha = a;
    const lift = (1 - pe) * 60 + o.exitK * -50;
    const sc = lerp(0.6, 1, p) * (o.active ? 1.06 : 1) * (1 + o.exitK * 0.15);
    const mx = o.x - o.w / 2;
    c.translate(mx, o.y + lift); c.scale(sc, sc);
    c.filter = (1 - pe) > 0.05 || o.exitK > 0.05 ? `blur(${(1 - pe) * 12 + o.exitK * 14}px)` : 'none';
    const gr = c.createLinearGradient(0, -o.size * 0.6, 0, o.size * 0.5);
    if (o.quote) { gr.addColorStop(0, '#fff4c8'); gr.addColorStop(0.5, '#ffcf4a'); gr.addColorStop(1, '#c8780e'); }
    else { gr.addColorStop(0, '#fbe7b0'); gr.addColorStop(0.55, '#e0ac4c'); gr.addColorStop(1, '#8a5a1c'); }
    c.shadowColor = o.quote ? 'rgba(255,190,60,0.9)' : 'rgba(255,170,60,0.45)'; c.shadowBlur = o.active ? 40 : (o.quote ? 26 : 12);
    drawWordText(o.text, 0, 0, o.size, THEMES.gold, gr, { align: 'center' });
    c.shadowBlur = 0; c.filter = 'none';
    // shine sweep on active word: re-fill the glyphs with a moving highlight stripe
    if (o.active) {
      const k = prog(o.t, o.wt, 0.5); const sx = lerp(o.w * 0.7, -o.w * 0.7, k);
      const sh = c.createLinearGradient(sx - 70, 0, sx + 70, 0); sh.addColorStop(0, 'rgba(255,255,240,0)'); sh.addColorStop(0.5, 'rgba(255,255,240,0.9)'); sh.addColorStop(1, 'rgba(255,255,240,0)');
      drawWordText(o.text, 0, 0, o.size, THEMES.gold, sh, { align: 'center' });
    }
    if (o.quote && o.qs) { // ornament under quotes
      c.strokeStyle = 'rgba(255,210,110,0.8)'; c.lineWidth = 3; const L = o.w * eOutExpo(prog(o.t, o.wt, 0.6));
      c.beginPath(); c.moveTo(o.w / 2, o.size * 0.62); c.lineTo(o.w / 2 - L, o.size * 0.62); c.stroke();
    }
    c.restore();
  },
  transition(t, sc, k) { // golden flash
    if (k <= 0) return; ctx.fillStyle = `rgba(255,220,150,${k * 0.85})`; ctx.fillRect(0, 0, W, H);
  },
  modeFor(sc, li) { if (isChorus(sc)) return 'stack'; return 'line'; },
};

// 2 ── SWISS MINIMAL B/W ────────────────────────────────────────
THEMES.mono = {
  font: "'Heebo'", weight: 900, lineSize: 140, stackSize: 190, lead: 0.05, inDur: 0.2,
  inv(sc) { return sc.idx % 2 === 1; },
  bg(t, sc) {
    const inv = this.inv(sc) ^ (isChorus(sc) && accentHit(t, 0.92, 0.06) > 0.6);
    const fg = inv ? '#0b0b0b' : '#f2f0ea', bgc = inv ? '#f2f0ea' : '#0b0b0b';
    this._fg = fg; this._bg = bgc;
    ctx.fillStyle = bgc; ctx.fillRect(0, 0, W, H);
    // grid
    ctx.strokeStyle = inv ? 'rgba(0,0,0,0.08)' : 'rgba(255,255,255,0.07)'; ctx.lineWidth = 1;
    for (let x = 120; x < W; x += 120) { ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, H); ctx.stroke(); }
    for (let y = 120; y < H; y += 120) { ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(W, y); ctx.stroke(); }
    // huge section number
    const num = String(sc.idx).padStart(2, '0');
    ctx.font = `900 520px 'Heebo'`; ctx.textAlign = 'left'; ctx.textBaseline = 'alphabetic'; ctx.direction = 'ltr';
    ctx.fillStyle = inv ? 'rgba(0,0,0,0.06)' : 'rgba(255,255,255,0.05)';
    ctx.fillText(num, 60 - (t - sc.cut) * 8, H - 40);
    // beat bar + counter
    const bi = beatIndex(t); const bp = beatPulse(t, 0.1);
    ctx.fillStyle = '#e1251b'; ctx.fillRect(W - 140, 80, 60, 8 + 40 * bp);
    ctx.font = `700 22px 'Heebo'`; ctx.fillStyle = fg; ctx.textAlign = 'right'; ctx.direction = 'ltr';
    ctx.fillText(`${(bi % 4 + 4) % 4 + 1}/4`, W - 80, 160);
    ctx.textAlign = 'left'; ctx.fillText(sc.name.toUpperCase(), 80, 100);
    ctx.fillRect(80, 112, 220 * clamp((t - sc.cut) / Math.max(1, sc.end - sc.cut)), 3);
  },
  word(c, o) {
    if (o.pIn <= 0) {  // ghost preview of upcoming words
      if (o.t > o.line.t0 - 0.3) { c.save(); c.globalAlpha = 0.12 * o.alpha * (1 - o.exitK); drawWordText(o.text, o.x, o.y, o.size, this, this._fg); c.restore(); }
      return;
    }
    const p = eOutExpo(o.pIn);
    c.save(); c.globalAlpha = (1 - o.exitK) * o.alpha;
    // mask-reveal: word slides up inside its own box
    c.beginPath(); c.rect(o.x - o.w - 10, o.y - o.size * 0.85, o.w + 20, o.size * 1.6); c.clip();
    const dy = (1 - p) * o.size * 1.1 - o.exitK * o.size * 1.2;
    const col = o.quote ? '#e1251b' : this._fg;
    drawWordText(o.text, o.x, o.y + dy, o.size, this, col);
    c.restore();
    if (o.active) { c.fillStyle = '#e1251b'; c.fillRect(o.x - o.w, o.y + o.size * 0.62, o.w * eOutExpo(prog(o.t, o.wt, 0.25)), 6); }
  },
  transition(t, sc, k, raw) { // horizontal shutter wipe
    if (raw < 0 || raw > 1) return; const kk = eInOut(raw);
    ctx.fillStyle = '#e1251b'; const w = W * (kk < 0.5 ? kk * 2 : (1 - kk) * 2);
    ctx.fillRect(kk < 0.5 ? W - w : 0, 0, w, H);
  },
  modeFor(sc, li) { if (isChorus(sc)) return 'stack'; return 'line'; },
};

// 3 ── SCROLL & PARCHMENT ───────────────────────────────────────
let parchment = null;
function makeParchment() {
  const c = document.createElement('canvas'); c.width = W; c.height = H; const g = c.getContext('2d');
  const r = rng(7);
  const lo = document.createElement('canvas'); lo.width = 48; lo.height = 27; const lg = lo.getContext('2d'); const li = lg.createImageData(48, 27);
  for (let i = 0; i < 48 * 27; i++) { const v = 0.84 + r() * 0.14; li.data[i * 4] = 238 * v; li.data[i * 4 + 1] = 216 * v; li.data[i * 4 + 2] = 170 * v; li.data[i * 4 + 3] = 255; }
  lg.putImageData(li, 0, 0); g.imageSmoothingEnabled = true; g.imageSmoothingQuality = 'high'; g.filter = 'blur(18px)'; g.drawImage(lo, -60, -60, W + 120, H + 120); g.filter = 'none';
  // fiber grain + stains
  for (let i = 0; i < 60000; i++) { g.fillStyle = `rgba(${r() < 0.5 ? '90,60,30' : '255,245,220'},${0.03 + r() * 0.05})`; g.fillRect(r() * W, r() * H, 1 + r() * 3, 1); }
  for (let i = 0; i < 14; i++) { const x = r() * W, y = r() * H, rr = 60 + r() * 220; const sg = g.createRadialGradient(x, y, 0, x, y, rr); sg.addColorStop(0, 'rgba(120,80,30,0.10)'); sg.addColorStop(1, 'rgba(120,80,30,0)'); g.fillStyle = sg; g.fillRect(x - rr, y - rr, rr * 2, rr * 2); }
  const vg = g.createRadialGradient(CX, CY, 300, CX, CY, 1150); vg.addColorStop(0, 'rgba(60,30,10,0)'); vg.addColorStop(1, 'rgba(60,30,10,0.55)'); g.fillStyle = vg; g.fillRect(0, 0, W, H);
  // scroll rods
  [60, H - 60].forEach(y => { const gr = g.createLinearGradient(0, y - 28, 0, y + 28); gr.addColorStop(0, '#3b2412'); gr.addColorStop(0.5, '#8a5a2b'); gr.addColorStop(1, '#2a180b'); g.fillStyle = gr; g.fillRect(0, y - 28, W, 56); });
  return c;
}
THEMES.scroll = {
  font: "'Frank Ruhl Libre'", weight: 700, lineSize: 128, stackSize: 160, lead: 0.1, inDur: 0.55,
  bg(t, sc) {
    if (!parchment) parchment = makeParchment();
    const pan = (t - sc.cut) * 4; ctx.drawImage(parchment, 0, 0);
    // candle flicker warm light
    const f = 0.5 + 0.25 * Math.sin(t * 7.3) + 0.15 * Math.sin(t * 13.1 + 1) + 0.25 * energySmooth(t);
    const g = ctx.createRadialGradient(CX, CY + 80, 80, CX, CY, 1100);
    g.addColorStop(0, `rgba(255,200,120,${0.10 + 0.08 * f})`); g.addColorStop(1, 'rgba(40,20,5,0.35)');
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
    // ruled lines like a sefer (sirtut)
    ctx.strokeStyle = 'rgba(90,60,30,0.10)'; ctx.lineWidth = 1;
    for (let y = 150; y < H - 120; y += 42) { ctx.beginPath(); ctx.moveTo(160, y + (pan % 42)); ctx.lineTo(W - 160, y + (pan % 42)); ctx.stroke(); }
    // column margins
    ctx.strokeStyle = 'rgba(90,60,30,0.18)'; [150, W - 150].forEach(x => { ctx.beginPath(); ctx.moveTo(x, 110); ctx.lineTo(x, H - 110); ctx.stroke(); });
    // section caption
    ctx.font = `400 34px 'David Libre'`; ctx.fillStyle = 'rgba(70,40,15,0.55)'; ctx.textAlign = 'center'; ctx.direction = 'rtl';
    const cap = { 'Verse': 'בַּיִת', 'Chorus': 'פִּזְמוֹן', 'Final Chorus': 'פִּזְמוֹן', 'Post-Chorus': 'גִּשְׁרוֹן', 'Outro': 'סִיּוּם', 'Intro': 'פְּתִיחָה', 'Interlude': '' };
    const nm = sc.name.replace(/ \d+/, ''); if (cap[nm]) ctx.fillText('· ' + cap[nm] + ' ·', CX, 150);
  },
  word(c, o) {
    if (o.pIn <= 0) return;
    const p = eOutCubic(o.pIn);
    c.save(); c.globalAlpha = (1 - o.exitK) * o.alpha;
    // ink reveal: right-to-left clip + blur-to-sharp (ink soaking in)
    const rw = (o.w + 30) * p; c.beginPath(); c.rect(o.x - rw, o.y - o.size, rw + 20, o.size * 2); c.clip();
    c.filter = p < 0.98 || o.exitK > 0 ? `blur(${(1 - p) * 6 + o.exitK * 8}px)` : 'none';
    const ink = o.quote ? '#8b1a10' : '#2b1608';
    c.shadowColor = 'rgba(60,30,10,0.35)'; c.shadowBlur = 3;
    drawWordText(o.text, o.x, o.y - o.exitK * 20, o.size * (o.active ? 1.04 : 1), this, ink);
    c.restore();
    if (o.active) { // gold leaf dot on sung word
      c.save(); c.globalAlpha = (1 - o.exitK) * 0.8; c.fillStyle = '#b8862b';
      const k = eOutBack(prog(o.t, o.wt, 0.3)); c.beginPath(); c.arc(o.x - o.w / 2, o.y + o.size * 0.75, 7 * k, 0, Math.PI * 2); c.fill(); c.restore();
    }
  },
  transition(t, sc, k, raw) { // ink sweep (dark wash right->left)
    if (raw < 0 || raw > 1) return; const x = lerp(W + 200, -400, eInOut(raw));
    const g = ctx.createLinearGradient(x - 300, 0, x + 300, 0); g.addColorStop(0, 'rgba(43,22,8,0)'); g.addColorStop(0.5, 'rgba(43,22,8,0.92)'); g.addColorStop(1, 'rgba(43,22,8,0)');
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  },
  modeFor(sc, li) { return isChorus(sc) ? 'stack' : 'line'; },
};

// 4 ── NEON GLITCH ──────────────────────────────────────────────
THEMES.neon = {
  font: "'Rubik'", weight: 900, lineSize: 132, stackSize: 180, lead: 0.06, inDur: 0.18,
  pal(sc) { const P = [['#00f0ff', '#ff2bd6'], ['#7cff4f', '#00b3ff'], ['#ff3b3b', '#ffd400'], ['#b46bff', '#00ffc3']]; return P[sc.idx % P.length]; },
  bg(t, sc) {
    const [c1, c2] = this.pal(sc); this._c = [c1, c2];
    ctx.fillStyle = '#05030a'; ctx.fillRect(0, 0, W, H);
    // perspective grid floor
    const e = energySmooth(t), bp = beatPulse(t, 0.12);
    ctx.save(); ctx.strokeStyle = c2; ctx.globalAlpha = 0.25 + 0.3 * bp; ctx.lineWidth = 2;
    const hz = H * 0.62, sp = ((t * 1.2) % 1);
    for (let i = 0; i < 14; i++) { const z = (i + sp) / 14; const y = hz + Math.pow(z, 2.2) * (H - hz); ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(W, y); ctx.stroke(); }
    for (let i = -16; i <= 16; i++) { ctx.beginPath(); ctx.moveTo(CX + i * 30, hz); ctx.lineTo(CX + i * 260, H); ctx.stroke(); }
    ctx.restore();
    // equalizer bars from energy history
    ctx.save(); for (let i = 0; i < 48; i++) { const v = energy(t - i * 0.04) * (0.6 + 0.4 * Math.sin(i * 1.7 + t * 3)); const h = 20 + v * 220; ctx.fillStyle = i % 2 ? c1 : c2; ctx.globalAlpha = 0.18; ctx.fillRect(CX + i * 20, H - h, 12, h); ctx.fillRect(CX - i * 20 - 12, H - h, 12, h); } ctx.restore();
    // scanlines
    ctx.fillStyle = 'rgba(0,0,0,0.25)'; for (let y = 0; y < H; y += 4) ctx.fillRect(0, y, W, 1);
    // corner HUD
    ctx.font = `700 22px 'Rubik'`; ctx.fillStyle = c1; ctx.textAlign = 'left'; ctx.direction = 'ltr'; ctx.globalAlpha = 0.8;
    ctx.fillText(`REC ● ${t.toFixed(2)}s  ${sc.name.toUpperCase()}`, 60, 60); ctx.globalAlpha = 1;
  },
  word(c, o) {
    if (o.pIn <= 0) return;
    const [c1, c2] = this._c; const p = eOutBack(o.pIn);
    const hit = accentHit(o.t, 0.85, 0.12);
    const jitter = (o.pIn < 1 ? (1 - o.pIn) * 30 : 0) + hit * 10;
    const r = rng(Math.floor(o.t * 30) + o.k * 77);
    c.save(); c.globalAlpha = (1 - o.exitK) * o.alpha;
    const s = lerp(1.6, 1, p) * (o.active ? 1.08 + 0.05 * beatPulse(o.t) : 1);
    c.translate(o.x - o.w / 2, o.y); c.scale(s, s);
    const main = o.quote ? '#ffffff' : (o.active ? '#ffffff' : c1);
    // RGB split
    c.globalCompositeOperation = 'lighter';
    drawWordText(o.text, -jitter * (r() - 0.2) - 4 * hit, 0, o.size, this, c2 + 'cc', { align: 'center' });
    drawWordText(o.text, jitter * (r() - 0.2) + 4 * hit, 0, o.size, this, c1 + 'cc', { align: 'center' });
    c.globalCompositeOperation = 'source-over';
    c.shadowColor = o.quote ? '#ffe600' : c1; c.shadowBlur = o.active ? 45 : 22;
    drawWordText(o.text, 0, 0, o.size, this, main, { align: 'center' });
    if (o.quote) { c.shadowColor = '#ffe600'; c.shadowBlur = 20; c.fillStyle = '#ffe600'; c.fillRect(-o.w / 2 - 12, o.size * 0.66, o.w + 24, 6); }
    c.restore();
  },
  transition(t, sc, k, raw) { // glitch slices
    if (raw < 0 || raw > 1 || k <= 0) return; const r = rng(Math.floor(t * 60));
    for (let i = 0; i < 18; i++) { const y = r() * H, h = 10 + r() * 80, dx = (r() - 0.5) * 300 * k; ctx.drawImage(cv, 0, y, W, h, dx, y, W, h); }
    ctx.fillStyle = `rgba(255,255,255,${0.5 * k})`; ctx.fillRect(0, 0, W, H);
  },
  modeFor(sc, li) { return isChorus(sc) || sc.name === 'Post-Chorus' ? 'stack' : 'line'; },
};

// 5 ── LIGHT FROM DARKNESS ──────────────────────────────────────
THEMES.dawn = {
  font: "'Noto Serif Hebrew'", weight: 900, lineSize: 124, stackSize: 160, lead: 0.14, inDur: 0.6,
  dawnK(t) { // darkness -> dawn across the story, full sunrise in final chorus
    const fc = T.sections.find(s => s.name === 'Final Chorus');
    return clamp(Math.pow(t / fc.cut, 1.6) * 0.55 + prog(t, fc.cut - 0.5, 2.5) * 0.45);
  },
  bg(t, sc) {
    const k = this.dawnK(t), e = energySmooth(t);
    const top = [lerp(4, 40, k), lerp(8, 60, k), lerp(28, 120, k)], mid = [lerp(10, 220, k), lerp(16, 120, k), lerp(50, 90, k)], bot = [lerp(14, 255, k), lerp(20, 190, k), lerp(60, 110, k)];
    const g = ctx.createLinearGradient(0, 0, 0, H); g.addColorStop(0, `rgb(${top})`); g.addColorStop(0.65, `rgb(${mid})`); g.addColorStop(1, `rgb(${bot})`);
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
    // stars fade as light grows
    particles(5, 220, t, (a, b, c, d) => { const tw = 0.5 + 0.5 * Math.sin(t * (1 + 3 * c) + d * 10); ctx.fillStyle = `rgba(255,255,255,${(1 - k) * 0.8 * tw * b})`; ctx.fillRect(a * W, b * H * 0.8, 2, 2); });
    // god-rays from horizon
    const cx = CX, cy = H * 0.98 - k * 160;
    ctx.save(); ctx.translate(cx, cy); ctx.globalCompositeOperation = 'lighter';
    for (let i = 0; i < 16; i++) {
      const ang = -Math.PI / 2 + (i - 7.5) * 0.13 + Math.sin(t * 0.2 + i) * 0.02;
      const len = 900 + 500 * e; const wdt = 0.035 + 0.02 * hash(i);
      ctx.fillStyle = `rgba(255,${200 + 40 * k},${150 + 50 * k},${(0.03 + 0.06 * k) * (0.6 + 0.8 * beatPulse(t, 0.3))})`;
      ctx.beginPath(); ctx.moveTo(0, 0); ctx.lineTo(Math.cos(ang - wdt) * len, Math.sin(ang - wdt) * len); ctx.lineTo(Math.cos(ang + wdt) * len, Math.sin(ang + wdt) * len); ctx.fill();
    }
    const sg = ctx.createRadialGradient(0, 0, 0, 0, 0, 380 + 200 * k); sg.addColorStop(0, `rgba(255,230,170,${0.15 + 0.6 * k})`); sg.addColorStop(1, 'rgba(255,200,120,0)');
    ctx.fillStyle = sg; ctx.fillRect(-900, -900, 1800, 1800); ctx.restore();
    // rising light motes
    particles(9, 90, t, (a, b, c, d) => { const y = H - ((b * H + t * (20 + 40 * c)) % (H + 50)); const x = a * W + Math.sin(t * 0.8 + d * 6) * 30; ctx.fillStyle = `rgba(255,220,160,${0.25 + 0.4 * k})`; ctx.beginPath(); ctx.arc(x, y, 1 + 3 * d, 0, 7); ctx.fill(); });
  },
  word(c, o) {
    if (o.pIn <= 0) return;
    const p = eOutCubic(o.pIn); const k = this.dawnK(o.t);
    c.save(); c.globalAlpha = clamp(o.pIn * 1.6) * (1 - o.exitK) * o.alpha;
    c.filter = (p < 0.97 || o.exitK > 0) ? `blur(${(1 - p) * 18 + o.exitK * 16}px)` : 'none';
    const s = lerp(1.25, 1, p);
    c.translate(o.x - o.w / 2, o.y - o.exitK * 40); c.scale(s, s);
    const col = o.quote ? '#ffd27a' : (o.active ? '#ffffff' : `rgb(${lerp(200, 255, k)},${lerp(215, 245, k)},${lerp(255, 225, k)})`);
    c.shadowColor = o.quote ? 'rgba(255,190,80,0.95)' : 'rgba(170,200,255,0.8)'; c.shadowBlur = o.active ? 50 : 18;
    if (k > 0.3) { c.save(); c.shadowColor = `rgba(40,20,60,${(k - 0.3) * 1.2})`; c.shadowBlur = 30; drawWordText(o.text, 0, 0, o.size, this, `rgba(60,30,70,${(k - 0.3) * 0.9})`, { align: 'center', stroke: 10 }); c.restore(); c.filter = 'none'; }
    drawWordText(o.text, 0, 0, o.size, this, col, { align: 'center' });
    c.restore();
  },
  transition(t, sc, k, raw) { // iris of light
    if (raw < 0 || raw > 1) return; const r = 60 + eOutExpo(raw) * 1500; const a = 1 - raw;
    const g = ctx.createRadialGradient(CX, CY, r * 0.6, CX, CY, r); g.addColorStop(0, 'rgba(255,240,210,0)'); g.addColorStop(0.8, `rgba(255,240,210,${0.7 * a})`); g.addColorStop(1, 'rgba(255,240,210,0)');
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  },
  modeFor(sc, li) { return isChorus(sc) ? 'stack' : 'line'; },
};

// ---------- title / interlude cards ----------
const TITLE = 'וַיִּגַּשׁ';
const SUB = 'יְהוּדָה · יוֹסֵף · יַעֲקֹב';
const HOOK = 'עוֹד אָבִינוּ חַי';
function cardText(th, text, size, y, k, col, extra = {}) {
  ctx.save(); ctx.globalAlpha = k; const s = lerp(0.85, 1, eOutCubic(k));
  ctx.translate(CX, y); ctx.scale(s, s);
  if (extra.glow) { ctx.shadowColor = extra.glow; ctx.shadowBlur = 40; }
  ctx.font = `${th.weight} ${size}px ${th.font}`; ctx.direction = 'rtl'; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
  if (extra.stroke) { ctx.lineWidth = extra.stroke; ctx.strokeStyle = col; ctx.strokeText(text, 0, 0); } else { ctx.fillStyle = col; ctx.fillText(text, 0, 0); }
  ctx.restore();
}
const CARD_COL = { gold: ['#f3c565', 'rgba(255,180,60,0.8)'], mono: [null, null], scroll: ['#2b1608', null], neon: ['#ffffff', '#00f0ff'], dawn: ['#e8eeff', 'rgba(170,200,255,0.9)'] };
function renderCard(t, th, sc) {
  const [col0, glow] = CARD_COL[THEME_ID]; const col = col0 || th._fg;
  const inK = eOutExpo(prog(t, sc.cut, 1.2)); const outK = 1 - prog(t, sc.end - 0.5, 0.5);
  const k = inK * outK; if (k <= 0) return;
  const bp = beatPulse(t, 0.18);
  if (sc.kind === 'intro') {
    const e0 = prog(t, 1.0, 1.6);
    // letter-by-letter rise of the title on beats
    cardText(th, TITLE, 300 + 20 * bp, CY - 40, eOutExpo(e0) * outK, col, { glow });
    cardText(th, SUB, 54, CY + 170, eOutExpo(prog(t, 4.2, 1.2)) * outK, col, {});
  } else if (sc.kind === 'inter') {
    // hook motif echoes, beat-synced outline copies
    const base = eOutExpo(prog(t, sc.cut, 0.8)) * outK;
    for (let i = 3; i >= 0; i--) {
      const lag = i * 0.12; const kk = eOutExpo(prog(t - lag, sc.cut, 0.8)) * outK * (i ? 0.25 : 1);
      ctx.save(); ctx.translate(0, i * 26 * Math.sin(t * 1.3)); cardText(th, HOOK, 210 + i * 30 + 14 * bp, CY, kk, col, i ? { stroke: 2 } : { glow }); ctx.restore();
    }
    cardText(th, SUB, 46, CY + 190, base * 0.8, col, {});
  } else if (sc.kind === 'outro') {
    cardText(th, 'מִשְׁפָּחָה אַחַת', 150 + 10 * bp, CY - 120, eOutExpo(prog(t, sc.cut, 1.4)) * outK, col, { glow });
    cardText(th, TITLE, 230, CY + 110, eOutExpo(prog(t, sc.cut + 3, 2)) * outK, col, { glow });
  }
}

// ---------- frame ----------
function renderFrame(t) {
  const th = THEMES[THEME_ID]; const sc = sceneAt(t);
  ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.globalAlpha = 1; ctx.filter = 'none'; ctx.shadowBlur = 0; ctx.globalCompositeOperation = 'source-over';
  th.bg(t, sc);
  // camera: slow drift + beat punch-in; stronger on chorus
  const ch = isChorus(sc) ? 1 : 0.5;
  const punch = 1 + (0.012 + 0.018 * ch) * beatPulse(t, 0.16) + 0.04 * eOutExpo(prog(t, sc.cut, 0.6)) * (1 - prog(t, sc.cut + 0.6, 0.8));
  const shake = THEME_ID === 'neon' ? accentHit(t, 0.9, 0.08) * 8 : (THEME_ID === 'gold' ? accentHit(t, 0.95, 0.08) * 3 : 0);
  const r = rng(Math.floor(t * 30));
  ctx.save();
  ctx.translate(CX + Math.sin(t * 0.31) * 10 + (r() - 0.5) * shake, CY + Math.cos(t * 0.23) * 8 + (r() - 0.5) * shake);
  ctx.rotate(Math.sin(t * 0.17) * 0.006); ctx.scale(punch, punch); ctx.translate(-CX, -CY);
  if (sc.kind !== 'sec') renderCard(t, th, sc);
  // visible lines: any line whose [t0-lead, t1] contains t
  for (let li = 0; li < T.lines.length; li++) {
    const L = T.lines[li]; if (t < L.t0 - 0.6 || t > L.t1 + 0.05) continue;
    const lsc = scenes.find(s => s.kind === 'sec' && s.sec === L.section) || sc;
    renderLine(li, t, th, lsc, th.modeFor(lsc, li));
  }
  ctx.restore();
  // section transitions around cut points
  for (const s of scenes) {
    if (s.cut <= 0) continue; const raw = (t - (s.cut - 0.12)) / 0.42;
    if (raw >= 0 && raw <= 1) th.transition(t, s, raw < 0.3 ? raw / 0.3 : 1 - (raw - 0.3) / 0.7, raw);
  }
  // global fade in/out
  const fade = Math.min(prog(t, 0, 0.8), 1 - prog(t, T.duration - 2.5, 2.4));
  if (fade < 1) { ctx.fillStyle = `rgba(0,0,0,${1 - fade})`; ctx.fillRect(0, 0, W, H); }
}

window.renderFrame = renderFrame;
window.engineReady = (async () => {
  const fam = { gold: "'Frank Ruhl Libre'", mono: "'Heebo'", scroll: "'Frank Ruhl Libre'", neon: "'Rubik'", dawn: "'Noto Serif Hebrew'" };
  const th = THEMES[THEME_ID];
  await Promise.all([document.fonts.load(`${th.weight} 100px ${th.font}`, 'אבג'), document.fonts.load(`900 100px 'Heebo'`, 'אב'), document.fonts.load(`400 100px 'David Libre'`, 'אב'), document.fonts.load(`700 100px 'Rubik'`, 'ab')]);
  await document.fonts.ready;
  if (THEME_ID === 'scroll') parchment = makeParchment();
  measureCache.clear(); layoutCache.clear();
  renderFrame(parseFloat(params.get('t') || '0'));
  return true;
})();
