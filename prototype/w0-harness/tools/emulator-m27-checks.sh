#!/usr/bin/env bash
# Blocking same-PID Back-exit/relaunch, then an isolated ADVISORY video probe.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m27}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$OUT"
LOG_PID=''
cleanup() {
  local rc=$?
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] M2.7 blocking same-PID timer/RAF and truthful deferred timer resume (emulator)' > "$OUT/SUMMARY.md"
    cat "$OUT/video-status.txt" >> "$OUT/SUMMARY.md"
  else
    echo '- [ ] **FAIL** M2.7 same-PID timer gate (emulator)' > "$OUT/SUMMARY.md"
    echo '::error::M2.7 gate failed'
    tail -n 15 "$OUT/remote.txt" 2>/dev/null || true
  fi
  exit "$rc"
}
trap cleanup EXIT
trap 'echo "::error::M27 rc=$? line=$LINENO command=$BASH_COMMAND"' ERR
trap 'exit 143' TERM
trap 'exit 130' INT
# shellcheck source=m27-remote.sh
source "$SCRIPT_DIR/m27-remote.sh"
wait_count() {
  local pattern="$1" count="$2" seconds="${3:-30}" deadline
  deadline=$((SECONDS + seconds))
  until [ "$(grep -c "$pattern" "$OUT/navigation.txt" || true)" -ge "$count" ]; do
    if (( SECONDS >= deadline )); then echo "::error::M27 missing $pattern x$count in ${seconds}s"; return 1; fi
    sleep 0.1
  done
}
timeout 20 adb shell am force-stop "$PKG"
timeout 20 adb shell pm clear "$PKG" > "$OUT/clear.txt"
timeout 20 adb logcat -c
timeout 20 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/launch.txt"
# am start may return before Zygote has published the new PID. This bounded
# startup wait is only for the FIRST launch, never a relaunch/PID replacement.
PID1=''
for attempt in $(seq 1 60); do
  PID1="$(timeout 20 adb shell pidof "$PKG" | tr -d '\r' || true)"
  [ -z "$PID1" ] || break
  echo "waiting for first launch PID attempt=$attempt" >> "$OUT/launch.txt"
  sleep 0.2
done
[ -n "$PID1" ] || { echo '::error::M27 first launch has no PID'; exit 1; }
adb logcat --pid="$PID1" -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
LOG_PID=$!
wait_count '"event":"COLD_START_FIRST_FRAME"' 1
url_from_home 'https://appassets.androidplatform.net/assets/m27/timer.html'
wait_count 'M27_TIMER_FIRED' 1 5
wait_count 'M27_RAF_FIRED' 1 5
wait_count '"event":"HOME_NAV_ROOT"' 1
key 4
expect_focus Example.com
key 4
wait_count '"event":"ACTIVITY_DESTROY"' 1
PID_EXIT="$(timeout 20 adb shell pidof "$PKG" | tr -d '\r')"
[ "$PID1" = "$PID_EXIT" ] || { echo '::error::M27 process died on Back exit'; exit 1; }
timeout 20 adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" >> "$OUT/launch.txt"
PID2="$(timeout 20 adb shell pidof "$PKG" | tr -d '\r')"
[ "$PID1" = "$PID2" ] || { echo '::error::M27 process replaced at relaunch'; exit 1; }
printf '%s\n' "$PID1" "$PID_EXIT" "$PID2" > "$OUT/pids.txt"
wait_count '"event":"WEBVIEW_PROCESS"' 2
url_from_home 'https://appassets.androidplatform.net/assets/m27/timer.html'
wait_count 'M27_TIMER_FIRED' 2 5
wait_count 'M27_RAF_FIRED' 2 5
python3 "$SCRIPT_DIR/check-m27-log.py" "$OUT/navigation.txt" "$PID1" "$PID2"
timeout 20 adb exec-out screencap -p > "$OUT/timer-relaunched.png"
# Never let software-rendered media wedge the blocking driver indefinitely.
key 4
expect_focus Example.com
VIDEO_RC=0
timeout --kill-after=5s 150s "$SCRIPT_DIR/emulator-m27-video.sh" "$PKG" "$OUT" > "$OUT/video-driver.txt" 2>&1 || VIDEO_RC=$?
if [ "$VIDEO_RC" = 0 ]; then
  echo '- [x] ADVISORY local clip playing + currentTime >2s (emulator only)' > "$OUT/video-status.txt"
  echo '::notice::M2.7 local clip advisory PASS: playing + currentTime >2s, remote UI path'
else
  echo "- [ ] ADVISORY local clip UNVERIFIED/FAIL (rc=$VIDEO_RC; see video-driver.txt)" > "$OUT/video-status.txt"
  echo "::warning::M2.7 local clip advisory UNVERIFIED/FAIL rc=$VIDEO_RC; not a blocking timer failure"
fi
