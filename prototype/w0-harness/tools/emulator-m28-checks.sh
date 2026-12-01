#!/usr/bin/env bash
# Verified remote path only. No touch, hooks, evaluateJavascript, or playback.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m28}"
MODE="${3:-both}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$OUT"
LOG_PID=''
cleanup() {
  local rc=$?
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo "- [x] M2.8 $MODE remote HUD/custom-view focus and key path (emulator only)" > "$OUT/SUMMARY.md"
    echo "::notice::M2.8 $MODE blocking remote gate PASS (emulator only; not playback)"
  else
    echo "- [ ] **FAIL** M2.8 $MODE remote gate" > "$OUT/SUMMARY.md"
    echo "::error::M2.8 $MODE gate failed"
    echo "::error::M28 remote-tail $(tail -c 1800 "$OUT/remote.txt" 2>/dev/null | tr '\n' ' ')"
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'echo "::error::M28 rc=$? line=$LINENO command=$BASH_COMMAND"' ERR
trap 'exit 143' TERM
trap 'exit 130' INT
# shellcheck source=m27-remote.sh
source "$SCRIPT_DIR/m27-remote.sh"
wait_log() {
  local pattern="$1" deadline=$((SECONDS + 40))
  until grep -q "$pattern" "$OUT/navigation.txt"; do
    if (( SECONDS >= deadline )); then echo "::error::M28 timeout $pattern"; return 1; fi
    sleep .1
  done
}
fresh_home() {
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  timeout 30 adb shell am force-stop "$PKG"
  timeout 30 adb shell pm clear "$PKG" > "$OUT/clear.txt"
  timeout 20 adb logcat -c
  adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
  LOG_PID=$!
  timeout 30 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/launch.txt"
  wait_log COLD_START_FIRST_FRAME
  expect_focus Example.com
}
if [ "$MODE" = a ] || [ "$MODE" = both ]; then
  fresh_home
  url_from_home 'https://appassets.androidplatform.net/assets/m27/timer.html'
  wait_log M27_TIMER_FIRED
  wait_log HOME_NAV_ROOT
  key 4
  expect_focus Example.com
  url_from_home 'https://appassets.androidplatform.net/assets/m28/slow.html'
  # FIRST dump after navigation OK/IME Done: no polling/retry may hide old HUD.
  timeout 20 adb shell uiautomator dump /sdcard/m28-first.xml > "$OUT/first-dump.txt" 2>&1
  timeout 20 adb pull /sdcard/m28-first.xml "$OUT/first-b.xml" >> "$OUT/first-dump.txt" 2>&1
  # Fail if fixture was not intercepted or response already returned. The UI
  # assertion must execute during the deliberate response delay, not after it.
  grep -q '"event":"M28_SLOW".*"phase":"begin"' "$OUT/navigation.txt"
  if grep -q '"event":"M28_SLOW".*"phase":"end"' "$OUT/navigation.txt"; then
    echo '::error::M28 first dump missed delay window'; exit 1
  fi
  python3 "$SCRIPT_DIR/check-m28.py" a "$OUT/first-b.xml" | tee "$OUT/a-assertion.txt"
  cp "$OUT/navigation.txt" "$OUT/a-navigation.txt"
  wait_log '"event":"PAGE_FINISHED".*m28/slow.html'
fi
if [ "$MODE" = b ] || [ "$MODE" = both ]; then
  fresh_home
  # M2.9 owns video keys; preserve this native delivery contract on no-video fallback.
  url_from_home 'https://appassets.androidplatform.net/assets/m29/fallback.html'
  wait_log '"event":"PAGE_FINISHED".*m29/fallback.html'
  key 82 # Menu hides HUD, focusing actual page (cursor OFF after clear)
  # Verify native page focus AND passive DOM focus, rather than guessing how
  # virtual HTML buttons are labelled by a particular uiautomator provider.
  for attempt in $(seq 1 8); do
    dump_ui
    label="$(python3 - "$OUT/navigation.txt" <<'PYFOCUS'
import json,sys
focus=''
for line in open(sys.argv[1]):
    try:
        row=json.loads(line[line.index('{'):]);message=row.get('data',{}).get('message','')
        if message.startswith('M28_PAGE_FOCUS '):focus=json.loads(message.split(' ',1)[1])['id']
    except (ValueError,KeyError):pass
print(focus)
PYFOCUS
)"
    echo "fullscreen-button attempt=$attempt DOM-focus=$label" >> "$OUT/remote.txt"
    case "$label" in
      fsbtn) break ;;
      play) key 21 ;;
      *) key 20 ;;
    esac
  done
  [ "$label" = fsbtn ] || { echo "::error::M28 no verified fullscreen button focus: $label"; exit 1; }
  python3 - "$OUT/ui.xml" <<'PY'
import sys,xml.etree.ElementTree as E
def page_focus(node, in_page=False):
    in_page=in_page or node.get('class')=='android.webkit.WebView'
    return (in_page and node.get('focused')=='true') or any(page_focus(c,in_page) for c in node)
assert page_focus(E.parse(sys.argv[1]).getroot()), 'native focus is not on page'
PY
  key 23 # native page focus + passive fsbtn evidence verified above
  wait_log FULLSCREEN_SHOW
  # Wait for the view's posted focus log, not a decoder/media event.
  sleep .3
  python3 "$SCRIPT_DIR/check-m28.py" focus "$OUT/navigation.txt" | tee "$OUT/focus-assertion.txt"
  key 22
  key 23
  wait_log '"event":"FULLSCREEN_KEY".*"keyCode":23.*"action":"UP"'
  # Chosen fullscreen hold policy: consume without HUD toggle or click replay.
  timeout 20 adb shell input keyevent --longpress 23
  key 4
  wait_log FULLSCREEN_HIDE
  wait_log FULLSCREEN_RETURN_FOCUS
  python3 "$SCRIPT_DIR/check-m28.py" keys "$OUT/navigation.txt" | tee "$OUT/keys-assertion.txt"
  python3 - "$OUT/navigation.txt" <<'PY'
import json,sys
rows=[]
for line in open(sys.argv[1]):
    try: rows.append(json.loads(line[line.index('{'):]))
    except ValueError:pass
for code in (22,23):
    assert any(r.get('event')=='FULLSCREEN_MEDIA' and r['data'].get('keyCode')==code and
               r['data'].get('found') is False and r['data'].get('fallback') is True for r in rows), 'no truthful no-video fallback'
PY

  # This path entered with hidden HUD; page must own focus again on Back.
  dump_ui
  python3 - "$OUT/ui.xml" <<'PY'
import sys,xml.etree.ElementTree as E
def page_focus(node, in_page=False):
    in_page=in_page or node.get('class')=='android.webkit.WebView'
    return (in_page and node.get('focused')=='true') or any(page_focus(c,in_page) for c in node)
assert page_focus(E.parse(sys.argv[1]).getroot()), 'page did not regain focus'
PY
fi
