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
cleanup() {
  local rc=$?
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.10 remote OK toggles twice, +/-10 seek outcomes, Back focus (emulator JS state, not frames)' > "$OUT/SUMMARY.md"
    echo '::notice::M2.10 blocking OUTCOME gate PASS: paused toggles twice, right/left currentTime moves >=5s, Back returns focus'
  else
    echo '- [ ] **FAIL** M2.10 fullscreen media OUTCOME gate' > "$OUT/SUMMARY.md"
    echo "::error::M210 failed: $(tail -c 1600 "$OUT/remote.txt" 2>/dev/null | tr '\n' ' ')"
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
native_page_focus() {
  local attempt
  # Never trust DOM activeElement while the HUD owns native focus.
  # Six Down presses maximum, with a fresh dump before each decision.
  for attempt in 0 1 2 3 4 5 6; do
    dump_ui
    if python3 "$SCRIPT_DIR/check-m210.py" native-page "$OUT/ui.xml"; then
      echo "native-page verified after $attempt Down presses" >> "$OUT/remote.txt"
      return 0
    fi
    echo "native-page absent attempt=$attempt; Down only (HUD retained)" >> "$OUT/remote.txt"
    [ "$attempt" = 6 ] || key 20
  done
  echo '::error::M210 native page focus not reached after six Down presses'
  return 1
}
page_button() {
  local expected="$1" label attempt
  for attempt in $(seq 1 8); do
    native_page_focus
    label="$(python3 - "$OUT/navigation.txt" <<'PYFOCUS'
import json,sys
focus=''
for line in open(sys.argv[1]):
    try:
        row=json.loads(line[line.index('{'):]);msg=row.get('data',{}).get('message','')
        if msg.startswith('M28_PAGE_FOCUS '):focus=json.loads(msg.split(' ',1)[1])['id']
    except (ValueError,KeyError):pass
print(focus)
PYFOCUS
)"
    echo "button=$expected attempt=$attempt focus=$label" >> "$OUT/remote.txt"
    [ "$label" != "$expected" ] || break
    case "$label:$expected" in fsbtn:play) key 22 ;; play:fsbtn) key 21 ;; *) key 20 ;; esac
  done
  [ "$label" = "$expected" ] || { echo "::error::M210 could not verify $expected focus"; return 1; }
  python3 - "$OUT/ui.xml" <<'PY'
import sys,xml.etree.ElementTree as E
def focused(n,page=False):
    page=page or n.get('class')=='android.webkit.WebView'
    return (page and n.get('focused')=='true') or any(focused(c,page) for c in n)
assert focused(E.parse(sys.argv[1]).getroot()),'native focus not in page'
PY
  key 23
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
python3 - "$OUT/ui.xml" <<'PYEXIT'
import sys,xml.etree.ElementTree as E
def focused(n,page=False):
    page=page or n.get('class')=='android.webkit.WebView'
    return (page and n.get('focused')=='true') or any(focused(c,page) for c in n)
assert focused(E.parse(sys.argv[1]).getroot()),'page focus not returned'
PYEXIT
