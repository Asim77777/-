# Design system — ארץ ישראל: מִפְלָס

One page, Hebrew, RTL. A scroll-driven descent through the land's elevation,
with a WebGL relief built from real elevation data.

The tokens below live in `index.html` under `:root`. This file documents them.
If the two disagree, the code wins and this file is out of date.

## Direction — מִפְלָס

**The scroll *is* the descent.** The single most extraordinary fact about this
land is its vertical range: in under 200 km you drop from snow on the Hermon
massif to the lowest exposed land surface on Earth. So altitude is not a topic on
the page — it is the page's organising principle. A fixed altitude rail stays on
screen the whole way down, the camera descends along the ridge, and the ground
colour is computed from the elevation at the current scroll position.

**Where it comes from:** the land's own rock and vegetation, read north to south —
cool alpine light on the Hermon, sage of the Galilee pine and oak, pale limestone
of the central hills, loess ochre of the Negev, salt and mineral at the Dead Sea.
Not from a tourism palette, and not from a software palette.

**The bet:** there are no conventional sections. The page is one continuous
descent, and one number — altitude — drives colour, type scale, camera and copy.

**The risk:** scroll-driven everything becomes a gimmick if the timing is wrong,
and it is the hardest of the three directions to get right on a phone. Mitigation
is in `prefers-reduced-motion` and in a static fallback that is still a complete
page.

**Rejected:** *חתך* (a geological survey sheet, seen edge-on — more distinctive
visually but the scroll would have no job to do) and *שבר* (the tectonic seam
splitting the page — strongest idea, but a phone screen flattens the split and it
needed a separate mobile design). Do not re-propose these as variants of this one.

## Colour — one function, five anchors

Ground and ink are **interpolated continuously** from the altitude at the current
scroll position. The five anchors below are sampled points on that curve, not five
separate themes. One input drives the whole page, which is what keeps a
five-colour page coherent rather than four templates in a row.

| Band | Altitude | `--ground` | `--ink` | ink/ground |
|---|---|---|---|---|
| פסגה | > 1800 m | `#E6EDF1` | `#15232B` | 13.6:1 |
| אורן | 700–1800 m | `#DDE7DC` | `#1B2E22` | 11.3:1 |
| גיר | 250–700 m | `#E4DBC6` | `#2B2418` | 11.1:1 |
| לס | 0–250 m | `#EBD6B4` | `#3A2810` | 9.9:1 |
| מלח | < 0 m | `#E9E7DC` | `#1F2E2D` | 11.4:1 |

**All five grounds are light on purpose.** An earlier version made the 700–1800 m
band a dark ground, because a dark band under a lit relief looks striking. It was
unusable: interpolating light → dark → light passes through mid-greys where ground
and ink converge, measured at **1.08:1** — invisible text, on screen for as long
as the transition lasts. Altitude is signalled by hue temperature instead.

Accents, verified on all five grounds:

| Token | Value | Job | Worst ratio |
|---|---|---|---|
| `--water` | `#2F5156` | the Kinneret, the Dead Sea, the Jordan | 6.09:1 |
| `--iron` | `#7A3123` | the makhteshim, flash-flood warnings, the one hot accent | 6.46:1 |
| `--ink-muted` | ink mixed 25% toward ground | captions, sources, units | 5.12:1 |
| `--rule` | ink at 18% alpha | hairlines, the altitude rail | boundary only |

`--ring` is **`currentColor`**, not a fixed value. The focus ring therefore
inherits the band's ink and can never fall below the body contrast on its own
ground — which is the only way a single ring colour survives a page whose
background changes continuously.

Every pair above was checked with a script, including the muted variants and the
interpolated quarter-points between adjacent bands. All pass WCAG 2.1 AA; most
pass AAA. No dark mode: the page already owns its full lightness range, and a
second scheme would need its own five-band system for no gain.

## Type

| Token | Face | Role |
|---|---|---|
| `--font-display` | **Rubik** 500 / 700 | the altitude figures, headings |
| `--font-body` | **Assistant** 400 / 600 | everything else |

**Why these, and not the obvious choice.** Heebo is the Hebrew Inter — the
default every Hebrew AI page reaches for — so it is out. Rubik's slightly
softened terminals hold up at the very large sizes the altitude figures need,
and Assistant is a humanist Hebrew sans that stays legible at caption size.
They are clearly different from each other, which is the point of using two.

Self-hosted, Hebrew **and** Latin subsets per weight, in `fonts/`. The Latin
subset is not optional: the Hebrew subset
(`U+0590-05FF, U+200C-2010, U+20AA, U+25CC, U+FB1D-FB4F`) contains the shekel
sign and the nikud presentation forms but **no digits**, and this page is mostly
numbers. Without it every figure falls back to a system font mid-sentence.

