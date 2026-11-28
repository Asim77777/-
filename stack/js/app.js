import { BRANDS, MODELS, TIMELINE } from './models.js';
import { createShoe, staticShoe } from './shoe.js';
import { createSpace } from './space.js';

const $ = (s, r = document) => r.querySelector(s);
const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
const byId = Object.fromEntries(MODELS.map((m) => [m.id, m]));
const brandOf = Object.fromEntries(BRANDS.map((b) => [b.id, b]));
const el = (tag, cls, text) => { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n; };

/* ---------- nav ---------- */
const menuBtn = $('.menu-btn'), menu = $('#menu');
menuBtn.addEventListener('click', () => {
  const open = menu.classList.toggle('open');
  menuBtn.setAttribute('aria-expanded', open);
});
menu.addEventListener('click', (e) => { if (e.target.closest('a')) { menu.classList.remove('open'); menuBtn.setAttribute('aria-expanded', 'false'); } });

/* ---------- hero: every shoe in orbit (falls back to the morphing drawing) ---------- */
const heroList = MODELS;
let hi = 0, timer = 0, paused = reduce, inBrands = false;
const labelEl = $('.label');
const space = createSpace($('#space'), heroList, {
  reduce,
  onFocus: (i) => label(i),
  onPick: (i) => openSheet(heroList[i]),
});
const hero = space ? null : createShoe($('#hero-shoe'));
document.documentElement.classList.toggle('has-space', !!space);
if (space) space.bindStage($('#stage'));

function label(i) {
  hi = (i + heroList.length) % heroList.length;
  const m = heroList[hi];
  if (!reduce && labelEl.animate) {
    labelEl.querySelectorAll('.label-brand, .label-name, .label-row').forEach((n) => n.animate(
      [{ filter: 'blur(2px)', opacity: 0.4 }, { filter: 'blur(0)', opacity: 1 }],
      { duration: 220, easing: 'cubic-bezier(.23, 1, .32, 1)' }));
  }
  $('#hero-brand').textContent = brandOf[m.brand].name;
  $('#hero-name').textContent = m.name;
  $('#hero-kind').textContent = m.kind;
  $('#hero-price').textContent = m.upcoming ? m.date : m.price;
  if (!inBrands) setAccent(m.brand);
}
function show(i, first = false) {
  hi = (i + heroList.length) % heroList.length;
  if (space) space.goTo(hi); else hero.set(heroList[hi], { animate: !first && !reduce });
  label(hi);
}
function restart() {
  clearInterval(timer);
  if (space) { space.setAuto(!paused); return; }
  if (!paused) timer = setInterval(() => show(hi + 1), 3800);
}
$('#hero-prev').addEventListener('click', () => { show(hi - 1); });
$('#hero-next').addEventListener('click', () => { show(hi + 1); });
$('#hero-more').addEventListener('click', () => openSheet(heroList[hi]));
const play = $('#hero-play');
function setPaused(p) {
  paused = p; play.setAttribute('aria-pressed', p);
  labelEl.setAttribute('aria-live', p ? 'polite' : 'off'); // no announcements while it spins
  play.setAttribute('aria-label', p ? 'Play rotation' : 'Pause rotation'); restart();
}
play.addEventListener('click', () => setPaused(!paused));
setPaused(paused);
document.addEventListener('visibilitychange', () => (document.hidden ? clearInterval(timer) : restart()));
show(0, true);

function setAccent(brand) {
  document.body.dataset.accent = brand;
  if (space) space.setAccent(getComputedStyle(document.documentElement).getPropertyValue(`--${brand}`).trim());
}

/* ---------- ticker ---------- */
const ticker = $('#ticker');
const tItems = TIMELINE.map((t) => {
  const s = el('span', 'ticker-item');
  const tm = el('time', null, `${t.m} ${t.d}`.trim()); s.append(tm, document.createTextNode(t.t));
  return s;
});
tItems.forEach((n) => ticker.append(n));
if (!reduce) tItems.forEach((n) => { const c = n.cloneNode(true); c.setAttribute('aria-hidden', 'true'); ticker.append(c); });

