# Hebrew and RTL

Read this at phase 3 and keep it open through phase 7 whenever any Hebrew, Arabic,
Persian or Urdu text appears in the project — or when the user writes to you in one
of those languages.

RTL is not a translation task. It is a layout, typography and bidirectional-text
task, and almost every default a Latin-first codebase ships with is wrong for it.

## The two lines that set everything up

```html
<html lang="he" dir="rtl">
```

- `lang` drives font selection, hyphenation, screen-reader pronunciation and spell
  check. Wrong `lang` makes a screen reader read Hebrew with an English voice —
  unintelligible.
- `dir="rtl"` flips the inline direction for the whole document.
- Mark any island of the other language on its own element:
  `<span lang="en" dir="ltr">`. A whole English paragraph inside a Hebrew page needs
  both attributes, not just `lang`.
- `dir="auto"` on an element makes the browser decide from the first strong
  directional character. Use it for **user-generated content** where you do not know
  the language — a name field, a comment, a search result. Do not use it for your own
  layout; it makes direction depend on content, which is unpredictable.

## CSS: logical properties only

This is the single highest-leverage rule. Write logical properties from the start and
RTL costs nothing; write `left`/`right` and you will do the work twice.

| Never | Always |
|---|---|
| `margin-left` / `margin-right` | `margin-inline-start` / `margin-inline-end` |
| `padding-left` / `padding-right` | `padding-inline-start` / `padding-inline-end` |
| `left:` / `right:` | `inset-inline-start` / `inset-inline-end` |
| `text-align: left` | `text-align: start` |
| `border-left` | `border-inline-start` |
| `border-radius: 8px 0 0 8px` | `border-start-start-radius` etc., or just `border-radius` |
| `top`/`bottom` for block flow | `inset-block-start` / `inset-block-end` |
| `width` / `height` in a flow context | `inline-size` / `block-size` |
| `float: left` | `float: inline-start` |

Flexbox and Grid are already direction-aware: `flex-direction: row` follows `dir`,
`justify-content: flex-start` means the start edge, and `grid-auto-flow: column`
flows the right way. **But** `row-reverse` means "reverse of the current direction",
so it flips again in RTL — usually not what you intended. And `order` is
direction-independent. Prefer DOM order plus `flex-direction: row`.

`transform: translateX(10px)` moves right in both directions. Anything positional
expressed as a transform needs flipping manually, or
`transform: translateX(calc(10px * var(--dir)))` with `--dir: 1 / -1`.

### Tailwind

Tailwind has logical utilities. Use them exclusively:

| Physical (avoid) | Logical (use) |
|---|---|
| `pl-4` / `pr-4` | `ps-4` / `pe-4` |
| `ml-4` / `mr-4` | `ms-4` / `me-4` |
| `left-0` / `right-0` | `start-0` / `end-0` |
| `text-left` | `text-start` |
| `border-l` | `border-s` |
| `rounded-l-lg` | `rounded-s-lg` |
| `space-x-4` | `gap-4` on a flex/grid parent |

For the genuine exceptions — a logo that must stay on one side, a decorative shape —
use the direction variants: `rtl:rotate-180`, `ltr:ml-2 rtl:mr-2`. Reach for these
rarely; if you need many, the layout is fighting the direction instead of using it.

`space-x-*` uses physical margins and breaks in RTL. Use `gap`.

## Bidi: the part that silently breaks

Hebrew text containing Latin letters, numbers, URLs or code is **bidirectional**, and
the Unicode algorithm resolves it per run. The failure is specific and common:
neutral characters (punctuation, parentheses, slashes, spaces) sitting between runs
of different direction get attached to the wrong side.

```
Want:  קוראים לי Dan Cohen, הטלפון 03-5551234
Get:   Dan Cohen ,קוראים לי      ← the comma jumped
```

Fixes, in order of preference:

1. **`<bdi>`** around any embedded foreign-direction content. It is one tag, it needs
   no CSS, and it is exactly what it is for:
   ```html
   שלום <bdi>Dan Cohen</bdi>, ברוך הבא
   מספר ההזמנה הוא <bdi>#A-1023</bdi>
   ```
2. **`unicode-bidi: isolate`** on a class, when the content comes from a template and
   you cannot wrap each instance:
   ```css
   .user-content, .code-inline, .email, .phone { unicode-bidi: isolate; }
   ```
3. **`dir="ltr"`** on the element when you know the content is Latin — an email
   address, a URL, a code block, a version number.

Where this bites in practice:

- **Phone numbers.** `03-555-1234` in Hebrew text often renders with the segments
  reordered. Wrap it, and use `<a href="tel:+97235551234" dir="ltr">`.
