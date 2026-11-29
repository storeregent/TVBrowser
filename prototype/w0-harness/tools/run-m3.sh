#!/usr/bin/env bash
# M3a + M3b local-only device driver (also executed by the blocking emulator C-suite).
# Never changes Wi-Fi/airplane settings or fabricates OK timestamps.
set -uo pipefail
APP_ID="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-m3-run-$(date +%Y%m%d-%H%M%S)}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ACTIVITY="$APP_ID/dev.tvbrowse.w0harness.EntryActivity"
mkdir -p "$OUT"
: > "$OUT/results.tsv"
CAPTURE_PID=""
LONG_PRESS_OLD=""
finish() {
  local rc=$?
  if [ -n "$LONG_PRESS_OLD" ]; then
    if [ "$LONG_PRESS_OLD" = null ]; then timeout 15 adb shell settings delete secure long_press_timeout >/dev/null || true
    else timeout 15 adb shell settings put secure long_press_timeout "$LONG_PRESS_OLD" >/dev/null || true; fi
  fi
  if [ "$rc" != 0 ] && [ -n "${LOG:-}" ]; then
    echo "::error::M3 failure evidence ($LOG): $(tail -c 2800 "$LOG" 2>/dev/null | tr '\n' ' ')"
  fi
  if [ -n "$CAPTURE_PID" ]; then kill "$CAPTURE_PID" 2>/dev/null || true; wait "$CAPTURE_PID" 2>/dev/null || true; fi
  timeout 30 adb pull "/sdcard/Android/data/$APP_ID/files/w0logs/" "$OUT/w0logs/" >/dev/null 2>&1 || true
  python3 "$SCRIPT_DIR/bundle-evidence.py" "$OUT" --rc "$rc" || exit 1
  exit "$rc"
}
trap finish EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
hook() { timeout 20 adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p "$APP_ID" "$@" >> "$OUT/hooks.txt" 2>&1; }
capture() {
  if [ -n "$CAPTURE_PID" ]; then kill "$CAPTURE_PID" 2>/dev/null || true; wait "$CAPTURE_PID" 2>/dev/null || true; fi
  timeout 15 adb logcat -c || return 1
  LOG="$OUT/$1.txt"
  adb logcat -v time -s W0H:I '*:S' > "$LOG" 2>&1 &
  CAPTURE_PID=$!
}
wait_event() {
  local deadline=$((SECONDS + 25))
  while ! grep -q "\"event\":\"$1\"" "$LOG"; do
    if (( SECONDS >= deadline )); then echo "::error::M3 timeout waiting for $1 ($LOG)"; return 1; fi
    sleep 0.2
  done
}
assert_log() {
  local mode="$1"; shift
  if python3 "$SCRIPT_DIR/check-m3-log.py" "$LOG" "$mode" "$@"; then
    printf 'PASS\tC-%s-%s\n' "$mode" "$*" >> "$OUT/results.tsv"
  else
    printf 'FAIL\tC-%s-%s\n' "$mode" "$*" >> "$OUT/results.tsv"
    return 1
  fi
}
wait_count() {
  local event="$1" count="$2" deadline=$((SECONDS + 25))
  until [ "$(grep -c "\"event\":\"$event\"" "$LOG" || true)" -ge "$count" ]; do
    if (( SECONDS >= deadline )); then echo "::error::M3b timeout $event x$count"; return 1; fi
    sleep 0.2
  done
}
assert_m3b() {
  local mode="$1" status=PASS
  if ! python3 "$SCRIPT_DIR/check-m3b-log.py" "$LOG" "$mode"; then
    printf 'FAIL\tC-m3b-%s\n' "$mode" >> "$OUT/results.tsv"; return 1
  fi
  if [ "$mode" = sw ] && grep -q '"event":"SW_PROBE_SKIPPED"' "$LOG"; then status='NOT TESTED'; fi
  printf '%s\tC-m3b-%s\n' "$status" "$mode" >> "$OUT/results.tsv"
}
timeout 20 adb shell getprop > "$OUT/device-props.txt" || exit 1
timeout 20 adb shell am force-stop "$APP_ID" || exit 1
# Fresh process; pm clear is explicit/destructive, like the existing emulator suites.
# Preserve user logs before running; README warns about this.
timeout 20 adb shell pm clear "$APP_ID" >> "$OUT/device-props.txt" || exit 1
capture fresh || exit 1
timeout 20 adb shell am start -n "$ACTIVITY" >> "$OUT/hooks.txt" || exit 1
wait_event COLD_START_FIRST_FRAME || exit 1
hook -e w0h.action network_snapshot || exit 1
wait_event NETWORK_SNAPSHOT || exit 1
assert_log fresh || exit 1
hook -e w0h.action blocklist_snapshot || exit 1
wait_event TEST_BLOCKLIST_STATE || exit 1
assert_m3b defaults || exit 1
hook -e w0h.action airplane_test || exit 1
wait_event AIRPLANE_TEST || exit 1
assert_log airplane || exit 1
hook -e w0h.action set_safe_browsing -e w0h.value true || exit 1
hook -e w0h.action set_safe_browsing -e w0h.value false || exit 1
# Broadcast completion means the synchronous setting/readback log has been emitted.
sleep 0.5
assert_log safe || exit 1
for policy in 1 2 3; do
  hook -e w0h.action set_popup_policy -e w0h.value "$policy" || exit 1
  for scenario in same cross delayed blank redirect c30 opener; do
    capture "popup-$policy-$scenario" || exit 1
    hook -e w0h.action popup_scenario -e w0h.value "$scenario" || exit 1
    wait_event LAB_PAGE_READY || exit 1
    timeout 15 adb shell input keyevent 23 || exit 1 # REAL OK; own native timestamp
    wait_event POPUP_DECISION || exit 1
    if [ "$scenario" = cross ] || [ "$scenario" = redirect ]; then
      wait_event POPUP_CONFIRM_OFFERED || exit 1
      hook -e w0h.action popup_confirm -e w0h.value allow || exit 1
    fi
    if [ "$scenario" != delayed ] && [ "$scenario" != c30 ]; then
      wait_event POPUP_PAGE_FINISHED || exit 1
      if [ "$scenario" = opener ]; then
        if [ "$policy" = 3 ]; then wait_event POPUP_OPENER_UNAVAILABLE || exit 1
        else wait_event POPUP_OPENER_ROUNDTRIP || exit 1; fi
      fi
    fi
    if [ "$scenario" = redirect ]; then
      deadline=$((SECONDS + 25))
      until grep '"event":"POPUP_PAGE_FINISHED"' "$LOG" | grep -q 'https://w0-secondary.invalid/assets/m3/target.html'; do
        if (( SECONDS >= deadline )); then echo '::error::redirect target did not finish'; exit 1; fi
        sleep 0.2
      done
    fi
    assert_log popup "$policy" "$scenario" || exit 1
    timeout 15 adb exec-out screencap -p > "$OUT/popup-$policy-$scenario.png" || exit 1
    hook -e w0h.action popup_close || exit 1
  done
