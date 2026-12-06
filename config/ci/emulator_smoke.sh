#!/usr/bin/env bash
# W1.1 emulator smoke test (brief §4.8), run inside reactivecircus/android-emulator-runner.
# Emulator evidence only: it never counts as a physical-device result.
#
#   1. Install gmsDebug + its androidTest APK and run HomeSmokeTest (the wordmark is displayed).
#   2. StrictMode gate (P-3): no StrictMode violation from dev.tvbrowse in the logcat of the debug run.
#   3. Install gmsReleaseLike OVER gmsDebug with `adb install -r` (no uninstall): same package and FD-10 key.
#      The installed versionName must be 0.1.0-w1.1+<short SHA of the APK> (R6).
#   4. Cold start of gmsReleaseLike: 5 x `am start -S -W`, median of TotalTime.
#   5. Screenshot of Home, then Back: the app must leave the foreground (Back exits on Home).
#
# Every result is one line in OUT_DIR/SUMMARY.md: PASS, FAIL, or BLOCKED (infra) when the device is gone
# (TECH_SPEC §7.3, ES-8.6). annotate_emulator_results.sh turns these lines into annotations.
#
# Usage: emulator_smoke.sh APK_DIR OUT_DIR
# -E: the ERR trap also fires inside functions.
set -Eeuo pipefail

apk_dir="$1"
out="$2"
pkg="dev.tvbrowse.browser"
activity="$pkg/.MainActivity"
script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$out"
summary="$out/SUMMARY.md"
: >"$summary"
# Overridable only so the script's own test (config/ci/tests/test_emulator_smoke.py) runs fast.
wait_ceiling_s="${TVBROWSE_WAIT_CEILING_S:-15}"
cold_start_spacing_s="${TVBROWSE_COLD_START_SPACING_S:-3}"
failures=0
step=0
step_name="setup"

note() { echo "$1" | tee -a "$summary"; }
publish_summary() { if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then cat "$summary" >>"$GITHUB_STEP_SUMMARY"; fi; }
fail() { note "- **FAIL** $1"; failures=$((failures + 1)); }
pass() { note "- PASS $1"; }

# R1: an infrastructure loss is BLOCKED, not FAIL. Check the device before every step.
blocked() {
  note "- **BLOCKED (infra)** $1"
  publish_summary
  exit 3
}
begin_step() {
  step=$((step + 1))
  step_name="$1"
  local state
  state="$(adb get-state 2>/dev/null | tr -d '\r' || true)"
  if [ "$state" != "device" ]; then
    blocked "adb lost at step $step ($step_name): adb get-state is '${state:-no device}'"
  fi
}
# A command that fails under `set -e` ends the script: report it as FAIL, or BLOCKED if the device is gone.
on_error() {
  local code=$?
  trap - ERR
  local state
  state="$(adb get-state 2>/dev/null | tr -d '\r' || true)"
  if [ "$state" != "device" ]; then
    blocked "adb lost at step $step ($step_name): a command exited with $code"
  fi
  fail "step $step ($step_name) stopped: a command exited with $code; see the step log"
  publish_summary
  exit "$code"
}
trap on_error ERR

# R2: wait for a condition, never for a fixed time. Polls every 0.5 s; returns 1 at the ceiling.
wait_for() {
  local ceiling_ms=$(($1 * 1000)) waited_ms=0
  shift
  until "$@"; do
    if [ "$waited_ms" -ge "$ceiling_ms" ]; then return 1; fi
    sleep 0.5
    waited_ms=$((waited_ms + 500))
  done
}
resumed_activity() {
  { adb shell dumpsys activity activities 2>/dev/null || true; } | tr -d '\r' \
    | grep -E 'mResumedActivity|ResumedActivity:' | head -n 1 || true
}
app_resumed() { [[ "$(resumed_activity)" == *"$activity"* ]]; }
app_not_resumed() { ! app_resumed; }

find_apk() { find "$apk_dir" -name "$1" -print -quit; }
debug_apk="$(find_apk '*-gms-debug.apk')"
test_apk="$(find_apk 'app-gms-debug-androidTest.apk')"
release_like_apk="$(find_apk '*-gms-releaseLike.apk')"
for apk in "$debug_apk" "$test_apk" "$release_like_apk"; do
  if [ -z "$apk" ]; then
    fail "APK missing in $apk_dir (the fast-job artifact is incomplete)"
    publish_summary
    exit 1
  fi