- **Email addresses and URLs.** Always `dir="ltr"` — a reversed domain is unusable.
- **Prices.** `₪1,200` vs `1,200 ₪` — pick one and be consistent; the shekel sign is
  conventionally written before the number in modern Hebrew usage, but check the
  client's existing printed material and match it.
- **Dates.** `27/11/2026` keeps its internal order, but the slashes can migrate.
  Isolate it.
- **Mixed lists.** A list with some Hebrew and some English items needs `dir="auto"`
  per item, or they will not share an alignment edge.
- **Code and identifiers** inside Hebrew prose: `<code dir="ltr">`.
- **Parentheses and quotes** around a Latin phrase in Hebrew text land on the visually
  wrong side without isolation.

Test by putting a real mixed string through every component — a Hebrew name with an
English surname, a Hebrew sentence containing a URL and a number.

## Hebrew typography

### Faces that actually work

Most Latin webfonts have no Hebrew glyphs at all. Specifying `Inter` for a Hebrew
page means every character falls back to whatever the OS supplies, which differs per
device and usually looks like a default system font — a visible sign nobody chose it.

Real options with full Hebrew coverage:

| Face | Character |
|---|---|
| **Heebo** | Hebrew companion to Roboto. Neutral, wide weight range. The safe default — which also means the most common. |
| **Assistant** | Humanist, friendly, very legible at small sizes. Excellent for body. |
| **Rubik** | Slightly rounded, contemporary, good at display sizes. |
| **Noto Sans Hebrew** | Widest coverage, very neutral. Good fallback. |
| **Frank Ruhl Libre** | The serious Hebrew serif. For editorial, legal, literary, religious texts. |
| **Secular One / Suez One** | Display only, single weight. Headline use. |
| **David Libre** | Classical Hebrew serif, strong traditional association. |
| **Alef / Varela Round** | Geometric and rounded respectively; distinctive, limited weights. |
| **Miriam Libre** | Clean sans with a Hebrew-first design. |

Phase 2's anti-default rule applies here too: Heebo is the Hebrew Inter. If every
option is free, do not spend the choice on the most common one.

If the project needs both scripts, pair a Hebrew face with a Latin face that shares
its weight and x-height, and declare the stack so the Hebrew face wins for Hebrew:

```css
--font-body: "Assistant", "Inter", system-ui, sans-serif;
```

Or scope by language, which is cleaner:

```css
:lang(he) { font-family: "Assistant", sans-serif; }
:lang(en) { font-family: "Söhne", sans-serif; }
```

### Setting Hebrew

- **More line-height than Latin.** Hebrew has no ascenders or descenders, so lines sit
  as even blocks and run together. Body at **1.65–1.8**, where Latin would take 1.5.
  This single value is the biggest difference between Hebrew type that looks
  professional and Hebrew type that looks cramped.
- **No letter-case.** Any design relying on capitals — ALL CAPS labels, small caps,
  `text-transform: uppercase`, a drop cap — has no Hebrew equivalent. `uppercase` on
  Hebrew does nothing, so a design that uses it for hierarchy loses that hierarchy
  entirely in Hebrew and you need a different device: weight, size, colour or spacing.
- **No italic.** Hebrew has no true italic; browsers synthesise a slant that looks
  broken. Use weight or colour for emphasis. Set `font-style: normal` on `<em>` for
  `:lang(he)` and style it another way.
- **Negative letter-spacing is dangerous.** Hebrew letters are already close; tracking
  that flatters a Latin headline collides Hebrew glyphs. Test before applying, and
  prefer 0 or slightly positive.
- **Nikud (vowel points)** sit below and inside letters. If the content has nikud —
  liturgical, poetic, children's or educational text — tight line-height clips it, and
  not every face renders it correctly. Test with real pointed text, increase
  line-height further, and check the chosen face actually supports it. Frank Ruhl
  Libre, David Libre and Noto Sans Hebrew are reliable here; many display faces are not.
- **Shorter text.** The same content is typically 20–30% shorter in Hebrew than in
  English. A layout tuned to English copy looks loose and under-filled in Hebrew; one
  tuned to Hebrew overflows in English. Design to the language you ship, and check
  both at every breakpoint if the site is bilingual.
- **Subset.** A `woff2` carrying Latin + Cyrillic + Greek + Vietnamese for a Hebrew
  site is dead weight on the critical path. Google Fonts' `&subset=hebrew` or a
  `unicode-range` split by script lets the browser fetch only what the page uses:
  ```css
  @font-face { font-family: "Assistant"; src: url(assistant-he.woff2) format("woff2");
               unicode-range: U+0590-05FF, U+200F, U+20AA, U+FB1D-FB4F; }
  ```
  `U+20AA` is the shekel sign and is easy to forget — leave it out and `₪` falls back
  to a different font mid-sentence.

## Icons and imagery

Mirror what encodes direction. Do not mirror what represents a real object.

