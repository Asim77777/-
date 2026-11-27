# Phase 4 — Content

Words appear in an interface for one reason: to make it easier to understand and
use. They are content, not decoration. Bring the same restraint to copy that you
bring to spacing.

**Write the real words before you lay anything out.** Placeholder text is the single
most expensive shortcut in this whole workflow: you size a column for a three-word
heading, the real heading is nine words, and the layout you spent an hour on is
wrong. Lorem ipsum also hides the fact that nobody has decided what the page says.

## The order

1. What does this page need to say, in plain sentences, to get the one action from
   phase 1?
2. How is each thing best said?
3. *Then* where does it sit?

## Voice rules

- **Active voice, plain verbs.** "Save changes", not "Submit". "Book a walkthrough",
  not "Get started".
- **A button says what happens when it is used.** "Send message" tells the user what
  the click does. "Submit" tells them nothing.
- **One name per action, everywhere.** The button says "Publish", the toast says
  "Published", the menu item says "Publish". An interface's vocabulary is the
  signposting people learn the product by; synonyms break it.
- **Name things as the user understands them.** A user manages notifications, not
  webhook configuration. Describe what a thing is or does; do not sell it.
- **Sentence case.** Title Case Everywhere reads as a template. ALL CAPS as a style
  for labels is on the forbidden list.
- **Specific beats clever.** "Free quote within one business day" beats "Lightning-fast
  service". Cleverness that costs clarity is a bug.
- **Cut filler.** "In order to" → "to". "We are able to" → "we can". Adjective stacks
  with no claim inside them ("powerful, seamless, innovative") can all be deleted
  without losing meaning — which is the proof they said nothing.

### Banned openers

"Elevate your…", "Unlock the power of…", "Seamlessly…", "Transform your…",
"…in seconds", "Welcome to our website", "We are passionate about…". These are the
copy equivalent of a purple gradient.

## Facts and claims

**Never invent a fact about a real business.** Not years in business, client counts,
response times, certifications, licence numbers, prices, guarantees, awards or
service areas. Not testimonials, not names, not star ratings.

A client is legally and reputationally accountable for every claim on their site.
An invented "Serving Austin since 2008" is a liability you created.

Each unknown fact gets a visible marker in the draft:

```
[NEEDS: year founded]
[NEEDS: real testimonial — name + what they actually said]
[NEEDS: service area, as a list of neighbourhoods]
```

Collect them all into one list at the gate, and carry it to phase 8.

Claims you may write without being told: descriptions of what the service *is*,
general explanations of a process, and anything the user has stated in the brief.

## Section patterns

Each pattern below gives what the section is for, the shape of the copy, and the way
it usually fails.

### Hero

- **Job:** in one glance, say what this is, for whom, and what to do.
- **Shape:** a headline that makes one claim · one supporting line of 10–20 words ·
  one primary action · optionally one piece of proof.
- **Fails when:** the headline is abstract ("Crafting experiences that inspire"), the
  supporting line repeats the headline, or there are two equally weighted buttons.
  Two primary actions means the user chooses neither.
- A headline naming the actual thing — "Garden design and maintenance in North Austin"
  — beats any amount of aspiration.

### Services / features

- **Job:** let someone find the one that is theirs.
- **Shape:** a plain name per item, one sentence on what it includes, and the outcome.
- **Fails when:** every item is the same length and shape (the card kit), names are
  invented product-speak, or the list is ordered by what the business likes rather
  than by what people ask for most.
- Unequal content deserves unequal space. Three equal columns for three items of
  different importance is a layout avoiding a decision.

### Proof

- **Job:** make the claim believable.
- **Shape:** a real quote, a real name, a real role or location. A number with a
  source. A before/after with a date.
- **Fails when:** fabricated. A site with no testimonials is credible; a site with
  three suspiciously similar five-star quotes is not. If there is no proof, say so
  and design a section that works without it — a clear process, a guarantee the
  owner will actually honour, a photo of the real team.

### Process / how it works

- **Job:** remove the fear of the first step.
- **Shape:** 3–5 steps, each a verb phrase, each with what the *user* does and what
  happens next. Include how long it takes.
- **Fails when:** the steps are about the company's internal workflow, or there are
  seven of them. This is also the one place `01 / 02 / 03` numbering is legitimate —
  it is genuinely a sequence.

### FAQ

- **Job:** answer the objection that stops the action.
- **Shape:** the question in the user's words, including the blunt ones ("How much
  does it cost?"). A direct answer in the first sentence.
- **Fails when:** the questions are marketing in disguise ("Why choose us?") or the
  answer takes three sentences to arrive.

### Contact / CTA

- **Job:** make the action trivially easy.
- **Shape:** the action repeated once more, the minimum number of fields, and what
  happens after they submit ("We reply within one business day").
- **Fails when:** the form asks for things the business does not need, the phone
  number is not a `tel:` link, or there is no statement of what happens next.
- Every field you remove increases completions. Ask for a name, a way to reply, and
  one line of context. That is usually it.

### Empty, loading and error states

For anything app-like, these are copy, and they are usually written last and badly.

- **Empty** is an invitation: say what goes here and give the button that creates the
  first one. "No projects yet" with no action is a dead end.
- **Error** says what happened and how to fix it, in the interface's voice. It does
  not apologise, does not blame the user, and is never vague. "Could not save — your
  connection dropped. Try again." not "An error occurred."
- **Loading**: if it can take more than a second, say what is happening. Skeletons
  should match the shape of what arrives, or the page jumps.

## Length discipline

Write to a budget, then design to it. Realistic working limits:

| Element | Budget |
|---|---|
| Hero headline | 4–9 words |
| Hero sub | 10–20 words |
| Section heading | 2–7 words |
| Card / item title | 1–4 words |
| Card body | 12–30 words |
| Button | 1–3 words |
| Body paragraph | 2–4 sentences, ≤80 chars per line |

Then test the extremes in phase 7 with `break-ui`. A name field that looks right with
"Dan" and breaks with a 40-character name is unfinished.

## Hebrew and other RTL copy

Hebrew runs roughly 20–30% shorter than the same English text, so a layout tuned to
English copy will have loose, airy Hebrew and a layout tuned to Hebrew will have
English that overflows. Write the copy in the language the site ships in, and if it
is bilingual, check both at the same breakpoints. See `10-rtl-hebrew.md`.

## The gate

Show the complete copy as a plain document — every heading, every line, every button
label, in order. No layout, no colour. It is far easier to fix wording in a list than
inside a rendered page, and the user will actually read it.

End with the `[NEEDS: …]` list and ask for those specific items.

- [ ] Every string on the page is written. No lorem, no "Your text here".
- [ ] Zero invented facts about the business.
- [ ] One primary action, named the same way everywhere.
- [ ] Empty / error / loading copy exists if the thing has states.
- [ ] The `[NEEDS: …]` list is collected and shown.
- [ ] The user has approved the words.
