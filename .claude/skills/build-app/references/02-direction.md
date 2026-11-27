# Phase 2 — Direction

This is the phase that decides whether the output looks designed or generated.
Everything downstream is execution.

## Why AI-built pages look alike

Given a brief and no direction, models converge on a handful of looks. They are not
bad looks — each is legitimate for *some* brief. The problem is that they arrive
**regardless of the subject**, which is the definition of a default rather than a
choice.

The five clusters, so you can recognise yourself doing it:

1. **Warm editorial** — cream background near `#F4F1EA`, high-contrast thin serif
   display, a terracotta or warm-clay accent near `#D97757`. (That accent is
   Claude's own interface colour, so on a client brief it reads as a tell.)
2. **Dark + acid** — near-black background, one bright acid-green or vermilion
   accent, everything else grey.
3. **Broadsheet** — hairline rules, zero border-radius, dense newspaper columns,
   a condensed display face.
4. **The SaaS card kit** — content chopped into identical rounded cards, one radius
   on everything, the same soft grey shadow under each, gradient washes behind.
5. **Template chrome** — the parts that show up whatever the subject: a tracked-out
   ALL-CAPS eyebrow above every heading, `A · B · C` middle-dot meta strings,
   `WORD — fragment` with a spaced em dash, a monospace face for small labels, `→`
   glued to button text, tinted near-black instead of a chosen dark.

**The rule:** where the brief pins a direction, follow the brief exactly — including
when it asks for one of these. Where the brief leaves an axis free, do not spend
that freedom on a default.

## Where a real direction comes from

Not from "what looks good". From the subject. Four places to dig:

- **The material.** What does this business physically touch? Stone, soil, paper,
  steel, textile, skin, code, water, dough. Materials have colour, texture, weight
  and edge. A stonemason's site and a dermatology clinic's site should not share a
  surface treatment.
- **The vernacular.** What does the industry's own printed matter look like? Legal
  letterhead, nursery plant tags, boxing posters, pharmacy packaging, seed catalogues,
  shipping manifests, synagogue announcements. This is free, specific and nobody else
  is mining it.
- **The job.** A page that has to be read on a phone in a car park at night wants
  different contrast from one read on a desktop at leisure. A page people reach while
  panicking wants a phone number at 32px, not a hero video.
- **The one rejected thing.** Phase 1 recorded what the user hates. Move away from it
  deliberately and say that you did.

Write one sentence naming the source before you name a colour. If you cannot, you do
not have a direction yet.

## Hero

The hero is the whole first impression. Open with **the most characteristic thing in
the subject's world**, in whatever form fits: a photograph, a headline set as the
image, a live demo, one interactive moment, a drawn diagram, a list.

The default — big number, small label, supporting stats, gradient accent — is the
treatment everyone gets. Use it only if it is genuinely the best answer here.

If the business is photographic (landscaping, food, interiors, events), the hero is a
photograph and the type stays out of its way. If the business is abstract (law,
software, consulting), the hero is typographic and the type does the work. Deciding
which one this is, is itself a direction decision.

## The three-option format

Produce three directions. Not one with variants — three that a client could not
confuse. Each gets:

```
NAME — one sentence on the idea and where it comes from

Palette   4–6 hex values, each with the role it plays and why this value
          #1B3A2F  surface, the deep green of wet cedar
          #D9C9A8  background, dry sand
          ...
Type      display face + body face, named, with the role of each
          why these two and not the obvious choice for this industry
Layout    one sentence, then an ASCII wireframe of the hero and one section
Motion    one sentence — what moves, and nothing else does
The bet   the single risky choice this direction makes
Risk      who would not like this and why
```

### ASCII wireframe — do this, it costs nothing and prevents rework

```
+--------------------------------------------------+
|  logo                              nav   [call]  |
+--------------------------------------------------+
|                                                  |
|   FULL-BLEED PHOTO: the yard at dusk             |
|                                                  |
|        one line of headline, bottom-left         |
|        set in the display face, two sizes        |
|                            [ book a walkthrough ]|
+--------------------------------------------------+
|  2-col: left = 3 lines of plain text             |
|         right = the price, large, single number  |
+--------------------------------------------------+
```

Three wireframes side by side make the difference between the options obvious in a
way three paragraphs never do.

## The swap test

Before you show the three options, run this on each:

> Would this direction work, unchanged, for a business in a completely different
> industry?

If yes, it is a template and not a direction. Replace it. A direction built from a
stonemason's material should look wrong on a dental clinic.

Second test: work the brief through as if you had no guidance and see where you land.
If one of your three options is where you landed, that one is the default. Cut it and
produce a real third.

## Using a reference image

Users will hand you an awwwards or dribbble screenshot and say "like this". What they
mean is almost never "copy this".

- Read the reference for **structure and energy**: section order, density, how much
  air, where the eye goes first, scale contrast, how type and image relate.
- Do **not** inherit its palette, its typefaces or its subject matter. Those belong
  to someone else's client, and copying them is both generic and a legal risk.
- Say explicitly what you took and what you deliberately did not:
  > Taking the full-bleed hero and the tight two-column proof block. Not taking the
  > palette or the serif — those are theirs, and the sand/green from your logo is
  > stronger for a landscaping company.
- One reference per project. Frankenstein-ing four references produces incoherence,
  not originality.

Good sources when the user has none: `awwwards.com`, `dribbble.com`,
`mobbin.com` (app UI), `land-book.com`, `siteinspire.com`, `godly.website`,
`typewolf.com` (type pairings in the wild).

## Companion skills here

- `ui-ux-pro-max` — a searchable catalogue of UI styles, palettes and font pairings
  with a reasoning engine that matches a style to a business type. Use it to widen
  the option space, then apply the swap test to what it returns. It proposes; you
  still decide.
- `frontend-design` — the same anti-default discipline as this file, from Anthropic.
  If it is installed it will fire alongside this phase. They agree; do not fight them.
- `design-taste-frontend` (installed as the name of the taste-skill) — strongest on
  landing pages, portfolios, company sites and redesigns; builds to a stated bar with
  its own browser-based finish gate. Its own docs scope it out of dashboards, data
  tables and multi-step product UI, so do not point it at those.

## The gate

Present the three with `AskUserQuestion`. Your recommendation first, labelled
`(Recommended)`, with the reason in its description. Include the "Risk" line — a
client who picks a bold direction having been told the risk will defend it later; one
who was not told will blame you.

Record the chosen direction verbatim at the top of `DESIGN.md` in phase 3. It is the
thing you check every later decision against.
