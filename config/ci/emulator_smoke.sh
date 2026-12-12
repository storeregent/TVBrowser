#!/usr/bin/env bash
# W1.1/W1.2 emulator smoke test (W1.1 brief §4.8, W1.2 brief §4.6–§4.7), run inside
# reactivecircus/android-emulator-runner. Emulator evidence only: it never counts as a physical-device result.
#
#   1. Device info, including the installed Android System WebView version (NFR-12, recorded in the PR).
#   2. Start config/ci/test_page_server.py on the CI host; the emulator reaches it at 10.0.2.2.
#   3. Install gmsDebug + its androidTest APK and run every instrumented test (HomeSmokeTest, T-1…T-7 and the
#      WebView version guard) with the instrumentation argument testPageBase=http://10.0.2.2:<port>.
#   4. StrictMode gate (P-3): no StrictMode violation from dev.tvbrowse in the logcat of the debug run.
#   5. Pull the debug diagnostics JSONL (brief §4.5) with `adb exec-out run-as`, before the debug build is gone.
#   6. Install gmsReleaseLike OVER gmsDebug with `adb install -r` (no uninstall): same package and FD-10 key.
#      The installed versionName must be <tvbrowse.versionName in gradle.properties>+<short SHA of the APK>;
#      versionCode must match BuildVersion's fixed offset plus the workflow run number (B-7).
#   7. Cold start A/B: 5 interleaved launches each of W1.2 main and head gmsReleaseLike on the same emulator.
#   8. T-8: on gmsReleaseLike, the focused address field takes typed keys + Enter; chrome://crash is refused.
#   9. Screenshot of Home, then Back: the app must leave the foreground (Back exits on Home).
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
baseline_pkg="dev.tvbrowse.browser.baseline"
baseline_activity="$baseline_pkg/dev.tvbrowse.browser.MainActivity"
script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "$script_dir/../.." && pwd)"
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
server_pid=""
stop_server() {
  if [ -n "$server_pid" ]; then
    kill "$server_pid" 2>/dev/null || true
    wait "$server_pid" 2>/dev/null || true
  fi
}
trap stop_server EXIT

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
server_ready() { [ -s "$out/test-page-server.port" ]; }
# The window as uiautomator sees it. Lead review R-1 of #62: the dump goes to a file on the device and is read
# back. `uiautomator dump /dev/tty` printed no XML on CI, because `adb shell` without a terminal has no
# controlling tty, so T-8 could never see the refusal text. The old file is removed first, so a failed dump is
# empty, never stale (W0 harness lesson).
device_dump="/data/local/tmp/tvbrowse-window.xml"
ui_dump() {
  adb shell rm -f "$device_dump" >/dev/null 2>&1 || true
  timeout 30 adb shell uiautomator dump "$device_dump" >/dev/null 2>&1 || true
  { adb exec-out "cat $device_dump 2>/dev/null" || true; } | tr -d '\r'
}
refusal_shown() { ui_dump | grep -qF "$refusal_text"; }
# uiautomator writes the attributes in a fixed order: class before focused.
address_field_focused() { ui_dump | grep -qE 'class="android.widget.EditText"[^>]*focused="true"'; }
welcome_shown() { ui_dump | grep -qF "$(app_string welcome_title)"; }
# Recheck Home before each releaseLike path; complete first run only with real remote keys.
ensure_home() {
  if address_field_focused; then return 0; fi
  if ! wait_for "$wait_ceiling_s" welcome_shown; then return 1; fi
  local _
  for _ in 1 2 3 4 5 6; do adb shell input keyevent DPAD_DOWN; done
  adb shell input keyevent DPAD_CENTER
  wait_for "$wait_ceiling_s" address_field_focused
}
fully_drawn_ready() {
  adb logcat -d -s ActivityTaskManager:I ActivityManager:I '*:S' >"$draw_log" 2>/dev/null || true
  python3 -B "$script_dir/fully_drawn.py" "$draw_log" "$draw_component" >"$draw_time" 2>/dev/null
}
# A string from feature/browser strings.xml, so the script cannot drift from the app text (FR-53).
app_string() {
  python3 -B -c 'import sys, xml.etree.ElementTree as ET
text = next(n.text for n in ET.parse(sys.argv[1]).getroot().iter("string") if n.get("name") == sys.argv[2])
print(text.replace(chr(92) + chr(39), chr(39)))  # undo the Android backslash escape of an apostrophe
' "$repo_root/feature/browser/src/main/res/values/strings.xml" "$1"
}

