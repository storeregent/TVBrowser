#!/usr/bin/env bash
# W0 harness tools (M2): drive the M2 scenarios non-interactively where possible,
# using the adb hooks documented in README §2.4/§2.4.1:
#   - LAUNCH hooks: extras on a COLD `am start` (F1: a warm `am start` on the
#     live singleTask task is silently dropped by the system — README §2.4.1),
#   - IN-PROCESS triggers: `am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK
#     -p "$APP_ID"` (the proven B2–B6 path; the receiver is permission-gated by
#     android.permission.DUMP, which the adb shell uid holds).
# Every trigger's expected log marker is ASSERTED at the end; the script exits
# non-zero if any marker is missing (same discipline as emulator-m2-checks.sh).
#
# Usage: ./run-m2.sh [application_id] [out_dir]
#   application_id defaults to dev.tvbrowse.w0harness (pass ...w0harness.alt for the alt flavor).
# Requires: adb connected to the TV/emulator.
#
# Sequence: device props -> tab open/switch hooks -> standby modes -> renderer
# crash + terminate triggers -> crash-loop guard -> session restore (am kill) ->
# fullscreen local page -> meminfo sampling -> pull logs -> assert markers.
# Outputs land in ./<out_dir>/ (default m2-run-<ts>/).
set -uo pipefail

APP_ID="${1:-dev.tvbrowse.w0harness}"
OUT="${2:-m2-run-$(date +%Y%m%d-%H%M%S)}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ACTIVITY="${APP_ID}/dev.tvbrowse.w0harness.EntryActivity"
STATE="/sdcard/Android/data/$APP_ID/files/tabs-state.json"
HOOK_ACTION="dev.tvbrowse.w0harness.ADB_HOOK"
mkdir -p "$OUT"

log_dump() { adb logcat -d -v time | grep -E "W0H|StrictMode" > "$OUT/$1" || true; }

hook() { # F1: in-process trigger -> the live activity's permission-gated hook receiver
  adb shell am broadcast -a "$HOOK_ACTION" -p "$APP_ID" "$@" >/dev/null 2>&1 || true
}

cold_open() { # launch hook -> cold start (the proven A5/B1 delivery path)
  adb shell am force-stop "$APP_ID" >/dev/null 2>&1 || true
  sleep 2
  adb shell am start -n "$ACTIVITY" "$@" >/dev/null 2>&1 || true
}

MISSES=0
expect() { # expect <file> <grep-pattern> <label>
  if grep -q "$2" "$OUT/$1" 2>/dev/null; then
    echo "  PASS $3"
  else
    echo "  FAIL $3 (pattern '$2' missing from $OUT/$1)"
    echo "::error::run-m2 [$1] pattern '$2' missing; tail: $(tail -c 400 "$OUT/$1" 2>/dev/null | tr '\n' ' ')"
    MISSES=$((MISSES + 1))
  fi
}

expect_at_least() { # expect_at_least <file> <grep-pattern> <min-count> <label>
  N="$(grep -c "$2" "$OUT/$1" 2>/dev/null || true)"
  N="${N:-0}"
  if [ "$N" -ge "$3" ]; then
    echo "  PASS $4 (found $N)"
  else
    echo "  FAIL $4 (found $N, need >= $3 of '$2' in $OUT/$1)"
    echo "::error::run-m2 [$1] found $N (< $3) of '$2'; tail: $(tail -c 400 "$OUT/$1" 2>/dev/null | tr '\n' ' ')"
    MISSES=$((MISSES + 1))
  fi
}

echo "== M2 run for $APP_ID -> $OUT/ =="

# ---------------------------------------------------------------- 1. device props
{
  echo "== getprop ro.product.cpu.abilist =="
  adb shell getprop ro.product.cpu.abilist
  echo "== renderer processes (ps -A | grep -i sandboxed; DEVICE-WIDE, see meminfo.sh N1) =="
  adb shell "ps -A | grep -i sandboxed" || echo "(none yet)"
} > "$OUT/device-props.txt" 2>&1

