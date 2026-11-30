#!/usr/bin/env bash
# LAST device action only: independently bounded advisory, never a blocking gate.
set -Eeuo pipefail
PKG="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-acceptance-out-m27-video}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$OUT"
LOG_PID=''
# Each health command has its own deadline; force-stop is intentionally observed,
# not hidden by || true. A nonzero result is diagnostic, not a playback PASS.
health() {
  local phase="$1" name rc
  shift
  for name in get-state pidof force-stop; do
    case "$name" in
      get-state) set -- adb get-state ;;
      pidof) set -- adb shell pidof "$PKG" ;;
      force-stop) set -- adb shell am force-stop "$PKG" ;;
    esac
    if timeout --kill-after=2s 10s "$@" > "$OUT/$phase-$name.stdout" 2> "$OUT/$phase-$name.stderr"; then rc=0; else rc=$?; fi
    printf '%s\n' "$rc" > "$OUT/$phase-$name.rc"
    printf '%s %s rc=%s\n' "$phase" "$name" "$rc" | tee -a "$OUT/adb-health.txt"
  done
}
cleanup() {
  local rc=$?
  trap - EXIT
  health after
  if [ -n "$LOG_PID" ]; then kill "$LOG_PID" 2>/dev/null || true; wait "$LOG_PID" 2>/dev/null || true; fi
  if [ "$rc" = 0 ]; then
    echo '- [x] ADVISORY local clip playing + currentTime >2s (emulator only)' > "$OUT/SUMMARY.md"
    echo '::notice::M2.7 local clip advisory PASS: playing + currentTime >2s'
  else
    echo "- [ ] ADVISORY local clip UNVERIFIED/FAIL (rc=$rc; see video-driver.txt and adb-health.txt)" > "$OUT/SUMMARY.md"
    echo "::warning::M2.7 local clip advisory UNVERIFIED/FAIL rc=$rc; no blocking checks follow"
  fi
  cp "$OUT/SUMMARY.md" "$OUT/video-status.txt"
  exit "$rc"
}
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
health before
# Separate action boots the same persisted AVD after the blocking runner exits.
# Set up a fresh Home and our own logcat; do not depend on the timer gate's logger
# or the UI/settings left behind by A/B. No UI-action bypass hooks or touch taps.
timeout --kill-after=2s 20s adb shell pm clear "$PKG" > "$OUT/clear.txt" 2>&1
adb logcat -v time -s W0H:I '*:S' > "$OUT/navigation.txt" 2>&1 &
LOG_PID=$!
timeout --kill-after=2s 20s adb shell am start -n "$PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/launch.txt" 2>&1
# Child is killed as a process group on timeout; reserve time for after-health.
timeout --kill-after=5s 150s "$SCRIPT_DIR/emulator-m27-video.sh" "$PKG" "$OUT" > "$OUT/video-driver.txt" 2>&1
