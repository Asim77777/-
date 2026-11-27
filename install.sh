#!/usr/bin/env bash
# install.sh — install build-app and its companion skills for Claude Code.
#
#   bash install.sh              # skill + all companions
#   bash install.sh --skill-only # just build-app
#   bash install.sh --design     # build-app + the four design skills
#
# Everything here is a user-level (global) install into ~/.claude/skills.
# Nothing is installed without printing what it is first.
#
# Commands verified working as of 2026-11-27. See SETUP.md for the detail,
# the plugin-command alternatives, and what to do when impeccable's own
# installer is blocked by a network policy.

set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODE="all"
for a in "$@"; do
  case "$a" in
    --skill-only) MODE="skill" ;;
    --design)     MODE="design" ;;
    -h|--help)    sed -n '2,14p' "$0"; exit 0 ;;
    *) echo "unknown option: $a" >&2; exit 1 ;;
  esac
done

export DO_NOT_TRACK=1
OK=(); FAILED=()

say()  { printf '\n\033[1m%s\033[0m\n' "$*"; }
note() { printf '  %s\n' "$*"; }

need() {
  command -v "$1" >/dev/null 2>&1 && return 0
  echo "error: '$1' is required and not on PATH" >&2
  exit 1
}
need node
need npx

step() { # step <name> <command...>
  local name="$1"; shift
  say "$name"
  note "$*"
  if "$@"; then OK+=("$name"); else FAILED+=("$name"); note "FAILED — see SETUP.md"; fi
}

# ── build-app itself ──────────────────────────────────────────────────────
say "build-app"
mkdir -p "$HOME/.claude/skills"
if [[ -d "$HERE/.claude/skills/build-app" ]]; then
  cp -r "$HERE/.claude/skills/build-app" "$HOME/.claude/skills/" \
    && { note "copied to ~/.claude/skills/build-app"; OK+=("build-app"); } \
    || { note "copy FAILED"; FAILED+=("build-app"); }
else
  note "not found at $HERE/.claude/skills/build-app — run this from the repo root"
  FAILED+=("build-app")
fi

[[ "$MODE" == "skill" ]] && MODE_DONE=1

if [[ "${MODE_DONE:-0}" != "1" ]]; then

  # ── the four design skills ──────────────────────────────────────────────
  step "frontend-design (Anthropic)" \
    npx -y skills add anthropics/skills --skill frontend-design -a claude-code -g -y

  step "ui-ux-pro-max (+ design-system, ui-styling, brand, slides, banner-design)" \
    npx -y ui-ux-pro-max-cli@latest init --ai claude --global

  step "emilkowalski/skills (motion, gestures, break-ui, learn-taste, …)" \
    npx -y skills@latest add emilkowalski/skills -a claude-code -g -y

  # impeccable: its own installer pulls a bundle from impeccable.style, which
  # some networks block. Try it, then fall back to the documented manual copy.
  say "impeccable (24 design commands + deterministic slop detector)"
  note "npx -y impeccable@latest install --providers=claude --scope=global"
  if npx -y impeccable@latest install --providers=claude --scope=global 2>&1 \
       | tee /tmp/imp-install.log | tail -4 \
     && [[ -d "$HOME/.claude/skills/impeccable" ]]; then
    OK+=("impeccable")
  else
    note "installer did not complete (often a blocked impeccable.style) — cloning instead"
    T="$(mktemp -d)"
    if git clone --depth 1 -q https://github.com/pbakaus/impeccable "$T/repo" \
       && cp -r "$T/repo/.claude/skills/impeccable" "$HOME/.claude/skills/"; then
      note "installed by manual copy — no design hook, no subagents; skill and detector work"
      OK+=("impeccable (manual copy)")
    else
      FAILED+=("impeccable")
    fi
    rm -rf "$T"
  fi

  if [[ "$MODE" != "design" ]]; then
    # ── taste-skill ───────────────────────────────────────────────────────
    step "taste-skill (installs as 'design-taste-frontend')" \
      npx -y skills add Leonxlnx/taste-skill -a claude-code -g -y

    # ── workflow ──────────────────────────────────────────────────────────
    step "find-skills (vercel-labs)" \
      npx -y skills add vercel-labs/skills --skill find-skills -a claude-code -g -y

    step "task-observer (rebelytics)" \
      npx -y skills add rebelytics/one-skill-to-rule-them-all --skill task-observer -a claude-code -g -y

    # superpowers ships as a plugin, not a skill. The README's
    # superpowers@claude-plugins-official did not resolve from the built-in
    # directory when this was tested; adding obra's marketplace first works.
    if command -v claude >/dev/null 2>&1; then
      say "superpowers (brainstorm -> plan -> TDD -> review gates)"
      note "claude plugin marketplace add obra/superpowers-marketplace"
      if claude plugin marketplace add obra/superpowers-marketplace >/dev/null 2>&1 \
         && claude plugin install superpowers@superpowers-marketplace 2>&1 | tail -2; then
        OK+=("superpowers")
      else
        FAILED+=("superpowers")
      fi
    else
      note "superpowers: no 'claude' CLI on PATH — install it from inside Claude Code"
    fi
  fi
fi

# ── report ────────────────────────────────────────────────────────────────
say "Installed"
for x in "${OK[@]:-}";     do [[ -n "$x" ]] && printf '  + %s\n' "$x"; done
if [[ ${#FAILED[@]} -gt 0 && -n "${FAILED[0]:-}" ]]; then
  say "Did not install"
  for x in "${FAILED[@]}"; do printf '  - %s\n' "$x"; done
  note ""
  note "These are optional — build-app works without any of them."
fi

say "Still to do by hand"
cat <<'MANUAL'
  impeccable     inside Claude Code, once per project:  /impeccable init
                 accept the design hook when offered
  claude-mem     npx claude-mem install    — needs a real machine, not a cloud container

  Note: superpowers fires its own `brainstorming` before any build, which
  overlaps build-app's phase 1. build-app is written to hand it the brief
  instead of interviewing you twice — see references/11-companions.md.

  Then restart Claude Code and run /skill to confirm what loaded.
MANUAL
printf '\n'