| Mirror | Leave alone |
|---|---|
| Back / forward arrows | Clocks (they still run clockwise) |
| Next / previous controls | The logo, always |
| Progress and step indicators | Photographs of people and places |
| Indent / outdent, list alignment | Checkmarks, `×`, `+`, `−` |
| Reply / forward | Recognisable brand marks |
| Undo / redo | Musical notation |
| Chevrons that mean "deeper in" | Numerals (Hebrew uses Western digits in the normal order) |
| Trend arrows read as directional motion | Magnifier, bell, gear, heart |

In CSS: `[dir="rtl"] .icon-back { transform: scaleX(-1); }` or the Tailwind
`rtl:-scale-x-100`.

**Media controls are not mirrored.** Play, fast-forward and rewind follow the
timeline, not the text, and are universally LTR. Mirroring them confuses everyone.

## Components in RTL

- **Navigation** starts at the right. The logo conventionally goes right, the nav
  items flow leftward, and the primary CTA sits at the left end.
- **Forms**: labels right-aligned to the field's start edge; required asterisks on the
  start side; error text aligned with the field; a telephone or email input gets
  `dir="ltr"` with `text-align: start` so the caret behaves.
- **Checkboxes and radios** sit at the start — the right.
- **Tables**: the first column is rightmost. Numeric columns stay LTR internally with
  `dir="ltr"` on the cell and the numbers aligned to their own decimal point.
- **Drag gestures reverse.** Swipe-to-dismiss, carousels and sliders must invert
  direction; a range input's low end goes right. Test every gesture, not just the
  layout.
- **Shadows and light direction.** A design with a consistent light source from the
  top-left: mirror the horizontal component so it reads as top-right, or the depth
  looks wrong against the reading direction.
- **Scroll position** starts at the right edge for horizontal scrollers. In RTL,
  `scrollLeft` is 0 at the right edge and goes **negative** leftward in Chrome and
  Firefox (WebKit historically differed). Never compute scroll with raw
  `scrollLeft > 0`; use `Math.abs()` or scroll-snap and `scrollIntoView` instead.
- **Text truncation**: an ellipsis belongs at the end — the left — and
  `text-overflow: ellipsis` with logical properties gets this right automatically.

## Bilingual sites

- Separate URLs per language: `/he/…` and `/en/…`, or subdomains. Not a client-side
  toggle that leaves one URL — search engines need to index both, and a shared URL
  cannot be linked to in a specific language.
- `hreflang` on each page pointing at every language version, plus
  `hreflang="x-default"`.
- The language switcher names each language **in that language** — "English" and
  "עברית", never a flag. Flags are countries, not languages.
- Switching language keeps the user on the equivalent page, not back at the home page.
- Decide what is **not** translated: proper nouns, brand names, legal text that only
  exists in one language, user-generated content. Write it down.
- `dir` changes with the language, so the whole layout flips. Both directions need the
  phase 7 review, not just the primary one.
- Numbers, dates and currency formatting per locale: `Intl.NumberFormat('he-IL')`,
  `Intl.DateTimeFormat('he-IL')`. Do not hand-format.

## Phase 7 additions for RTL

Add these to the P0 list:

- [ ] `lang` and `dir` correct on `<html>`, and on every foreign-language island.
- [ ] **Screenshots taken in RTL**, not only LTR. `scripts/shots.mjs` does both when
      the page is RTL — look at both sets.
- [ ] No `pl-`/`pr-`/`ml-`/`mr-`/`left-`/`right-`/`text-left` left in the markup:
      ```bash
      grep -rnE '\b(p|m)[lr]-[0-9]|\b(left|right)-[0-9]|text-(left|right)\b' src/
      grep -rnE 'margin-(left|right)|padding-(left|right)|\b(left|right)\s*:' src/
      ```
- [ ] A real mixed string — Hebrew containing a name, a URL, a price and a date —
      renders correctly in every component that takes text.
- [ ] Every directional icon mirrored; clocks, logos and media controls not mirrored.
- [ ] Hebrew body line-height ≥1.65.
- [ ] No `uppercase`, no synthesised italic, no negative tracking on Hebrew.
- [ ] Nikud not clipped, if the content has any.
- [ ] Font subset includes `U+20AA` if `₪` appears.
- [ ] Horizontal scrollers start at the right and the scroll maths handles negative
      `scrollLeft`.
- [ ] Gestures and sliders inverted.
- [ ] Phone numbers are `tel:` links and render in the correct order.

## Build LTR-safe from the start

Everything above also makes the Latin version correct. Logical properties, `gap`
instead of `space-x`, `text-align: start`, `Intl` formatting and `<bdi>` are all
simply better CSS. Writing them from the first line costs nothing and removes the
RTL retrofit entirely.
