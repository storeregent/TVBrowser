#!/usr/bin/env bash
# Browser action path: only real remote keys. JS in the page is passive evidence.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m210}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODE="${3:-pre-IME + activity}"
EXPECTED_SHA="${4:?built SHA required}"
STAGE=pre_ime
[ "$MODE" != "activity only" ] || STAGE=activity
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
focus_diag() {
  if [ -f "$OUT/navigation.txt" ]; then
    python3 "$SCRIPT_DIR/check-m210.py" focus-diag "$OUT/navigation.txt" 2>/dev/null || echo '<diag-unavailable>'
  else
    echo '<no-navigation.txt>'
  fi
}
cleanup() {
  local rc=$?
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.10 remote OK toggles twice, +/-10 seek outcomes, Back focus (emulator JS state, not frames)' > "$OUT/SUMMARY.md"
    echo '::notice::M2.10 blocking OUTCOME gate PASS: paused toggles twice, right/left currentTime moves >=5s, Back returns focus'
  else
    echo '- [ ] **FAIL** M2.10 fullscreen media OUTCOME gate' > "$OUT/SUMMARY.md"
    echo "::error::M210 failed (focused=[$(focused_nodes)]): $(tail -c 1400 "$OUT/remote.txt" 2>/dev/null | tr '\n' ' ')"
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'echo "::error::M210 rc=$? line=$LINENO command=$BASH_COMMAND"' ERR
trap 'exit 143' TERM
trap 'exit 130' INT
# shellcheck source=m27-remote.sh
source "$SCRIPT_DIR/m27-remote.sh"
wait_log() {
  local pattern="$1" deadline=$((SECONDS + 30))
  until grep -q "$pattern" "$OUT/navigation.txt"; do
    if (( SECONDS >= deadline )); then echo "::error::M210 missing $pattern"; return 1; fi
    sleep .1
  done
}
wait_key_event() {
  local code="$1" offset="$2" deadline=$((SECONDS + ${M210_KEY_WAIT_S:-10}))
  until python3 "$SCRIPT_DIR/check-m210.py" key-seen "$OUT/navigation.txt" "$offset" "$code"; do
    if (( SECONDS >= deadline )); then
      dump_ui || true
      echo "::error::M210 missing KEY_EVENT keyCode=$code after offset=$offset; focused=[$(focused_nodes)]"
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
  deadline=$((SECONDS + ${M210_SETTLE_WAIT_S:-5}))
  while true; do
    dump_ui || return 1
    if python3 "$SCRIPT_DIR/check-m210.py" step-changed "$OUT/navigation.txt" "$offset" "$OUT/ui.prev.xml" "$OUT/ui.xml"; then
      echo "step_key code=$code offset=$offset focused=[$(focused_nodes)]" >> "$OUT/remote.txt"
      return 0
    fi
    if (( SECONDS >= deadline )); then
      if [ "$mode" = "setup_nav" ] && [ "${REPRESS_USED:-1}" -eq 0 ] && \
         python3 "$SCRIPT_DIR/check-m210.py" can-repress "$OUT/navigation.txt" "$offset" "$code"; then
        REPRESS_USED=1
        payload="$(python3 -c 'import json,sys; print(json.dumps({"keyCode":int(sys.argv[1]),"reason":"no_focusin_with_webview_focus"}))' "$code")"
        echo "$payload" >> "$OUT/represses.jsonl"
        echo "M210_SETUP_REPRESS $payload" >> "$OUT/remote.txt"
        echo "::warning::M210_SETUP_REPRESS $payload"
        step_key "$code" none
        return $?
      fi
      echo "::error::M210 keyCode=$code after offset=$offset produced no focus event or dump change; focused=[$(focused_nodes)] diag=$(focus_diag)"
      return 1
    fi
    sleep .2
  done
}
wait_page_ready() {
  local offset="$1" wait_s="${M210_READY_WAIT_S:-3}" settle_s="${M210_READY_SETTLE_S:-0.5}" deadline
  deadline=$((SECONDS + wait_s))
  until python3 "$SCRIPT_DIR/check-m210.py" page-ready "$OUT/navigation.txt" "$offset"; do
    if (( SECONDS >= deadline )); then
      dump_ui || true
      echo "::error::M210 page not ready within ${wait_s}s after HUD Down (offset=$offset); focused=[$(focused_nodes)] diag=$(focus_diag)"
      return 1
    fi
    sleep .1
  done
  sleep "$settle_s"
}
native_page_focus() {
  local attempt
  # Never trust DOM activeElement while the HUD owns native focus.
  # Move from the HUD to the page with bounded Down until strict native_page passes.
  dump_ui || return 1
  for attempt in 0 1 2 3 4 5 6; do
    if python3 "$SCRIPT_DIR/check-m210.py" native-page "$OUT/ui.xml"; then
      echo "native-page verified after $attempt Down presses; focused=[$(focused_nodes)]" | tee -a "$OUT/remote.txt"
      return 0
    fi
    echo "native-page absent attempt=$attempt focused=[$(focused_nodes)]; Down only (HUD retained)" | tee -a "$OUT/remote.txt"
    if [ "$attempt" = 6 ]; then break; fi
    if [ -z "${HUD_DOWN_OFFSET:-}" ]; then
      [ -f "$OUT/navigation.txt" ] || : > "$OUT/navigation.txt"
      HUD_DOWN_OFFSET="$(wc -c < "$OUT/navigation.txt" | tr -d ' ')"
    fi
    step_key 20 || return 1
  done
  echo "::error::M210 native page focus not reached after six Down presses; focused=[$(focused_nodes)]"
  return 1
}
page_button() {
  local expected="$1" label='' attempt code offset
  HUD_DOWN_OFFSET=''
  REPRESS_USED=0
  native_page_focus || return 1
  if [ -n "$HUD_DOWN_OFFSET" ]; then
    wait_page_ready "$HUD_DOWN_OFFSET" || return 1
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
    echo "button=$expected attempt=$attempt focus=$label focused=[$(focused_nodes)]" >> "$OUT/remote.txt"
    [ "$label" != "$expected" ] || break
    case "$label:$expected" in fsbtn:play) code=22 ;; play:fsbtn) code=21 ;; *) code=20 ;; esac
    step_key "$code" setup_nav || return 1
  done
  if [ "$label" != "$expected" ]; then
    echo "::error::M210 could not verify $expected focus (last=$label); focused=[$(focused_nodes)]"
    return 1
  fi
  if ! python3 "$SCRIPT_DIR/check-m210.py" native-page "$OUT/ui.xml"; then
    echo "::error::M210 native focus left page before $expected OK; focused=[$(focused_nodes)]"
    return 1
  fi
  [ -f "$OUT/navigation.txt" ] || : > "$OUT/navigation.txt"
  offset="$(wc -c < "$OUT/navigation.txt" | tr -d ' ')"
  key 23
  wait_key_event 23 "$offset" || return 1
}
action() {
  local name="$1" code="$2" assertion="$3"
  python3 "$SCRIPT_DIR/check-m29.py" before "$OUT/navigation.txt" "$OUT/$name-before.json"
  python3 "$SCRIPT_DIR/check-m210.py" count "$OUT/navigation.txt" "$OUT/$name-count.txt"
  key "$code"
  python3 "$SCRIPT_DIR/check-m29.py" outcome "$OUT/navigation.txt" "$OUT/$name-before.json" "$assertion" | tee "$OUT/$name-outcome.txt"
  # Wait for the asynchronous result and settle before counting: no duplicate action may hide.
  sleep .5
  python3 "$SCRIPT_DIR/check-m210.py" press "$OUT/navigation.txt" "$OUT/$name-count.txt" "$code" "$STAGE" | tee "$OUT/$name-route.txt"
}

