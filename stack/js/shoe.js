/* Parametric side-profile sneaker. Every shoe uses the same path structure,
   so any two shoes can be interpolated: that is how the hero morphs. */
const G = 262, X0 = 34, X1 = 566;
const f = (n) => Math.round(n * 10) / 10;

export function geometry(p) {
  const { heel, fore, rocker, upper, collar, fin, pod, plate, toe } = p;
  const midTopHeel = G - heel, midTopToe = G - rocker - fore;
    // midsole + outsole outline
  const mid = `M${X0},${f(G - 16)} Q${X0 + 4},${G} ${X0 + 34},${G} L${f(X1 - 210)},${G}
    Q${f(X1 - 90)},${G} ${f(X1 - 8)},${f(G - rocker)}
    Q${X1 + 8},${f(G - rocker - fore * 0.55)} ${f(X1 - 14)},${f(midTopToe)}
    C${f(X1 - 160)},${f(midTopToe + fore * 0.12)} ${f(X0 + 230)},${f(midTopHeel + heel * 0.18)} ${X0 + 46},${f(midTopHeel)}
    L${X0 + 12},${f(midTopHeel + 3)} Q${X0 - 8},${f(G - heel * 0.5)} ${X0},${f(G - 16)}Z`;
  const outsole = `M${X0 + 10},${G - 3} L${f(X1 - 210)},${G - 3} Q${f(X1 - 92)},${G - 3} ${f(X1 - 16)},${f(G - rocker - 2)}`;
  // upper
  const U = upper * 2.1, T = toe * 1.5;
  const top = midTopHeel - U;
  const tongueX = X0 + 176, tongueY = top - 10;
  const vampX = X0 + 348, vampY = midTopToe - T - 16;
  const toeTopX = X1 - 76, toeTopY = midTopToe - T;
  const up = `M${X0 + 14},${f(midTopHeel + 8)}
    C${X0 - 14},${f(midTopHeel - U * 0.4)} ${X0 - 2},${f(top - collar)} ${X0 + 26},${f(top - collar)}
    Q${X0 + 84},${f(top - collar + 2)} ${X0 + 132},${f(top + 26)}
    Q${X0 + 156},${f(top + 10)} ${tongueX},${f(tongueY)}
    C${X0 + 236},${f(tongueY + 30)} ${f(vampX - 60)},${f(vampY - 14)} ${f(vampX)},${f(vampY)}
    C${f(vampX + 64)},${f(vampY + 12)} ${f(toeTopX - 24)},${f(toeTopY)} ${f(toeTopX)},${f(toeTopY)}
    C${f(X1 - 30)},${f(toeTopY + 2)} ${f(X1 - 4)},${f(midTopToe - 8)} ${f(X1 - 18)},${f(midTopToe + 6)}
    L${X0 + 60},${f(midTopHeel + 10)}Z`;
  // heel counter + toe cap seams
  const seams = `M${X0 + 8},${f(midTopHeel - U * 0.62)} Q${X0 + 70},${f(midTopHeel - U * 0.58)} ${X0 + 96},${f(midTopHeel + 4)}
    M${f(toeTopX - 40)},${f(midTopToe + 2)} Q${f(toeTopX - 34)},${f(toeTopY + 4)} ${f(toeTopX + 6)},${f(toeTopY - 1)}`;
  // laces: points along tongue -> vamp
  const laces = [];
  for (let i = 0; i < 6; i++) {
    const t = 0.1 + i * 0.16;
    const x = tongueX + (vampX - tongueX) * t;
    const y = tongueY + 10 + (vampY - tongueY - 4) * t + Math.sin(t * Math.PI) * 10;
    laces.push(`M${f(x - 10)},${f(y - 6)} L${f(x + 10)},${f(y + 4)} M${f(x - 10)},${f(y + 4)} L${f(x + 10)},${f(y - 6)}`);
  }
  // generic accent band (deliberately no brand mark)
  const band = `M${X0 + 52},${f(midTopHeel - U * 0.3)} C${X0 + 150},${f(midTopHeel - U * 0.2)} ${X0 + 240},${f(midTopToe - 10)} ${f(vampX - 20)},${f(midTopToe - 14)}`;
  // heel fin / pull tab
  const finP = `M${X0 + 22},${f(top - collar + 2)} Q${f(X0 + 2 - fin * 14)},${f(top - collar - fin * 20)} ${f(X0 - 4 - fin * 10)},${f(top - collar + 14 + fin * 2)}`;
  // carbon plate
  const plateP = `M${X0 + 50},${f(G - heel * 0.42)} C${X0 + 220},${f(G - heel * 0.36)} ${f(X1 - 170)},${f(G - fore * 0.3)} ${f(X1 - 26)},${f(G - rocker - fore * 0.45)}`;
  const podCx = X1 - 170, podCy = G - fore * 0.48 - rocker * 0.25;
  // stack ruler at heel
  const ruler = { x: X0 - 18, y1: G, y2: midTopHeel };
  return { mid, outsole, up, laces: laces.join(' '), seams, band, fin: finP, plate: plateP,
    pods: [[podCx, podCy], [podCx + 46, podCy - 4]], podR: pod, plateO: plate, finO: fin > 0.05 ? 1 : 0, ruler };
}

