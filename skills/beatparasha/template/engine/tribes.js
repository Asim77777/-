// Cut-paper illustrations for the twelve tribes, after Bereshit 49 as the song sings it.
// Each tribe is 4–9 pieces of paper on a torn card: flat palette fills, hand-cut jittered edges,
// a cream fibre edge, a soft offset shadow and, on some pieces, a screen-print halftone.
// Coordinates: a card spans x,y in [-180, 180]; (0,0) is its centre.

// ---------- shape helpers ----------
const TAU = Math.PI * 2;
const E = (cx, cy, rx, ry, rot = 0, a0 = 0, a1 = TAU, n = 34) => {
  const pts = [], c = Math.cos(rot), s = Math.sin(rot), closed = Math.abs(a1 - a0 - TAU) < 1e-6;
  for (let i = 0; i < (closed ? n : n + 1); i++) { const a = a0 + (a1 - a0) * i / n, x = Math.cos(a) * rx, y = Math.sin(a) * ry; pts.push([cx + x * c - y * s, cy + x * s + y * c]); }
  return pts;
};
const R = (x0, y0, x1, y1) => [[x0, y0], [x1, y0], [x1, y1], [x0, y1]];
const rot = (pts, a, cx = 0, cy = 0) => pts.map(([x, y]) => [cx + (x - cx) * Math.cos(a) - (y - cy) * Math.sin(a), cy + (x - cx) * Math.sin(a) + (y - cy) * Math.cos(a)]);
const move = (pts, dx, dy) => pts.map(([x, y]) => [x + dx, y + dy]);
// a polyline thickened into a ribbon (width may taper from w0 to w1)
function thick(pts, w0, w1 = w0) {
  const L = [], Rr = [];
  pts.forEach((p, i) => {
    const a = pts[Math.max(0, i - 1)], b = pts[Math.min(pts.length - 1, i + 1)];
    const dx = b[0] - a[0], dy = b[1] - a[1], len = Math.hypot(dx, dy) || 1, w = (w0 + (w1 - w0) * i / (pts.length - 1)) / 2;
    L.push([p[0] - dy / len * w, p[1] + dx / len * w]); Rr.push([p[0] + dy / len * w, p[1] - dx / len * w]);
  });
  return L.concat(Rr.reverse());
}
const curve = (f, n = 24) => Array.from({ length: n + 1 }, (_, i) => f(i / n));
const wave = (y, amp, per, ph, bottom = 180) => { const top = curve(k => { const x = -180 + 360 * k; return [x, y + Math.sin(x / per * TAU + ph) * amp]; }, 36); return top.concat([[180, bottom], [-180, bottom]]); };
const star = (cx, cy, r0, r1, n, ph = 0) => Array.from({ length: n * 2 }, (_, i) => { const a = ph + i * Math.PI / n, r = i % 2 ? r1 : r0; return [cx + Math.cos(a) * r, cy + Math.sin(a) * r]; });

// piece: { p: points, c: palette key, h: halftone key or null }
const P = (p, c, h = null) => ({ p, c, h });