Scale ratio **1.25**, with the display steps set much larger because a single
altitude number is the page's recurring hero.

| Token | Size | Line-height |
|---|---|---|
| `--step--1` | 0.8rem | 1.5 |
| `--step-0` | 1rem | **1.7** |
| `--step-1` | 1.25rem | 1.55 |
| `--step-2` | 1.563rem | 1.4 |
| `--step-3` | 2.441rem | 1.2 |
| `--step-4` | clamp(3rem, 12vw, 7rem) | 1 |

- **Hebrew body is 1.7, not 1.5.** Hebrew has no ascenders or descenders, so
  lines read as even blocks and run together at Latin line-heights.
- Measure capped at `58ch` — shorter than the 80ch Latin maximum, because Hebrew
  sets narrower per character.
- No `text-transform: uppercase` anywhere: Hebrew has no case, so it does nothing
  and any hierarchy built on it is lost. Weight and size carry hierarchy instead.
- No italic: Hebrew has no true italic and browsers synthesise a broken slant.
  `font-style: normal` is forced on `em`, which is restyled with weight.
- Letter-spacing stays at 0 or positive. Negative tracking collides Hebrew glyphs.

## Spacing, radius, elevation

Spacing base **8px**, steps `8 / 16 / 24 / 40 / 64 / 104` (Fibonacci-ish, so
adjacent steps are always clearly different).

Radius: `--radius-sm 3px` (inputs, chips), `--radius-md 8px` (panels). The relief
canvas and all full-bleed elements have **no radius**. One radius on everything is
the card-kit tell.

**No shadows.** Elevation is carried by hairline rules (`--rule`) and by the
relief's own real lighting. A soft grey shadow under every element is on the
forbidden list, and on a ground that changes colour continuously a fixed shadow
would go muddy.

## Motion

| Token | Value |
|---|---|
| `--dur-fast` | 150ms |
| `--dur-mid` | 250ms |
| `--ease-out` | `cubic-bezier(0,0,.2,1)` — entrances |
| `--ease-in` | `cubic-bezier(.4,0,1,1)` — exits |

The one non-user-triggered moment is the relief's first appearance. Everything
else answers a scroll or a pointer. Colour and camera follow the scroll position
directly — they are not animations with their own duration, so they cannot lag
behind the input.

`prefers-reduced-motion: reduce` keeps the state and removes the travel: the
relief renders once at a fixed camera, the ground colour steps per section
instead of interpolating, and nothing moves on scroll.

## Language and direction

- `<html lang="he" dir="rtl">`
- **Logical properties only.** `margin-inline-*`, `padding-inline-*`,
  `inset-inline-*`, `text-align: start`. No `left`/`right` in the stylesheet.
- `gap` for spacing between items, never `space-x`-style physical margins.
- **Bidi isolation** on every figure, unit, coordinate and Latin word inside
  Hebrew text: `<bdi>` or `unicode-bidi: isolate`. Elevation figures like
  `1,208 מ'` and `−430 מ'` reorder without it, and the minus sign migrates.
- The minus sign is `−` (U+2212), not a hyphen, and the figure is isolated so it
  stays on the correct side.
- Digits are Western and run left-to-right inside the Hebrew line — correct, and
  the reason the Latin font subset is loaded.
- The relief canvas is **not** mirrored. It is a map: north stays north. Only
  directional UI affordances mirror.
- Every screenshot in review is taken in RTL, and once with the direction forced
  to LTR to catch physical-property leaks.

## Data

The relief is real elevation, not a procedural landscape.

| | |
|---|---|
| Source | AWS Terrain Tiles (terrarium encoding), SRTM-derived. Public domain. |
| Fetched | zoom 9, 32 tiles, ~76 m/px at this latitude |
| Area | 34.15–35.95 °E, 29.40–33.40 °N |
| Asset | `data/relief-180x469.png`, 16-bit greyscale, 140 KB, 84,420 vertices |
| Range | −438 m to 2,411 m after sea clamp |

**Sea floor is clamped to 0 at source resolution**, before resampling. The tiles
carry bathymetry — the Mediterranean surface reads about −230 m and its floor
about −1,900 m — which would otherwise tear a hole in the land mesh. The cut sits
at −440 m: below the lowest real land, above the shelf. Clamping *after*
resampling was tried and was wrong: a bilinear sample mixing sea floor with
shoreline invented 400 m pits inland of the coast.

**The mesh is not a survey instrument.** At 76 m/px a sharp summit averages down —
Mount Meron reads 986 m in the tiles against a published 1,204–1,208 m. So the
relief carries the *shape* of the land, and every figure quoted in the copy comes
from a cited published source instead of from the mesh. The page says so.

## Rules