timeout 30 adb shell am force-stop "$PKG"
timeout 30 adb shell pm clear "$PKG" > "$OUT/clear.txt"
timeout 20 adb logcat -c
adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
LOG_PID=$!
timeout 30 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/launch.txt"
wait_log COLD_START_FIRST_FRAME
if [ "$MODE" = 'activity only' ]; then
  # Real Settings row, remote-only. No preferences/adb action/JS test bypass.
  expect_focus Example.com
  for step in $(seq 1 12); do
    echo "Settings navigation step=$step" >> "$OUT/remote.txt"
    dump_ui
    label="$(focused)"; label="${label%%|*}"
    case "$label" in
      Settings) break ;;
      Example.com|Go) key 19 ;;
      URL) key 20 ;;
      Device\ Info|Logs) key 22 ;;
      Tests|Mark\ step) key 21 ;;
      *) echo "::error::M210 Settings navigation unknown $label"; exit 1 ;;
    esac
  done
  ok Settings
  ok 'Fullscreen key entry'
  key 4
  expect_focus Example.com
fi
local_video_from_home
wait_log '"event":"PAGE_FINISHED".*m27/video-local.html'
# Founder path must retain the visible HUD. Never press Menu here.
dump_ui
python3 - "$OUT/ui.xml" <<'PYHUD'
import sys,xml.etree.ElementTree as E
texts=[n.get('text','') for n in E.parse(sys.argv[1]).iter('node')]
assert 'Back' in texts and 'Reload' in texts,('Tests path did not have visible HUD',texts)
PYHUD
page_button play
python3 "$SCRIPT_DIR/check-m210.py" hud-down "$OUT/navigation.txt" | tee "$OUT/hud-down-focus.txt"
python3 "$SCRIPT_DIR/check-m29.py" ready "$OUT/navigation.txt" | tee "$OUT/ready.txt"
page_button fsbtn
wait_log FULLSCREEN_READY
wait_log 'M29_STATE.*fullscreen\\":true'
python3 "$SCRIPT_DIR/check-m210.py" ready "$OUT/navigation.txt" "$EXPECTED_SHA" "$MODE" | tee "$OUT/banner.txt"
python3 "$SCRIPT_DIR/check-m291.py" seekable "$OUT/navigation.txt" | tee "$OUT/seekable.txt"
action ok-first 23 toggle
action seek-right 22 right
action seek-left 21 left
action ok-second 23 toggle
python3 "$SCRIPT_DIR/check-m29.py" media "$OUT/navigation.txt" | tee "$OUT/media-results.txt"
key 4
wait_log FULLSCREEN_HIDE
wait_log FULLSCREEN_RETURN_FOCUS
python3 "$SCRIPT_DIR/check-m210.py" back "$OUT/navigation.txt" | tee "$OUT/back.txt"
dump_ui
if ! python3 "$SCRIPT_DIR/check-m210.py" native-page "$OUT/ui.xml"; then
  echo "::error::M210 page focus not returned after Back; focused=[$(focused_nodes)]"
  exit 1
fi
