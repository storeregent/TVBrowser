#!/usr/bin/env bash
# M2.5 F2. Offline Example/Wikipedia stand-ins; real Back and link activation.
# F1 is enforced by the upgraded, still-blocking emulator-m24-checks.sh.
set -euo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m25}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BASE=https://appassets.androidplatform.net/assets/m25
mkdir -p "$OUT"
PID=""
cleanup() {
  local rc=$?
  if [ -n "$PID" ]; then kill "$PID" 2>/dev/null || true; wait "$PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.5 Home root/link/Back: portal, Home, exit; no Example.com revisit (local emulator fixtures)' > "$OUT/SUMMARY.md"
    echo '::notice::M2.5 PASS: local Home root/link/Back sequence; no previous Home-session URL'
  else
    echo '- [ ] **FAIL** M2.5 Home root navigation (local emulator fixtures)' > "$OUT/SUMMARY.md"
    echo "::error::M2.5 failed: $(tail -c 4000 "$OUT/navigation.txt" 2>/dev/null | tr '\n' ' ')"
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
hook() { timeout 15 adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p "$PKG" "$@" >> "$OUT/hooks.txt"; }
wait_count() {
  local pattern="$1" count="$2" deadline=$((SECONDS + 30))
  until [ "$(grep -c "$pattern" "$OUT/navigation.txt" || true)" -ge "$count" ]; do
    if (( SECONDS >= deadline )); then echo "::error::M2.5 timeout $pattern x$count"; return 1; fi
    sleep 0.2
  done
}
timeout 15 adb shell am force-stop "$PKG"
# Clear deterministic test data, not device settings. Pull prior user logs first.
timeout 15 adb shell pm clear "$PKG" > "$OUT/clear.txt"
timeout 15 adb logcat -c
adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
PID=$!
timeout 15 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" >> "$OUT/hooks.txt"
wait_count '"event":"COLD_START_FIRST_FRAME"' 1
hook -e w0h.action home_url -e w0h.value "$BASE/example.html"
wait_count '"event":"PAGE_FINISHED"' 1
wait_count '"event":"HOME_NAV_ROOT"' 1
timeout 15 adb shell input keyevent 4
wait_count '"event":"BACK_DISPATCH"' 1
hook -e w0h.action home_url -e w0h.value "$BASE/wikipedia.html"
wait_count '"event":"PAGE_FINISHED"' 2
wait_count '"event":"HOME_NAV_ROOT"' 2
# Hide HUD and focus page, then a real OK follows the focused English anchor.
timeout 15 adb shell input keyevent 82
wait_count '"event":"HUD_TOGGLED"' 1
timeout 15 adb shell input keyevent 23
wait_count '"event":"PAGE_FINISHED"' 3
timeout 15 adb shell input keyevent 4
wait_count '"event":"PAGE_FINISHED"' 4
timeout 15 adb exec-out screencap -p > "$OUT/portal-after-back.png"
timeout 15 adb shell input keyevent 4
wait_count '"event":"BACK_DISPATCH"' 3
timeout 15 adb shell input keyevent 4
wait_count '"event":"ACTIVITY_DESTROY"' 1
python3 "$SCRIPT_DIR/check-m25-log.py" "$OUT/navigation.txt"
