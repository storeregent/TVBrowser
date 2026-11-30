#!/usr/bin/env bash
# M2.6 blocking OFFLINE emulator-only main-frame 404 + Home overlay evidence.
# Assertion failures are mirrored to annotations for restricted-network reviews.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m26}"
BASE=https://appassets.androidplatform.net/assets
mkdir -p "$OUT"
PID=""
cleanup() {
  local rc=$?
  if [ -n "$PID" ]; then kill "$PID" 2>/dev/null || true; wait "$PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.6 local emulator: Home overlay, HTTP 404 panel, URL/code/Retry/Home, main-frame logs/timing, remote Retry/Show page and focus return' > "$OUT/SUMMARY.md"
    echo '::notice::M2.6 local emulator PASS: 404 error panel + Home overlay + timing (not physical evidence)'
  else
    echo '- [ ] **FAIL** M2.6 local emulator error/overlay acceptance' > "$OUT/SUMMARY.md"
    echo '::error::M2.6 local emulator error/overlay gate failed; see acceptance-out-m26'
    if [ -f "$OUT/navigation.txt" ]; then
      while IFS= read -r line; do echo "::notice::M2.6 failure log: $line"; done < <(tail -n 30 "$OUT/navigation.txt")
    fi
  fi
  exit "$rc"
}
trap 'rc=$?; echo "::error::M2.6 command failed rc=$rc line=$LINENO command=$BASH_COMMAND"' ERR
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
hook() { timeout 45 adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p "$PKG" "$@" >> "$OUT/hooks.txt"; }
wait_for() {
  local pattern="$1" deadline=$((SECONDS + 30))
  until grep -q "$pattern" "$OUT/navigation.txt"; do
    if (( SECONDS >= deadline )); then echo "::error::M2.6 missing $pattern"; return 1; fi
    sleep 0.2
  done
}
timeout 45 adb shell am force-stop "$PKG"
timeout 45 adb shell pm clear "$PKG" > "$OUT/clear.txt"
timeout 45 adb logcat -c
adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
PID=$!
timeout 45 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" >> "$OUT/hooks.txt"
wait_for '"event":"COLD_START_FIRST_FRAME"'
hook -e w0h.action home_url -e w0h.value "$BASE/m25/example.html"
wait_for '"event":"HOME_NAV_ROOT"'
wait_for '"reason":"commit_visible"'
wait_for '"event":"PAGE_FINISHED"'
timeout 45 adb shell input keyevent 4
wait_for '"event":"BACK_DISPATCH"'
hook -e w0h.action home_url -e w0h.value "$BASE/m26/missing.html"
wait_for '"event":"MAIN_FRAME_HTTP_ERROR"'
wait_for '"event":"MAIN_FRAME_ERROR_PANEL"'
wait_for '"reason":"main_frame_error"'
sleep 2
# UiAutomation can report a null/non-idle root during a Compose focus/layout
# transition. As in the A-suite, require a FRESH successful dump, bounded retries;
# never use an old XML or skip the panel assertions when a dump is unavailable.
dump_panel() {
local DUMP_OK=0 attempt
for attempt in 1 2 3; do
  rm -f "$OUT/panel.xml"
  timeout 45 adb shell rm -f /sdcard/m26.xml
  if timeout 60 adb shell uiautomator dump /sdcard/m26.xml >> "$OUT/hooks.txt" 2>&1 &&
      timeout 45 adb pull /sdcard/m26.xml "$OUT/panel.xml" >> "$OUT/hooks.txt" 2>&1 &&
      [ -s "$OUT/panel.xml" ]; then DUMP_OK=1; break; fi
  echo "::notice::M2.6 fresh UI dump attempt $attempt failed: $(tail -c 1200 "$OUT/hooks.txt" | tr '\n' ' ')"
  sleep 1
done
[ "$DUMP_OK" = 1 ] || { echo '::error::M2.6 no fresh UI dump after 3 attempts'; return 1; }
}
dump_panel
timeout 45 adb exec-out screencap -p > "$OUT/panel.png"
python3 - "$OUT" <<'PY'
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
out = Path(sys.argv[1])
def fail(exc_type, exc, tb):
    import traceback
    detail = ''.join(traceback.format_exception(exc_type, exc, tb)).replace('\n', ' | ')
    print('::error::M2.6 assertion: ' + detail, flush=True)
    for line in reversed((out/'navigation.txt').read_text().splitlines()):
        if any(event in line for event in ('HOME_LOAD_OVERLAY', 'MAIN_FRAME_', 'LOAD_TIMING', 'NON_LOCAL_REQUEST', 'RECEIVED_ERROR')):
            print('::notice::M2.6 diagnostic: ' + line, flush=True)
