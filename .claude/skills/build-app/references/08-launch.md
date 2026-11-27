# Phase 8 — Launch

This is the phase every tutorial skips, and it is where an impressive-looking page
turns out not to be a working business asset. A beautiful site whose contact form
posts nowhere has negative value: the owner thinks enquiries are coming and they are
not.

Work through all six parts. None of them is optional for a real site.

## 1. Forms that actually deliver

A static site has no server. A `<form>` with no `action` does nothing. Pick a route
and **verify it by submitting a real message and seeing it arrive.**

| Route | Use when | Watch out for |
|---|---|---|
| **Netlify Forms** | Already hosting on Netlify | Add `data-netlify="true"`; free tier caps submissions per month |
| **Cloudflare Pages + a Worker** | Already on Cloudflare | You write the handler; most control |
| **Formspree / Basin / Web3Forms** | Any host, including classic shared hosting | Free tiers are small and branded; the endpoint is public, so rate-limit |
| **Resend / Postmark + a serverless function** | You want the email to come from the client's domain | Needs SPF/DKIM on the domain or it lands in spam |
| **Supabase / Firebase** | Submissions must be stored and reviewed, not just emailed | Now you own data protection obligations |
| **`mailto:`** | Never for a primary contact path | Opens an empty mail client, fails on most phones, loses the message |

Then:

- **Spam.** A public endpoint will be found. Use a honeypot field plus a timestamp
  check as the baseline; add Turnstile or hCaptcha if it gets abused. Do not use a
  maths puzzle — it blocks real users too.
- **Where does it go?** Confirm the destination address with the owner and send a
  test. An address nobody reads is the same as no form.
- **Autoresponder.** "We got your message, we reply within one business day" prevents
  the duplicate enquiry and the phone call.
- **States.** Loading while it posts, success replacing the form, error that keeps
  everything the user typed. Never a page reload that loses the message.
- **Data protection.** If the form stores personal data, that is what triggers the
  privacy policy below.

## 2. SEO and metadata

Not advanced SEO — the baseline without which the site is invisible.

- `<title>` unique per page, 50–60 characters, the specific thing first.
- `<meta name="description">`, 140–160 characters, written as a reason to click.
- `<link rel="canonical">` on every page.
- Open Graph + Twitter card: `og:title`, `og:description`, `og:image`
  (1200×630), `og:url`, `og:type`, `twitter:card=summary_large_image`. Without an
  `og:image` every WhatsApp and Facebook share of the site is a grey box — and in
  Israel that is most of the traffic.
- Favicon set: `favicon.ico`, a 180×180 `apple-touch-icon`, an SVG icon, and a
  `site.webmanifest` with 192 and 512 PNGs.
- `sitemap.xml` and `robots.txt`. Point the sitemap at the canonical URLs only.
- **Structured data.** For a local business, `schema.org/LocalBusiness` with name,
  address, phone, `openingHoursSpecification`, `geo` and `areaServed` is what gets
  the business into map and panel results. For a company, `Organization`. For
  articles, `Article`. Validate it; malformed JSON-LD is ignored silently.
- One `<h1>` per page containing the real subject.
- `lang` and `dir` correct — see `10-rtl-hebrew.md`, and add `hreflang` for a
  multilingual site.
- Do not block indexing by accident: check for a stray `noindex` from a staging build.

## 3. Analytics and consent

- Decide whether analytics is wanted at all. If yes, prefer a lightweight,
  cookie-free option (Plausible, Fathom, Cloudflare Web Analytics, Umami) —
  no consent banner needed, no performance cost, and far less legal surface than GA4.
- If GA4 or Meta Pixel is required, then **consent before loading**, not after, for
  EU visitors — and the banner must have a real "reject" that works.
- Track the one action from phase 1 as a conversion. A form submit that is not
  measured means nobody can tell whether the site works.
- Never pass personal data into an analytics event.

## 4. Legal and accessibility statements

- **Privacy policy** — required as soon as the site collects anything, including a
  contact form or analytics. Say what is collected, why, where it goes, how long it
  is kept, and how to ask for deletion. Generate a draft, and tell the owner plainly
  that a template is a starting point and not legal advice.
- **Accessibility statement** — in Israel, public-facing business websites fall under
  the accessibility regulations (תקנות נגישות השירות), and a statement plus a named
  contact for accessibility issues is part of compliance. Say what standard was
  targeted (WCAG 2.1 AA), what is known not to conform, and who to contact. Flag to
  the owner that compliance is their legal obligation and that they should confirm
  the current requirements — do not state a legal conclusion yourself.
