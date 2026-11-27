# Design system — <project>

> Written in phase 3. The tokens below live in exactly one place in the code
> (`:root`, `@theme`, or `tailwind.config`); this file documents them. If they
> disagree, the code wins and this file is out of date.
>
> `Rules` starts empty and grows every session via phase 9. Delete these lines.

## Direction

**<Name of the chosen direction>**

<The direction verbatim from phase 2 — one sentence on the idea and where it comes
from. Every later decision is checked against this paragraph. If a choice does not
follow from it, the choice is wrong or the direction has changed on purpose.>

**The bet:** <the one risky choice this direction makes.>

**Rejected:** <the other two directions, in a phrase each, so nobody re-proposes them.>

## Colour

Named by **job**, never by hue. `--primary`, not `--green`.

| Token | Value | Job |
|---|---|---|
| `--bg` | | page |
| `--surface` | | raised panels, cards |
| `--fg` | | body text on `--bg` |
| `--fg-muted` | | secondary text — must still pass 4.5:1 |
| `--primary` | | the action colour |
| `--primary-fg` | | text on `--primary` |
| `--border` | | hairlines, dividers |
| `--ring` | | focus ring |

### Contrast, checked

| Pair | Ratio | Needs | Pass |
|---|---|---|---|
| `--fg` on `--bg` | | 4.5:1 | |
| `--fg-muted` on `--bg` | | 4.5:1 | |
| `--fg-muted` on `--surface` | | 4.5:1 | |
| `--primary-fg` on `--primary` | | 4.5:1 | |
| `--border` on `--bg` | | 3:1 | |
| `--ring` on every bg it lands on | | 3:1 | |

Dark mode: <designed, or deliberately not built. Not an inversion. If built, repeat
the contrast table for it.>

## Type

| Token | Face | Role |
|---|---|---|
| `--font-display` | | headlines, and as a visual element |
| `--font-body` | | everything else |

**Why these:** <one line. Not the obvious choice for this industry, and why.>

Scale ratio: **<1.2 / 1.25 / 1.333>**

| Token | Size | Line-height | Used for |
|---|---|---|---|
| `--step--1` | | | small print |
| `--step-0` | 1rem | | body |
| `--step-1` | | | sub-headings |
| `--step-2` | | | section headings |
| `--step-3` | | | display |

- Max line length: `<65ch>`
- Body line-height: `<1.5–1.65 Latin · 1.65–1.8 Hebrew>`
- Loading: `<self-hosted woff2 · font-display: swap · subset: … · preloaded: …>`

## Spacing, radius, elevation, motion

**Spacing** — base `<4px / 8px>`, steps: `<…>`. Nothing arbitrary.

**Radius** — by hierarchy, not one value everywhere.

| Token | Value | Used for |
|---|---|---|
| `--radius-sm` | | inputs, badges |
| `--radius-md` | | buttons, cards |
| `--radius-lg` | | panels, modals |

**Elevation** — `<two or three levels, one light direction — or none, borders only>`

**Motion**

| Token | Value |
|---|---|
| `--dur-fast` | 150ms |
| `--dur-mid` | 250ms |
| `--dur-slow` | 400ms |
| `--ease-out` | `cubic-bezier(0,0,.2,1)` — entrances |
| `--ease-in` | `cubic-bezier(.4,0,1,1)` — exits |
| `--ease-soft` | `cubic-bezier(.32,.72,0,1)` — moving and resizing |

The one non-user-triggered moment on the page: <what it is, or none.>

## Language and direction

- `lang` / `dir`: `<he / rtl>`
- Logical CSS properties only. No `left`/`right`, no `pl-`/`pr-`/`ml-`/`mr-`.
- Bidi: `<bdi>` or `unicode-bidi: isolate` on phone numbers, emails, URLs, prices,
  dates and any Latin text inside <language> prose.
- Mirrored icons: `<list>` · Not mirrored: logo, clocks, media controls, checkmarks.

## Rules

> Added in phase 9 as the user corrects things. Each rule carries **its reason** and
> a date — a rule without a reason gets applied in the wrong situation, and a rule
> without a date never gets questioned after a rebrand.

<!-- example of the shape:
- Never a pure black background. — The brand's shadows are low-opacity and become
  invisible on #000, so the elevation system disappears. (2026-11-27)
-->

## Approved examples

> Examples outperform rules. Match these rather than re-deriving the look.

| File | Why it is good |
|---|---|
| `DESIGN/examples/…` | |

## Open `[NEEDS: …]`

- [ ] …