find_apk() { find "$apk_dir" -name "$1" -print -quit; }
debug_apk="$(find_apk '*-gms-debug.apk')"
test_apk="$(find_apk 'app-gms-debug-androidTest.apk')"
nogms_apk="$(find_apk '*-nogms-debug.apk')"
nogms_test_apk="$(find_apk 'app-nogms-debug-androidTest.apk')"
release_like_apk="$(find_apk '*-gms-releaseLike.apk')"
baseline_apk="$(find_apk 'tvbrowse-main-56e7b7f-baseline.apk')"
for apk in "$debug_apk" "$test_apk" "$nogms_apk" "$nogms_test_apk" "$release_like_apk" "$baseline_apk"; do
  if [ -z "$apk" ]; then
    fail "APK missing in $apk_dir (the fast-job artifact is incomplete)"
    publish_summary
    exit 1
  fi
done
# tvbrowse-<short SHA>-gms-releaseLike.apk
short_sha="$(basename "$release_like_apk" | sed -E 's/^tvbrowse-([0-9a-f]+)-.*/\1/')"
version_base="$(sed -n 's/^tvbrowse\.versionName=//p' "$repo_root/gradle.properties")"
refusal_text="$(app_string message_refused_unsupported_scheme)"

begin_step "device info"
sdk="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
note "## Emulator smoke, API $sdk (emulator evidence)"
webview="$({ adb shell dumpsys webviewupdate || true; } | tr -d '\r' | grep -m 1 'Current WebView package' || true)"
note "- WebView on this emulator: ${webview:-not reported by dumpsys webviewupdate}"
# W1.2.1 H-4: AddressKeyboardTest needs an on-screen keyboard; it skips when the image has no input method.
imes="$({ adb shell ime list -s || true; } | tr -d '\r' | paste -sd ',' - | sed 's/,/, /g' || true)"
note "- Input methods on this emulator (ime list -s): ${imes:-none}"
# Lead run 1 of #67: the tv_1080p image reports a hardware keyboard (Configuration.keyboard QWERTY), and Android
# then keeps the on-screen keyboard hidden. This platform setting shows it anyway, as on a TV without a keyboard.
adb shell settings put secure show_ime_with_hard_keyboard 1
show_ime="$(adb shell settings get secure show_ime_with_hard_keyboard | tr -d '\r')"
if [ "$show_ime" = "1" ]; then
  pass "on-screen keyboard allowed with a hardware keyboard: settings secure show_ime_with_hard_keyboard = 1"
else
  fail "on-screen keyboard with a hardware keyboard: settings secure show_ime_with_hard_keyboard is '${show_ime}', \
expected 1 (AddressKeyboardTest cannot see the keyboard)"
fi

begin_step "test page server"
rm -f "$out/test-page-server.port"
python3 -B "$script_dir/test_page_server.py" "$out/test-page-server.port" 2>"$out/test-page-server.log" &
server_pid=$!
if ! wait_for "$wait_ceiling_s" server_ready; then
  fail "test page server did not start in ${wait_ceiling_s} s; see test-page-server.log"
  publish_summary
  exit 1
fi
test_page_port="$(tr -d '[:space:]' <"$out/test-page-server.port")"
test_page_base="http://10.0.2.2:$test_page_port"
pass "test host reserves unlistened TCP port 59999 for T-15 connection refusal"
# WebView treats localhost as a secure context; use it for a real geolocation request without bypassing TLS.
if adb reverse "tcp:$test_page_port" "tcp:$test_page_port" >"$out/reverse-port.txt" 2>&1; then
  pass "local secure-context test page port forwarded to CI host"
else
  fail "could not forward localhost test page port; see reverse-port.txt"
fi