/* ---------- brand chapters with carousels ---------- */
const host = $('#brands');
BRANDS.forEach((b) => {
  const models = MODELS.filter((m) => m.brand === b.id);
  const sec = el('section', 'brand'); sec.id = b.id; sec.dataset.brand = b.id;
  sec.setAttribute('aria-labelledby', `${b.id}-title`);
  const head = el('div', 'brand-head');
  const h2 = el('h2', 'brand-name'); h2.id = `${b.id}-title`; h2.append(el('span', null, b.name));
  const intro = el('div'); intro.append(el('p', 'brand-intro', b.intro), el('span', 'brand-count', `${models.length} shoes in this guide`));
  head.append(h2, intro);

  const rail = el('div', 'rail');
  const track = el('ul', 'track'); track.setAttribute('aria-label', `${b.name} shoes`); track.tabIndex = 0;
  models.forEach((m) => track.append(card(m)));
  const foot = el('div', 'rail-foot');
  const prev = el('button', 'icon-btn'); prev.innerHTML = '<svg viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg>'; prev.setAttribute('aria-label', `Previous ${b.name} shoes`);
  const next = el('button', 'icon-btn'); next.innerHTML = '<svg viewBox="0 0 24 24"><path d="M9 5l7 7-7 7"/></svg>'; next.setAttribute('aria-label', `Next ${b.name} shoes`);
  const bar = el('div', 'rail-bar'); const fill = el('span'); bar.append(fill); bar.setAttribute('aria-hidden', 'true');
  foot.append(bar, prev, next);
  rail.append(track, foot);
  sec.append(head, rail);
  host.append(sec);
  wireRail(track, prev, next, fill);
});

function card(m) {
  const li = el('li', 'card');
  const art = el('div', 'card-art');
  art.append(staticShoe(m));
  const tag = el('span', `card-tag${m.upcoming ? ' soon' : ''}`, m.upcoming ? 'Coming soon' : m.date);
  art.append(tag);
  const body = el('div', 'card-body');
  const h3 = el('h3', null, m.name);
  body.append(el('span', 'card-kind', m.kind), h3, el('p', 'card-line', m.line));
  const meta = el('div', 'card-meta'); meta.append(el('span', null, m.price), el('span', null, m.upcoming ? m.date : 'Details'));
  body.append(meta);
  const more = el('button', 'card-more'); more.append(el('span', null, `Details for ${m.name}`));
  more.addEventListener('click', () => openSheet(m));
  li.append(art, body, more);
  if (!reduce && matchMedia('(hover: hover) and (pointer: fine)').matches) tilt(li);
  return li;
}

/* Card tilt follows the pointer through a spring, so it has weight instead of snapping. */
function tilt(card) {
  let tx = 0, ty = 0, x = 0, y = 0, vx = 0, vy = 0, raf = 0;
  const K = 0.12, D = 0.72; // stiffness, damping
  const loop = () => {
    vx = (vx + (tx - x) * K) * D; vy = (vy + (ty - y) * K) * D; x += vx; y += vy;
    card.style.transform = `rotateX(${(-y * 10).toFixed(2)}deg) rotateY(${(x * 12).toFixed(2)}deg)`;
    raf = Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(vx) + Math.abs(vy) > 0.0005 ? requestAnimationFrame(loop) : 0;
    if (!raf && tx === 0 && ty === 0) card.style.transform = '';
  };
  const kick = () => { if (!raf) raf = requestAnimationFrame(loop); };
  card.addEventListener('pointermove', (e) => {
    const r = card.getBoundingClientRect();
    tx = (e.clientX - r.left) / r.width - 0.5; ty = (e.clientY - r.top) / r.height - 0.5;
    card.style.setProperty('--gx', `${(tx + 0.5) * 100}%`); card.style.setProperty('--gy', `${(ty + 0.5) * 100}%`);
    kick();
  });
  card.addEventListener('pointerleave', () => { tx = 0; ty = 0; kick(); });
}