done
# Explicit deny branch (fresh opener, no approved cross origin).
capture cross-block || exit 1
hook -e w0h.action set_popup_policy -e w0h.value 1 || exit 1
hook -e w0h.action popup_scenario -e w0h.value cross || exit 1
wait_event LAB_PAGE_READY || exit 1
timeout 15 adb shell input keyevent 23 || exit 1
wait_event POPUP_CONFIRM_OFFERED || exit 1
hook -e w0h.action popup_confirm -e w0h.value block || exit 1
sleep 0.5
assert_log block || exit 1
# D-pad traversal proves every newly enabled Tests entry can receive focus.
capture tests-focus || exit 1
hook -e w0h.screen tests || exit 1
sleep 1
for _ in $(seq 1 45); do timeout 15 adb shell input keyevent 20 || exit 1; sleep 0.1; done
assert_log focus || exit 1
# Exercise ordinary tab exit/cleanup with an inert URL, never an external site.
hook -e w0h.action open_tab -e w0h.url about:blank || exit 1
hook -e w0h.action network_snapshot || exit 1
wait_event NETWORK_SNAPSHOT || exit 1
assert_log exit || exit 1
# R1: ordinary, non-lab navigation must retain pre-M3a same-view behavior.
# Capture AFTER lab exit, so no earlier lab decisions can satisfy/taint this check.
capture normal-blank || exit 1
hook -e w0h.action open_tab -e w0h.url https://appassets.androidplatform.net/assets/m3/normal-blank.html || exit 1
wait_event PAGE_FINISHED || exit 1
timeout 15 adb shell input keyevent 23 || exit 1
deadline=$((SECONDS + 25))
until grep '"event":"PAGE_FINISHED"' "$LOG" | grep -q '"url":"https://appassets.androidplatform.net/assets/m3/target.html"'; do
  if (( SECONDS >= deadline )); then echo '::error::normal target=_blank did not navigate'; exit 1; fi
  sleep 0.2
done
assert_log normal_blank || exit 1
echo '::notice::M3a C-suite complete: 28 blocking checks (including 21 popup cases and normal target=_blank)'

# M3b: all fake worker fetches are denied independently of list/client selection.
capture service-worker || exit 1
hook -e w0h.action sw_probe || exit 1
deadline=$((SECONDS + 25))
until grep -qE '"event":"SW_PROBE_(READY|SKIPPED)"' "$LOG"; do
  if (( SECONDS >= deadline )); then echo '::error::SW probe neither ready nor unsupported'; exit 1; fi
  sleep 0.2