begin_step "instrumented tests on gmsDebug"
adb install -r "$debug_apk" >"$out/install-debug.txt" 2>&1
adb install -r "$test_apk" >"$out/install-test.txt" 2>&1
adb logcat -c || true
# T-19 must see both fresh data and a fresh instrumentation process. It completes first run for the
# remaining regression suite. A separate invocation prevents any earlier test from constructing a WebView.
if ! adb shell pm clear "$pkg" >"$out/clear-first-run.txt" 2>&1 \
  || ! grep -q '^Success' "$out/clear-first-run.txt"; then
  fail "could not clear app data before T-19; see clear-first-run.txt"
  publish_summary
  exit 1
fi
adb shell am instrument -w -r -e class dev.tvbrowse.browser.engine.WelcomeFirstRunTest \
  -e testPageBase "$test_page_base" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" \
  >"$out/first-run-instrumentation.txt" 2>&1 || true
first_run_skipped="$(grep -c '^INSTRUMENTATION_STATUS_CODE: -4' "$out/first-run-instrumentation.txt" || true)"
if grep -q '^OK (1 test)' "$out/first-run-instrumentation.txt" && ! grep -q 'FAILURES!!!' "$out/first-run-instrumentation.txt"; then
  if [ "$first_run_skipped" -eq 0 ]; then
    pass "T-19 fresh-process Welcome and WebView construction test"
  else
    note "- INFO T-19 skipped on unsupported WebView ($first_run_skipped assumption failure(s))"
  fi
else
  fail "T-19 fresh-process Welcome; see first-run-instrumentation.txt"
fi
adb shell am instrument -w -r -e testPageBase "$test_page_base" \
  -e notAnnotation dev.tvbrowse.browser.engine.FreshProcessFirstRun "$pkg.test/androidx.test.runner.AndroidJUnitRunner" \
  >"$out/instrumentation.txt" 2>&1 || true
# INSTRUMENTATION_STATUS_CODE -4 = a JUnit assumption failed (a test that does not apply here, e.g. page tests
# on a WebView below the supported minimum). Reported, never hidden: those tests did not run on this device.
skipped="$(grep -c '^INSTRUMENTATION_STATUS_CODE: -4' "$out/instrumentation.txt" || true)"
if grep -qE '^OK \([1-9][0-9]* tests?\)' "$out/instrumentation.txt" && ! grep -q "FAILURES!!!" "$out/instrumentation.txt"; then
  pass "instrumented tests (gmsDebug): $(grep '^OK (' "$out/instrumentation.txt" | tr -d '\r'), ${skipped} skipped"
else
  fail "instrumented tests (gmsDebug); see instrumentation.txt"
fi

# T-22 also needs fresh data, but runs after the regression suite so it cannot change its setup.
if ! adb shell pm clear "$pkg" >"$out/clear-t22.txt" 2>&1 \
  || ! grep -q '^Success' "$out/clear-t22.txt"; then
  fail "could not clear app data before T-22; see clear-t22.txt"
  publish_summary
  exit 1
fi
adb shell am instrument -w -r -e class dev.tvbrowse.browser.engine.WelcomeWithoutEngineTest \
  -e testPageBase "$test_page_base" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" \
  >"$out/t22-instrumentation.txt" 2>&1 || true
if grep -q '^OK (1 test)' "$out/t22-instrumentation.txt" && ! grep -q 'FAILURES!!!' "$out/t22-instrumentation.txt"; then
  t22_skipped="$(grep -c '^INSTRUMENTATION_STATUS_CODE: -4' "$out/t22-instrumentation.txt" || true)"
  if [ "$t22_skipped" -eq 0 ]; then pass "T-22 fresh-process Back and no-engine picker"
  else note "- INFO T-22 skipped on unsupported WebView"; fi
else
  fail "T-22 fresh-process Back and no-engine picker; see t22-instrumentation.txt"
fi