const NS = 'http://www.w3.org/2000/svg';
export function createShoe(svg) {
  svg.setAttribute('viewBox', '0 0 600 300');
  svg.innerHTML = `
    <ellipse class="sh-shadow" cx="300" cy="${G + 10}" rx="250" ry="8"/>
    <path class="sh-fin"/>
    <path class="sh-upper"/>
    <path class="sh-seams"/>
    <path class="sh-band"/>
    <path class="sh-laces"/>
    <path class="sh-mid"/>
    <path class="sh-plate"/>
    <circle class="sh-pod"/><circle class="sh-pod"/>
    <path class="sh-out"/>`;
  const q = (c) => svg.querySelector(c);
  const els = { fin: q('.sh-fin'), up: q('.sh-upper'), band: q('.sh-band'), seams: q('.sh-seams'), laces: q('.sh-laces'),
    mid: q('.sh-mid'), plate: q('.sh-plate'), pods: svg.querySelectorAll('.sh-pod'), out: q('.sh-out') };
  let cur = null, raf = 0;

  function paint(p) {
    const g = geometry(p);
    els.fin.setAttribute('d', g.fin); els.fin.style.opacity = g.finO;
    els.up.setAttribute('d', g.up); els.band.setAttribute('d', g.band); els.seams.setAttribute('d', g.seams);
    els.laces.setAttribute('d', g.laces); els.mid.setAttribute('d', g.mid);
    els.plate.setAttribute('d', g.plate); els.plate.style.opacity = g.plateO;
    els.out.setAttribute('d', g.outsole);
    els.pods.forEach((c, i) => { c.setAttribute('cx', f(g.pods[i][0])); c.setAttribute('cy', f(g.pods[i][1])); c.setAttribute('r', f(Math.max(0, g.podR))); });
  }
  function color(c) {
    svg.style.setProperty('--sh-upper', c.upper);
    svg.style.setProperty('--sh-mid', c.mid);
    svg.style.setProperty('--sh-band', c.band);
    const h = c.upper.replace('#', ''), n = (i) => parseInt(h.slice(i, i + 2), 16) / 255;
    const lum = 0.2126 * n(0) + 0.7152 * n(2) + 0.0722 * n(4);
    svg.style.setProperty('--sh-detail', lum < 0.35 ? '#E9EAE6' : '#15171C');
  }
  const ease = (t) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2);

  return {
    set(model, { animate = true, duration = 900 } = {}) {
      color(model.colors);
      const to = model.shape;
      if (!cur || !animate) { cur = { ...to }; paint(cur); return; }
      const from = { ...cur }; const t0 = performance.now();
      cancelAnimationFrame(raf);
      const step = (now) => {
        const t = Math.min(1, (now - t0) / duration), e = ease(t);
        for (const k in to) cur[k] = from[k] + (to[k] - from[k]) * e;
        paint(cur);
        if (t < 1) raf = requestAnimationFrame(step);
      };
      raf = requestAnimationFrame(step);
    },
  };
}

export function staticShoe(model, cls = '') {
  const svg = document.createElementNS(NS, 'svg');
  svg.setAttribute('class', `shoe ${cls}`);
  svg.setAttribute('aria-hidden', 'true');
  createShoe(svg).set(model, { animate: false });
  return svg;
}

/* Standalone SVG string (attributes inline) for drawing onto a WebGL texture. */
export function svgMarkup(model, line = '#15171C') {
  const g = geometry(model.shape), c = model.colors;
  const h = c.upper.replace('#', ''), n = (i) => parseInt(h.slice(i, i + 2), 16) / 255;
  const detail = 0.2126 * n(0) + 0.7152 * n(2) + 0.0722 * n(4) < 0.35 ? '#E9EAE6' : '#15171C';
  const pods = g.podR > 0.5 ? g.pods.map(([x, y]) => `<circle cx="${x}" cy="${y}" r="${g.podR}" fill="#F4F5EF" stroke="${line}" stroke-width="2"/>`).join('') : '';
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 -20 600 320" width="1200" height="640">
  ${g.finO ? `<path d="${g.fin}" fill="none" stroke="${line}" stroke-width="6" stroke-linecap="round"/>` : ''}
  <path d="${g.up}" fill="${c.upper}" stroke="${line}" stroke-width="2.5" stroke-linejoin="round"/>
  <path d="${g.seams}" fill="none" stroke="${detail}" stroke-width="1.5" opacity=".7"/>
  <path d="${g.band}" fill="none" stroke="${c.band}" stroke-width="10" stroke-linecap="round"/>
  <path d="${g.laces}" fill="none" stroke="${detail}" stroke-width="2.2" stroke-linecap="round"/>
  <path d="${g.mid}" fill="${c.mid}" stroke="${line}" stroke-width="2.5" stroke-linejoin="round"/>
  ${g.plateO ? `<path d="${g.plate}" fill="none" stroke="${line}" stroke-width="1.6" stroke-dasharray="7 5"/>` : ''}
  ${pods}
  <path d="${g.outsole}" fill="none" stroke="${line}" stroke-width="6" stroke-linecap="round"/>
</svg>`;
}
