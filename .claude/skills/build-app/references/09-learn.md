# Phase 9 — Learn

Every correction the user made during the session is a rule you did not have. If it
is not written down, the next session makes the same mistake and the user corrects it
again. That repetition is the thing that makes working with an agent feel like
starting over.

Run this at the end of a session, and after any round of corrections.

## Collect

Go back through the session and list every instance of:

- A change the user asked for after you had produced something.
- A change the user made **themselves** — check `git diff` for edits that are not
  yours. These are the most valuable and the easiest to miss, because the user never
  said anything.
- Anything you proposed that was rejected.
- A choice you got right that the user explicitly praised. Record these too; "do more
  of this" is as useful as "never do that".
- A tool, command or path that did not work the way you expected.

## Classify, because the fix location differs

| What went wrong | Where the fix goes |
|---|---|
| You did the steps in the wrong order, or skipped a gate | `SKILL.md` — the process |
| You lacked knowledge about a technique, format or platform | the relevant `references/*.md` |
| A choice was wrong **for this project** | the project's `DESIGN.md` → Rules |
| A choice would be wrong on **every** project | `SKILL.md` → Forbidden defaults |
| A tool was used wrongly | `references/11-companions.md` |
| A fact about this client or business | `BRIEF.md` or `PRODUCT.md` |

Keep `SKILL.md` lean. It is loaded on every single invocation, so knowledge belongs
in a reference file and only *process* belongs in `SKILL.md`. A bloated SKILL.md
makes every future session more expensive and less focused.

## Write the rule with its reason

A rule without a reason gets followed in the wrong situation, or dropped the first
time it is inconvenient.

```markdown
## Rules

- Never a pure black background. — The brand's shadows are defined with low opacity
  and become invisible on #000, so the elevation system disappears. (2026-11-27)
- The team photo is always full width, never cropped into a circle. — There are five
  people in it and circular crops cut two of them out. (2026-11-27)
- Prices are written with a ₪ prefix and no decimals. — Owner's existing printed
  price list does it this way. (2026-11-27)
- Hebrew body copy gets 1.7 line-height, not 1.5. — Hebrew has no ascenders or
  descenders to create visual separation between lines. (2026-11-27)
```

Date them. A rule from eighteen months ago on a project that has since been
rebranded should be questioned, and the date is what prompts that.

## Save an approved output

When the user approves something, keep it:

```
DESIGN/examples/
  hero-approved-2026-11-27.html
  services-approved-2026-11-27.html
  NOTES.md        ← one line per example: why this one is good
```

Examples outperform rules. "Match the density and type treatment of
`DESIGN/examples/hero-approved-2026-11-27.html`" communicates more than ten
sentences of description. The next session reads the examples first.

## Companion skills

- **`learn-taste`** (installed) — made for exactly this. Run it at the end of a
  session; it collects the design corrections, including the ones the user made
  themselves, and turns each into a rule with its reason in `DESIGN.md`.
- **`task-observer`** (installed) — broader than design. Logs corrections, repeated
  workflows and judgement calls across a session with their evidence, and stages
  every proposed skill change for your approval instead of applying it silently.
  It wants to be invoked at the **start** of a session, so if it is installed and you
  are early in a session, start it then rather than reaching for it only here.
- **`/impeccable document`** — regenerates `DESIGN.md` from what the code now
  actually does. Useful after a session with many visual changes, when `DESIGN.md`
  has drifted from reality.

Use them where they fit; do the work by hand where they do not. The point is that
the correction survives the session, not which tool carried it.

## Propose, do not rewrite silently

Changing a skill or a design system is changing something the user owns and will rely
on later. Show the diff and get a yes:

> Three rules to add to `DESIGN.md` from this session:
> 1. No pure black background — shadows vanish.
> 2. Team photo full width, never circle-cropped — it cuts people out.
> 3. Hebrew body at 1.7 line-height.
>
> And one for the skill itself: I should screenshot in RTL as well as LTR by
> default when the project is Hebrew, instead of only when something looks wrong.
>
> Add these?

Never edit `SKILL.md` or `DESIGN.md` without showing what changed.

## Checklist

- [ ] `git diff` read for edits the user made themselves.
- [ ] Each correction classified and placed in the right file.
- [ ] Each rule has a reason and a date.
- [ ] At least one approved output saved under `DESIGN/examples/`.
- [ ] `SKILL.md` is no longer than it was, unless the change is genuinely process.
- [ ] Changes shown to the user and approved.
