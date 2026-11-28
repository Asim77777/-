# Stack Height — DESIGN.md

## Direction (chosen)
**Stockroom spec sheet.** Source: the back-of-store stockroom — shoebox end labels,
size runs, technical side-profile drawings. Every shoe is a parametric line drawing
(js/shoe.js) instead of a photo: one drawing system that morphs between models.
Rejected: (a) dark+neon hype-drop site (generic), (b) glossy product-photo grid
(needs licensed photography we do not have).

Signature (the one bold thing): the hero drawing that morphs model to model.
Everything else stays quiet: paper ground, ink lines, one brand accent at a time.

## Tokens
| token | value | use |
|---|---|---|
| --paper | #E9EAE6 | page ground (cool, not cream) |
| --paper-2 | #DCDDD8 | card ground |
| --ink | #15171C | text, strokes, dark sections |
| --ink-2 | #4A4D55 | secondary text (7.6:1 on paper) |
| --rule | #BFC1BB | hairlines |
| --nike / on | #D4F000 / ink | |
| --adidas / on | #1F45D6 / paper | |
| --puma / on | #C81E28 / paper | |
| --nb / on | #A7AFB8 / ink | |

Type: Archivo variable (wdth 62–125). Display = wdth 125, wght 800. Labels on the
box-label component only = IBM Plex Mono (shoebox labels are monospaced — reason).
Scale: 0.8125 / 1 / 1.25 / 1.75 / 2.5 / clamp display.
Radius: 2px (labels), 14px (cards, dialog). Space: 4-based.
Motion: ease-out cubic-bezier(.2,.7,.2,1) entrances; morph 900ms ease-in-out;
reduced-motion = no autoplay, no marquee, instant morph.

## Content
All model facts live in js/models.js with a source URL each. Never add a price,
weight or date without a source.
