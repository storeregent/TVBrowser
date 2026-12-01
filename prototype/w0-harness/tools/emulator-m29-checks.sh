#!/usr/bin/env bash
# Browser action path: only real remote keys. JS in the page is passive evidence.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m29}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$OUT"
LOG_PID=''
cleanup() {
  local rc=$?
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.9 remote OK toggles twice, +/-10 seek outcomes, Back focus (emulator JS state, not frames)' > "$OUT/SUMMARY.md"
    echo '::notice::M2.9 blocking OUTCOME gate PASS: paused toggles twice, right/left currentTime moves >=5s, Back returns focus'
  else
    echo '- [ ] **FAIL** M2.9 fullscreen media OUTCOME gate' > "$OUT/SUMMARY.md"
    echo "::error::M29 failed: $(tail -c 1600 "$OUT/remote.txt" 2>/dev/null | tr '\n' ' ')"
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'echo "::error::M29 rc=$? line=$LINENO command=$BASH_COMMAND"' ERR
trap 'exit 143' TERM
trap 'exit 130' INT
# shellcheck source=m27-remote.sh
source "$SCRIPT_DIR/m27-remote.sh"
wait_log() {
  local pattern="$1" deadline=$((SECONDS + 30))
  until grep -q "$pattern" "$OUT/navigation.txt"; do
    if (( SECONDS >= deadline )); then echo "::error::M29 missing $pattern"; return 1; fi
    sleep .1
  done
}
page_button() {
  local expected="$1" label attempt
  for attempt in $(seq 1 8); do
    dump_ui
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
  [ "$label" = "$expected" ] || { echo "::error::M29 could not verify $expected focus"; return 1; }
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
  key "$code"
  python3 "$SCRIPT_DIR/check-m29.py" outcome "$OUT/navigation.txt" "$OUT/$name-before.json" "$assertion" | tee "$OUT/$name-outcome.txt"
}
timeout 30 adb shell am force-stop "$PKG"
timeout 30 adb shell pm clear "$PKG" > "$OUT/clear.txt"
timeout 20 adb logcat -c
adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
LOG_PID=$!
timeout 30 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/launch.txt"
wait_log COLD_START_FIRST_FRAME
url_from_home 'https://appassets.androidplatform.net/assets/m27/video-local.html'
wait_log '"event":"PAGE_FINISHED".*m27/video-local.html'
key 82
page_button play
python3 "$SCRIPT_DIR/check-m29.py" ready "$OUT/navigation.txt" | tee "$OUT/ready.txt"
page_button fsbtn
wait_log FULLSCREEN_SHOW
wait_log 'M29_STATE.*fullscreen\\":true'
action ok-first 23 toggle
action ok-second 23 toggle
# Explicit pause stabilizes seek measurement; real rewind keys put timeline in
# a safe range, never a JS/adb action hook. Assertions are unchanged at +/-5s.
action media-pause 127 pause
for attempt in 1 2 3; do
  time_value="$(python3 - "$OUT/navigation.txt" "$SCRIPT_DIR" <<'PY'
import sys
sys.path.insert(0,sys.argv[2])
import importlib.util
s=importlib.util.spec_from_file_location('m29',sys.argv[2]+'/check-m29.py');m=importlib.util.module_from_spec(s);s.loader.exec_module(m)
print(m.states(sys.argv[1])[-1]['currentTime'])
PY
)"
  if python3 - "$time_value" <<'PY'
import sys
sys.exit(0 if float(sys.argv[1])<=12 else 1)
PY
  then break; fi
  key 89
  sleep .5
done
action seek-right 22 right
action seek-left 21 left
# Allow the browser promise/result callback to be logged, then verify native JS
# result fields as well as the independently observed page state above.
wait_log '"event":"FULLSCREEN_MEDIA".*"keyCode":21.*"action":"rewind"'
python3 "$SCRIPT_DIR/check-m29.py" media "$OUT/navigation.txt" | tee "$OUT/media-results.txt"
key 4
wait_log FULLSCREEN_HIDE
wait_log FULLSCREEN_RETURN_FOCUS
dump_ui
python3 - "$OUT/ui.xml" <<'PY'
import sys,xml.etree.ElementTree as E
def focused(n,page=False):
    page=page or n.get('class')=='android.webkit.WebView'
    return (page and n.get('focused')=='true') or any(focused(c,page) for c in n)
assert focused(E.parse(sys.argv[1]).getroot()),'page focus not returned'
PY
