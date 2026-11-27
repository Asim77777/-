#!/usr/bin/env bash
# Install build-app and its companion design skills into the global skills
# directory, so every project in every session can use them.
# Idempotent: each step is skipped when the skill is already present.
export DO_NOT_TRACK=1
export CI=1
S="$HOME/.claude/skills"
mkdir -p "$S"
ok() { echo "[skills] $*"; }

# build-app: prefer the repo checkout, else clone the public repo.
if [ ! -d "$S/build-app" ]; then
  if [ -d ./-/.claude/skills/build-app ]; then
    cp -r ./-/.claude/skills/build-app "$S/" && ok "build-app (checkout)"
  else
    T=$(mktemp -d)
    for R in ccr-f8be175f-wzuviw main; do
      [ -d "$S/build-app" ] && break
      git clone --depth 1 -b "$R" -q https://github.com/Asim77777/-.git "$T/r" 2>/dev/null || continue
      [ -d "$T/r/.claude/skills/build-app" ] && cp -r "$T/r/.claude/skills/build-app" "$S/" && ok "build-app ($R)"
      rm -rf "$T/r"
    done
    rm -rf "$T"
  fi
fi

# frontend-design - Anthropic's aesthetic-direction skill
if [ ! -d "$S/frontend-design" ]; then
  npx -y skills add anthropics/skills --skill frontend-design -a claude-code -g -y >/dev/null 2>&1
  [ -d "$S/frontend-design" ] && ok frontend-design
fi

# emilkowalski - motion, gestures, break-ui, learn-taste, mobile-native, ...
if [ ! -d "$S/emil-design-eng" ]; then
  npx -y skills@latest add emilkowalski/skills -a claude-code -g -y >/dev/null 2>&1
  [ -d "$S/emil-design-eng" ] && ok emilkowalski
fi

# taste-skill - installs under the name design-taste-frontend
if [ ! -d "$S/design-taste-frontend" ]; then
  npx -y skills add Leonxlnx/taste-skill -a claude-code -g -y >/dev/null 2>&1
  [ -d "$S/design-taste-frontend" ] && ok taste-skill
fi

if [ ! -d "$S/find-skills" ]; then
  npx -y skills add vercel-labs/skills --skill find-skills -a claude-code -g -y >/dev/null 2>&1
  [ -d "$S/find-skills" ] && ok find-skills
fi

if [ ! -d "$S/task-observer" ]; then
  npx -y skills add rebelytics/one-skill-to-rule-them-all --skill task-observer -a claude-code -g -y >/dev/null 2>&1
  [ -d "$S/task-observer" ] && ok task-observer
fi

# ui-ux-pro-max - plus design-system, ui-styling, brand, slides, banner-design
if [ ! -d "$S/ui-ux-pro-max" ]; then
  npx -y ui-ux-pro-max-cli@latest init --ai claude --global >/dev/null 2>&1
  [ -d "$S/ui-ux-pro-max" ] && ok ui-ux-pro-max
fi

# impeccable - its own installer fetches from impeccable.style, which this
# network blocks; the documented manual copy works. 24 commands + detector.
if [ ! -d "$S/impeccable" ]; then
  T=$(mktemp -d)
  git clone --depth 1 -q https://github.com/pbakaus/impeccable "$T/r" 2>/dev/null
  [ -d "$T/r/.claude/skills/impeccable" ] && cp -r "$T/r/.claude/skills/impeccable" "$S/" && ok impeccable
  rm -rf "$T"
fi

# superpowers ships as a plugin. claude-plugins-official does not resolve it;
# obra's marketplace does.
if command -v claude >/dev/null 2>&1; then
  if [ ! -d "$HOME/.claude/plugins/cache/superpowers-marketplace" ]; then
    claude plugin marketplace add obra/superpowers-marketplace >/dev/null 2>&1
    claude plugin install superpowers@superpowers-marketplace >/dev/null 2>&1 && ok superpowers
  fi
fi

ok "ready: $(ls "$S" 2>/dev/null | grep -cv '^synced$') skills in $S"
exit 0
