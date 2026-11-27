# Phase 3 — Design system

The chosen direction becomes a small set of named values. From here on, components
reference names and never literals. This is what makes a change to one colour a
one-line edit instead of a search-and-replace across forty files.

Output: `DESIGN.md` at the project root, plus the tokens in whatever form the stack
uses (CSS custom properties, `@theme`, `tailwind.config`).

If `DESIGN.md` already exists, **read it and obey it**. Do not write a second system
beside the first; that is how a project ends up with two blues.

## If the look already exists somewhere

Four ways to capture a system you did not design, in order of fidelity:

| Source | How |
|---|---|
| A codebase | Read the stylesheets, theme files and component props. Extract the values that actually repeat, not the ones defined and unused. |
| A live URL | Fetch it, read the computed colours and font stacks, screenshot it. Name what you see. |
| A brand kit / PDF / deck | Read the files. Logo, specified fonts, specified hex values, spacing of the printed matter. |
| A document or slide | Same, and note that print systems often have no interactive states — you will have to design hover, focus and disabled yourself. |

`/impeccable document` does this for an existing project and writes `DESIGN.md`. Use
it when the codebase is the source, then review what it found against the direction.

## Colour — semantic roles, not colour names

Name by **job**, never by hue. `--color-primary`, not `--color-green`. The day the
brand goes blue, `--color-green: blue` is the kind of thing that outlives everyone.

Minimum set:

```css
:root {
  --bg:            /* page */
  --surface:       /* raised panels, cards */
  --surface-2:     /* a second level, only if the design has one */
  --fg:            /* body text on --bg */
  --fg-muted:      /* secondary text — must still pass 4.5:1 */
  --primary:       /* the action colour */
  --primary-fg:    /* text on --primary */
  --border:        /* hairlines, dividers */
  --ring:          /* focus ring — visible on every background it lands on */
  --danger: --warning: --success:  /* only if the product has states */
}
```

Rules:

- 4–6 base values from the direction. More than that is not a palette.
- **Check every pair that will actually touch**, before you build: `--fg-muted` on
  `--surface` is the one that fails. 4.5:1 for body, 3:1 for large text and for UI
  boundaries that carry meaning.
- Do not use colour as the only carrier of meaning. A red border alone fails for the
  ~8% of men with red-green colour deficiency.
- `--ring` is not optional and is not `outline: none`. It is part of the palette.

### Dark mode is a design, not an inversion

If the project needs dark mode, design it. Flipping lightness produces muddy,
low-contrast surfaces and shadows that do nothing.

- Dark surfaces get **lighter** as they get closer to the viewer; light surfaces get
  more shadow. Elevation reverses.
- Pure `#000` is harsh on OLED and makes shadows invisible. Pick a dark, do not default.
- Saturated accents vibrate on dark backgrounds — desaturate and lighten them.
- Photographs need a slight brightness reduction on dark, or they glare.
- Re-check every contrast pair. Passing in light says nothing about dark.
- If dark mode is not in the brief, do not build it. A half-built dark mode is worse
  than none, and `prefers-color-scheme` will find it.

## Type

Two families at most. One is often better. If two, make them **clearly** different —
two similar sans faces look like a mistake, not a pairing.

```css
--font-display: ...;   /* headlines, and used as a visual element */
--font-body:    ...;   /* everything else */
```

Scale: pick a ratio and state it. 1.2 (minor third) for dense UI, 1.25–1.333 for
marketing pages, 1.5+ only with real restraint. Write the computed steps out; do not
leave them to be improvised per component.

```css
--step--1: ...;  --step-0: 1rem;  --step-1: ...;  --step-2: ...;  --step-3: ...;
```

Non-negotiables:

- **Line length ≤ 80 characters** (`max-width: 65ch` is a good working value). Serif
  faces tolerate slightly longer lines than sans.
- **Line-height scales inversely with size.** Body 1.5–1.65; a 48px headline wants
  1.05–1.2. One line-height for everything is a tell.