function wireRail(track, prev, next, fill) {
  const step = () => track.querySelector('.card').getBoundingClientRect().width + 24;
  prev.addEventListener('click', () => track.scrollBy({ left: -step(), behavior: reduce ? 'auto' : 'smooth' }));
  next.addEventListener('click', () => track.scrollBy({ left: step(), behavior: reduce ? 'auto' : 'smooth' }));
  const update = () => {
    const max = track.scrollWidth - track.clientWidth;
    const ratio = track.clientWidth / track.scrollWidth;
    fill.style.width = `${Math.min(100, ratio * 100)}%`;
    fill.style.transform = `translateX(${max > 0 ? (track.scrollLeft / max) * ((1 - ratio) / ratio) * 100 : 0}%)`;
    prev.disabled = track.scrollLeft < 4; next.disabled = track.scrollLeft > max - 4;
    prev.parentElement.hidden = max <= 4;
  };
  track.addEventListener('scroll', update, { passive: true });
  addEventListener('resize', update); update();
  // mouse drag (touch scrolls natively)
  let down = false, sx = 0, sl = 0, moved = 0, t0 = 0;
  track.addEventListener('pointerdown', (e) => { if (e.pointerType !== 'mouse') return; down = true; sx = e.clientX; sl = track.scrollLeft; moved = 0; t0 = performance.now(); });
  addEventListener('pointermove', (e) => {
    if (!down) return; const dx = e.clientX - sx; moved = Math.abs(dx);
    if (moved > 5) { track.classList.add('dragging'); track.scrollLeft = sl - dx; }
  });
  addEventListener('pointerup', () => {
    if (!down) return; down = false;
    if (track.classList.contains('dragging')) {
      track.classList.remove('dragging');
      const w = step(), dx = track.scrollLeft - sl, v = Math.abs(dx) / (performance.now() - t0);
      const base = Math.round(sl / w) * w;
      const left = v > 0.11 ? base + Math.sign(dx) * w : Math.round(track.scrollLeft / w) * w;
      track.scrollTo({ left, behavior: reduce ? 'auto' : 'smooth' });
    }
  });
  track.addEventListener('keydown', (e) => {
    if (e.target !== track) return;
    if (e.key === 'ArrowRight') { e.preventDefault(); next.click(); }
    if (e.key === 'ArrowLeft') { e.preventDefault(); prev.click(); }
  });
}

/* accent follows the brand you are reading */
const io = new IntersectionObserver((entries) => {
  entries.forEach((en) => {
    if (en.isIntersecting) { inBrands = true; setAccent(en.target.dataset.brand); }
  });
}, { rootMargin: '-45% 0px -45% 0px' });
document.querySelectorAll('.brand').forEach((s) => io.observe(s));
new IntersectionObserver(([en]) => { if (en.isIntersecting) { inBrands = false; setAccent(heroList[hi].brand); } }, { threshold: 0.5 }).observe($('.hero'));

/* ---------- detail sheet ---------- */
const sheet = $('#sheet');
const sheetShoe = createShoe($('#sheet-shoe'));
function openSheet(m) {
  sheet.dataset.brand = m.brand;
  sheet.style.setProperty('--brand', `var(--${m.brand})`);
  sheetShoe.set(m, { animate: false });
  $('#sheet-brand').textContent = `${brandOf[m.brand].name}, ${m.kind.toLowerCase()}`;
  $('#sheet-name').textContent = m.name;
  $('#sheet-line').textContent = m.line;
  const dl = $('#sheet-specs'); dl.replaceChildren();
  [['Price', m.price], ['Date', m.date], ...m.specs].forEach(([k, v]) => {
    const d = el('div'); d.append(el('dt', null, k), el('dd', null, v)); dl.append(d);
  });
  const src = $('#sheet-src'); src.href = m.source; src.textContent = `Source: ${new URL(m.source).hostname.replace('www.', '')}`;
  sheet.showModal();
}
sheet.addEventListener('click', (e) => { if (e.target === sheet) sheet.close(); });

