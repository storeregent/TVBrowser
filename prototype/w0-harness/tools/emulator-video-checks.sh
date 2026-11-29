#!/usr/bin/env bash
# Internal B8c/B8d child probe. Called ONLY by emulator-m2-checks.sh under a
# 90 s timeout (+5 s kill grace). No device/W0 acceptance status is claimed.
# Partial results survive timeout; the parent records absent results TIMEOUT.
set -uo pipefail
PKG="$1"
OUT="$2"

logcat_dump() { adb logcat -d -v time 2>/dev/null | grep -E 'W0H|StrictMode' > "$1" || true; }
result() { # atomic so a timeout cannot leave a truncated PASS/FAIL
  printf '%s\n' "$2" > "$OUT/$1-status.tmp"
  mv "$OUT/$1-status.tmp" "$OUT/$1-status.txt"
}

# Bundled wrapper: Big Buck Bunny, Blender Foundation/Peach, CC BY 3.0;
# host commondatastorage.googleapis.com; preload=none (no video fetch here).
{
  echo "== video hook $(date -u +%H:%M:%S) open_tab =="
  adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p "$PKG" \
    -e w0h.action open_tab -e w0h.url 'https://appassets.androidplatform.net/assets/m2-video.html'
} >> "$OUT/hooks.log" 2>&1 || true
sleep 9
adb shell input keyevent 82 >/dev/null 2>&1 || true # MENU hides HUD
sleep 2
adb shell input keyevent 20 >/dev/null 2>&1 || true # DOWN -> Fullscreen
sleep 1
# Clear old fullscreen markers so B8a/B8b cannot satisfy video assertions.
adb logcat -c >/dev/null 2>&1 || true
adb shell input keyevent 23 >/dev/null 2>&1 || true # OK -> video.requestFullscreen()
sleep 4
logcat_dump "$OUT/b8-video-fullscreen.txt"
if grep -q '"event":"FULLSCREEN_SHOW"' "$OUT/b8-video-fullscreen.txt"; then
  result b8c PASS
else
  result b8c FAIL
fi
adb exec-out screencap -p > "$OUT/b8_video_fullscreen.png" 2>/dev/null || true
adb shell input keyevent 4 >/dev/null 2>&1 || true # BACK exits video fullscreen
sleep 3
logcat_dump "$OUT/b8-video-hide.txt"
if grep -q '"event":"FULLSCREEN_HIDE"' "$OUT/b8-video-hide.txt"; then
  result b8d PASS
else
  result b8d FAIL
fi
