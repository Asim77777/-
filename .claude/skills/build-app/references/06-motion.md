# Phase 6 — Motion

Motion comes last, after the page is correct without it. A page that needs animation
to feel good has a layout problem that animation will hide rather than fix.

Most AI-built pages fail here in the same way: motion applied as a coat of paint —
every section fading up on scroll, every card lifting on hover — which announces that
nothing in particular was worth drawing attention to.

If `emil-design-eng`, `animate`, `choreograph` or `gestures` are installed, use them.
They go deeper than this file. This file is the floor.

## The two kinds

**Motion that answers an action** — a menu opening, a panel expanding, a toggle
flipping, a toast arriving, something confirming. This is almost always welcome: it
shows what changed and where it came from. Build this.

**Motion that nobody asked for** — scroll reveals, entrance animations, loops,
parallax, auto-advancing carousels. Use sparingly and deliberately, and only to
direct attention. **One orchestrated moment** — a single page-load sequence, or one
reveal at the page's most important point — lands harder than effects scattered down
the page, and it does not read as generated.

## Easing

Getting the direction of the curve right is most of the work. The common mistake is
a single `ease` or `ease-in-out` on everything, or `ease-in` on an entrance.

| What is happening | Curve | Duration |
|---|---|---|
| Something enters / appears | `ease-out` — fast then settling | 150–250 ms |
| Something exits / disappears | `ease-in` — slow then away | 100–200 ms |
| Something moves or resizes in place | `cubic-bezier(.32,.72,0,1)` | 250–400 ms |
| Hover, focus, small colour change | `ease-out` | 100–150 ms |
| Following a finger or pointer | no curve — 1:1 with the input | — |
| Released after a drag | spring, carrying the release velocity | — |
| Large surface (sheet, full-screen) | `ease-out` or soft spring | 300–450 ms |

Why: an entrance that starts slowly feels unresponsive, because the user has already
acted and nothing is happening yet. An exit that starts fast feels like the element
was yanked. Enter fast and settle; leave gently and accelerate away.

Anything over ~500 ms on a frequent interaction becomes an obstacle. A user who opens
a menu forty times a day will come to resent 600 ms.

## Duration scales with distance and size

A 4px toggle and a full-screen sheet should not share a duration. Small and near =
fast. Large and far = slower. A single `transition: all .3s` across a page is a tell.

Never `transition: all`. Name the properties — it is both clearer and faster.

## What is cheap to animate, and what is not

Animate only these, and the browser can do it on the compositor without recalculating
layout:

- `transform` (`translate`, `scale`, `rotate`)
- `opacity`
- `filter` (with care)

Avoid animating: `width`, `height`, `top`, `left`, `margin`, `padding`,
`box-shadow`, `background-position`. Each forces layout or paint on every frame.

- To move something: `transform: translate()`, not `top`/`left`.
- To resize something: `transform: scale()`, or animate `grid-template-rows` /
  `height` only with modern interpolation and only on something small and infrequent.
- For a shadow that appears on hover: animate the `opacity` of a pseudo-element that
  holds the shadow.
- `will-change` only immediately before the animation and removed after. Left on
  permanently it holds a GPU layer for nothing and can make things slower.

## `prefers-reduced-motion` is not optional

For some people motion is a vestibular trigger that causes real nausea. This is an
accessibility requirement, and in phase 7 it is a P0.

```css
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: .01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: .01ms !important;
    scroll-behavior: auto !important;
  }
}
```

That blanket rule is a safety net, not the design. Better: keep the *state change*
and remove the *travel*. A menu should still appear — it just appears rather than
slides. A cross-fade is usually fine where a slide is not.

Also honour it for autoplaying video, looping background effects, parallax and
scroll-scrubbing. Those get a static state.

## Things that should not move

- **Body text while it is being read.** Text that fades in as you scroll means the
  reader waits for the page.
- **Functional numbers.** A price or a balance that counts up is unreadable at the
  moment it matters.
- **Anything triggered by a keyboard shortcut.** The user is in a hurry by definition.
- **High-frequency surfaces.** The animation you see a hundred times a day should be
  nearly instant or absent.
- **Layout on load.** Content arriving by animation is content that is not there yet,
  and it costs CLS.
- **More than one thing at a time**, unless they are choreographed to read as one
  movement.

## Choreography, when several things move

- Decide what leads and what follows. Simultaneous equal motion reads as a glitch.
- Stagger by 30–60 ms between siblings; more than ~5 staggered items and the last one
  is annoyingly late. Cap the stagger, do not scale it with the list.
- Total sequence under ~600 ms.
- Things that belong together move together; things that are separate do not move at
  the same time.

## Interruptibility

Every animation must survive being interrupted. A user who closes a menu mid-open
should see it close from where it is, not jump to fully open and then close. In CSS
this mostly comes free with `transition`; with keyframes and JS it does not — check it
by clicking fast.

## Hover is desktop-only

`:hover` on a touch device sticks after a tap, leaving an element visibly stuck.
Guard it:

```css
@media (hover: hover) and (pointer: fine) {
  .card:hover { ... }
}
```

See `mobile-native` (installed) for the rest of the touch quirks: tap highlight,
long-press selection, `100vh`, input zoom, safe areas.

## Review

- `review-animations` (installed) — strict review against motion rules.
- `find-animation-opportunities` — where motion would genuinely help.
- `remove-animations` — when the page already has too much.
- `animation-performance` — when something drops frames.

## Gate

- [ ] Every animation has a reason you can state in one sentence.
- [ ] Entrances `ease-out`, exits `ease-in`, no `ease-in` on an entrance.
- [ ] Only `transform` / `opacity` / `filter` animated.
- [ ] No `transition: all`.
- [ ] `prefers-reduced-motion` honoured, and the page still makes sense under it.
- [ ] Hover effects guarded for touch.
- [ ] Animations survive being interrupted.
- [ ] At most one non-user-triggered moment per page.
