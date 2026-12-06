#!/usr/bin/env bash
# Turns the emulator smoke results into GitHub annotations, because the job logs and artifacts cannot be
# read from the agent and Lead sandboxes (Lead review R1 + R4).
#
#   - every SUMMARY.md line becomes a notice titled "emulator API <n>";
#   - one outcome annotation: "emulator API <n> - PASS", "... - FAIL" or "... - BLOCKED (infra)".
#     No SUMMARY.md means the emulator did not boot or the script never ran: BLOCKED (infra), not FAIL
#     (TECH_SPEC §7.3, ES-8.6).
#
# Diagnostics only: the job result comes from the smoke step. This step always exits 0.
#
# Usage: annotate_emulator_results.sh API OUT_DIR SMOKE_STEP_OUTCOME
set -euo pipefail

api="$1"
summary="$2/SUMMARY.md"
outcome="$3"
title="emulator API $api"

escape() {
  local text="${1//'%'/'%25'}"
  text="${text//$'\r'/}"
  printf '%s' "${text//$'\n'/'%0A'}"
}
plain() { sed -E 's/^- //; s/^## //; s/\*\*//g' <<<"$1"; }

if [ ! -s "$summary" ]; then
  case "$outcome" in
    success) echo "::error title=$title - FAIL::the smoke step succeeded but wrote no SUMMARY.md" ;;
    skipped) echo "::error title=$title - BLOCKED (infra)::the smoke step did not run: an earlier step failed (APK download or KVM setup)" ;;
    *) echo "::error title=$title - BLOCKED (infra)::no SUMMARY.md: the emulator did not boot, or the smoke script never ran (smoke step: $outcome)" ;;
  esac
  exit 0
fi

while IFS= read -r line; do
  [ -n "$line" ] || continue
  echo "::notice title=$title::$(escape "$(plain "$line")")"
done <"$summary"

blocked_line="$(grep -m 1 'BLOCKED (infra)' "$summary" || true)"
fail_count="$(grep -c '\*\*FAIL\*\*' "$summary" || true)"
if [ -n "$blocked_line" ]; then
  echo "::error title=$title - BLOCKED (infra)::$(escape "$(plain "$blocked_line")")"
elif [ "$fail_count" -gt 0 ]; then
  first_fail="$(grep -m 1 '\*\*FAIL\*\*' "$summary")"
  echo "::error title=$title - FAIL::$fail_count failing check(s); first: $(escape "$(plain "$first_fail")")"
elif ! grep -q '^Result: ' "$summary"; then
  echo "::error title=$title - BLOCKED (infra)::the smoke script stopped before the end with no FAIL result (smoke step: $outcome); see the step log"
elif [ "$outcome" != "success" ]; then
  echo "::error title=$title - BLOCKED (infra)::every check passed, but the emulator step ended with '$outcome' after the script (emulator shutdown)"
else
  echo "::notice title=$title - PASS::every check passed"
fi