// ---------- the twelve ----------
// order follows project keyWords: ראובן שמעון לוי יהודה זבולן יששכר דן גד אשר נפתלי יוסף בנימין
export const ART = [
  // ראובן — "פַּחַז כַּמַּיִם" (מט ד): water spilling over
  { card: 'cream', pieces: [
    P(E(-95, -95, 46, 46), 'peach'),
    P(wave(-15, 18, 150, 0.4), 'sand', 'rose'),
    P(wave(35, 22, 120, 2.1), 'rose'),
    P(wave(85, 20, 100, 4.0), 'blue', 'cream'),
    P(thick(curve(k => [40 + 90 * k, -60 - 70 * Math.sin(k * Math.PI)]), 16, 5), 'blue'),
    P(E(140, -20, 11, 15), 'blue'),
  ] },
  // שמעון — "כְּלֵי חָמָס" (מט ה): two crossed swords
  { card: 'sand', pieces: (() => {
    const sword = [[-11, 55], [-11, -110], [0, -150], [11, -110], [11, 55]];
    const guard = R(-48, 52, 48, 66), grip = R(-8, 66, 8, 112), pommel = E(0, 120, 13, 13);
    const s1 = a => [P(rot(sword, a, 0, 40), 'blue', 'cream'), P(rot(guard, a, 0, 40), 'rose'), P(rot(grip, a, 0, 40), 'peach'), P(rot(pommel, a, 0, 40), 'rose')];
    return [P(E(0, 140, 150, 26), 'peach'), ...s1(-0.6), ...s1(0.6)];
  })() },
  // לֵוִי — "עִקְּרוּ שׁוֹר" (מט ו): the ox
  { card: 'cream', pieces: [
    P(thick(curve(k => [-60 - 100 * k, -55 - 70 * Math.sin(k * 2.4)]), 30, 8), 'peach'),
    P(thick(curve(k => [60 + 100 * k, -55 - 70 * Math.sin(k * 2.4)]), 30, 8), 'peach'),
    P(E(-95, -20, 42, 18, 0.35), 'blue'), P(E(95, -20, 42, 18, -0.35), 'blue'),
    P([[-75, -85], [75, -85], [62, 40], [38, 100], [-38, 100], [-62, 40]], 'rose', 'blue'),
    P(E(0, 105, 52, 34), 'sand'),
    P(E(-20, 108, 8, 11), 'blue'), P(E(20, 108, 8, 11), 'blue'),
  ] },
  // יְהוּדָה — "גּוּר אַרְיֵה ... רָבַץ ... לֹא יָסוּר שֵׁבֶט" (מט ט–י): couchant lion and sceptre
  { card: 'sand', pieces: [
    P(thick([[-130, 120], [-130, -110]], 14), 'rose'), P(E(-130, -122, 20, 20), 'peach'),
    P(thick(curve(k => [-95 - 60 * k, 70 - 90 * k + 30 * Math.sin(k * 3)]), 12, 8), 'blue'), P(E(-160, -15, 16, 20), 'blue'),
    P(E(-40, 70, 70, 52), 'blue'), P(E(30, 80, 95, 44), 'blue', 'rose'),
    P(R(70, 95, 165, 122), 'blue'),
    P(star(100, 5, 72, 52, 11, 0.2), 'peach'),
    P(E(80, -30, 13, 13), 'blue'), P(E(104, 8, 44, 42), 'blue', 'rose'), P(E(132, 22, 20, 15), 'peach'), P([[146, 12], [156, 18], [146, 24]], 'rose'), P(E(112, -6, 6, 5), 'cream'),
  ] },
  // זְבוּלֻן — "לְחוֹף יַמִּים ... לְחוֹף אֳנִיֹּת" (מט יג): ship off the shore
  { card: 'cream', pieces: [
    P([[40, 180], [90, 95], [180, 70], [180, 180]], 'sand'),
    P(thick([[-5, 45], [-5, -140]], 8), 'blue'),
    P([[2, -132], [2, 30], [110, 30]], 'peach', 'rose'),
    P([[-12, -112], [-12, 30], [-92, 30]], 'sand'),
    P([[-120, 38], [115, 38], [80, 88], [-88, 88]], 'rose'),
    P(wave(85, 12, 90, 1.2), 'blue', 'cream'),
  ] },
  // יִשָּׂשכָר — "חֲמֹר גָּרֶם רֹבֵץ בֵּין הַמִּשְׁפְּתָיִם" (מט יד): the donkey lying between the folds
  { card: 'sand', pieces: [
    P(R(-180, 120, 180, 180), 'peach'),
    ...[-165, -140, -115].map(x => P(R(x, -10, x + 10, 125), 'rose')), P(R(-172, 15, -100, 25), 'rose'), P(R(-172, 60, -100, 70), 'rose'),
    ...[125, 150, 172].map(x => P(R(x, -10, x + 10, 125), 'rose')),
    P(E(95, -58, 10, 34, -0.35), 'blue'), P(E(120, -52, 10, 32, 0.15), 'blue'),
    P(E(-10, 70, 100, 46), 'blue', 'cream'),
    P(E(100, 15, 54, 25, -0.55), 'blue'),
    P(R(-70, 102, 60, 120), 'blue'),
  ] },
  // דָּן — "נָחָשׁ עֲלֵי־דֶרֶךְ ... הַנֹּשֵׁךְ עִקְּבֵי־סוּס" (מט יז): serpent on the road, a horseshoe
  { card: 'cream', pieces: [
    P(thick([[-190, 150], [190, 40]], 90), 'sand'),
    P(thick(E(105, -85, 42, 42, 0, Math.PI / 2 + 0.75, Math.PI / 2 + TAU - 0.75, 20), 16), 'rose'),
    P(thick(curve(k => [-150 + 260 * k, 70 - 60 * k + 38 * Math.sin(k * TAU * 1.5)], 40), 10, 26), 'blue', 'rose'),
    P(E(122, 8, 26, 16, -0.3), 'blue'),
    P(thick([[145, 0], [172, -10], [180, -2]], 4), 'rose'),
  ] },
  // גָּד — "גְּדוּד יְגוּדֶנּוּ" (מט יט): a troop — spears and shields
  { card: 'sand', pieces: [
    ...[-130, -70, -10, 50, 110].map((x, i) => P(thick([[x, 160], [x + 40, -115 + (i % 2) * 18]], 8), 'blue')),
    ...[-130, -70, -10, 50, 110].map((x, i) => P(rot([[-13, 0], [0, -42], [13, 0]], 0.14, 0, 0).map(([a, b]) => [a + x + 40, b - 115 + (i % 2) * 18]), 'peach')),
    ...[-110, 0, 110].map(x => P(E(x, 95, 50, 50), 'rose', 'blue')),
    ...[-110, 0, 110].map(x => P(E(x, 95, 13, 13), 'peach')),
  ] },
  // אָשֵׁר — "שְׁמֵנָה לַחְמוֹ ... מַעֲדַנֵּי־מֶלֶךְ" (מט כ): rich bread and a king's delicacies
  { card: 'cream', pieces: [
    P([[-70, -40], [-70, -120], [-38, -82], [0, -138], [38, -82], [70, -120], [70, -40]], 'peach', 'rose'),
    P(R(-72, -48, 72, -28), 'blue'),
    P(E(70, 55, 85, 50, -0.1), 'rose'),
    P(E(-35, 85, 115, 58, 0.05), 'peach', 'rose'),
    ...[-80, -35, 10].map(x => P(E(x, 78, 8, 30, 0.6), 'sand')),
    P(R(-160, 140, 160, 158), 'blue'),
  ] },
  // נַפְתָּלִי — "אַיָּלָה שְׁלֻחָה" (מט כא): a hind let loose, leaping
  { card: 'sand', pieces: [
    P(E(-85, -70, 62, 62), 'peach'),
    P(thick([[-55, 15], [-115, 60], [-170, 72]], 14), 'blue'),
    P(thick([[60, 10], [120, 40], [168, 22]], 13), 'blue'),
    P(E(0, 0, 92, 36, -0.2), 'blue', 'rose'),
    P(thick([[70, -12], [104, -78]], 32, 22), 'blue'),
    P(E(122, -88, 36, 18, 0.35), 'blue'),
    P(E(98, -116, 8, 22, -0.5), 'rose'),
    P(E(-92, -10, 12, 7, -0.6), 'cream'),
  ] },
  // יוֹסֵף — "בֵּן פֹּרָת עֲלֵי־עָיִן בָּנוֹת צָעֲדָה עֲלֵי־שׁוּר" (מט כב): fruitful bough by a spring, over a wall
  { card: 'cream', pieces: [
    P(E(0, 150, 150, 24), 'blue', 'cream'),
    P(R(-180, 60, 180, 125), 'sand', 'rose'),
    P(thick([[-20, 125], [-12, -30]], 26, 18), 'blue'),
    P(thick([[-10, -15], [60, 10], [125, 52], [150, 90]], 11, 6), 'blue'),
    P(thick([[-15, 5], [-80, 30], [-140, 75]], 10, 6), 'blue'),
    P(E(-60, -78, 70, 62), 'rose'),
    P(E(35, -98, 78, 66), 'peach', 'rose'),
    P(E(-5, -38, 58, 40), 'rose'),
    P(E(-118, -30, 40, 36), 'peach'), P(E(110, -55, 44, 38), 'rose'),
    ...[[-98, -96], [58, -138], [96, -40], [-138, -20], [8, -150]].map(([x, y]) => P(E(x, y, 9, 9), 'sand')),
  ] },
  // בִּנְיָמִין — "זְאֵב יִטְרָף בַּבֹּקֶר ... וְלָעֶרֶב" (מט כז): wolf between morning and evening
  { card: 'sand', pieces: [
    P(E(-118, 150, 62, 62, 0, Math.PI, TAU, 20), 'peach'),
    P(E(128, -118, 40, 40, 0.4, -2.2, 2.2, 20).concat(E(108, -112, 34, 34, 0.4, 2.0, -2.0, 20)), 'cream'),
    P(R(-180, 145, 180, 180), 'rose'),
    P(thick(curve(k => [-55 - 95 * k, 140 - 20 * k - 40 * Math.sin(k * 2.6)]), 24, 12), 'blue'),
    P([[-72, 152], [-84, 80], [-62, 18], [-32, -40], [-8, -92], [-2, -138], [12, -168], [26, -128], [46, -124], [108, -156], [126, -146], [104, -126], [64, -98], [48, -62], [58, 0], [64, 80], [92, 142], [92, 152], [38, 152], [34, 92], [0, 112], [-30, 152]], 'blue', 'rose'),
    P(E(22, -112, 6, 5), 'cream'),
  ] },
];