# ---------------------------------------------------------------- 2. tabs: open two, switch back
adb shell rm -f "$STATE" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
cold_open -e w0h.action open_tab -e w0h.url "https://example.com/"
sleep 8
hook -e w0h.action open_tab -e w0h.url "https://www.wikipedia.org/"
sleep 8
hook -e w0h.action switch_tab -e w0h.value 1
sleep 8
log_dump "m2-tabs.txt"

# ---------------------------------------------------------------- 3. standby modes
hook -e w0h.action set_standby -e w0h.value prewarm; sleep 4
hook -e w0h.action set_standby -e w0h.value mru; sleep 4
hook -e w0h.action set_standby -e w0h.value none; sleep 4
log_dump "m2-standby.txt"

# ---------------------------------------------------------------- 4. renderer triggers + crash-loop guard
hook -e w0h.action open_tab -e w0h.url "https://example.com/"
sleep 6
hook -e w0h.action crash_active; sleep 10
log_dump "m2-crash-1.txt"
hook -e w0h.action terminate_renderer; sleep 10
log_dump "m2-terminate.txt"
hook -e w0h.action crash_active; sleep 10
log_dump "m2-crash-guard.txt"

# ---------------------------------------------------------------- 5. session restore (am kill)
cold_open -e w0h.action open_tab -e w0h.url "https://example.com/"
sleep 8
adb shell input keyevent 3 >/dev/null 2>&1   # HOME -> background
sleep 3
adb shell am kill "$APP_ID" >/dev/null 2>&1 || true
sleep 3
if adb shell pidof "$APP_ID" 2>/dev/null | tr -d '\r' | grep -q .; then
  echo "  (am kill left the process alive; retrying)" | tee "$OUT/run-m2-notes.txt"
  adb shell am kill "$APP_ID" >/dev/null 2>&1 || true
  sleep 3
  if adb shell pidof "$APP_ID" 2>/dev/null | tr -d '\r' | grep -q .; then
    # force-stop also skips the clean-exit path, so the session_open marker
    # survives and the next cold start still offers Restore.
    echo "  (process still alive; force-stop fallback)" | tee -a "$OUT/run-m2-notes.txt"
    adb shell am force-stop "$APP_ID" >/dev/null 2>&1 || true
    sleep 2
  fi
fi
# am kill does NOT remove the task record (force-stop does): without this, the
# plain cold start matches the task's baseIntent and RE-DELIVERS the previous
# open_tab extras, which trips the restore-offer launch gate (observed on the
# API 34 emulator: RESTORE_OFFER_SUPPRESSED "launch gate" + browser screen).
adb shell am force-stop "$APP_ID" >/dev/null 2>&1 || true
sleep 1
adb shell cat "$STATE" > "$OUT/state-before-restore.txt" 2>/dev/null || true
echo "::notice::run-m2 restore pre-start: pidof=[$(adb shell pidof "$APP_ID" 2>/dev/null | tr -d '\r' | tr '\n' ' ')] notes=[$(head -c 150 "$OUT/run-m2-notes.txt" 2>/dev/null | tr '\n' ' ')] state-head=[$(head -c 150 "$OUT/state-before-restore.txt" 2>/dev/null | tr '\n' ' ')]"
adb logcat -c >/dev/null 2>&1 || true   # B's session alone in the buffer (crash-chain logs would otherwise rotate it out)
adb shell am start -n "$ACTIVITY" >/dev/null 2>&1   # cold start -> Restore session?
sleep 12
adb exec-out screencap -p > "$OUT/restore-offer.png" 2>/dev/null || true
# Activate the Restore button deterministically: locate it in the UI dump and
# tap it (a blind OK can lose the initial-focus race on the offer dialog).
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
DUMP_OK=0
for _ in 1 2 3; do
  if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; then DUMP_OK=1; break; fi
  sleep 1