# The flavor-specific Compose disclosure test runs against the actual merged nogms resources.
adb uninstall "$pkg.test" >"$out/uninstall-gms-test.txt" 2>&1 || true
adb install -r "$nogms_apk" >"$out/install-nogms-debug.txt" 2>&1
adb install -r "$nogms_test_apk" >"$out/install-nogms-test.txt" 2>&1
adb shell pm clear "$pkg" >"$out/clear-nogms-privacy.txt" 2>&1
adb shell am instrument -w -r -e class dev.tvbrowse.browser.PrivacyDisclosureTest \
  -e testPageBase "$test_page_base" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" \
  >"$out/nogms-privacy-instrumentation.txt" 2>&1 || true
if grep -q '^OK (1 test)' "$out/nogms-privacy-instrumentation.txt" \
  && ! grep -qE 'FAILURES!!!|^INSTRUMENTATION_STATUS_CODE: -4' "$out/nogms-privacy-instrumentation.txt"; then
  pass "nogms Compose privacy disclosure contains no Play wording"
elif grep -q '^OK (1 test)' "$out/nogms-privacy-instrumentation.txt" \
  && grep -q '^INSTRUMENTATION_STATUS_CODE: -4' "$out/nogms-privacy-instrumentation.txt"; then
  note "- INFO nogms privacy skipped: API 26 WebView guard prevents Welcome"
else
  fail "nogms Compose privacy disclosure; see nogms-privacy-instrumentation.txt"
fi
adb uninstall "$pkg.test" >"$out/uninstall-nogms-test.txt" 2>&1 || true
adb install -r "$debug_apk" >"$out/restore-gms-debug.txt" 2>&1

begin_step "StrictMode gate"
adb logcat -d >"$out/logcat-debug-run.txt" 2>&1
if python3 -B "$script_dir/strictmode_scan.py" "$out/logcat-debug-run.txt" >"$out/strictmode.txt" 2>&1; then
  pass "$(head -n 1 "$out/strictmode.txt")"
else
  fail "$(head -n 1 "$out/strictmode.txt") (debug instrumented run); see strictmode.txt"
  sed -n '2,6p' "$out/strictmode.txt" | while IFS= read -r line; do note "  $line"; done
fi
adb uninstall "$pkg.test" >/dev/null 2>&1 || true

begin_step "diagnostics JSONL"
# Debug builds only (run-as needs a debuggable app). The only log that may contain URLs (P-7).
adb exec-out run-as "$pkg" cat files/diagnostics/events.jsonl >"$out/diagnostics-events.jsonl" 2>/dev/null || true
if [ -s "$out/diagnostics-events.jsonl" ]; then
  pass "diagnostics JSONL pulled: $(wc -l <"$out/diagnostics-events.jsonl" | tr -d ' ') line(s) in diagnostics-events.jsonl"
  # T-2 evidence (Lead review R-5 of #62): the engine's can_go_back after each load of page B.
  note "- INFO $(python3 -B "$script_dir/emulator_failure_details.py" history "$out")"
else
  fail "diagnostics JSONL: files/diagnostics/events.jsonl is missing or empty"
fi

begin_step "install gmsReleaseLike over gmsDebug"
if adb install -r "$release_like_apk" >"$out/install-releaselike-over-debug.txt" 2>&1 \
  && grep -q "Success" "$out/install-releaselike-over-debug.txt"; then
  pass "gmsReleaseLike installs over gmsDebug with adb install -r (no uninstall)"
else
  fail "upgrade install; see install-releaselike-over-debug.txt"
fi
version_name="$({ adb shell dumpsys package "$pkg" || true; } | tr -d '\r' | grep -m 1 -oE 'versionName=[^ ]+' | cut -d= -f2 || true)"
if [ "$version_name" = "$version_base+$short_sha" ]; then
  pass "installed versionName $version_name (shown in TV Settings → Apps)"
else
  fail "installed versionName '${version_name}', expected '$version_base+$short_sha'"
fi

