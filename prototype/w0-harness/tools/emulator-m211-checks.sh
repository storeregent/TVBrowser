#!/usr/bin/env bash
# M2.11 blocking emulator gate:
# 1) Arm P1 recorder via "P1 sleep/wake trials (local clip)" (HUD visible), enter fullscreen,
#    advance debug-only reducer clock >=120 s (no wall-clock wait), press Right, assert one
#    P1_TRIAL with firstKeyReachedApp=true and drop=false plus non-focusable counter update.
# The armed M2.9 / M2.10 reruns (observational-only proof) are separate explicit workflow lines,
# each verified with `check-m211.py verify-armed`.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m211}"
EXPECTED_SHA="${3:?built SHA required}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$OUT"
LOG_PID=''
HUD_DOWN_OFFSET=''
REPRESS_USED=0

focused_nodes() {
  if [ -f "$OUT/ui.xml" ]; then
    python3 "$SCRIPT_DIR/check-m210.py" focused-nodes "$OUT/ui.xml" 2>/dev/null || echo '<invalid-ui.xml>'
  else
    echo '<no-ui.xml>'
  fi
}

cleanup() {
  local rc=$?
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    {
      echo '- [x] M2.11 P1_TRIAL (>=120s debug clock, Right -> forward, firstKeyReachedApp=true, 0 drops, counter updated)'
      echo '- [x] M2.11.1 force-stop while armed -> next cold start logs P1_TRIAL drop process_restarted (trial 2, drops 1, new session)'
    } > "$OUT/SUMMARY.md"
    echo '::notice::M2.11 blocking P1_TRIAL gate PASS (emulator only; debug clock, not physical sleep/wake)'
  else
    echo '- [ ] **FAIL** M2.11 P1 trial recorder / armed gate check' > "$OUT/SUMMARY.md"
    echo "::error::M211 failed (focused=[$(focused_nodes)]): $(tail -c 1400 "$OUT/remote.txt" 2>/dev/null | tr '\n' ' ')"
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'echo "::error::M211 rc=$? line=$LINENO command=$BASH_COMMAND"' ERR
trap 'exit 143' TERM
trap 'exit 130' INT

# shellcheck source=m27-remote.sh
source "$SCRIPT_DIR/m27-remote.sh"

wait_log() {
  local pattern="$1" deadline=$((SECONDS + 30))
  until grep -q "$pattern" "$OUT/navigation.txt"; do
    if (( SECONDS >= deadline )); then echo "::error::M211 missing $pattern"; return 1; fi
    sleep .1
  done
}

wait_key_event() {
  local code="$1" offset="$2" deadline=$((SECONDS + 10))
  until python3 "$SCRIPT_DIR/check-m210.py" key-seen "$OUT/navigation.txt" "$offset" "$code"; do
    if (( SECONDS >= deadline )); then
      dump_ui || true
      echo "::error::M211 missing KEY_EVENT keyCode=$code after offset=$offset"
      return 1
    fi
    sleep .1
  done
}

step_key() {
  local code="$1" mode="${2:-none}" offset deadline payload
  [ -f "$OUT/navigation.txt" ] || : > "$OUT/navigation.txt"
  offset="$(wc -c < "$OUT/navigation.txt" | tr -d ' ')"
  if [ -f "$OUT/ui.xml" ]; then cp -f "$OUT/ui.xml" "$OUT/ui.prev.xml"; else rm -f "$OUT/ui.prev.xml"; fi
  key "$code"
  wait_key_event "$code" "$offset" || return 1
  deadline=$((SECONDS + 5))
  while true; do
    dump_ui || return 1
    if python3 "$SCRIPT_DIR/check-m210.py" step-changed "$OUT/navigation.txt" "$offset" "$OUT/ui.prev.xml" "$OUT/ui.xml"; then
      return 0
    fi
    if (( SECONDS >= deadline )); then
      if [ "$mode" = "setup_nav" ] && [ "${REPRESS_USED:-1}" -eq 0 ] && \
         python3 "$SCRIPT_DIR/check-m210.py" can-repress "$OUT/navigation.txt" "$offset" "$code"; then
        REPRESS_USED=1
        payload="$(python3 -c 'import json,sys; print(json.dumps({"keyCode":int(sys.argv[1]),"reason":"no_focusin_with_webview_focus"}))' "$code")"
        echo "::warning::M211_SETUP_REPRESS $payload"
        step_key "$code" none
        return $?
      fi
      echo "::error::M211 keyCode=$code after offset=$offset produced no focus change"
      return 1
    fi
    sleep .2
  done
}

native_page_focus() {
  local attempt
  dump_ui || return 1
  for attempt in 0 1 2 3 4 5 6; do
    if python3 "$SCRIPT_DIR/check-m210.py" native-page "$OUT/ui.xml"; then
      return 0
    fi
    if [ "$attempt" = 6 ]; then break; fi
    if [ -z "${HUD_DOWN_OFFSET:-}" ]; then
      [ -f "$OUT/navigation.txt" ] || : > "$OUT/navigation.txt"
      HUD_DOWN_OFFSET="$(wc -c < "$OUT/navigation.txt" | tr -d ' ')"
    fi
    step_key 20 || return 1
  done
  echo "::error::M211 native page focus not reached"
  return 1
}

page_button() {
  local expected="$1" label='' attempt code offset deadline
  HUD_DOWN_OFFSET=''
  REPRESS_USED=0
  native_page_focus || return 1
  if [ -n "$HUD_DOWN_OFFSET" ]; then
    deadline=$((SECONDS + 3))
    until python3 "$SCRIPT_DIR/check-m210.py" page-ready "$OUT/navigation.txt" "$HUD_DOWN_OFFSET"; do
      if (( SECONDS >= deadline )); then return 1; fi
      sleep .1
    done
    sleep 0.5
  fi
  for attempt in $(seq 1 8); do
    label="$(python3 - "$OUT/navigation.txt" <<'PYFOCUS'
import json,sys
focus=''
for line in open(sys.argv[1],errors='replace'):
    try:
        row=json.loads(line[line.index('{'):]);msg=row.get('data',{}).get('message','')
        if msg.startswith('M28_PAGE_FOCUS '):focus=json.loads(msg.split(' ',1)[1])['id']
    except (ValueError,KeyError):pass
print(focus)
PYFOCUS
)"
    [ "$label" != "$expected" ] || break
    case "$label:$expected" in fsbtn:play) code=22 ;; play:fsbtn) code=21 ;; *) code=20 ;; esac
    step_key "$code" setup_nav || return 1
  done
  [ "$label" = "$expected" ] || { echo "::error::M211 could not verify $expected focus"; return 1; }
  python3 "$SCRIPT_DIR/check-m210.py" native-page "$OUT/ui.xml"
  offset="$(wc -c < "$OUT/navigation.txt" | tr -d ' ')"
  key 23
  wait_key_event 23 "$offset"
}

