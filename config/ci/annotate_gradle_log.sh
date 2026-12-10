#!/usr/bin/env bash
# Turns the essentials of a failed Gradle log into GitHub error annotations (failed tasks, "What went wrong"
# blocks, Kotlin compiler errors, Lint errors), so the failure reason is visible on the run page and through
# the check-run annotations API without opening the full log. Diagnostics only: it never decides pass/fail.
#
# Usage: annotate_gradle_log.sh LOG [TITLE]
set -euo pipefail

log="$1"
title="${2:-Gradle}"
[ -f "$log" ] || exit 0

# emit TITLE TEXT: one annotation; GitHub needs %, CR and LF encoded. Annotations are capped at 6000 chars.
emit() {
  local text="$2"
  [ -n "$text" ] || return 0
  text="${text//'%'/'%25'}"
  text="${text//$'\r'/}"
  text="${text//$'\n'/'%0A'}"
  echo "::error title=$1::${text:0:6000}"
}

emit "$title - failed tasks and tests" "$(grep -E -A3 ' FAILED$' "$log" | head -n 60 || true)"

blocks_dir="$(mktemp -d)"
awk -v dir="$blocks_dir" '
  /^\* What went wrong:/ { inside = 1; count++; next }
  /^\* (Try|Exception is|Get more help):/ { inside = 0 }
  inside { print > (dir "/block-" count ".txt") }
' "$log"
for block in $(find "$blocks_dir" -name 'block-*.txt' | sort -V | head -n 6); do
  emit "$title - what went wrong" "$(head -n 80 "$block")"
  # Long detekt reports otherwise exceed the GitHub annotation limit; retain every finding in bounded chunks.
  if grep -q 'detekt failed.*finding(s)' "$block"; then
    part=0
    while IFS= read -r -d '' chunk; do
      part=$((part + 1))
      [ "$part" -le 6 ] || break
      emit "$title - detekt findings part $part" "$chunk"
    done < <(awk '
      /^  [[:alnum:]]+ - / {
        if (size + length($0) > 2500 && size > 0) { printf "%c", 0; size = 0 }
        print; size += length($0) + 1
      }
      END { if (size > 0) printf "%c", 0 }
    ' "$block")
  fi
done
rm -rf "$blocks_dir"

emit "$title - Kotlin compiler errors" "$(grep -E '^e: ' "$log" | head -n 60 || true)"
emit "$title - Lint errors" "$(grep -E ': Error: ' "$log" | head -n 60 || true)"