sys.excepthook = fail
texts = {n.get('text') for n in ET.parse(out/'panel.xml').iter('node')}
for text in ('Page could not load', 'HTTP_404', 'Retry', 'Home', 'Show page', 'https://appassets.androidplatform.net/assets/m26/missing.html'):
    assert text in texts, (text, texts)
rows = []
for line in (out/'navigation.txt').read_text().splitlines():
    try: rows.append(json.loads(line[line.index('{'):]))
    except (ValueError, json.JSONDecodeError): pass
assert any(r['event'] == 'MAIN_FRAME_HTTP_ERROR' and r['data']['status'] == 404 for r in rows), 'No main-frame HTTP 404 in parsed events'
timing = [r['data'] for r in rows if r['event'] == 'LOAD_TIMING']
assert timing and all(all(k in r for k in ('url','startedMs','commitMs','finishedMs')) for r in timing), ('Missing timing keys', timing)
assert any(r['commitMs'] is not None and r['finishedMs'] is not None for r in timing), ('No completed timing', timing)
overlays = [r['data'] for r in rows if r['event'] == 'HOME_LOAD_OVERLAY']
assert sum(r['state'] == 'shown' for r in overlays) == 2, ('Expected two Home covers', overlays)
assert any(r['state'] == 'hidden' and r['reason'] == 'commit_visible' for r in overlays), ('Missing commit-visible hide', overlays)
assert any(r['state'] == 'hidden' and r['reason'] == 'main_frame_error' for r in overlays), ('Missing main-frame-error hide', overlays)
assert not any(r['event'] in ('NON_LOCAL_REQUEST', 'SW_PROBE_READY') for r in rows), ('Unexpected network/lab event', [r for r in rows if r['event'] in ('NON_LOCAL_REQUEST', 'SW_PROBE_READY')])
print('M2.6 emulator local 404 + overlay + timing assertions PASS')
PY

# All activations below use fresh verified D-pad focus + OK, never touch or
# an adb click bypass. Read descendants for merged Compose button semantics.
focused_label() {
  python3 - "$OUT/panel.xml" <<'PYFOCUS'
import sys
import xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter('node'))
node = next((n for n in nodes if n.get('focused') == 'true'), None)
if node is None:
    print('<none>')
else:
    labels = [(n.get('text') or n.get('content-desc') or '').strip() for n in node.iter('node')]
    print(node.get('class') if node.get('class') == 'android.webkit.WebView' else next((s for s in labels if s), node.get('class', '<unlabelled>')))
