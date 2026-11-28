# Setting up the design skills on your own machine

The companion skills are separate installs — this file is the verified command list.

Every command below was run in this project and confirmed working, except where
noted.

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

### claude-mem — on a real machine only

```bash
npx claude-mem install
```

Not installed here: it needs a local runtime and a browser setup step, so it cannot
survive an ephemeral cloud container. Where it is unavailable, `DESIGN.md`,
`BRIEF.md` and `DESIGN/examples/` are the memory.

## 3. Quick check that it all landed

```bash
ls ~/.claude/skills            # expect frontend-design, ui-ux-pro-max, impeccable,
                               # design-taste-frontend, animate, gestures,
                               # learn-taste, break-ui, find-skills, task-observer…
node -e "require.resolve('playwright')"
~/.claude/skills/impeccable/scripts/impeccable detect .
```

Inside Claude Code, `/skill` lists everything that is actually loaded. A skill on
disk that is not in that list usually needs a restart.

## 4. Cloud sessions (claude.ai/code)

A cloud container is wiped when the session ends, so anything installed into
`~/.claude/skills` there is gone next time. Installing by hand each session is not
the answer — the environment's **setup script** is.

The setup script runs as root each time a container is built fresh, after the
repositories are cloned and before Claude starts, for **every** session on that
environment. Putting these installs there makes the skills global and durable across
all projects.

The script this repo was set up with is in `.claude/env-setup.sh`. It:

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
