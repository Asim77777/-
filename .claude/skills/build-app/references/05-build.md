# Phase 5 — Build

Direction chosen, tokens written, copy approved. Now the mechanical part — which is
where the quality is either kept or thrown away.

## Choosing the stack

Pick from the situation, not from habit. State the choice and its ceiling out loud
so nobody discovers the ceiling after launch.

| Situation | Build it as | Why | It breaks when |
|---|---|---|---|
| One landing page. No blog, no search, no login. | Single HTML file, CSS and JS inline or beside it | Hosts anywhere, no build step, the owner can open it and change a phone number | You add a second page — nav and `<head>` immediately duplicate and drift |
| 2–6 static pages | Multi-file static, one shared header/footer via a tiny include step or a 20-line build script | Still almost no tooling | You need a list of content that grows (blog, portfolio index) |
| Content site, blog, many pages, i18n | **Astro** + Tailwind | Ships near-zero JS, content collections, islands for the interactive bits, excellent Lighthouse by default | Heavily stateful app UI |
| App, dashboard, auth, payments, user data | **Next.js** + React + Tailwind + shadcn | Routing, server actions, a real component library | A one-page brochure — you are shipping a framework to render six paragraphs |
| Mobile app prototype only, no backend | Static HTML screens on a canvas, or Next.js with mocked data | A prototype's job is to be judged, not to work | Someone mistakes it for a product |

Also binding: **what the hosting can actually run.** Phase 0 checked this. A client on
shared cPanel hosting cannot run Next.js SSR. Astro and static both deploy there as
plain files; Next.js needs `output: 'export'` and loses half its features, or a
different host.

### Migration paths — say these when you choose

- Single file → multi-file: extract `<head>`, header and footer; keep the same CSS.
  Half an hour.
- Multi-file static → Astro: layouts and pages map almost one-to-one. An afternoon.
- Astro → Next.js: a real rewrite of routing and data. Do not promise it is cheap.
- Anything → "we need a CMS": decide this *before* building, not after. See phase 8.

**The trap the tutorials walk into:** build a single HTML file, put a "Blog" item in
the nav, and ship it pointing at nothing. If the content does not exist, the nav item
does not exist. Remove the link or build the page.

## How to build

### One section at a time, verified

Build a section, run `scripts/shots.mjs`, **look at the screenshots**, fix, move on.
Do not build eight sections and then look. Errors compound: a wrong spacing scale
applied eight times is eight edits.

```
node .claude/skills/build-app/scripts/shots.mjs http://localhost:4321
```

The script captures 390 / 768 / 1440 widths, plus RTL when the page is RTL. Reading
the images is the point — "the code is correct" is not evidence the page is right.

### Order of work

1. Document shell: `<head>`, meta, fonts, tokens, reset, skip link, landmarks.
2. Header and navigation, including the mobile state. Mobile nav built last is
   mobile nav built badly.
3. Hero.
4. Sections in page order.
5. Footer.
6. Interactive behaviour.
7. Motion — phase 6, last.

### Semantics, which are also accessibility and SEO

- One `<h1>` per page. Heading levels descend without skipping. A heading used
  because it is the right size, rather than the right level, is a bug — set the size
  with a class.
- `<button>` for actions, `<a href>` for navigation. A `<div onclick>` is invisible to
  keyboards and screen readers. There is never a reason for it.
- Landmarks: `<header>`, `<nav>`, `<main>`, `<footer>`. Exactly one `<main>`.
- A skip link as the first focusable element.
- Every input has a real `<label>`. A placeholder is not a label — it disappears
  exactly when the user needs it, and fails contrast in most designs.
- Lists are `<ul>`/`<ol>`. Tabular data is a `<table>` with `<th scope>`.

### CSS discipline

- Reference tokens. A literal hex, `px` font size, or shadow inside a component is a
  phase 3 failure. Grep your own output for `#[0-9a-f]{3,6}` before the gate.