- **Terms** — only if there is a transaction, an account or user-generated content.
- **Cookie banner** — only if there are actually non-essential cookies. A banner on a
  site that sets no cookies is noise that costs conversions.
- Copyright year in the footer generated, not hard-coded, or it will say 2026 forever.

## 5. Domain, hosting, deploy

**Domain** — register it in the **owner's** account, not yours. Set a renewal
reminder; an expired domain is the most avoidable way to lose a business's web
presence. Turn on auto-renew and WHOIS privacy.

**DNS** — point apex and `www` at the host, redirect one to the other consistently
(pick either, but be consistent), verify HTTPS with a valid certificate, and add
HSTS once you are confident. Propagation can take hours; do not promise minutes.

**Deploy** — pick the route that matches the stack and the owner's abilities:

| Route | Good for | Note |
|---|---|---|
| Netlify / Vercel / Cloudflare Pages | Anything static or Astro; Next.js on Vercel | Git push deploys; previews per branch; free tiers are generous |
| GitHub Pages | Static, public repo | No server functions, so no forms without a third party |
| Classic shared hosting (Hostinger, cPanel, etc.) | Owner already pays for it; wants cPanel email | Static files only; upload by zip or FTP |

**The zip trap on classic hosting.** When uploading a zip to a host's file manager or
migration tool, compress the **contents** of the project folder — `index.html` must
be at the top level of the archive. Compressing the folder itself produces
`mysite/index.html` inside the zip, the site ends up one directory deep, and the
domain shows an empty directory listing. This is the most common upload failure.

Prefer a git-connected deploy where possible: a manual zip upload means the next
content change requires you again, which breaks part 6.

## 6. Verify live, then hand over

### Verify on the real thing

Open the live URL **on a phone, on mobile data**, not localhost over wifi. Then:

- [ ] Submit the contact form and confirm the message arrives.
- [ ] Tap the phone number and confirm it dials; tap the email and confirm it opens.
- [ ] Click every nav item and every footer link.
- [ ] Share the URL in WhatsApp and look at the preview card.
- [ ] Check HTTPS, and that `www` and apex both resolve.
- [ ] Re-run Lighthouse against the live URL — production differs from local.
- [ ] Load it once with a cold cache.
- [ ] Hard-refresh after deploying a change and confirm you see the new version;
      caching surprises are routine.

### The handoff document

Write it into the repo as `HANDOFF.md`. Without it you are the single point of
failure for a business's website.

```markdown
# Handoff — <site>

Live:        https://…
Repo:        …
Host:        … (account owner: …)
Domain:      … registrar, renews <date>, auto-renew ON
Form goes to: …
Analytics:   … (login: owner's account)

## Changing content
<the exact steps — which file or which CMS screen, and how it goes live>

## What still needs you
- [NEEDS: real team photo] — currently a licensed stand-in, see CREDITS.md
- [NEEDS: year founded] — the About text avoids the claim for now

## Yearly cost
Domain …, hosting …, form service …, fonts …

## Known limits
<e.g. one-page build; adding a blog is a multi-page rebuild>
```

### How the owner edits content — decide this, do not leave it

| Owner's situation | Answer |
|---|---|
| Comfortable with a text editor, rare changes | Edit the HTML; show them exactly which lines |
| Non-technical, occasional changes | Content in a separate JSON/Markdown file with a short "how to edit" section, or a git-based CMS (Decap, Sveltia, TinaCMS) |
| Frequent changes, multiple editors, a blog | A real CMS decided **in phase 5**, not bolted on now |
| Will always ask you | Say so out loud, and agree what that costs |

### Credits and licences

If any stand-in photo, icon set or font is in the build, record the source and
licence in a `CREDITS.md` at the **project** root (not in this skill's folder), and
list every stand-in in the handoff's "still needs you" so it cannot ship permanently
by accident.

## Gate

- [ ] Form tested end to end on the live site.
- [ ] Metadata, OG image, favicons, sitemap, robots, structured data in place.
- [ ] Privacy and accessibility statements present if applicable.
- [ ] Domain in the owner's name with auto-renew on.
- [ ] HTTPS valid, apex and www both resolve.
- [ ] Verified from a phone on mobile data.
- [ ] `HANDOFF.md` written, including the `[NEEDS: …]` list and the yearly cost.
- [ ] The content-editing path is decided and written down.