/* ---------- the year: horizontal scroll driven by vertical scroll ---------- */
const yTrack = $('#year-track'), yBar = $('#year-bar'), year = $('#year');
let lastM = '';
TIMELINE.forEach((t) => {
  const li = el('li', 'year-item');
  if (t.m !== lastM) { li.classList.add('is-month'); li.append(el('span', 'year-month', t.m)); lastM = t.m; }
  li.append(el('span', 'year-day', t.d ? `${t.m} ${t.d}` : t.m));
  const b = el('button', null, t.t); b.addEventListener('click', () => openSheet(byId[t.id]));
  li.append(b, staticShoe(byId[t.id]));
  yTrack.append(li);
});
const horizontal = matchMedia('(min-width: 761px) and (prefers-reduced-motion: no-preference)');
let yTicking = false;
function yearScroll() {
  yTicking = false;
  if (!horizontal.matches) { yTrack.style.transform = ''; return; }
  const r = year.getBoundingClientRect();
  const total = year.offsetHeight - innerHeight;
  const p = Math.min(1, Math.max(0, -r.top / total));
  const dist = yTrack.scrollWidth - innerWidth;
  yTrack.style.transform = `translate3d(${-p * Math.max(0, dist)}px,0,0)`;
  yBar.style.transform = `scaleX(${p})`;
}
addEventListener('scroll', () => { if (!yTicking) { yTicking = true; requestAnimationFrame(yearScroll); } }, { passive: true });
addEventListener('resize', yearScroll); yearScroll();

/* ---------- find your pair ---------- */
const form = $('#fit-form'), fitText = $('#fit-text');
const fitShoe = createShoe($('#fit-shoe'));
fitShoe.set(MODELS[0], { animate: false });
$('#fit-shoe').classList.add('ghost');

function pick({ goal, feel, budget }) {
  const pool = MODELS.filter((m) => !m.upcoming && m.goal.includes(goal));
  const priceOf = (m) => { const n = parseInt(m.price.replace(/[^0-9]/g, ''), 10); return Number.isNaN(n) ? 0 : n; };
  const fits = pool.filter((m) => priceOf(m) <= budget);
  const list = (fits.length ? fits : pool).slice().sort((a, b) => (b.feel === feel) - (a.feel === feel) || priceOf(b) - priceOf(a));
  return { best: list[0], also: list[1], over: !fits.length };
}
form.addEventListener('change', () => {
  const d = Object.fromEntries(new FormData(form));
  if (!d.goal || !d.feel || !d.budget) return;
  const { best, also, over } = pick({ goal: d.goal, feel: d.feel, budget: +d.budget });
  if (!best) return;
  $('#fit-shoe').classList.remove('ghost');
  fitShoe.set(best, { animate: !reduce });
  setAccent(best.brand);
  fitText.replaceChildren(
    el('span', 'fit-pick', `${brandOf[best.brand].name}, ${best.price}`),
    el('h3', null, best.name),
    el('p', null, best.line),
  );
  if (over) fitText.append(el('p', 'fit-also', 'Nothing this year fits that budget for this job. This is the closest.'));
  if (also) fitText.append(el('p', 'fit-also', `Also worth a look: ${brandOf[also.brand].name} ${also.name}.`));
  const more = el('button', 'btn btn-solid', 'See the details'); more.type = 'button';
  more.addEventListener('click', () => openSheet(best)); fitText.append(more);
});
form.addEventListener('reset', () => {
  $('#fit-shoe').classList.add('ghost');
  fitText.replaceChildren(el('p', 'fit-wait', 'Answer the three questions and your shoe draws itself here.'));
});
