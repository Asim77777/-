# Phase 1 — Brief

A brief is not a feature list. It is the answer to "what has to be true for this to
have been worth building". Without it you are decorating.

If `superpowers` is installed, its `brainstorming` skill fires before any build.
Let it run this phase and do not re-ask what it already drew out — then write the
result into `BRIEF.md` in the shape below and go to phase 2.

## The gate

Write `BRIEF.md`, show it, and get an explicit "yes" before phase 2. Not "looks
good so far" while you are already coding — a real stop.

## What to ask

Ask in **one** `AskUserQuestion` call of up to four questions, then a second call
only if the first answers opened something genuinely new. Do not interview the user
across eight messages.

Skip any question phase 0 already answered. Skip anything you can decide yourself
without risk. Ask only what the user alone knows.

### Tier 1 — always, unless phase 0 found it

1. **What is this, concretely?** Not "a website" — "a one-page site for a
   two-person landscaping company in Austin that books consultations". If the user
   has not said, propose one concrete reading and ask them to confirm. Never guess
   silently.
2. **Who is the one person it is for?** One audience, specific. "Everyone" and
   "businesses" are not audiences. Age, situation, what they are worried about, what
   device they are on. Two audiences means two different designs; make the user pick
   the primary one.
3. **What is the one action?** Call, book, buy, sign up, apply, download, read,
   contact. Everything on the page either serves that action or is in its way.
   A page with four equally weighted goals converts on none of them.
4. **What do you already hate?** The most valuable answer in the whole brief. Ask
   for a link or a screenshot of something they rejected and why. This is what keeps
   you out of the defaults.

### Tier 2 — ask when relevant

5. **Facts a human is accountable for.** Years in business, number of clients,
   certifications, licence numbers, awards, prices, guarantees, opening hours,
   service area. **Never invent any of these.** Every one not supplied becomes
   `[NEEDS: …]` and appears in the handoff list.
6. **Proof.** Real testimonials with real names, real before/after photos, real
   client logos — or none. A site with no proof is better than a site with invented
   proof, and inventing it exposes the client to a complaint.
7. **Sections.** Propose a section list from the one action and let the user add and
   remove. Do not ask them to design the page; ask them to react to your proposal.
8. **Constraints.** Deadline, budget, existing hosting, who maintains it, languages,
   does it have to match an existing printed identity, any regulator or platform rules.
9. **Success.** How will they know in a month that it worked? Calls per week, form
   fills, a specific page getting read. This sharpens the one action.

### Never ask

- Anything in `package.json`, the repo, or the assets folder.
- "What colours do you like?" — read them off the logo, then propose directions in
  phase 2. Asking an untrained person to pick colours produces the defaults.
- "Should it be responsive / accessible / fast?" Those are not options.
- "Which framework?" unless hosting makes it a real constraint. You decide in phase 5.
- Anything whose answer would not change what you build.

## Writing the brief

Use `assets/BRIEF-template.md`. Keep it one screen. A brief nobody reads is
decoration too.

Mark every unknown as `[NEEDS: thing]` on its own line. At the end, collect them
into a single list. That list is the user's homework and it goes into the handoff in
phase 8 — do not let it get lost mid-build.

## Scoping honestly

Before the gate, say in one line what you are **not** building, and what the
realistic limit of the chosen scope is. For example:

> This is a one-page site. If you want a blog with its own pages later, that is a
> move to a multi-page build — not a bolt-on. Worth deciding now.

Letting someone discover the ceiling after launch is the failure the videos all walk
into: a blog link in the nav that goes nowhere.

## Gate checklist

- [ ] The product, the audience and the one action are each one specific sentence.
- [ ] At least one thing the user has rejected is recorded, with the reason.
- [ ] Every factual claim is either sourced from the user or marked `[NEEDS: …]`.
- [ ] The section list is agreed.
- [ ] Out-of-scope is stated.
- [ ] The user has said yes.
