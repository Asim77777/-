# Phase 0 — Intake

Read the ground before you ask a single question. Anything you find here is a
question you have earned the right not to ask. Asking the user what is already in
their repo is the fastest way to look like you are not paying attention.

Intake is cheap and silent. Do all of it, then say in one or two lines what you
found, then move to phase 1.

## 1. Files that override you

Read these if they exist, in this order. Later files lose to earlier ones only
where they contradict; otherwise everything applies.

| File | What it means |
|---|---|
| `CLAUDE.md`, `AGENTS.md` | Project instructions. These outrank this skill. |
| `DESIGN.md` | A design system already exists. **Do not invent a new one.** Skip phase 2, go to phase 3 and read it. |
| `PRODUCT.md` | Audience, jobs and constraints already captured (impeccable writes this). Phase 1 becomes a confirmation, not an interview. |
| `BRIEF.md` | A brief from an earlier session. Confirm it is still current. |
| `.impeccable/`, `DESIGN/examples/` | Prior critiques and approved outputs. Read the examples — they are what "good" means here. |
| `README.md` | Often the only place the real purpose is written down. |

## 2. Assets — look at them, do not just list them

```
ls -R media assets public static src/assets img images 2>/dev/null
```

Then **open the files**. A logo is where the palette comes from; a photo set tells
you whether the site is photographic or typographic; the absence of photos is a
design constraint, not a detail.

- Read the logo with the Read tool. Name its colours as hex in your notes. Note
  whether it is horizontal or stacked, and whether it has a dark-background variant.
  If it does not, that is a `[NEEDS: …]`.
- Note photo quality and aspect ratios. Six landscape photos and no portraits rules
  out some layouts before you draw them.
- Note what is missing. A services section needs one image per service; count them.
- Check for fonts in the repo (`.woff2`, `.ttf`) — a licensed brand font changes
  phase 3 entirely.

## 3. Stack — from the files, never from memory

```
cat package.json 2>/dev/null
ls next.config.* astro.config.* vite.config.* tailwind.config.* svelte.config.* 2>/dev/null
```

Read the **installed versions**, then follow those versions' conventions. Tailwind
v3 and v4 configure differently; React 18 and 19 differ; shadcn generations differ.
Writing v3 syntax into a v4 project is the single most common wasted hour.

If there is no `package.json` and no config, this is a plain static project. That is
a legitimate stack, not a problem to fix.

## 4. What has already been tried

```
git log --oneline -20
git diff --stat HEAD~5 2>/dev/null
```

A history of repeated attempts at one section tells you where the user is unhappy.
Ask about that section in phase 1; do not rebuild it the way it already failed.

## 5. Language and direction

Grep the existing markup before assuming English and LTR:

```
grep -rhoE 'lang="[a-z-]+"|dir="(rtl|ltr|auto)"' --include='*.html' --include='*.tsx' --include='*.jsx' . 2>/dev/null | sort -u
```

Also look for Hebrew, Arabic, Persian or Urdu characters in content files. If any
RTL language is present or the user writes to you in one, treat RTL as a
requirement, not an option, and read `10-rtl-hebrew.md` at phase 3.

## 6. Hosting reality

Look for `netlify.toml`, `vercel.json`, `wrangler.toml`, `.github/workflows/`,
`CNAME`, or an FTP config. Where the site is already hosted constrains the stack
choice in phase 5. A client on shared cPanel hosting cannot run a Node server, and
discovering that after you build an app is an expensive mistake.

## Output of this phase

Two to four lines to the user, no more:

> Read the repo: Tailwind 4 + Astro 5, logo is deep green `#1B3A2F` and sand
> `#D9C9A8`, eight landscape photos and no team photo, content is Hebrew RTL,
> deployed on Netlify. No `DESIGN.md` yet.
>
> Three things I could not find: [NEEDS: team photo], [NEEDS: phone number],
> [NEEDS: dark-background logo variant].

Then go to phase 1 and ask only what is left.
