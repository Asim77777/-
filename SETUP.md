# Setting up `build-app` on your own machine

The skill itself lives in this repo at `.claude/skills/build-app/`, so it is active
for any Claude Code session opened on this repository. The companion skills are
separate installs — this file is the verified command list.

Every command below was run in this project and confirmed working, except where
noted.

## 1. The skill itself

**In this repo** — nothing to do. It is already at `.claude/skills/build-app/` and
Claude Code picks it up automatically.

**Everywhere else** — copy it into your user-level skills folder so it is available
in every project:

```bash
# from a clone of this repo
mkdir -p ~/.claude/skills
cp -r .claude/skills/build-app ~/.claude/skills/
```

Or straight from GitHub:

```bash
npx -y skills add Asim77777/- --skill build-app -a claude-code -g -y
```

Restart Claude Code afterwards. Check it loaded with `/skill` — `build-app` should
be in the list.

## 2. Companion skills

Run `bash install.sh` for all of them at once, or pick individually.

### The four design skills

```bash
# frontend-design — Anthropic's aesthetic-direction skill
npx -y skills add anthropics/skills --skill frontend-design -a claude-code -g -y

# ui-ux-pro-max — 79 styles, 192 palettes, 74 font pairings, UX guidelines
npx -y ui-ux-pro-max-cli@latest init --ai claude --global
#   installs ui-ux-pro-max plus design-system, ui-styling, brand, slides,
#   banner-design and design. Needs Python 3 for its search script.
#   Plugin route inside Claude Code instead:
#     /plugin marketplace add nextlevelbuilder/ui-ux-pro-max-skill
#     /plugin install ui-ux-pro-max@ui-ux-pro-max-skill

# emilkowalski/skills — motion, taste, gestures, mobile-native, break-ui,
#   learn-taste, review-animations and about a dozen more
DO_NOT_TRACK=1 npx -y skills@latest add emilkowalski/skills -a claude-code -g -y

# impeccable — 24 named design commands + a deterministic slop detector
npx -y impeccable@latest install --providers=claude --scope=global
#   then, inside Claude Code, once per project:
#     /impeccable init
#   Accept the design hook when offered — it scans every UI file you edit.
```

> **impeccable, if the installer fails.** Its installer downloads a bundle from
> `impeccable.style`, which some corporate and cloud networks block. It failed that
> way in this container. The manual route works and was used here:
>
> ```bash
> git clone --depth 1 https://github.com/pbakaus/impeccable /tmp/impeccable
> cp -r /tmp/impeccable/.claude/skills/impeccable ~/.claude/skills/
> ```
>
> A manual copy skips the design hook and the subagents. The skill, its 46
> playbooks and the detector all still work — the detector's engine binary
> downloads once into `~/.impeccable/bin/` on first use. Verified: it caught 9
> anti-patterns on a deliberately bad test page.
>
> Plugin route, if you prefer: `/plugin marketplace add pbakaus/impeccable`, then
> `/plugin` and install Impeccable.

### taste-skill

```bash
npx -y skills add Leonxlnx/taste-skill -a claude-code -g -y
```

Installs under the name **`design-taste-frontend`**, not `taste-skill`. Scoped to
landing pages, company sites, portfolios and redesigns — its own docs rule out
dashboards and data tables.

### Workflow skills

```bash
# find-skills — searches the open skills registry when you need something new
npx -y skills add vercel-labs/skills --skill find-skills -a claude-code -g -y

# task-observer — turns session corrections into staged skill updates
npx -y skills add rebelytics/one-skill-to-rule-them-all --skill task-observer -a claude-code -g -y

# superpowers — brainstorm -> plan -> TDD -> review gates
claude plugin marketplace add obra/superpowers-marketplace
claude plugin install superpowers@superpowers-marketplace
```

> `superpowers@claude-plugins-official` is the route the project's README gives,
> but it did not resolve from the built-in directory here — adding
> `obra/superpowers-marketplace` first is what worked. Inside Claude Code the
> equivalents are `/plugin marketplace add obra/superpowers-marketplace` then
> `/plugin install superpowers@superpowers-marketplace`.

