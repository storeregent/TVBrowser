#!/usr/bin/env bash
# Called as one command by android-emulator-runner (the action splits its script input at newlines).
# Run smoke first: it clears app data and runs T-19 in a fresh process before P5 can install/clear anything.
# Run P5 even on smoke failure; preserve each exit code for separate annotations.
set -uo pipefail
apk_dir="$1"
out="$2"
api="$3"
proxy="$4"
capture="$5"
script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$out"

cleanup_density() {
  local status=$?
  if [ "$api" = 36 ] && ! bash "$script_dir/reset_emulator_density.sh"; then
    echo 'BLOCKED: emulator density cleanup failed' >&2
    status=1
  fi
  exit "$status"
}
trap cleanup_density EXIT

bash "$script_dir/emulator_smoke.sh" "$apk_dir" "$out"
smoke=$?
# Restore the display before P5 and cold-run follow-ups even if instrumentation stopped mid-trial.
if [ "$api" = 36 ] && ! bash "$script_dir/reset_emulator_density.sh"; then smoke=1; fi
echo "$smoke" >"$out/smoke-exit.txt"
if [ "$api" = 36 ]; then
  gms="$(find "$apk_dir" -name '*-gms-debug.apk' -print -quit)"
  gms_test="$(find "$apk_dir" -name 'app-gms-debug-androidTest.apk' -print -quit)"
  nogms="$(find "$apk_dir" -name '*-nogms-debug.apk' -print -quit)"
  nogms_test="$(find "$apk_dir" -name 'app-nogms-debug-androidTest.apk' -print -quit)"
  bash "$script_dir/p5_emulator.sh" "$gms" "$gms_test" "$nogms" "$nogms_test" "$out/p5" \
    "$proxy" "$capture" >"$out/p5-summary.txt" 2>&1
  p5=$?
else
  echo "P5 runs on API 36; API $api covers the applicable browser regression suite." >"$out/p5-summary.txt"
  p5=0
fi
echo "$p5" >"$out/p5-exit.txt"
if [ "$smoke" -ne 0 ] || [ "$p5" -ne 0 ]; then exit 1; fi
