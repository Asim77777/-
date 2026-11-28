import { BRANDS, MODELS, TIMELINE } from './models.js';
import { createShoe, staticShoe } from './shoe.js';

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

/* ---------- hero: one drawing, every shoe ---------- */
const heroList = MODELS.filter((m) => !m.id.includes('hyrox'));
const hero = createShoe($('#hero-shoe'));
const dots = $('#hero-dots');
let hi = 0, timer = 0, paused = reduce;
heroList.forEach((m, i) => {
  const li = el('li'); const b = el('button');
  b.setAttribute('aria-label', `${brandOf[m.brand].name} ${m.name}`);
  b.addEventListener('click', () => { show(i); restart(); });
  li.append(b); dots.append(li);
});
function show(i, first = false) {
  hi = (i + heroList.length) % heroList.length;
  const m = heroList[hi];
  hero.set(m, { animate: !first && !reduce });
  $('#hero-brand').textContent = brandOf[m.brand].name;
  $('#hero-name').textContent = m.name;
  $('#hero-kind').textContent = m.kind;
  $('#hero-price').textContent = m.upcoming ? m.date : m.price;
  dots.querySelectorAll('button').forEach((b, j) => b.setAttribute('aria-current', j === hi));
  if (!inBrands) document.body.dataset.accent = m.brand;
}
function restart() { clearInterval(timer); if (!paused) timer = setInterval(() => show(hi + 1), 3800); }
$('#hero-prev').addEventListener('click', () => { show(hi - 1); restart(); });
$('#hero-next').addEventListener('click', () => { show(hi + 1); restart(); });
const play = $('#hero-play');
function setPaused(p) {
  paused = p; play.setAttribute('aria-pressed', p);
  play.setAttribute('aria-label', p ? 'Play rotation' : 'Pause rotation'); restart();
}
play.addEventListener('click', () => setPaused(!paused));
setPaused(paused);
$('.stage').addEventListener('pointerenter', () => clearInterval(timer));
$('.stage').addEventListener('pointerleave', restart);
document.addEventListener('visibilitychange', () => (document.hidden ? clearInterval(timer) : restart()));
let inBrands = false;
show(0, true);
if (!reduce) $('#hero-shoe').classList.add('draw');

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
  return li;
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
  let down = false, sx = 0, sl = 0, moved = 0;
  track.addEventListener('pointerdown', (e) => { if (e.pointerType !== 'mouse') return; down = true; sx = e.clientX; sl = track.scrollLeft; moved = 0; });
  addEventListener('pointermove', (e) => {
    if (!down) return; const dx = e.clientX - sx; moved = Math.abs(dx);
    if (moved > 5) { track.classList.add('dragging'); track.scrollLeft = sl - dx; }
  });
  addEventListener('pointerup', () => {
    if (!down) return; down = false;
    if (track.classList.contains('dragging')) {
      track.classList.remove('dragging');
      const w = step(); track.scrollTo({ left: Math.round(track.scrollLeft / w) * w, behavior: 'smooth' });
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
    if (en.isIntersecting) { inBrands = true; document.body.dataset.accent = en.target.dataset.brand; }
  });
}, { rootMargin: '-45% 0px -45% 0px' });
document.querySelectorAll('.brand').forEach((s) => io.observe(s));
new IntersectionObserver(([en]) => { if (en.isIntersecting) { inBrands = false; document.body.dataset.accent = heroList[hi].brand; } }, { threshold: 0.5 }).observe($('.hero'));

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
  document.body.dataset.accent = best.brand;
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