> **superpowers overlaps phase 1 of `build-app`.** It fires `brainstorming`
> automatically before any build. `build-app` is written to hand it the brief rather
> than interview you twice — see `references/11-companions.md`. Install it if you
> want its engineering discipline (worktrees, written plans, TDD, review between
> tasks) on app-sized work; skip it for one-page static sites, where the TDD loop is
> overhead.

### claude-mem — on a real machine only

```bash
npx claude-mem install
```

Not installed here: it needs a local runtime and a browser setup step, so it cannot
survive an ephemeral cloud container. Where it is unavailable, `DESIGN.md`,
`BRIEF.md` and `DESIGN/examples/` are the memory — which is most of why the skill
has a phase 9.

## 3. The scripts

`build-app` ships two scripts. Both were tested in this repo.

```bash
# screenshots at 320/390/768/1440, plus a direction-flipped set, plus the
# mechanical DOM checks (overflow, semantics, dead links, placeholder copy)
node .claude/skills/build-app/scripts/shots.mjs http://localhost:3000 --both

# everything available in one pass: shots + impeccable (source and rendered)
# + lighthouse + greps for secrets, physical CSS and hard-coded values
bash .claude/skills/build-app/scripts/audit.sh http://localhost:3000 src/
```

**`shots.mjs` needs Playwright.** It resolves a global or `NODE_PATH` install as well
as a local `node_modules`, so it usually just works. If not:

```bash
npm i -D playwright && npx playwright install chromium
```

**Pass `audit.sh` a real http URL, not a file path.** impeccable's contrast and
text-size rules and all of Lighthouse only run against a rendered page. On a file
path they are silently skipped — which is the single easiest way to under-use the
tool. Verified against a live server: the http run found 9 anti-patterns including
three contrast failures that the file run did not see at all.

Exit codes: `0` clean, `2` findings, `1` something could not be scanned.

## 4. Quick check that it all landed

```bash
ls ~/.claude/skills            # expect frontend-design, ui-ux-pro-max, impeccable,
                               # design-taste-frontend, animate, gestures,
                               # learn-taste, break-ui, find-skills, task-observer…
node -e "require.resolve('playwright')"
~/.claude/skills/impeccable/scripts/impeccable detect .
```

Inside Claude Code, `/skill` lists everything that is actually loaded. A skill on
disk that is not in that list usually needs a restart.

## 5. Cloud sessions (claude.ai/code)

A cloud container is wiped when the session ends, so anything installed into
`~/.claude/skills` there is gone next time. Installing by hand each session is not
the answer — the environment's **setup script** is.

The setup script runs as root each time a container is built fresh, after the
repositories are cloned and before Claude starts, for **every** session on that
environment. Putting these installs there makes the skills global and durable across
all projects.

The script this repo was set up with is in `.claude/env-setup.sh`. It:

- installs `build-app` from the repo checkout when present, otherwise clones this
  public repo — so it works in sessions on other repositories too
- installs frontend-design, emilkowalski's set, taste-skill, find-skills,
  task-observer and ui-ux-pro-max with the `npx` commands from section 2
- installs impeccable by the manual clone, because its own installer's host is
  blocked on this network
- installs superpowers through `obra/superpowers-marketplace`
- skips any step whose skill is already there, and always exits 0 so a failed
  download can never stop a session from starting

Measured in this container: **23 seconds** for a completely clean install, 8
milliseconds when everything is already present.

Two ways to use it:

**On the environment** — paste it into the environment's setup script in settings,
or ask Claude in a cloud session to add it there. Then every new session starts with
the skills already installed and you never think about it again.

**By hand, per session** — one command, 23 seconds. In a session that has this repo:

```bash
bash .claude/env-setup.sh
```

In a session on any other repository, fetch it first and read it before running it:

```bash
curl -fsSL -o /tmp/env-setup.sh \
  https://raw.githubusercontent.com/Asim77777/-/ccr-f8be175f-wzuviw/.claude/env-setup.sh
bash /tmp/env-setup.sh
```

Either way, restart or reload Claude Code afterwards so it picks the new skills up.

## 6. Using it

Just describe what you want built — `build-app` triggers on its own:

> בנה לי אתר נחיתה לעסק שלי
>
> build me a landing page for a bakery in Jerusalem
>
> why does this page look AI-made?

It will stop and ask before it writes code. That stop is the point of the whole
thing; the videos this skill was distilled from all skip it, and that is why their
output looks generated.