// ---------- hand-cut edges (built once, seeded) ----------
let G = null, ctx = null, HALF = {};
export function initTribes(api) {
  G = api; ctx = api.ctx;
  ART.forEach((a, ti) => {
    const r = G.rng(900 + ti);
    a.card = { c: a.card, p: cut(R(-176, -176, 176, 176), r, 6, 16) };
    a.pieces = a.pieces.map(pc => ({ ...pc, p: cut(pc.p, r, 2.2, 10) }));
    // non-uniform stagger, 40–70ms between pieces
    let acc = 0; a.delays = a.pieces.map(() => { const d = acc; acc += 0.04 + r() * 0.03; return d; });
    const span = a.delays[a.delays.length - 1] || 1; if (span > 0.34) a.delays = a.delays.map(d => d * 0.34 / span);
  });
  for (const k of ['blue', 'rose', 'cream']) {
    const c = document.createElement('canvas'); c.width = c.height = 11; const g = c.getContext('2d');
    g.fillStyle = G.col(k, 0.55); g.beginPath(); g.arc(5.5, 5.5, 2.1, 0, TAU); g.fill();
    const pat = ctx.createPattern(c, 'repeat'); pat.setTransform(new DOMMatrix().rotateSelf(22)); HALF[k] = pat;
  }
}
function cut(pts, r, amp, step) {
  const out = [], n = pts.length, closed = true;
  for (let i = 0; i < n; i++) {
    const a = pts[i], b = pts[(i + 1) % n]; const len = Math.hypot(b[0] - a[0], b[1] - a[1]); const m = Math.max(1, Math.round(len / step));
    const nx = -(b[1] - a[1]) / (len || 1), ny = (b[0] - a[0]) / (len || 1);
    for (let k = 0; k < m; k++) { const f = k / m, j = k === 0 ? 0 : (r() - 0.5) * 2 * amp; out.push([a[0] + (b[0] - a[0]) * f + nx * j, a[1] + (b[1] - a[1]) * f + ny * j]); }
  }
  return closed ? out : out;
}
function path(pts) { ctx.beginPath(); pts.forEach(([x, y], i) => i ? ctx.lineTo(x, y) : ctx.moveTo(x, y)); ctx.closePath(); }
function piece(pts, fill, half, fibre = 2.2, mono = null) {
  ctx.save(); ctx.translate(3.5, 4.5); path(pts); ctx.fillStyle = G.col('blue', 0.32); ctx.fill(); ctx.restore();
  path(pts); ctx.fillStyle = G.col(mono || fill); ctx.fill();
  if (half && !mono) { ctx.fillStyle = HALF[half]; ctx.fill(); }
  if (fibre) { ctx.lineWidth = fibre; ctx.strokeStyle = G.col('cream', 0.85); ctx.lineJoin = 'round'; ctx.stroke(); }
}

