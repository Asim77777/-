#!/usr/bin/env bash
# audit.sh — run every review tool that happens to be installed, skip the rest.
#
#   bash audit.sh http://localhost:3000
#   bash audit.sh http://localhost:3000 src/
#
# Nothing here replaces looking at the page. These tools find what is
# mechanically wrong; whether the page looks designed is a judgement call.

set -uo pipefail

URL="${1:-}"
SRC="${2:-.}"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

if [[ -z "$URL" ]]; then
  echo "usage: bash audit.sh <url> [src-dir]" >&2
  echo "  the url must be a running dev server or a file:// path" >&2
  exit 1
fi

BLOCKED=0
rule() { printf '\n%s\n' "────────────────────────────────────────────────────────"; }
have() { command -v "$1" >/dev/null 2>&1; }

# Skip this skill's own files, build output and dependencies. Without this the
# greps below match the documentation that describes the thing being grepped for.
PRUNE=(--exclude-dir=node_modules --exclude-dir=.git --exclude-dir=.shots
       --exclude-dir=.claude --exclude-dir=dist --exclude-dir=build
       --exclude-dir=.next --exclude-dir=.astro --exclude-dir=.svelte-kit
       --exclude-dir=.impeccable --exclude-dir=vendor)

# Run the impeccable detector against one target. Exit 2 means findings (not a
# script failure); 0 with no output means a clean scan and is worth saying.
run_detect() {
  local what="$1" target="$2" out rc
  out="$("$IMP" detect "$target" 2>&1)"; rc=$?
  if [[ -n "$out" ]]; then
    printf '%s\n' "$out"
  elif [[ $rc -eq 0 ]]; then
    echo "  clean — no anti-patterns found in $what"
  else
    echo "  could not scan $what (exit $rc)"
  fi
}

echo "auditing  $URL"
echo "source    $SRC"

# ── 1. screenshots + mechanical DOM checks ────────────────────────────────
rule; echo "1/5  shots.mjs — viewports, overflow, semantics, placeholders"
if node -e "require.resolve('playwright')" 2>/dev/null; then
  node "$HERE/shots.mjs" "$URL" --both || BLOCKED=1
else
  echo "  skipped: playwright not resolvable from this directory"
  echo "  try running from a directory where 'require(\"playwright\")' works"
fi

# ── 2. impeccable detector, source files ──────────────────────────────────
rule; echo "2/5  impeccable detect — source files (pattern rules)"
IMP=""
for c in "$HOME/.claude/skills/impeccable/scripts/impeccable" \
         ".claude/skills/impeccable/scripts/impeccable"; do
  [[ -x "$c" ]] && IMP="$c" && break
done
if [[ -z "$IMP" ]] && have npx; then
  IMP_NPX=1
  IMP="$(mktemp)"; printf '#!/bin/sh\nexec npx -y impeccable "$@"\n' > "$IMP"; chmod +x "$IMP"
fi
if [[ -n "$IMP" ]]; then
  run_detect "source files" "$SRC"
else
  echo "  skipped: impeccable not installed and no npx"
fi

# ── 3. impeccable detector, rendered page ─────────────────────────────────
# The contrast and text-size rules ONLY run against a rendered page, so a
# source-only scan silently misses them. Point it at the running URL too.
rule; echo "3/5  impeccable detect — rendered page (contrast, text size)"
if [[ -n "$IMP" ]]; then
  if [[ "$URL" == http* ]]; then
    run_detect "the rendered page" "$URL"
  else
    run_detect "the html file" "$URL"
    echo "  note: for the contrast and text-size rules, run a dev server and"
    echo "        pass its http:// url instead of a file path"
  fi
else
  echo "  skipped"
fi
[[ -n "${IMP_NPX:-}" ]] && rm -f "$IMP"

# ── 4. lighthouse ─────────────────────────────────────────────────────────
rule; echo "4/5  lighthouse — core web vitals, a11y, SEO"
if [[ "$URL" == http* ]] && have npx; then
  CHROME=""
  for c in /opt/pw-browsers/chromium "$(command -v chromium 2>/dev/null)" \
           "$(command -v google-chrome 2>/dev/null)"; do
    [[ -n "$c" && -x "$c" ]] && CHROME="$c" && break
  done
  if [[ -n "$CHROME" ]]; then
    CHROME_PATH="$CHROME" npx -y lighthouse "$URL" \
      --quiet --only-categories=performance,accessibility,seo,best-practices \
      --output=json --output-path=./.shots/lighthouse.json \
      --chrome-flags="--headless --no-sandbox --disable-dev-shm-usage" 2>/dev/null \
      && node -e '
        const r=require("./.shots/lighthouse.json");
        for (const [k,c] of Object.entries(r.categories))
          console.log("  "+k.padEnd(16)+Math.round(c.score*100));
        const m=r.audits;
        for (const k of ["largest-contentful-paint","cumulative-layout-shift","total-blocking-time"])
          if (m[k]) console.log("  "+k.padEnd(28)+m[k].displayValue);
      ' || echo "  lighthouse ran but produced no parsable report"
  else
    echo "  skipped: no chrome binary found"
  fi
else
  echo "  skipped: needs an http(s) url"
fi

# ── 5. greps that catch what tools miss ───────────────────────────────────
rule; echo "5/5  greps — secrets, physical CSS, hard-coded values"

show() { # show <label> <grep-output>
  if [[ -n "$2" ]]; then printf '  %s\n%s\n' "$1" "$2"; else printf '  %s\n    none found\n' "$1"; fi
}

CODE=(--include='*.js' --include='*.ts' --include='*.jsx' --include='*.tsx'
      --include='*.html' --include='*.svelte' --include='*.vue' --include='*.astro')

show "secrets:" "$(
  grep -rnIE '(api[_-]?key|secret|password|token|bearer)[[:space:]]*[:=][[:space:]]*["'"'"'][A-Za-z0-9_-]{16,}' \
    "$SRC" "${PRUNE[@]}" "${CODE[@]}" 2>/dev/null \
    | grep -vE '\.min\.|placeholder|example|YOUR_|xxx|process\.env' | head -5
)"

show "physical CSS (breaks RTL — use logical properties):" "$(
  grep -rnIE 'margin-(left|right)|padding-(left|right)|border-(left|right)|text-align:[[:space:]]*(left|right)' \
    "$SRC" "${PRUNE[@]}" --include='*.css' --include='*.scss' --include='*.sass' 2>/dev/null | head -5
)"

show "physical Tailwind (use ps-/pe-/ms-/me-/start-/end-/text-start/gap):" "$(
  grep -rnoIE '\b(p|m)[lr]-[0-9.]+|\b(left|right)-[0-9.]+|\btext-(left|right)\b|\bspace-x-[0-9]' \
    "$SRC" "${PRUNE[@]}" "${CODE[@]}" 2>/dev/null | head -5
)"

show "hard-coded colours in components (should reference tokens):" "$(
  grep -rnoIE '#[0-9a-fA-F]{6}\b' "$SRC" "${PRUNE[@]}" \
    --include='*.jsx' --include='*.tsx' --include='*.svelte' --include='*.vue' 2>/dev/null | head -5
)"

show "placeholder content:" "$(
  grep -rnIiE 'lorem ipsum|your text here|TODO:|FIXME|href="#"' \
    "$SRC" "${PRUNE[@]}" "${CODE[@]}" 2>/dev/null | head -5
)"

rule
if [[ $BLOCKED -ne 0 ]]; then
  echo "BLOCKERS were reported above. Do not call this done."
else
  echo "No mechanical blockers. Now look at the screenshots."
fi
echo
exit $BLOCKED
