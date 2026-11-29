#!/usr/bin/env bash
# Blocking M2.4 regression. Local asset only; emulator evidence, never TV PASS.
set -euo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m24}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$OUT"
PID=""
OLD_TIMEOUT="$(timeout 15 adb shell settings get secure long_press_timeout | tr -d '\r')"
cleanup() {
  local rc=$?
  if [ -n "$PID" ]; then kill "$PID" 2>/dev/null || true; wait "$PID" 2>/dev/null || true; fi
  if [ "$OLD_TIMEOUT" = null ]; then timeout 15 adb shell settings delete secure long_press_timeout >/dev/null || true
  else timeout 15 adb shell settings put secure long_press_timeout "$OLD_TIMEOUT" || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.4/M2.5 held OK 23/66 toggles before UP twice each, no held clicks; short OK still clicks (emulator only)' > "$OUT/SUMMARY.md"
    echo '::notice::M2.4/M2.5 PASS: long OK 23/66 held hide/show before UP twice each; no held HUD/page click; short OK control PASS (emulator only)'
  else
    echo '- [ ] **FAIL** M2.4 long OK emulator check (see logs/UI evidence)' > "$OUT/SUMMARY.md"
    echo "::error::M2.4 failed: $(tail -c 2800 "$OUT/held.txt" 2>/dev/null | tr '\n' ' ')"
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
# API 34 `input --longpress` uses this duration (default can be <600ms).
# Restore it in EXIT; the app threshold remains 600, verified in native logs.
timeout 15 adb shell settings put secure long_press_timeout 650
capture() {
  if [ -n "$PID" ]; then kill "$PID" 2>/dev/null || true; wait "$PID" 2>/dev/null || true; fi
  timeout 15 adb logcat -c
  adb logcat -v time -s W0H:I '*:S' > "$OUT/$1.txt" 2>&1 &
  PID=$!
}
# Continuous startup capture is needed before any assertions/key injection.
# Start again from cold with capture already attached, never infer readiness.
timeout 15 adb shell am force-stop "$PKG"
capture setup
timeout 15 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" -e w0h.url https://appassets.androidplatform.net/assets/m24-long-ok.html >> "$OUT/launch.txt"
wait_count() {
  local file="$1" pattern="$2" count="$3" deadline=$((SECONDS + 30))
  until [ "$(grep -c "$pattern" "$file" || true)" -ge "$count" ]; do
    if (( SECONDS >= deadline )); then echo "::error::M2.4 timeout waiting for $pattern x$count"; return 1; fi
    sleep 0.2
  done
}
wait_count "$OUT/setup.txt" '"event":"PAGE_FINISHED"' 1
# Ensure initial Compose HUD Back has focus, not an underlying WebView.
timeout 15 adb shell input keyevent 82
wait_count "$OUT/setup.txt" '"event":"HUD_TOGGLED"' 1
timeout 15 adb shell input keyevent 82
wait_count "$OUT/setup.txt" '"event":"HUD_TOGGLED"' 2
hud_focus() {
  timeout 20 adb shell uiautomator dump /sdcard/m24-ui.xml >/dev/null
  timeout 15 adb pull /sdcard/m24-ui.xml "$OUT/$1.xml" >/dev/null
  python3 - "$OUT/$1.xml" <<'PY'
import sys
import xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1])
focused = [n for n in root.iter('node') if n.get('focused') == 'true']
assert any(any(c.get('text') == 'Back' for c in n.iter()) for n in focused), 'HUD Back not focused'
PY
}
hud_focus initial-hud
capture held
N=0
for KEY in 23 23 66 66; do
  timeout 20 adb shell input keyevent --longpress "$KEY"
  N=$((N + 1))
  wait_count "$OUT/held.txt" '"event":"HUD_TOGGLED"' "$N"
  timeout 15 adb exec-out screencap -p > "$OUT/toggle-$N.png"
  if [ "$N" = 2 ] || [ "$N" = 4 ]; then hud_focus "hud-$N"; fi
done
# Separate positive control: the page button is real/clickable and short OK
# still passes through. No key repeat or long release should have clicked it.
capture short
timeout 15 adb shell input keyevent 82
wait_count "$OUT/short.txt" '"event":"HUD_TOGGLED"' 1
timeout 15 adb shell input keyevent 23
wait_count "$OUT/short.txt" W0_M24_CLICK 1
python3 "$SCRIPT_DIR/check-m24-log.py" "$OUT/held.txt" "$OUT/short.txt"