done
# tvbrowse-<short SHA>-gms-releaseLike.apk
short_sha="$(basename "$release_like_apk" | sed -E 's/^tvbrowse-([0-9a-f]+)-.*/\1/')"

begin_step "device info"
sdk="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
note "## Emulator smoke, API $sdk (emulator evidence)"

begin_step "HomeSmokeTest on gmsDebug"
adb install -r "$debug_apk" >"$out/install-debug.txt" 2>&1
adb install -r "$test_apk" >"$out/install-test.txt" 2>&1
adb logcat -c || true
adb shell am instrument -w -r "$pkg.test/androidx.test.runner.AndroidJUnitRunner" >"$out/instrumentation.txt" 2>&1 || true
if grep -q "^OK (" "$out/instrumentation.txt" && ! grep -q "FAILURES!!!" "$out/instrumentation.txt"; then
  pass "HomeSmokeTest: $(grep '^OK (' "$out/instrumentation.txt" | tr -d '\r')"
else
  fail "HomeSmokeTest; see instrumentation.txt"
fi

begin_step "StrictMode gate"
adb logcat -d >"$out/logcat-debug-run.txt" 2>&1
if python3 -B "$script_dir/strictmode_scan.py" "$out/logcat-debug-run.txt" >"$out/strictmode.txt" 2>&1; then
  pass "$(head -n 1 "$out/strictmode.txt")"
else
  fail "$(head -n 1 "$out/strictmode.txt") (debug instrumented run); see strictmode.txt"
  sed -n '2,6p' "$out/strictmode.txt" | while IFS= read -r line; do note "  $line"; done
fi
adb uninstall "$pkg.test" >/dev/null 2>&1 || true

begin_step "install gmsReleaseLike over gmsDebug"
if adb install -r "$release_like_apk" >"$out/install-releaselike-over-debug.txt" 2>&1 \
  && grep -q "Success" "$out/install-releaselike-over-debug.txt"; then
  pass "gmsReleaseLike installs over gmsDebug with adb install -r (no uninstall)"
else
  fail "upgrade install; see install-releaselike-over-debug.txt"
fi
version_name="$({ adb shell dumpsys package "$pkg" || true; } | tr -d '\r' | grep -m 1 -oE 'versionName=[^ ]+' | cut -d= -f2 || true)"
if [ "$version_name" = "0.1.0-w1.1+$short_sha" ]; then
  pass "installed versionName $version_name (shown in TV Settings → Apps)"
else
  fail "installed versionName '${version_name}', expected '0.1.0-w1.1+$short_sha'"
fi

begin_step "cold start x5"
adb shell input keyevent KEYCODE_WAKEUP || true
times=()
for run in 1 2 3 4 5; do
  adb shell am start -S -W -n "$activity" >"$out/cold-start-$run.txt" 2>&1 || true
  t="$(grep -E '^TotalTime:' "$out/cold-start-$run.txt" | awk '{print $2}' | tr -d '\r' || true)"
  if [ -n "$t" ]; then times+=("$t"); fi
  # Spacing between the runs so the device settles; `am start -W` already waits for each launch.
  sleep "$cold_start_spacing_s"
done
if [ "${#times[@]}" -eq 5 ]; then
  median="$(printf '%s\n' "${times[@]}" | sort -n | sed -n '3p')"
  pass "cold start gmsReleaseLike (am start -S -W TotalTime, ms): ${times[*]}; median $median"
else
  fail "cold start: only ${#times[@]} of 5 runs reported TotalTime"
fi

begin_step "Home screenshot and Back exits"
if wait_for "$wait_ceiling_s" app_resumed; then
  adb exec-out screencap -p >"$out/home-api$sdk.png" || true
  resumed_before="$(resumed_activity)"
  adb shell input keyevent KEYCODE_BACK
  if wait_for "$wait_ceiling_s" app_not_resumed; then
    pass "Back on Home leaves the app (resumed after Back: $(resumed_activity))"
  else
    fail "Back on Home: still resumed after ${wait_ceiling_s} s; before: '${resumed_before}' after: '$(resumed_activity)'"
  fi
else
  fail "Home is not the resumed activity after ${wait_ceiling_s} s: '$(resumed_activity)'"
fi

begin_step "logcat"
adb logcat -d >"$out/logcat.txt" 2>&1
if grep -q "FATAL EXCEPTION" "$out/logcat.txt"; then
  fail "logcat contains a FATAL EXCEPTION"
fi

# The last line marks a script that ran to the end (annotate_emulator_results.sh relies on it).
note "Result: $failures failure(s)"
publish_summary
[ "$failures" -eq 0 ]