done
if ! grep -q '"event":"SW_PROBE_SKIPPED"' "$LOG"; then
  hook -e w0h.action set_test_blocklist -e w0h.value false || exit 1
  hook -e w0h.action sw_run -e w0h.value client || exit 1
  wait_count SW_PROBE_RESULT 1 || exit 1
  hook -e w0h.action set_test_blocklist -e w0h.value true || exit 1
  hook -e w0h.action sw_run -e w0h.value no_client || exit 1
  wait_count SW_PROBE_RESULT 2 || exit 1
  hook -e w0h.action sw_run -e w0h.value client || exit 1
  wait_count SW_PROBE_RESULT 3 || exit 1
  hook -e w0h.action sw_stop || exit 1
  wait_event SW_PROBE_STOPPED || exit 1
fi
assert_m3b sw || exit 1
hook -e w0h.action set_test_blocklist -e w0h.value false || exit 1
capture cursor-page || exit 1
hook -e w0h.action cursor_page || exit 1
wait_event CURSOR_PAGE_READY || exit 1
# WebView page finished is not necessarily a compositor frame; capture screenshot
# and center after layout before starting either injection comparison.
timeout 15 adb exec-out screencap -p > "$OUT/cursor-target.png" || exit 1
sleep 0.5
for mode in synthetic_touch mouse_hover; do
  capture "cursor-$mode" || exit 1
  hook -e w0h.action cursor_mode -e w0h.value "$mode" || exit 1
  timeout 15 adb shell input keyevent 22 || exit 1
  timeout 15 adb shell input keyevent 21 || exit 1
  wait_event CURSOR_FRAME_STATS || exit 1
  hook -e w0h.action cursor_center || exit 1
  timeout 15 adb shell input keyevent 23 || exit 1
  wait_event CURSOR_INJECT || exit 1
  deadline=$((SECONDS + 25))
  until grep -q 'W0_CURSOR_CLICK' "$LOG"; do
    if (( SECONDS >= deadline )); then echo "::error::no DOM click in $mode"; exit 1; fi
    sleep 0.2
  done
  if [ "$mode" = synthetic_touch ]; then assert_m3b cursor_touch || exit 1
  else assert_m3b cursor_mouse || exit 1; fi
done
capture cursor-motion || exit 1
hook -e w0h.action cursor_center || exit 1
timeout 15 adb shell input keyevent 22 || exit 1
hook -e w0h.action cursor_move -e w0h.value 22:10 || exit 1
hook -e w0h.action cursor_move -e w0h.value 21:4 || exit 1
# Exercise edge clamping, then a second real key burst (no fake frame durations).
for _ in $(seq 1 24); do hook -e w0h.action cursor_move -e w0h.value 22:10 || exit 1; done
timeout 15 adb shell input keyevent 20 || exit 1
wait_event CURSOR_FRAME_STATS || exit 1
assert_m3b cursor_motion || exit 1
LONG_PRESS_OLD="$(timeout 15 adb shell settings get secure long_press_timeout | tr -d '\r')" || exit 1
[ -n "$LONG_PRESS_OLD" ] || exit 1
timeout 15 adb shell settings put secure long_press_timeout 650 || exit 1
capture cursor-keys || exit 1
N=0
for key in 23 66; do
  timeout 15 adb shell input keyevent --longpress "$key" || exit 1
  N=$((N + 1)); wait_count HUD_TOGGLED "$N" || exit 1
  sleep 0.3
  timeout 15 adb shell input keyevent 82 || exit 1
  N=$((N + 1)); wait_count HUD_TOGGLED "$N" || exit 1
  sleep 0.3
done
assert_m3b cursor_keys || exit 1
capture cursor-focus || exit 1
timeout 15 adb shell input keyevent 186 || exit 1 # KEYCODE_PROG_BLUE
wait_count CURSOR_TOGGLED 1 || exit 1
timeout 15 adb shell input keyevent 22 || exit 1
timeout 15 adb shell input keyevent 186 || exit 1
wait_count CURSOR_TOGGLED 2 || exit 1
assert_m3b cursor_focus || exit 1
capture m3b-exit || exit 1
hook -e w0h.action set_cursor -e w0h.value false || exit 1
hook -e w0h.action cursor_mode -e w0h.value synthetic_touch || exit 1
hook -e w0h.action open_tab -e w0h.url about:blank || exit 1
wait_event PAGE_FINISHED || exit 1
hook -e w0h.action blocklist_snapshot || exit 1
wait_event TEST_BLOCKLIST_STATE || exit 1
assert_m3b exit || exit 1
echo '::notice::M3b C-suite extension complete: 8 blocking checks (SW comparison NOT TESTED if unsupported); total 36'
