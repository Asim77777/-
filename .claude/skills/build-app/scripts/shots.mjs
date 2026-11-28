#!/usr/bin/env node
/**
 * shots.mjs — capture a page at the widths it ships at, and report the
 * mechanical faults that are tedious to find by eye.
 *
 *   node shots.mjs http://localhost:3000
 *   node shots.mjs ./index.html
 *   node shots.mjs <target> --out=.shots --both --retina --wait=1500
 *
 *   --both     also capture with the document direction flipped (RTL/LTR check)
 *   --retina   deviceScaleFactor 2 (for screenshots a person will look at)
 *   --out=DIR  output directory (default .shots/)
 *   --wait=MS  extra settle time per viewport (default 350)
 *
 * Taking the screenshots is not the point. Reading them is. This script tells
 * you where to look.
 */

import { mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { createRequire } from 'node:module';

/**
 * Resolve playwright wherever it lives. A plain `import 'playwright'` only
 * finds it in a local node_modules; CommonJS resolution also reaches global
 * and NODE_PATH installs, so fall back to that and import the resolved file.
 */
async function loadChromium() {
  try {
    return (await import('playwright')).chromium;
  } catch { /* not in a local node_modules — keep looking */ }

  const bases = [
    join(process.cwd(), 'noop.cjs'),
    join(import.meta.dirname ?? '.', 'noop.cjs'),
    '/opt/node-tools/noop.cjs',
  ];
  for (const base of bases) {
    try {
      const req = createRequire(base);
      for (const name of ['playwright', 'playwright-core', '@playwright/test']) {
        try {
          const entry = req.resolve(name);
          const mod = await import(pathToFileURL(entry).href);
          const chromium = mod.chromium ?? mod.default?.chromium;
          if (chromium) return chromium;
        } catch { /* try the next package name */ }
      }
    } catch { /* try the next base */ }
  }

  console.error(
    'playwright not found.\n' +
    '  Install it (npm i -D playwright) or run this from a directory where\n' +
    "  node -e \"require.resolve('playwright')\" succeeds."
  );
  process.exit(1);
}

const chromium = await loadChromium();

const argv = process.argv.slice(2);
const target = argv.find((a) => !a.startsWith('--'));
const flag = (n) => argv.some((a) => a === `--${n}`);
const opt = (n, d) => {
  const hit = argv.find((a) => a.startsWith(`--${n}=`));
  return hit ? hit.slice(n.length + 3) : d;
};

if (!target) {
  console.error('usage: node shots.mjs <url|file> [--out=DIR] [--both] [--retina] [--wait=MS]');
  process.exit(1);
}

const url = /^https?:\/\//.test(target)
  ? target
  : pathToFileURL(resolve(target)).href;

const outDir = resolve(opt('out', '.shots'));
const settle = Number(opt('wait', '350'));
const scale = flag('retina') ? 2 : 1;

const VIEWPORTS = [
  { name: '320-min', width: 320, height: 760 },
  { name: '390-phone', width: 390, height: 844 },
  { name: '768-tablet', width: 768, height: 1024 },
  { name: '1440-desktop', width: 1440, height: 900 },
];

/** Runs in the page. Returns the checks that need a rendered DOM. */
function audit() {
  const text = document.body?.innerText ?? '';
  const sel = (q) => Array.from(document.querySelectorAll(q));

  const overflowing = sel('*')
    .filter((el) => {
      const r = el.getBoundingClientRect();
      if (!r.width) return false;
      return r.right > document.documentElement.clientWidth + 1 || r.left < -1;
    })
    .slice(0, 12)
    .map((el) => {
      const id = el.id ? `#${el.id}` : '';
      const cls = typeof el.className === 'string' && el.className
        ? `.${el.className.trim().split(/\s+/).slice(0, 2).join('.')}`
        : '';
      return el.tagName.toLowerCase() + id + cls;
    });

  const headings = sel('h1,h2,h3,h4,h5,h6').map((h) => +h.tagName[1]);
  const skips = [];
  for (let i = 1; i < headings.length; i++) {
    if (headings[i] - headings[i - 1] > 1) {
      skips.push(`h${headings[i - 1]} -> h${headings[i]}`);
    }
  }

  const smallTargets = sel('a,button,[role="button"],input,select,summary')
    .filter((el) => {
      const r = el.getBoundingClientRect();
      return r.width > 0 && r.height > 0 && (r.width < 44 || r.height < 44);
    }).length;

  return {
    dir: document.documentElement.getAttribute('dir') || '(unset)',
    lang: document.documentElement.getAttribute('lang') || '(unset)',
    title: document.title || '(none)',
    hasH1: sel('h1').length,
    hasMain: sel('main').length,
    hasSkipLink: sel('a[href^="#"]').slice(0, 2)
      .some((a) => /skip|דלג|לתוכן/i.test(a.textContent || '')),
    metaDescription: !!document.querySelector('meta[name="description"]'),
    ogImage: !!document.querySelector('meta[property="og:image"]'),
    docScrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
    overflowing,
    headingSkips: skips,
    smallTargets,
    imagesMissingDims: sel('img')
      .filter((i) => !i.getAttribute('width') && !i.style.aspectRatio &&
                     !getComputedStyle(i).aspectRatio.includes('/'))
      .map((i) => i.currentSrc || i.src || '(no src)').slice(0, 10),
    imagesMissingAlt: sel('img:not([alt])').map((i) => i.src || '(no src)').slice(0, 10),
    deadLinks: sel('a[href="#"], a[href=""], a:not([href])')
      .map((a) => (a.textContent || '').trim().slice(0, 40)).filter(Boolean).slice(0, 10),
    inputsWithoutLabel: sel('input:not([type=hidden]),select,textarea')
      .filter((el) => !el.labels?.length && !el.getAttribute('aria-label') &&
                      !el.getAttribute('aria-labelledby')).length,
    placeholders: ['lorem ipsum', 'your text here', 'TODO', 'FIXME', 'placeholder text',
                   'Elevate your', 'Unlock the power', 'Seamlessly']
      .filter((p) => text.toLowerCase().includes(p.toLowerCase())),
    divClickHandlers: sel('div[onclick],span[onclick]').length,
  };
}

const browser = await chromium.launch();
await mkdir(outDir, { recursive: true });

const consoleErrors = [];
const failedRequests = [];
const report = { url, viewports: {} };

/**
 * One fresh page per viewport.
 *
 * Reusing a page and only calling setViewportSize is much faster and gives
 * wrong answers: on a page with `position: sticky` and `100vh` elements the
 * layout had not settled when the screenshot was taken, so a 320px capture
 * came out 390px wide and a 7,000px page captured as 217,000px tall. The
 * measurements and the image disagreed by a whole viewport. A fresh page
 * costs a few seconds and is correct.
 */
async function capture(label, forceDir) {
  for (const vp of VIEWPORTS) {
    const ctx = await browser.newContext({
      viewport: { width: vp.width, height: vp.height },
      deviceScaleFactor: scale,
    });
    const page = await ctx.newPage();
    const tag = `${label}-${vp.name}`;

    page.on('console', (m) => {
      if (m.type() === 'error') consoleErrors.push(`[${tag}] ${m.text().slice(0, 200)}`);
    });
    page.on('pageerror', (e) => consoleErrors.push(`[${tag}] ${String(e).slice(0, 200)}`));
    page.on('requestfailed', (r) =>
      failedRequests.push(`[${tag}] ${r.url().slice(0, 120)} — ${r.failure()?.errorText}`));

    await page.goto(url, { waitUntil: 'networkidle', timeout: 45000 });
    if (forceDir) {
      await page.evaluate((d) => document.documentElement.setAttribute('dir', d), forceDir);
    }
    await page.waitForTimeout(settle);

    // Wait for the document height to stop moving, then capture from the top.
    await page.evaluate(() => window.scrollTo(0, 0));
    let last = -1;
    for (let i = 0; i < 12; i++) {
      const h = await page.evaluate(() => document.documentElement.scrollHeight);
      if (h === last) break;
      last = h;
      await page.waitForTimeout(120);
    }

    const file = join(outDir, `${tag}.png`);
    // A fullPage shot of a very tall page is unreadable and can exceed the
    // encoder; past ~12k px capture the viewport and say so.
    const tall = last > 12000;
    await page.screenshot({ path: file, fullPage: !tall });

    const a = await page.evaluate(audit);
    report.viewports[tag] = { shot: file, docHeight: last, clipped: tall, ...a };

    await ctx.close();
  }
}

try {
  await capture('ltr-or-native', null);

  if (flag('both')) {
    const native = Object.values(report.viewports)[0]?.dir;
    const flipped = native === 'rtl' ? 'ltr' : 'rtl';
    await capture(`forced-${flipped}`, flipped);
  }
} finally {
  await browser.close();
}

await writeFile(join(outDir, 'report.json'), JSON.stringify(report, null, 2));

// ---- summary -------------------------------------------------------------

const first = Object.values(report.viewports)[0] ?? {};
const P = [];   // blockers
const N = [];   // notes

console.log(`\n  ${url}`);
console.log(`  dir=${first.dir}  lang=${first.lang}  title="${first.title}"\n`);

for (const [key, v] of Object.entries(report.viewports)) {
  const wide = v.docScrollWidth > v.clientWidth + 1;
  const bits = [];
  if (wide) bits.push(`H-SCROLL ${v.docScrollWidth}>${v.clientWidth}`);
  if (v.overflowing.length) bits.push(`overflow: ${v.overflowing.join(', ')}`);
  console.log(`  ${key.padEnd(26)} ${bits.length ? bits.join(' | ') : 'ok'}`);
  if (wide && key.includes('320')) P.push(`horizontal scroll at 320px (${key})`);
  else if (wide) N.push(`horizontal scroll at ${key}`);
}

if (first.hasH1 !== 1) P.push(`${first.hasH1} <h1> on the page — needs exactly 1`);
if (first.hasMain !== 1) P.push(`${first.hasMain} <main> — needs exactly 1`);
if (first.headingSkips?.length) P.push(`skipped heading levels: ${first.headingSkips.join(', ')}`);
if (first.imagesMissingAlt?.length) P.push(`${first.imagesMissingAlt.length} <img> without alt`);
if (first.inputsWithoutLabel) P.push(`${first.inputsWithoutLabel} form field(s) with no label`);
if (first.deadLinks?.length) P.push(`dead links: ${first.deadLinks.join(' / ')}`);
if (first.placeholders?.length) P.push(`placeholder/banned copy: ${first.placeholders.join(', ')}`);
if (first.divClickHandlers) P.push(`${first.divClickHandlers} <div onclick> — use <button>`);
if (consoleErrors.length) P.push(`${consoleErrors.length} console error(s)`);

if (first.imagesMissingDims?.length) N.push(`${first.imagesMissingDims.length} <img> without width/height or aspect-ratio (CLS risk)`);
if (first.smallTargets) N.push(`${first.smallTargets} touch target(s) under 44px`);
if (!first.hasSkipLink) N.push('no skip link found');
if (!first.metaDescription) N.push('no meta description');
if (!first.ogImage) N.push('no og:image — shares will be a grey box');
if (failedRequests.length) N.push(`${failedRequests.length} failed request(s)`);

if (P.length) { console.log('\n  BLOCKERS'); P.forEach((x) => console.log(`   ! ${x}`)); }
if (N.length) { console.log('\n  NOTES');    N.forEach((x) => console.log(`   - ${x}`)); }
if (consoleErrors.length) { console.log('\n  CONSOLE'); consoleErrors.slice(0, 8).forEach((x) => console.log(`   ${x}`)); }
if (failedRequests.length) { console.log('\n  REQUESTS'); failedRequests.slice(0, 8).forEach((x) => console.log(`   ${x}`)); }

console.log(`\n  ${Object.keys(report.viewports).length} screenshots in ${outDir}/`);
console.log('  Now OPEN them. This script finds mechanical faults; it cannot see');
console.log('  whether the page looks designed.\n');

process.exit(P.length ? 2 : 0);