timeout 30 adb shell am force-stop "$PKG"
timeout 30 adb shell pm clear "$PKG" > "$OUT/clear.txt"
timeout 20 adb logcat -c
adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
LOG_PID=$!
timeout 30 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/launch.txt"
wait_log COLD_START_FIRST_FRAME

W0H_P1_ENTRY='P1 sleep/wake trials (local clip)' local_video_from_home
wait_log '"event":"P1_ARMED"'
wait_log '"event":"PAGE_FINISHED".*m27/video-local.html'
dump_ui
python3 - "$OUT/ui.xml" <<'PYHUD'
import sys,xml.etree.ElementTree as E
texts=[n.get('text','') for n in E.parse(sys.argv[1]).iter('node')]
assert 'Back' in texts and 'Reload' in texts,('P1 sleep/wake entry did not keep visible HUD',texts)
PYHUD

page_button play
python3 "$SCRIPT_DIR/check-m29.py" ready "$OUT/navigation.txt" > "$OUT/ready.txt"
page_button fsbtn
wait_log FULLSCREEN_READY
wait_log 'M29_STATE.*fullscreen\\":true'
python3 "$SCRIPT_DIR/check-m291.py" seekable "$OUT/navigation.txt" > "$OUT/seekable.txt"

# Ensure timeline has >=10 s headroom BEFORE advancing the >=120 s idle clock.
for _ in 1 2 3; do
  t_now="$(python3 - "$OUT/navigation.txt" "$SCRIPT_DIR" <<'PYT'
import importlib.util,sys
s=importlib.util.spec_from_file_location('m29',sys.argv[2]+'/check-m29.py');m=importlib.util.module_from_spec(s);s.loader.exec_module(m)
print(m.states(sys.argv[1])[-1]['currentTime'])
PYT
)"
  if python3 - "$t_now" <<'PYOK'
import sys
sys.exit(0 if float(sys.argv[1])<=12 else 1)
PYOK
  then break; fi
  key 89
  sleep .5
done

timeout 20 adb shell am broadcast \
  -a dev.tvbrowse.w0harness.DEBUG_P1_CLOCK \
  --el advance_ms 125000 \
  -p "$PKG" > "$OUT/debug-clock.txt"
wait_log '"event":"P1_DEBUG_CLOCK"'

python3 "$SCRIPT_DIR/check-m29.py" before "$OUT/navigation.txt" "$OUT/p1-right-before.json"
key 22
python3 "$SCRIPT_DIR/check-m29.py" outcome "$OUT/navigation.txt" "$OUT/p1-right-before.json" right > "$OUT/p1-right-outcome.txt"
wait_log '"event":"P1_TRIAL"'

# Pause video on a still frame before uiautomator dump so 30fps frames never stall UiAutomation idle wait.
python3 "$SCRIPT_DIR/check-m29.py" before "$OUT/navigation.txt" "$OUT/p1-pause-before.json"
key 127
python3 "$SCRIPT_DIR/check-m29.py" outcome "$OUT/navigation.txt" "$OUT/p1-pause-before.json" pause > "$OUT/p1-pause-outcome.txt"
dump_ui
cp "$OUT/ui.xml" "$OUT/ui-fullscreen-after.xml"
python3 "$SCRIPT_DIR/check-m211.py" verify-trial \
  "$OUT/navigation.txt" \
  "$OUT/ui-fullscreen-after.xml" \
  "$EXPECTED_SHA" | tee "$OUT/p1-trial.json"

key 4
wait_log FULLSCREEN_HIDE
wait_log FULLSCREEN_RETURN_FOCUS

# M2.11.1 F1: process death while armed must surface as a process_restarted drop
# on the next cold start (force-stop is not a clean exit, so the series stays armed).
timeout 30 adb shell am force-stop "$PKG"
timeout 30 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/relaunch.txt"
wait_log 'process_restarted'
python3 "$SCRIPT_DIR/check-m211.py" verify-restart "$OUT/navigation.txt" | tee "$OUT/p1-restart.json"

kill "$LOG_PID" 2>/dev/null || true
wait "$LOG_PID" 2>/dev/null || true
LOG_PID=''