// tape strip with ragged ends
export function tape(x, y, a, w = 110, h = 30) {
  ctx.save(); ctx.translate(x, y); ctx.rotate(a);
  const r = G.rng(Math.round(x * 7 + y * 13)); const pts = [];
  for (let i = 0; i <= 6; i++) pts.push([-w / 2 + (r() - 0.5) * 5, -h / 2 + h * i / 6]);
  for (let i = 6; i >= 0; i--) pts.push([w / 2 + (r() - 0.5) * 5, -h / 2 + h * i / 6]);
  path(pts); ctx.fillStyle = G.col('sand', 0.62); ctx.fill(); ctx.lineWidth = 1; ctx.strokeStyle = G.col('cream', 0.5); ctx.stroke();
  ctx.restore();
}

// draw tribe ti centred at (x,y), scaled s. Pieces enter after tIn with a staggered, ease-out paste;
// the whole card is torn away (faster than it came) from tOut.
export function drawTribe(ti, x, y, s, t, tIn, { tOut = 1e9, angle = 0, mono = null, label = null, card = true, sway = 0 } = {}) {
  const a = ART[ti]; if (!a || t < tIn - 0.05) return;
  const q = G.clamp((t - tOut) / 0.18); if (q >= 1) return;
  const eo = G.eOut, out = q * q * q;
  ctx.save(); ctx.translate(x - out * 260, y - out * 420); ctx.rotate(angle - out * 0.5); ctx.scale(s, s); ctx.globalAlpha = 1 - out;
  if (card) {
    const p = eo(G.clamp((t - tIn + 0.04) / 0.26)), k = 0.92 + 0.08 * p;
    ctx.save(); ctx.scale(k, k); ctx.rotate((1 - p) * 0.08); ctx.globalAlpha *= Math.min(1, p * 3);
    ctx.save(); ctx.translate(10, 14); path(a.card.p); ctx.fillStyle = G.col('blue', 0.4); ctx.fill(); ctx.restore();
    path(a.card.p); ctx.fillStyle = G.col(a.card.c); ctx.fill();
    if (G.crumple) { ctx.save(); ctx.clip(); ctx.globalAlpha *= 0.45; ctx.drawImage(G.crumple, -260 - ti * 20, -200, 620, 400); ctx.restore(); }
    path(a.card.p); ctx.lineWidth = 4; ctx.strokeStyle = G.col('cream', 0.9); ctx.stroke();
    ctx.restore();
  }
  a.pieces.forEach((pc, i) => {
    const t0 = tIn + 0.08 + a.delays[i], p = eo(G.clamp((t - t0) / 0.3)); if (p <= 0) return;
    const r = G.rng(ti * 31 + i), k = 0.92 + 0.08 * p, dy = (1 - p) * -14 + sway * Math.sin(t * 1.7 + i) * 2;
    ctx.save(); ctx.translate(0, dy); ctx.rotate((1 - p) * (r() - 0.5) * 0.18); ctx.scale(k, k); ctx.globalAlpha *= Math.min(1, p * 3);
    piece(pc.p, pc.c, pc.h, 2.2, mono); ctx.restore();
  });
  ctx.restore();
  if (label && card) {
    const lp = eo(G.clamp((t - tIn - 0.12) / 0.24)); if (lp > 0) {
      const lx = x - Math.sin(angle) * 168 * s - out * 260, ly = y + 168 * s - out * 420;
      ctx.save(); ctx.translate(lx, ly); ctx.rotate(angle - 0.06); ctx.scale(0.92 + 0.08 * lp, 0.92 + 0.08 * lp); ctx.globalAlpha = Math.min(1, lp * 3) * (1 - out);
      G.labelPaper(label, s); ctx.restore();
    }
  }
}
