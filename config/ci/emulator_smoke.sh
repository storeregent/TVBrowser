#!/usr/bin/env bash
# W1.1 emulator smoke test (brief §4.8), run inside reactivecircus/android-emulator-runner.
# Emulator evidence only: it never counts as a physical-device result.
#
#   1. Install gmsDebug + its androidTest APK and run HomeSmokeTest (the wordmark is displayed).
#   2. Install gmsReleaseLike OVER gmsDebug with `adb install -r` (no uninstall): same package and FD-10 key.
#   3. Cold start of gmsReleaseLike: 5 x `am start -S -W`, median of TotalTime.
#   4. Screenshot of Home, then Back: the app must leave the foreground (Back exits on Home).
#
# Usage: emulator_smoke.sh APK_DIR OUT_DIR
set -euo pipefail

apk_dir="$1"
out="$2"
pkg="dev.tvbrowse.browser"
activity="$pkg/.MainActivity"
mkdir -p "$out"
summary="$out/SUMMARY.md"
: >"$summary"
failures=0

note() { echo "$1" | tee -a "$summary"; }
fail() { note "- **FAIL** $1"; failures=$((failures + 1)); }
pass() { note "- PASS $1"; }

find_apk() { find "$apk_dir" -name "$1" -print -quit; }
debug_apk="$(find_apk '*-gms-debug.apk')"
test_apk="$(find_apk 'app-gms-debug-androidTest.apk')"
release_like_apk="$(find_apk '*-gms-releaseLike.apk')"
for apk in "$debug_apk" "$test_apk" "$release_like_apk"; do
  [ -n "$apk" ] || { echo "::error::APK missing in $apk_dir"; exit 1; }
done

sdk="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
note "## Emulator smoke, API $sdk (emulator evidence)"

# 1. Instrumented smoke test on gmsDebug
adb install -r "$debug_apk" >"$out/install-debug.txt" 2>&1
adb install -r "$test_apk" >"$out/install-test.txt" 2>&1
adb shell am instrument -w -r "$pkg.test/androidx.test.runner.AndroidJUnitRunner" >"$out/instrumentation.txt" 2>&1 || true
if grep -q "^OK (" "$out/instrumentation.txt" && ! grep -q "FAILURES!!!" "$out/instrumentation.txt"; then
  pass "HomeSmokeTest: $(grep '^OK (' "$out/instrumentation.txt" | tr -d '\r')"
else
  fail "HomeSmokeTest; see instrumentation.txt"
fi
adb uninstall "$pkg.test" >/dev/null 2>&1 || true

# 2. Upgrade install without uninstall
if adb install -r "$release_like_apk" >"$out/install-releaselike-over-debug.txt" 2>&1 \
  && grep -q "Success" "$out/install-releaselike-over-debug.txt"; then
  pass "gmsReleaseLike installs over gmsDebug with adb install -r (no uninstall)"
else
  fail "upgrade install; see install-releaselike-over-debug.txt"
fi

# 3. Cold start, 5 runs
adb shell input keyevent KEYCODE_WAKEUP || true
times=()
for run in 1 2 3 4 5; do
  adb shell am start -S -W -n "$activity" >"$out/cold-start-$run.txt" 2>&1 || true
  t="$(grep -E '^TotalTime:' "$out/cold-start-$run.txt" | awk '{print $2}' | tr -d '\r')"
  if [ -n "$t" ]; then times+=("$t"); fi
  sleep 3
done
if [ "${#times[@]}" -eq 5 ]; then
  median="$(printf '%s\n' "${times[@]}" | sort -n | sed -n '3p')"
  pass "cold start gmsReleaseLike (am start -S -W TotalTime, ms): ${times[*]}; median $median"
else
  fail "cold start: only ${#times[@]} of 5 runs reported TotalTime"
fi

# 4. Home screenshot, then Back exits
sleep 2
adb exec-out screencap -p >"$out/home-api$sdk.png" || true
adb shell dumpsys activity activities >"$out/activities-before-back.txt" 2>&1 || true
adb shell input keyevent KEYCODE_BACK
sleep 3
adb shell dumpsys activity activities >"$out/activities-after-back.txt" 2>&1 || true
resumed_before="$(grep -E 'mResumedActivity|ResumedActivity:' "$out/activities-before-back.txt" | head -n 1 || true)"
resumed_after="$(grep -E 'mResumedActivity|ResumedActivity:' "$out/activities-after-back.txt" | head -n 1 || true)"
if [[ "$resumed_before" == *"$activity"* ]] && [[ "$resumed_after" != *"$activity"* ]]; then
  pass "Back on Home leaves the app (resumed after Back: ${resumed_after:-none})"
else
  fail "Back on Home; before: '${resumed_before}' after: '${resumed_after}'"
fi

adb logcat -d >"$out/logcat.txt" 2>&1 || true
if grep -q "FATAL EXCEPTION" "$out/logcat.txt"; then
  fail "logcat contains a FATAL EXCEPTION"
fi

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then cat "$summary" >>"$GITHUB_STEP_SUMMARY"; fi
[ "$failures" -eq 0 ]
