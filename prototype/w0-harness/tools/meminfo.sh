#!/usr/bin/env bash
# W0 harness tools (brief §6): P3 memory sampling of host + renderer PIDs.
# This is the corrected P3 method (AA R-06, C-16): sample BOTH the host app
# process and every WebView renderer (sandboxed_process) with timestamps.
#
# Usage: ./meminfo.sh [interval_s] [count] [application_id] [out_file]
#   interval_s     seconds between samples (default 5)
#   count          number of samples (default 12)
#   application_id defaults to dev.tvbrowse.w0harness
#   out_file       output path (default ./w0h-meminfo-<timestamp>.txt)
#
# N1: the `ps -A | grep sandboxed_process` renderer list is DEVICE-WIDE — it
# includes OTHER apps' WebView renderers. This script therefore (a) matches the
# renderers whose parent PID is the app's own host process (PPID match) and
# dumps only those in full, and (b) lists the foreign ones in a summary line so
# they can be ignored (or cross-matched against the app's renderer PIDs in the
# session header / Device Info export). For clean device runs, force-stop other
# WebView apps first (see README §4.1).
set -euo pipefail

INTERVAL="${1:-5}"
COUNT="${2:-12}"
APP_ID="${3:-dev.tvbrowse.w0harness}"
OUT="${4:-w0h-meminfo-$(date +%Y%m%d-%H%M%S).txt}"

echo "Sampling 'dumpsys meminfo' for $APP_ID every ${INTERVAL}s x$COUNT -> $OUT"
echo "(Start the harness page load you want to measure, then let this run.)"

for i in $(seq 1 "$COUNT"); do
  TS="$(date +%Y-%m-%dT%H:%M:%S)"
  HOST_PID="$(adb shell pidof "$APP_ID" | tr -d '\r' | awk '{print $1}')"
  # Device-wide sandboxed_process list (all WebView apps on the device).
  RENDERERS_ALL="$(adb shell "ps -A | grep -i sandboxed_process" | tr -d '\r' | awk '{print $2}' || true)"
  # App-scoped: renderers whose PPID is the app's own host process (N1).
  if [ -n "$HOST_PID" ]; then
    RENDERERS_APP="$(adb shell "ps -A -o PID,PPID,NAME" 2>/dev/null | tr -d '\r' \
      | awk -v app="$HOST_PID" '$3 ~ /sandboxed_process/ && $2 == app {print $1}' || true)"
  else
    # Host not running: fall back to the device-wide list (labelled below).
    RENDERERS_APP="$RENDERERS_ALL"
  fi

  {
    echo "===== sample $i @ $TS  host_pid=${HOST_PID:-none} ====="
    echo "# NOTE: renderer list below is app-scoped via PPID=$HOST_PID when known;"
    echo "# NOTE: foreign (other-app) sandboxed processes: [$(comm -13 <(echo "$RENDERERS_APP" | sort -u) <(echo "$RENDERERS_ALL" | sort -u) | tr '\n' ' ')]"
    echo "# NOTE: cross-match against the app's own renderer PIDs in Device Info (session header)."
  } >> "$OUT"

  if [ -n "${HOST_PID:-}" ]; then
    adb shell dumpsys meminfo "$HOST_PID" >> "$OUT"
  else
    echo "(host process not running)" >> "$OUT"
  fi

  for RPID in $RENDERERS_APP; do
    echo "----- renderer pid $RPID (app-scoped) -----" >> "$OUT"
    adb shell dumpsys meminfo "$RPID" >> "$OUT"
  done
  [ -n "$RENDERERS_APP" ] || echo "(no app-scoped renderers; if the host just started, the first renderer appears after the first page load)" >> "$OUT"

  echo "sample $i/$i done" >&2
  if [ "$i" -lt "$COUNT" ]; then
    sleep "$INTERVAL"
  fi
done

echo "Wrote $OUT"