- Serif body text wants slightly more line-height than sans at the same size.
- Minimum body size 16px. 14px body is a design that has given up on its reader.
- Set `font-weight` explicitly. Browser-synthesised bold on a face that has no bold
  weight looks smeared.
- If the display face is doing visual work — big, tight, cropped — then it is an
  image and needs the same care as one.

### Font loading, which is a performance decision

- `font-display: swap` unless a FOUT is genuinely unacceptable, in which case
  `optional` beats `block`.
- `<link rel="preload" as="font" type="font/woff2" crossorigin>` for the **one or two**
  faces in the first viewport. Preloading six fonts is slower than preloading none.
- Subset. A full Latin + Cyrillic + Greek `woff2` for a Hebrew site is dead weight —
  see `10-rtl-hebrew.md` for the Hebrew subsetting specifics.
- Self-host where you can. A Google Fonts stylesheet is a second DNS lookup and a
  render-blocking request on the critical path.
- Always give a real fallback stack with similar metrics, and set
  `size-adjust`/`ascent-override` on `@font-face` if the swap causes visible reflow.
  Reflow on font swap is a CLS failure in phase 7.

## Spacing, radius, shadow, motion

**Spacing** — one scale, used everywhere. A 4px or 8px base with a limited set of
steps. Arbitrary values (`margin-top: 37px`) are how rhythm dies.

**Radius** — by hierarchy, not one value for everything. A card, a button, an input
and an avatar having identical radii is the card-kit tell. Define `--radius-sm`,
`--radius-md`, `--radius-lg` and assign them by meaning.

**Shadow** — if the design uses elevation, define two or three levels and use them.
If it does not, use none and let borders do the work. The default
`0 1px 3px rgba(0,0,0,.1)` under every element is a tell. Shadows should share a
single light direction.

**Motion** — define the durations and easings here so phase 6 applies rather than
invents:

```css
--dur-fast: 150ms;  --dur-mid: 250ms;  --dur-slow: 400ms;
--ease-out: cubic-bezier(0, 0, .2, 1);
--ease-in:  cubic-bezier(.4, 0, 1, 1);
--ease-soft: cubic-bezier(.32, .72, 0, 1);
```

## Deriving tokens from a logo

Common case: a logo and nothing else.

1. Read the image. Pull the two or three real colours, not the anti-aliasing.
2. Those are rarely usable as-is for text or backgrounds — a brand green at full
   saturation as a page background is unreadable. Build a tint and shade ramp from it,
   and pick `--bg`, `--surface` and `--fg` from the ramp.
3. The logo's accent usually becomes `--primary`, but check contrast against
   `--primary-fg` first. If it fails, darken the button and keep the logo as-is.
4. A logo's typeface is usually **not** the right body face. Logos are drawn for one
   word at one size.
5. Check the logo against both `--bg` and `--surface`. If there is no variant that
   works on the dark one, that is `[NEEDS: dark logo variant]`.

## Writing it down

Use `assets/DESIGN-template.md`. The file opens with the chosen direction verbatim
from phase 2, then the tokens, then a **Rules** section that starts empty and grows
in phase 9.

Keep the tokens in exactly one place. If the stack has a theme file, that file is the
source of truth and `DESIGN.md` documents it — not a second copy that drifts.

### Make the tokens real in the stack

- **Plain CSS** — custom properties on `:root`, redefined under
  `@media (prefers-color-scheme: dark)` if there is a dark mode.
- **Tailwind v4** — `@theme` in your CSS entry. Check the installed version first.
- **Tailwind v3** — `theme.extend` in `tailwind.config.js`.
- **shadcn** — it already expects a specific set of CSS variable names. Use its names
  rather than inventing parallel ones, or every component you add will fight you.

Then grep your own output: a hex value or a `px` font size inside a component is a
phase 3 failure that phase 7 will catch anyway. Fix it now, it is cheaper.