- **Watch selector specificity on spacing.** `.section { padding: 6rem 0 }` and
  `.cta { padding: 4rem 0 }` on the same element is the classic silent cancel — the
  gap between two sections ends up as neither value. Keep section spacing owned by
  one layer, and prefer a single-direction convention (margin-block-end only, or a
  flow utility) over margins fighting from both sides.
- Use logical properties (`margin-inline`, `padding-block`, `inset-inline-start`) by
  default, not `left`/`right`. Costs nothing, and RTL works for free. See
  `10-rtl-hebrew.md`.
- `:focus-visible` styling on everything interactive. Never `outline: none` without a
  replacement that is clearly visible on every background it can land on.
- Container queries over media queries for components that appear in more than one
  column width.

## Images

The most common cause of a slow, jumpy page.

- Format: AVIF with WebP fallback; JPEG only as a last resort. PNG only for things
  that need transparency or sharp edges. SVG for logos and icons.
- **Always set `width` and `height`** (or `aspect-ratio`). Omitting them is the main
  source of layout shift, and CLS is a phase 7 blocker.
- `srcset` + `sizes` so a phone does not download a 2400px file.
- Below the fold: `loading="lazy"`. In the first viewport: **not** lazy, plus
  `fetchpriority="high"` on the LCP image.
- Real `alt` text that says what the image shows. `alt=""` for purely decorative
  images — that is correct, not lazy. `alt="image"` is worse than empty.
- Compress. A 4 MB hero photo is a failure regardless of how good it looks.
- Never hotlink someone else's image. If the user has no photos, that is
  `[NEEDS: photography]`; use a clearly-licensed placeholder and **list it in the
  handoff** so it cannot ship by accident.

## Video in a hero

Attractive and frequently a mistake. If you do it:

- `muted playsinline` (without `playsinline`, iOS takes over the screen), `loop`,
  `preload="metadata"`, and a `poster` that is the first frame so there is no flash.
- Keep it under a few seconds and a couple of MB. Encode for web, do not ship a
  phone recording.
- Provide a static-image fallback and honour `prefers-reduced-motion: reduce` by
  showing the poster instead. For some people motion is a vestibular trigger.
- **Scroll-scrubbed video** — the effect where scrolling moves the playhead — looks
  great on a desktop and is a genuine performance trap on mobile: seeking a
  compressed video per scroll event drops frames and heats the device. If the brief
  wants it: desktop and pointer-fine only, a frame-sequence or short low-bitrate
  encode rather than seeking a long file, and a plain image everywhere else.
- Never autoplay audio.

## Interactive behaviour

- Progressive enhancement where it is cheap: a form that posts, a nav that is a list
  of links, content that is in the HTML. JavaScript then improves it.
- Every interactive element has hover, focus-visible, active and disabled states.
  Disabled needs to look unavailable *and* explain why nearby.
- Forms: validate on blur, not on every keystroke; show the error next to the field;
  never clear what the user typed. See phase 8 for actually delivering the submission.
- Respect `prefers-reduced-motion` from the start.

## Secrets

- Nothing secret in client code. Anything in the browser bundle is public, including
  `NEXT_PUBLIC_*`, and including a key you "only" use from the frontend.
- API keys, SMTP passwords and private endpoints live in the host's environment
  variables and are read server-side.
- `.env*` in `.gitignore` before the first commit. A key pushed to GitHub is a key
  that must be rotated, not deleted.
- A static site that needs a secret needs a form service or a serverless function,
  not a brave decision.

## Gate for each section

- [ ] Screenshots at 390 / 768 / 1440 looked at, not just taken.
- [ ] No horizontal scroll at 320px.
- [ ] Keyboard reaches everything in a sensible order, with visible focus.
- [ ] No literal colours or font sizes in the component.
- [ ] Real copy from phase 4, no placeholder.
- [ ] Images sized, compressed, with real `alt`.
