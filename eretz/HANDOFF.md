# Handoff — ארץ ישראל: מִפְלָס

A one-page Hebrew site on the physical geography of the Land of Israel, built
around a WebGL relief made from real elevation data. Static files only: no
server, no database, no build step.

| | |
|---|---|
| Live | `[NEEDS: domain]` — not deployed yet |
| Source | `eretz/` in `Asim77777/-`, branch `ccr-f8be175f-wzuviw` |
| Stack | plain HTML + CSS + one ES module. Three.js 0.160.0, self-hosted |
| Forms | none, by design |
| Analytics | none, by design |
| Yearly cost | a domain, if you want one. Hosting is free at this size |

## Deploying

Upload the contents of `eretz/` as-is. Netlify, Cloudflare Pages, GitHub Pages
and classic shared hosting all work unchanged.

**If you upload a zip to a cPanel-style file manager, compress the *contents*
of `eretz/`, not the folder.** Zipping the folder puts `index.html` one
directory deep and the domain shows an empty listing. This is the commonest
way a static upload fails.

After it is live:

- Open it on a phone, on mobile data, not on wifi over localhost.
- Share the URL in WhatsApp and check the preview card renders `og.png`.
- Add a `sitemap.xml` with the real domain and point `robots.txt` at it.
- Set `<link rel="canonical">` in `index.html` to the real URL. It currently
  reads `/eretz/`.

## Editing content

All the text is in `index.html`, in plain Hebrew, inside `<section>` elements.
Each section carries two attributes that drive the page:

```html
<section data-alt="610" data-lat="0.30">
```

- `data-alt` — the altitude in metres. Drives the rail reading and the ground
  colour. Keep the sequence descending or the page stops making sense.
- `data-lat` — where the camera looks, and where the locator band sits, 0 at
  the north edge to 1 at the south.
- `data-place` — the Hebrew name of the stretch of land this section is about.
  It appears as a label pinned to the band on the relief. Leave it empty and
  both the label and the band disappear, which is what the sources section
  does.

The band marks the section you are reading, not an interpolated position
between two. If you add a section, give it all three attributes or the relief
will stop agreeing with the text.

`COPY.md` holds the same text as a plain document; if you rewrite a section,
update both so the next person can review wording without reading markup.

**Figures are wrapped in `<bdi>`.** Keep the wrapper. Hebrew text containing
Latin digits reorders without it, and a minus sign migrates to the wrong side
of the number.

## Where the numbers come from

Every figure on the page is from Wikipedia's *Geography of Israel* and the
articles it links, which cite the US Library of Congress country study and the
CIA World Factbook. The sources are listed on the page itself.

Two figures are deliberately shown as a disagreement rather than a single
number, and this is the editorial point of the page, not an oversight:

- **Mount Meron** is cited at both 1,204 m and 1,208 m by two Wikipedia articles.
- **The Dead Sea** has no single correct level. It falls about a metre a year,
  so −417, −420, −430 and −439 are all published and all correct for different
  years.

If you ever replace these with one number, you remove the idea.

## The relief

`data/relief.bin` — 165 KB, Int16, 180 × 469 elevation samples over
34.15–35.95 °E, 29.40–33.40 °N. Derived from AWS Terrain Tiles (SRTM, public
domain). `tools/README.md` has the two commands that regenerate it.

Three things worth knowing before anyone changes it:

1. **It is not a survey instrument.** At ~76 m/px sharp summits average down —
   Mount Meron reads 986 m in the data. The mesh carries the shape of the land;
   the figures come from sources. The page states this.
2. **Vertical exaggeration is ×7 and is labelled on the page.** An exaggerated
   relief that does not say so is a misleading map. ×14 was tried and turned
   the central hills into alps.
3. **Sea is masked, not flattened.** Cells below −440 m carry the sentinel
   −32768 and render as water. Without the mask the Mediterranean draws as a
   flat slab in the sand colour.

The mesh halves itself on screens under 760 px and on software rasterisers.
Measured here without a GPU: 84k vertices cost ~250 ms a frame, 21k ~67 ms.

## Known limits

- **Performance was never measured on a real phone.** This container has no
  GPU — Chromium falls back to SwiftShader — so every WebGL number above is
  from a software rasteriser and is pessimistic by a wide margin. Lighthouse
  reports performance 90, LCP 0.8 s, CLS 0.001, TBT 420 ms under 4× CPU
  throttling. Worth one check on an actual mid-range Android before you treat
  the page as proven.
- Three.js is 670 KB. That is the price of real WebGL and it is loaded after
  the page is interactive, not before. Tree-shaking it would need a build step,
  which this project deliberately does not have.
- One page. A second page means extracting the `<head>`, header and footer —
  about half an hour — not a bolt-on.
- No dark mode. The page already uses its full lightness range; a second scheme
  would need its own five-band system.

## Checks before shipping a change

```bash
cd eretz && npx -y http-server -p 8111 -s -c-1 . &
bash ../.claude/skills/build-app/scripts/audit.sh http://127.0.0.1:8111/ .
python3 -I tools/contrast.py      # only if a colour changed
```

Passing means: zero blockers across eight viewports including forced-LTR,
impeccable clean on the rendered page, accessibility 100, LCP under 2.5 s,
CLS under 0.1 — and someone actually looking at the screenshots.
