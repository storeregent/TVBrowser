#!/usr/bin/env bash
# Publishes the result lines of every W1.1 check and fail-first proof from the ciFast log as GitHub notice
# annotations, so the PR can quote them without opening the full log. Diagnostics only: the Gradle tasks
# themselves decide pass/fail.
#
# Usage: annotate_check_results.sh LOG
set -euo pipefail

log="$1"
[ -f "$log" ] || exit 0

# A result header line, plus the indented detail lines the task prints right after it.
results="$(awk '
  /^(Fail-first proof|detekt: |Source policy: |Permission allow-list |Manifest requirements |Debug-class absence |R8 keep rules |Coverage)/ { keep = 1; print; next }
  keep && /^  / { print; next }
  { keep = 0 }
' "$log" | sed -E 's#/home/runner/work/[^/]+/[^/]+/##g')"

# detekt is a cacheable task: on a cache hit it prints nothing, but its report files are restored.
for report in build/reports/detekt/detekt.txt build/reports/detekt/fail-first.txt; do
  if [ -f "$report" ]; then
    results+=$'\n'"$report: $(grep -c . "$report" || true) finding(s)"
    [ -s "$report" ] && results+=$'\n'"$(sed -E 's#/home/runner/work/[^/]+/[^/]+/##g; s#^#  #' "$report")"
  fi
done
[ -n "$results" ] || { echo "::warning::no check result lines found in $log"; exit 0; }

# GitHub truncates an annotation message at about 4 KB: send chunks of at most 3000 characters.
chunk=0
while IFS= read -r -d '' part; do
  chunk=$((chunk + 1))
  text="${part//'%'/'%25'}"
  text="${text//$'\n'/'%0A'}"
  echo "::notice title=ciFast check results (part $chunk)::$text"
done < <(printf '%s\n' "$results" | awk '
  size + length($0) > 3000 && size > 0 { printf "%c", 0; size = 0 }
  { print; size += length($0) + 1 }
  END { printf "%c", 0 }
')