PYFOCUS
}
verify_focus() {
  local expected="$1" label attempt
  for attempt in 1 2 3 4; do
    dump_panel
    label="$(focused_label)"
    echo "focus expected='$expected' actual='$label'" >> "$OUT/focus.txt"
    if [ "$label" = "$expected" ]; then return 0; fi
    sleep 0.3
  done
  echo "::error::M2.6.2 expected focus '$expected', got '$label'; refusing activation"
  return 1
}
press_ok() { verify_focus "$1" || return 1; timeout 45 adb shell input keyevent 23; }
step_right() { timeout 45 adb shell input keyevent 22; verify_focus "$1"; }
wait_count() {
  local pattern="$1" count="$2" deadline=$((SECONDS + 30))
  until [ "$(grep -c "$pattern" "$OUT/navigation.txt" || true)" -ge "$count" ]; do
    if (( SECONDS >= deadline )); then echo "::error::M2.6.2 missing $pattern x$count"; return 1; fi
    sleep 0.2
  done
}
# Retry must be focused automatically, and real OK must start another Home
# overlay and return the 404 panel, not just produce a successful adb command.
verify_focus Retry
cp "$OUT/panel.xml" "$OUT/panel-before-retry.xml"
press_ok Retry
wait_count '"state":"shown"' 3
wait_count '"event":"MAIN_FRAME_ERROR_PANEL"' 2
verify_focus Retry
cp "$OUT/panel.xml" "$OUT/panel-after-retry.xml"
grep -q 'HTTP_404' "$OUT/panel-after-retry.xml"
step_right Home
step_right 'Show page'
cp "$OUT/panel.xml" "$OUT/panel-before-dismiss.xml"
press_ok 'Show page'
wait_for '"event":"MAIN_FRAME_ERROR_PANEL_DISMISSED"'
dump_panel
mv "$OUT/panel.xml" "$OUT/page-after-dismiss.xml"
timeout 45 adb exec-out screencap -p > "$OUT/page-after-dismiss.png"
python3 - "$OUT/page-after-dismiss.xml" <<'PYREVEAL'
import sys
import xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter('node'))
assert not any(n.get('text') == 'Page could not load' for n in nodes), 'error panel still visible after Show page'
assert any(n.get('class') == 'android.webkit.WebView' for n in nodes), 'WebView not revealed by Show page'
print('::notice::M2.6.1 emulator Show page: panel dismissed, WebView revealed')
PYREVEAL

# HUD-visible dismissal returns to Back, never to a removed panel button.
verify_focus Back
# Exercise the hidden-HUD path too: reload via verified HUD focus, then Menu
# must leave Retry focused despite the HUD being absent.
step_right Fwd
step_right Reload
press_ok Reload
wait_count '"event":"MAIN_FRAME_ERROR_PANEL"' 3
verify_focus Retry
timeout 45 adb shell input keyevent 82
verify_focus Retry
cp "$OUT/panel.xml" "$OUT/panel-hidden-hud.xml"
step_right Home
step_right 'Show page'
press_ok 'Show page'
wait_count '"event":"MAIN_FRAME_ERROR_PANEL_DISMISSED"' 2
verify_focus android.webkit.WebView
cp "$OUT/panel.xml" "$OUT/page-hidden-hud-revealed.xml"
python3 - "$OUT/navigation.txt" "$OUT/page-hidden-hud-revealed.xml" <<'PYFINAL'
import json
import sys
import xml.etree.ElementTree as ET
rows=[]
for line in open(sys.argv[1]):
    try: rows.append(json.loads(line[line.index('{'):]))
    except ValueError: pass
focus=[r['data']['target'] for r in rows if r['event']=='MAIN_FRAME_ERROR_PANEL_FOCUS']
assert all(t in focus for t in ('Retry','HUD Back','WebView')), focus
assert sum(r['event']=='HOME_LOAD_OVERLAY' and r['data']['state']=='shown' for r in rows)==3
assert sum(r['event']=='MAIN_FRAME_ERROR_PANEL_DISMISSED' for r in rows)==2
assert not any(r['event'] in ('NON_LOCAL_REQUEST','SW_PROBE_READY') for r in rows)
nodes=list(ET.parse(sys.argv[2]).iter('node'))
assert not any(n.get('text')=='Page could not load' for n in nodes)
assert any(n.get('class')=='android.webkit.WebView' and n.get('focused')=='true' for n in nodes)
print('::notice::M2.6.2 emulator PASS: verified Retry + OK reload, Show page + OK, focus returns to HUD Back and hidden-HUD WebView')
PYFINAL
