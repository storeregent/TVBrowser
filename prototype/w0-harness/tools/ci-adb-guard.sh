#!/usr/bin/env bash
# M2.11.1 F3: run ONE blocking emulator suite exactly once and classify its failure.
# Usage: tools/ci-adb-guard.sh <label> <command> [args...]
#
#  - success            -> exit 0, no output from the guard.
#  - failure, adb gone  -> "::error title=BLOCKED (infra)::" with `adb get-state`, the
#                          emulator process and host `free -m`; the same line is appended
#                          to $W0H_INFRA_OUT/BLOCKED.md (default acceptance-out-infra) so
#                          the workflow can re-emit it after the per-step annotation cap.
#  - failure, adb fine  -> annotated as a check FAIL (adb healthy), never as infra.
#
# The command's exit code is always returned unchanged and the command is never
# retried: BLOCKED (infra) is a classification, not a pass.
set -uo pipefail

if [ "$#" -lt 2 ]; then
  echo "usage: $0 <label> <command> [args...]" >&2
  exit 2
fi
LABEL="$1"
shift
INFRA_OUT="${W0H_INFRA_OUT:-acceptance-out-infra}"

"$@"
rc=$?
if [ "$rc" -eq 0 ]; then
  exit 0
fi

state="$(timeout 10 adb get-state 2>&1)"
src=$?
state="$(printf '%s' "$state" | tr -d '\r' | tr '\n' ' ' | sed 's/ *$//')"
if [ "$src" -eq 124 ]; then
  state="timeout after 10s${state:+ ($state)}"
fi
state="${state:-<empty>}"

if [ "$state" = "device" ]; then
  echo "::error title=$LABEL FAIL::$LABEL rc=$rc with adb healthy (get-state=device): check failure, not infra"
  exit "$rc"
fi

emu="$(pgrep -a -f 'qemu-system|/emulator/emulator' 2>/dev/null | cut -c1-160 | tr '\n' ';' | sed 's/;$//')"
emu="${emu:-none}"
mem="$(free -m 2>&1 | tr -s ' ' | tr '\n' ';' | sed 's/;$//')"
line="$LABEL rc=$rc; adb get-state: $state; emulator process: $emu; free -m: $mem"

mkdir -p "$INFRA_OUT"
echo "- [ ] **BLOCKED (infra)** $line" >> "$INFRA_OUT/BLOCKED.md"
echo "::error title=BLOCKED (infra)::$line"
exit "$rc"
