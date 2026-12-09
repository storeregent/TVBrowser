#!/usr/bin/env bash
# Turns the emulator smoke results into GitHub annotations, because the job logs and artifacts cannot be
# read from the agent and Lead sandboxes (Lead review R1 + R4, and R-2 of #62).
#
# GitHub shows at most 10 annotations of each level per step, and cuts a message at about 4 KB. So:
#   - notices: the whole SUMMARY.md plus one line with every instrumented test result, in chunks of at most
#     3000 characters (never one notice per line: the end of the summary would be hidden);
#   - one outcome annotation: "emulator API <n> - PASS", "... - FAIL" or "... - BLOCKED (infra)". A FAIL lists
#     EVERY FAIL line, then the details from emulator_failure_details.py (failing tests with their first
#     assertion line, FATAL EXCEPTIONs with process and stack, the T-8 window). A FAIL text over 3000
#     characters continues in "emulator API <n> details (part k)" errors.
#     No SUMMARY.md means the emulator did not boot or the script never ran: BLOCKED (infra), not FAIL
#     (TECH_SPEC §7.3, ES-8.6).
#
# Diagnostics only: the job result comes from the smoke step. This step always exits 0.
#
# Usage: annotate_emulator_results.sh API OUT_DIR SMOKE_STEP_OUTCOME
set -euo pipefail

api="$1"
out="$2"
summary="$out/SUMMARY.md"
outcome="$3"
title="emulator API $api"
details_tool="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/emulator_failure_details.py"
max_chunk=3000
# 10 per level and step; the outcome annotation is one of the errors.
max_detail_parts=8
max_notices=9

escape() {
  local text="${1//'%'/'%25'}"
  text="${text//$'\r'/}"
  printf '%s' "${text//$'\n'/'%0A'}"
}
plain() { sed -E 's/^- //; s/^## //; s/\*\*//g' <<<"$1"; }
# Splits stdin into NUL-terminated chunks of at most $max_chunk characters, at line boundaries.
chunks() {
  awk -v max="$max_chunk" '
    size + length($0) > max && size > 0 { printf "%c", 0; size = 0 }
    { print; size += length($0) + 1 }
    END { printf "%c", 0 }
  '
}

if [ ! -s "$summary" ]; then
  case "$outcome" in
    success) echo "::error title=$title - FAIL::the smoke step succeeded but wrote no SUMMARY.md" ;;
    skipped) echo "::error title=$title - BLOCKED (infra)::the smoke step did not run: an earlier step failed (APK download or KVM setup)" ;;
    *) echo "::error title=$title - BLOCKED (infra)::no SUMMARY.md: the emulator did not boot, or the smoke script never ran (smoke step: $outcome)" ;;
  esac
  exit 0
fi

notices=0
while IFS= read -r -d '' part; do
  [ -n "${part//[$'\n']/}" ] || continue
  notices=$((notices + 1))
  [ "$notices" -le "$max_notices" ] || break
  echo "::notice title=$title (summary part $notices)::$(escape "${part%$'\n'}")"
done < <({
  while IFS= read -r line; do
    [ -n "$line" ] && plain "$line"
  done <"$summary"
  python3 -B "$details_tool" i1 "$out" || true
  python3 -B "$details_tool" shell "$out" || true
  python3 -B "$details_tool" tests "$out" || true
} | chunks)

blocked_line="$(grep -m 1 'BLOCKED (infra)' "$summary" || true)"
fail_count="$(grep -c '\*\*FAIL\*\*' "$summary" || true)"
if [ -n "$blocked_line" ]; then
  echo "::error title=$title - BLOCKED (infra)::$(escape "$(plain "$blocked_line")")"
elif [ "$fail_count" -gt 0 ]; then
  part_number=0
  while IFS= read -r -d '' part; do
    part_number=$((part_number + 1))
    if [ "$part_number" -eq 1 ]; then
      echo "::error title=$title - FAIL::$(escape "${part%$'\n'}")"
    elif [ "$part_number" -le $((max_detail_parts + 1)) ]; then
      echo "::error title=$title details (part $part_number)::$(escape "${part%$'\n'}")"
    fi
  done < <({
    echo "$fail_count failing check(s):"
    grep '\*\*FAIL\*\*' "$summary" | while IFS= read -r line; do plain "$line"; done
    details="$(python3 -B "$details_tool" details "$out" || true)"
    if [ -n "$details" ]; then
      echo "Details:"
      printf '%s\n' "$details"
    fi
  } | chunks)
elif ! grep -q '^Result: ' "$summary"; then
  echo "::error title=$title - BLOCKED (infra)::the smoke script stopped before the end with no FAIL result (smoke step: $outcome); see the step log"
elif [ "$outcome" != "success" ]; then
  echo "::error title=$title - BLOCKED (infra)::every check passed, but the emulator step ended with '$outcome' after the script (emulator shutdown)"
else
  echo "::notice title=$title - PASS::every check passed"
fi