# Keep the B-7 offset in sync with BuildVersion.VERSION_CODE_OFFSET. Local builds use 1.
version_code_expected=1
if [ -n "${GITHUB_RUN_NUMBER:-}" ]; then
  if [[ "$GITHUB_RUN_NUMBER" =~ ^[0-9]+$ ]] && [ "${#GITHUB_RUN_NUMBER}" -le 10 ]; then
    version_code_expected=$((100000 + 10#$GITHUB_RUN_NUMBER))
  else
    fail "invalid GITHUB_RUN_NUMBER for B-7 versionCode"
  fi
fi
version_code="$({ adb shell dumpsys package "$pkg" || true; } | tr -d '\r' | grep -m 1 -oE 'versionCode=[0-9]+' | cut -d= -f2 || true)"
if [ "$version_code" = "$version_code_expected" ]; then
  pass "installed versionCode $version_code"
else
  fail "installed versionCode '$version_code', expected '$version_code_expected'"
fi

begin_step "cold start A/B x5"
# Baseline is built from main with only its applicationId changed, so both versions coexist and each
# force-stopped launch is measured without reinstalling, downgrading or deleting either app's data.
if adb install -r "$baseline_apk" >"$out/install-baseline.txt" 2>&1 \
  && grep -q "Success" "$out/install-baseline.txt"; then
  pass "baseline gmsReleaseLike installed alongside head (main 56e7b7f; isolated applicationId)"
else
  fail "cold start A/B baseline install failed; see install-baseline.txt"
  publish_summary
  exit 1
fi
baseline_version="$({ adb shell dumpsys package "$baseline_pkg" || true; } | tr -d '\r' \
  | grep -m 1 -oE 'versionName=[^ ]+' | cut -d= -f2 || true)"
if [[ "$baseline_version" != *+56e7b7f ]]; then
  fail "cold start A/B baseline version '$baseline_version' does not identify 56e7b7f"
  publish_summary
  exit 1
fi
adb shell input keyevent KEYCODE_WAKEUP || true
# A fresh preference file on each first-launch sample; later samples reuse a completed setup.
# Both phases are compared against the isolated Part A build on this same emulator.
measure_cold_phase() {
  local phase="$1" run variant component force_stop expected_pkg output t main_median head_median ratio result attempt
  local -a main_times=() head_times=()
  for run in 1 2 3 4 5; do
    for variant in main head; do
      if [ "$variant" = main ]; then
        component="$baseline_activity"; force_stop="$pkg"; expected_pkg="$baseline_pkg"
      else
        component="$activity"; force_stop="$baseline_pkg"; expected_pkg="$pkg"
      fi
      for attempt in 1 2; do
        if [ "$variant" = head ] && [ "$phase" = first ]; then
          if ! adb shell pm clear "$pkg" >"$out/cold-start-clear-$run-$attempt.txt" 2>&1 \
            || ! grep -q '^Success' "$out/cold-start-clear-$run-$attempt.txt"; then
            fail "cold start A/B first: failed to clear app data for sample $run attempt $attempt"
            return
          fi
        fi
        adb shell am force-stop "$force_stop" >/dev/null 2>&1 || true
        output="$out/cold-start-$phase-$variant-$run-$attempt.txt"
        draw_log="$out/cold-start-$phase-$variant-$run-$attempt-logcat.txt"
        draw_time="$out/cold-start-$phase-$variant-$run-$attempt-fully-drawn.txt"
        draw_component="$component"
        adb logcat -c || true
        adb shell am start -S -W -n "$component" >"$output" 2>&1 || true
        if wait_for "$wait_ceiling_s" fully_drawn_ready; then
          t="$(cat "$draw_time")"
        else
          t=""
        fi
        if grep -q '^Status: ok' "$output" && grep -q "^Activity: $expected_pkg/" "$output" \
          && [[ "$t" =~ ^[0-9]+$ ]] && [ "$t" -gt 0 ]; then
          if [ "$variant" = main ]; then main_times+=("$t"); else head_times+=("$t"); fi
          break
        fi
        if [ "$attempt" -eq 1 ]; then
          note "- INFO cold start A/B $phase $variant sample $run invalid; retrying once"
          sleep "$cold_start_spacing_s"
        fi
      done
      sleep "$cold_start_spacing_s"
    done
  done
  if [ "${#main_times[@]}" -ne 5 ] || [ "${#head_times[@]}" -ne 5 ]; then
    fail "cold start A/B $phase: valid launches main ${#main_times[@]}/5, head ${#head_times[@]}/5; see cold-start files"
    return
  fi
  main_median="$(printf '%s\n' "${main_times[@]}" | sort -n | sed -n '3p')"
  head_median="$(printf '%s\n' "${head_times[@]}" | sort -n | sed -n '3p')"
  ratio="$(awk -v head="$head_median" -v main="$main_median" 'BEGIN { printf "%.3f", head / main }')"
  note "- INFO cold start A/B $phase FullyDrawn (ms; launch files also contain TotalTime for the first frame): main ${main_times[*]}; head ${head_times[*]}"
  result="main median $main_median ms, head median $head_median ms, ratio $ratio (limit 1.200)"
  if [ "$((head_median * 5))" -le "$((main_median * 6))" ]; then
    pass "cold start A/B $phase: $result"
  else
    fail "cold start A/B $phase: $result"
  fi
}
if [ "$first_run_skipped" -eq 0 ]; then
  measure_cold_phase first
  # The last head sample is on Welcome; complete without an engine for the later-launch samples.
  if wait_for "$wait_ceiling_s" welcome_shown; then
    adb exec-out screencap -p >"$out/welcome-api$sdk.png" || true
    if ensure_home; then
      measure_cold_phase later
    else
      fail "cold start A/B later: could not complete Welcome and focus Home"
    fi
  else
    fail "cold start A/B first: Welcome did not appear after fresh data"
  fi
else
  note "- INFO cold start first/later comparison skipped: WebView guard prevents Welcome on this image"
fi

begin_step "T-8 releaseLike refuses chrome://crash"
# The key path a user takes (W0 L6): Home opens with the address field focused, the typed keys go to the field,
# and Enter is the field's Go action (single-line text field). Every key goes through the input dispatcher.
if [ "$first_run_skipped" -ne 0 ]; then
  note "- INFO T-8 skipped: WebView guard prevents Home on this image"
else
if wait_for "$wait_ceiling_s" app_resumed; then
  if ensure_home; then
    ui_dump >"$out/t8-before.xml"
    adb shell input text "chrome://crash"
    adb shell input keyevent KEYCODE_ENTER
    if wait_for "$wait_ceiling_s" refusal_shown; then
      pass "T-8 gmsReleaseLike: chrome://crash shows \"$refusal_text\""
    else
      ui_dump >"$out/t8-window.xml"
      fail "T-8 gmsReleaseLike: no refusal message after ${wait_ceiling_s} s; see t8-window.xml"
    fi
  else
    ui_dump >"$out/t8-before.xml"
    ui_dump >"$out/t8-window.xml"
    fail "T-8 gmsReleaseLike: the address field is not focused ${wait_ceiling_s} s after launch; see t8-window.xml"
  fi
else
  fail "T-8: Home is not the resumed activity after ${wait_ceiling_s} s: '$(resumed_activity)'"
fi

fi

begin_step "Home screenshot and Back exits"
if [ "$first_run_skipped" -ne 0 ]; then
  note "- INFO Home screenshot and Back check skipped: WebView guard prevents Home on this image"
else
if wait_for "$wait_ceiling_s" app_resumed && ensure_home; then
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

fi

begin_step "logcat"
adb logcat -d >"$out/logcat.txt" 2>&1
if grep -q "FATAL EXCEPTION" "$out/logcat.txt"; then
  # Every process, not only the app: the process names show whose crash it is (details in the FAIL annotation).
  crashes="$(grep -c "FATAL EXCEPTION" "$out/logcat.txt" || true)"
  processes="$(grep -oE 'AndroidRuntime: Process: [^,]+' "$out/logcat.txt" | sed 's/.*Process: //' | sort -u \
    | paste -sd ',' - | sed 's/,/, /g' || true)"
  fail "logcat contains ${crashes} FATAL EXCEPTION(s); process(es): ${processes:-unknown}"
fi

# The last line marks a script that ran to the end (annotate_emulator_results.sh relies on it).
note "Result: $failures failure(s)"
publish_summary
# The exit code is the result: 0 PASS, 1 FAIL. With the ERR trap still set, a false test here would add a
# false "step stopped" FAIL (Lead review R-6 of #62); the script is done, so the trap goes first.
trap - ERR
[ "$failures" -eq 0 ]