done
adb pull /sdcard/ui.xml "$OUT/restore-offer.xml" >/dev/null 2>&1 || true
TAP=""
DIAG="dump=$DUMP_OK"
if command -v python3 >/dev/null 2>&1 && [ -s "$OUT/restore-offer.xml" ]; then
  read -r TAPRAW DIAG <<EOF
$(python3 - "$OUT/restore-offer.xml" <<'PY'
import re, sys
tap = "|"
diag = "dump=pulled"
try:
    xml = open(sys.argv[1], encoding="utf-8", errors="ignore").read()
    diag += " restore-text=" + str("Restore session?" in xml)
    m = re.search(r' text="Restore"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m:
        x = (int(m.group(1)) + int(m.group(3))) // 2
        y = (int(m.group(2)) + int(m.group(4))) // 2
        tap = str(x) + "|" + str(y)
        diag += " restore-button=yes"
    else:
        diag += " restore-button=no"
    f = re.search(r' focused="true"[^>]*', xml)
    diag += " focused-node=" + (f.group(0)[:120] if f else "none")
except Exception as e:
    diag += " parse-error=" + type(e).__name__
print(tap + "|" + diag)
PY
)" || true
EOF
fi
TAP_X="${TAPRAW%%|*}"
TAP_Y="${TAPRAW#*|}"
TAP_Y="${TAP_Y%%|*}"
TAP=""
if [ -n "${TAP_X:-}" ] && [ -n "${TAP_Y:-}" ]; then TAP="$TAP_X $TAP_Y"; fi
echo "::notice::run-m2 restore diag: $DIAG tap=[$TAP]"
if [ -n "$TAP" ]; then
  adb shell input tap $TAP >/dev/null 2>&1 || true
else
  adb shell input keyevent 23 >/dev/null 2>&1 || true # OK -> Restore (initial focus = Restore button)
fi
sleep 3
log_dump "m2-restore-early.txt"   # capture BEFORE the restored page's chromium flood rotates the buffer
if ! grep -q '"event":"RESTORE_APPLIED"' "$OUT/m2-restore-early.txt" 2>/dev/null; then
  # The dump proved the Restore button holds focus; if the touch missed, a
  # plain OK on the focused button is the second attempt.
  echo "::notice::run-m2 tap did not restore; trying OK key on the focused Restore button"
  adb shell input keyevent 23 >/dev/null 2>&1 || true
  sleep 3
  log_dump "m2-restore-early.txt"
fi
sleep 7
log_dump "m2-restore.txt"
echo "::notice::run-m2 restore-events: $(cat "$OUT/m2-restore-early.txt" "$OUT/m2-restore.txt" 2>/dev/null | grep -o '"event":"[A-Z_]*"' | grep -E 'RESTORE|PREVIOUS_SESSION|ACTIVITY_NEW_INTENT|SESSION_SAVED' | sort | uniq -c | tr '\n' ' ')"

# ---------------------------------------------------------------- 6. fullscreen (local page)
hook -e w0h.action open_tab -e w0h.url "https://appassets.androidplatform.net/assets/m2-fullscreen.html"
sleep 9
adb shell input keyevent 82 >/dev/null 2>&1   # MENU -> page focus
sleep 2
adb shell input keyevent 20 >/dev/null 2>&1   # DOWN -> button
sleep 1
adb shell input keyevent 23 >/dev/null 2>&1   # OK -> requestFullscreen()
sleep 4
adb exec-out screencap -p > "$OUT/fullscreen.png" 2>/dev/null || true
adb shell input keyevent 4 >/dev/null 2>&1    # BACK -> exit fullscreen
sleep 3
log_dump "m2-fullscreen.txt"

# ---------------------------------------------------------------- 7. memory sampling (P3 method, brief §6)
# F2: call by absolute script dir, pass APP_ID, write straight into $OUT.
hook -e w0h.action open_tab -e w0h.url "https://www.wikipedia.org/"
sleep 6
"$SCRIPT_DIR/meminfo.sh" 5 6 "$APP_ID" "$OUT/meminfo.txt" \
  || echo "(meminfo.sh failed; sampling skipped)" >> "$OUT/meminfo-error.txt"

# ---------------------------------------------------------------- 8. pull logs
timeout 60 adb pull "/sdcard/Android/data/$APP_ID/files/w0logs/" "$OUT/w0logs/" >/dev/null 2>&1 || true

# ---------------------------------------------------------------- 9. assert log markers (F1)
echo ""
echo "== Marker assertions =="
expect_at_least "m2-tabs.txt" '"event":"TAB_OPENED"' 2 "TAB_OPENED x2 (open_tab launch hook + broadcast)"
expect "m2-tabs.txt" '"event":"TAB_SWITCH"' "TAB_SWITCH (switch_tab broadcast)"
expect "m2-tabs.txt" '"event":"TAB_SWITCH_COMPLETE"' "TAB_SWITCH_COMPLETE with latencyMs"
expect_at_least "m2-standby.txt" '"event":"STANDBY_MODE_SET"' 3 "STANDBY_MODE_SET x3 (prewarm|mru|none)"
expect "m2-crash-1.txt" '"event":"RENDER_PROCESS_GONE"' "RENDER_PROCESS_GONE (crash_active #1)"
expect "m2-crash-1.txt" '"event":"RECOVERY_COMPLETE"' "RECOVERY_COMPLETE after crash #1"
expect "m2-terminate.txt" '"event":"RENDERER_TERMINATE_REQUESTED"' "RENDERER_TERMINATE_REQUESTED (terminate_renderer)"
expect "m2-terminate.txt" '"didCrash":false' "terminate path reports didCrash=false"
expect "m2-crash-guard.txt" '"event":"CRASH_GUARD_TRIPPED"' "CRASH_GUARD_TRIPPED (3rd trigger in window)"
{ grep -q '"event":"RESTORE_APPLIED"' "$OUT/m2-restore-early.txt" 2>/dev/null || grep -q '"event":"RESTORE_APPLIED"' "$OUT/m2-restore.txt" 2>/dev/null; }
RESTORE_RC=$?
if [ "$RESTORE_RC" = "0" ]; then
  echo "  PASS RESTORE_APPLIED after am kill + cold start"
else
  echo "  FAIL RESTORE_APPLIED after am kill + cold start"
  echo "::error::run-m2 [m2-restore-early] RESTORE_APPLIED missing; events: $(cat "$OUT/m2-restore-early.txt" 2>/dev/null | grep -o '"event":"[A-Z_]*"' | sort | uniq -c | tr '\n' ' ' | head -c 900)"
  MISSES=$((MISSES + 1))
fi
expect "m2-fullscreen.txt" '"event":"FULLSCREEN_SHOW"' "FULLSCREEN_SHOW (local page)"
expect "m2-fullscreen.txt" '"event":"FULLSCREEN_HIDE"' "FULLSCREEN_HIDE (BACK)"
if [ -s "$OUT/meminfo.txt" ]; then
  echo "  PASS meminfo sampling wrote $OUT/meminfo.txt"
else
  echo "  FAIL meminfo sampling produced no output"
  echo "::error::run-m2 meminfo sampling produced no output; stderr: $(head -c 250 "$OUT/meminfo-error.txt" 2>/dev/null | tr '\n' ' ')"
  MISSES=$((MISSES + 1))
fi

echo "::notice::run-m2 assertion misses=$MISSES"
echo ""
if [ "$MISSES" -ne 0 ]; then
  echo "== M2 run INCOMPLETE: $MISSES marker(s) missing. Artifacts in $OUT/ =="
  exit 1
fi
echo "== M2 run complete, all markers found. Artifacts in $OUT/ =="
