# Phase 7 — Review

These are gates, not suggestions. **P0 blocks shipping.** Do not report the work as
done with an open P0; fix it, or tell the user plainly that it is open and why.

Run the review on what you built. If you only touched one section, review that
section and anything it shares tokens with.

## P0 — blocks shipping

### Accessibility

- [ ] **Contrast, WCAG 2.1 AA.** 4.5:1 for body text, 3:1 for text ≥24px (or ≥19px
      bold) and for UI boundaries that carry meaning. Check the pairs that actually
      occur — muted text on a tinted surface, white text over a photograph, the
      placeholder colour, the disabled state, text on `--primary`.
- [ ] **Visible focus on every interactive element.** Tab the whole page. Nothing
      invisible, nothing skipped, order follows the visual order. No `outline: none`
      without a clearly visible replacement, and the ring must be visible on every
      background it can land on.
- [ ] **Full keyboard operation.** Menus open and close with Enter/Escape, modals
      trap focus and return it on close, custom controls respond to the keys their
      role implies. A `<div onclick>` fails this automatically.
- [ ] **Skip link** as the first focusable element, and it actually moves focus.
- [ ] **Touch targets ≥ 44×44 px**, with spacing between adjacent ones. Icon-only
      buttons are the usual offender.
- [ ] **Semantics**: one `<h1>`, no skipped heading levels, `<header>`/`<nav>`/
      `<main>`/`<footer>` present, one `<main>`, real `<label>` on every input,
      `<table>` for tabular data.
- [ ] **Real `alt`** on meaningful images, `alt=""` on decorative ones.
- [ ] **`prefers-reduced-motion` honoured**, and the page is still usable under it.
- [ ] **Colour is never the only signal.** Error states need an icon or text too.
- [ ] **Page zooms to 200%** without content being lost or cut off.
- [ ] `lang` (and `dir`) set correctly on `<html>`.

### Layout

- [ ] **No horizontal scroll at 320 px.** The commonest cause is a fixed-width
      element, a long unbroken string, or a negative margin.
- [ ] Nothing clipped, overlapping or escaping its container at 320 / 390 / 768 /
      1024 / 1440.
- [ ] Nothing important hidden behind a sticky header on an anchor jump
      (`scroll-margin-top`).
- [ ] The hero fits its viewport on a phone, or clearly continues — content cut
      ambiguously at the fold is a bug.

### Function

- [ ] **Every form actually delivers**, verified by submitting one. A form that posts
      nowhere is the single most common failure of an AI-built business site.
- [ ] Each form has a loading state, a success state and an error state, and never
      discards what the user typed.
- [ ] Every link goes somewhere real. No `href="#"`, no 404s, no nav item for a page
      that does not exist.
- [ ] `tel:` and `mailto:` links on phone numbers and addresses.
- [ ] No placeholder text, lorem, `TODO`, stand-in photo or dummy contact detail.
- [ ] No invented facts, testimonials, ratings, prices or credentials.
- [ ] No secret in client code or in the repo. Grep for keys before the gate.
- [ ] No console errors on load or on the main interactions.

### Performance — measured, not estimated

- [ ] **LCP < 2.5 s** · **CLS < 0.1** · **INP < 200 ms**, on a throttled mobile
      profile. Not on your fast local machine with a warm cache.
- [ ] Hero image is not lazy-loaded and has `fetchpriority="high"`.
- [ ] Every image has `width`/`height` or `aspect-ratio` — missing dimensions are the
      main cause of CLS failures.
- [ ] No image shipped much larger than it renders; modern format in use.
- [ ] Fonts: ≤2 families, subset, `font-display: swap`, only first-viewport faces
      preloaded, and no visible reflow on swap.
- [ ] No render-blocking resource that is not needed for the first paint.

## P1 — fix before showing the client

- [ ] Empty, loading and error states exist for anything app-like, with written copy.
- [ ] A real 404 page, styled like the site.
- [ ] Hover effects guarded behind `@media (hover: hover)`.
- [ ] Mobile Safari: `100vh` handled (`100dvh`), tap highlight tamed, no zoom-on-focus
      (inputs ≥16px), safe-area insets respected, long-press does not select button
      text. `mobile-native` covers these.
- [ ] Dark mode, if it exists, is designed and passes contrast independently.
- [ ] `<title>` and meta description per page; favicon present.
- [ ] Print does not produce a broken mess if anyone would print it (invoices,
      recipes, menus, directions).

## P2 — worst-case data

Run `break-ui` (installed), or do it by hand. Replace the happy-path content with:

| Case | What it catches |
|---|---|
| A 60-character name or title | Overflow, truncation without an ellipsis, broken grid |
| A one-letter name | Avatars and layouts that assumed two initials |
| `averyveryverylongemailaddress@subdomain.example.com` | Unbreakable strings forcing horizontal scroll |
| An empty list | Missing empty state |
| One item where the design assumed three | A grid with one lonely card in a 3-column row |
| 99,999 or ₪1,234,567.89 | Number formatting, column width, alignment |
| A missing image | No fallback, collapsed layout |
| Text with no spaces, 80 chars | Needs `overflow-wrap: anywhere` |
| Hebrew, Arabic, Japanese, emoji | Font fallback, line-height, direction |
| A very long single word in a button | Button growing past its container |

## P3 — polish

- [ ] Optical alignment, not just mathematical — icons beside text, quotes hanging.
- [ ] Consistent spacing rhythm between sections; nothing arbitrary.
- [ ] No orphan word alone on a heading's last line at common widths.
- [ ] Shadows share one light direction.
- [ ] Radii follow hierarchy rather than one value everywhere.
- [ ] `::selection` styled to the palette.
- [ ] Scrollbar not jarring in dark mode (`color-scheme`).

## How to run it

```bash
# screenshots at every width, plus RTL — then LOOK at them
node .claude/skills/build-app/scripts/shots.mjs http://localhost:3000

# everything available, in one pass
bash .claude/skills/build-app/scripts/audit.sh http://localhost:3000
```

`audit.sh` runs whatever is installed and skips the rest. Individually:

| Tool | Command | Finds |
|---|---|---|
| Deterministic slop + quality rules | `npx impeccable detect src/` and `npx impeccable detect http://localhost:3000` | Overused fonts, cramped padding, skipped headings, low contrast, tiny text. No LLM. Point it at the **URL** too — the contrast and text-size rules only run on a rendered page. |
| Scored UX review | `/impeccable critique the hero` | Usability heuristics, ranked |
| Technical report | `/impeccable audit` | A11y, perf, theming, responsive — ranked P0–P3 |
| Lighthouse | `npx -y lighthouse <url> --quiet --chrome-flags="--headless --no-sandbox"` | Core Web Vitals, a11y, SEO, best practices |
| Motion | `review-animations` | Easing, duration, what should not move |
| Worst-case data | `break-ui` | The P2 table above |

Narrow targets get better results. "Critique the pricing cards" beats "critique the
site".

## Fixing by name

When review names a weakness, use the matching `impeccable` command rather than
improvising: `typeset` (type and hierarchy) · `layout` (spacing and rhythm) ·
`colorize` (a grey interface) · `quieter` (too loud) · `bolder` (too safe) ·
`distill` (too much) · `harden` (errors, i18n, overflow, edge cases) · `adapt`
(screens and devices) · `optimize` (loading and rendering) · `onboard` (first-run and
empty states) · `clarify` (unclear copy) · `polish` (the final pass, last).

## Know what your measurement is worth

Two traps that make a performance number lie, both met in practice:

**A headless container usually has no GPU.** Chromium falls back to
SwiftShader and rasterises WebGL, canvas and heavy compositing on the CPU.
Anything graphical then measures many times slower than on a real device, and
optimising against it will cost quality for nothing. Check before you believe
a number:

```js
const gl = document.createElement('canvas').getContext('webgl2');
const i = gl.getExtension('WEBGL_debug_renderer_info');
gl.getParameter(i ? i.UNMASKED_RENDERER_WEBGL : gl.RENDERER);
// swiftshader / llvmpipe / "software" => you are not measuring a GPU
```

If it is software, say so in the report, state which numbers are therefore
unproven, and name the one check that needs a real device. Do not quietly
present it as a phone measurement.

**TBT is not INP.** The gate above names INP, which is a response to an
interaction. Total Blocking Time is a lab proxy and the two can move in
opposite directions — deferring work to idle once made TBT worse while making
the page usable far sooner. Measure the thing the gate names: throttle the CPU
4×, then time a scroll or a tap to the frame that answers it.

```js
const t = performance.now();
window.scrollBy(0, 420);
await new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)));
// median and p95 over a dozen samples; the gate is p95 < 200 ms
```

And when a frame is already slower than the gate, coalescing calls cannot
help — find what one frame costs before optimising how often it runs.

## Reporting

State what you ran, what it found, what you fixed, and **what is still open**. An
open P0 is reported as an open P0, in plain words, with what it needs — usually
something from the `[NEEDS: …]` list. Never describe a build as finished over an open
blocker.