> Added in phase 9 as corrections come in. Each rule carries its reason and a date.

- The relief is a map and is never mirrored for RTL. — North must stay north;
  mirroring it would put the Mediterranean on the east. (2026-11-27)
- No figure on this page may come from the heightmap. — At 76 m/px the mesh
  smooths summits by 200 m; it describes shape, not elevation at a point.
  (2026-11-27)
- Where published sources disagree on a figure, the page shows the disagreement
  rather than picking one. — Mount Meron is cited at both 1,204 m and 1,208 m, and
  the Dead Sea level has no single correct value because it falls about a metre a
  year. Stating a range with its date teaches more than false precision.
  (2026-11-27)

### From building it

- Never put a dark band in a palette that interpolates continuously. — Going
  light → dark → light passes through mid-greys where ground and ink converge;
  measured 1.08:1, invisible text, on screen for as long as the transition
  lasts. Signal the variable with hue instead. (2026-11-27)
- Check the interpolated points between palette anchors, not only the anchors.
  — All five bands passed AA individually while the quarter-points between two
  of them failed. `tools/contrast.py` now checks both. (2026-11-27)
- `[hidden]` loses to any class that sets `display`. — The loading overlay had
  `.relief-status{display:grid}` and stayed on screen for ever after
  `hidden = true`. The sheet needs `[hidden]{display:none!important}`.
  (2026-11-27)
- Never feed a fractional `getBoundingClientRect` back into `renderer.setSize`.
  — The canvas grew a pixel per render, measured 901 → 905 across five scroll
  steps. Use integer `clientWidth`/`clientHeight` and skip the call when
  unchanged. (2026-11-27)
- Fit a camera from the projected box corners with `tan`, not from a bounding
  sphere with `sin`. — A sphere around a long, thin country wastes most of its
  radius and left the land as a strip in an empty frame; `r / sin(halfFov)` is
  the tangent-circle formula, not the one for a flat extent. (2026-11-27)
- State the vertical exaggeration on any relief. — ×14 turned the central hills
  into alps, which is a misleading map however good it looks. ×7, labelled.
  (2026-11-27)
- Mask sea rather than flattening it to 0 m. — Clamped bathymetry rendered in
  the ramp's 0 m sand colour and read as a grey slab floating beside the land.
  And clamp at source resolution: clamping after resampling let a bilinear
  sample mix the sea floor with the shoreline and invent 400 m pits inland.
  (2026-11-27)
- Em-dash saturation is the same AI tell in Hebrew as in English. — The first
  draft had 25 in one page. Commas, colons and full stops carry most of them
  better. Now 3. (2026-11-27)
- Coalesce renders into `requestAnimationFrame`. — The drag handler rendered
  synchronously per `pointermove`, queueing several full redraws per frame.
  (2026-11-27)
- Reduce the mesh for software rasterisers, not for everyone. — Without a GPU,
  84k vertices cost ~250 ms a frame against ~67 ms for 21k, while cutting pixels
  alone changed little. A real GPU does not care, so detect the renderer rather
  than taking detail away from every visitor. (2026-11-27)
- A 3D model on a teaching page must say *where*, not just show terrain. — The
  first build let you read about the Negev while the camera showed the Galilee,
  with nothing connecting the two: the relief was scenery. A dimmed-outside
  locator band plus a label anchored to it turns it into an instrument.
  (2026-11-28)
- The locator band is discrete, the camera is continuous. — Driving the band
  off the interpolated scroll position made the label flip at the halfway mark
  while the band kept sliding, so the two disagreed. A marker names a place; it
  must not sit between two of them. (2026-11-28)
- To focus part of a scene, dim the rest. — Lifting the band 16% was invisible
  against varied terrain; dropping everything else to 62% reads immediately.
  Measured from the render: the band peaks at 156 mean luminance against ~115
  outside it. (2026-11-28)
- An element positioned from a 3D projection must use PHYSICAL offsets. — The
  projection returns pixels from the canvas's left edge, `inset-inline-start`
  resolves to the *right* edge in RTL, and `transform: translateX` never flips.
  Mixing them put the label 600 px off the canvas. This is the one documented
  exception to logical-properties-only: a map's coordinates are not logical.
  (2026-11-28)
- A lab metric is not the gate; the interaction is. — Deferring the 3D to idle
  made TBT *worse* (780 → 930 ms) while making the text usable at 110 ms. What
  actually fixed responsiveness, scroll p95 352 → 184 ms, was the mesh
  reduction. Measure what the gate names. (2026-11-27)

## Approved examples

| File | Why it is good |
|---|---|
| _(none yet)_ | |

## Open `[NEEDS: …]`

- [ ] Nothing outstanding — the page quotes only published figures and needs no
      client-supplied facts, photography or logo.
