#!/usr/bin/env bash
# P5 uses unprivileged netstats snapshots, plus proxy and pcap destination evidence.
# Collection precedes final classification after emulator shutdown flushes tcpdump.
set -Eeuo pipefail
gms="$1"; gms_test="$2"; nogms="$3"; nogms_test="$4"; out="$5"; proxy="$6"; capture="$7"
pkg=dev.tvbrowse.browser
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
mkdir -p "$out"
if [ ! -f "$proxy" ] || [ ! -s "$capture" ]; then
  echo 'BLOCKED (infra) P5 proxy log or emulator packet capture is missing'
  exit 3
fi
# Exercise the guest network stack before either measured interval. A failure is recorded here,
# but finalization independently checks both sensors after the pcap has been flushed.
if printf 'GET /p5-control HTTP/1.1\r\nHost: 203.0.113.10\r\nConnection: close\r\n\r\n' \
  | timeout 20 adb shell nc -w 5 203.0.113.10 80 >"$out/control-response.txt" 2>&1 \
  && grep -q 'HTTP/1.[01] 200' "$out/control-response.txt"; then
  echo 'P5 control device HTTP response: 200'
else
  echo 'P5 control device HTTP response: unavailable (sensor checks follow)'
fi
failed=0
for flavor in nogms gms; do
  if [ "$flavor" = gms ]; then apk="$gms"; test_apk="$gms_test"; else apk="$nogms"; test_apk="$nogms_test"; fi
  adb uninstall "$pkg.test" >"$out/$flavor-uninstall-test.txt" 2>&1 || true
  if ! adb install -r "$apk" >"$out/$flavor-install.txt" 2>&1 \
    || ! grep -q '^Success' "$out/$flavor-install.txt" \
    || ! adb install -r "$test_apk" >"$out/$flavor-install-test.txt" 2>&1 \
    || ! grep -q '^Success' "$out/$flavor-install-test.txt" \
    || ! adb shell pm clear "$pkg" >"$out/$flavor-clear.txt" 2>&1 \
    || ! grep -q '^Success' "$out/$flavor-clear.txt"; then
    echo "FAIL P5 $flavor install or fresh data setup"
    failed=1; continue
  fi
  # package list reports the full UID on current Android, including the user component. Match the
  # package exactly because the command's package filter is substring-based.
  uid=""
  if adb shell cmd package list packages -U "$pkg" >"$out/$flavor-package-uid.txt" 2>&1; then
    uid="$(tr -d '\r' <"$out/$flavor-package-uid.txt" | awk -v target="package:$pkg" '
      $1 == target { for (i = 2; i <= NF; i++) if ($i ~ /^uid:[0-9]+$/) { sub(/^uid:/, "", $i); value=$i; n++ } }
      END { if (n == 1) print value }
    ')"
  fi
  if ! [[ "$uid" =~ ^[1-9][0-9]*$ ]]; then
    # Older package managers may not support -U; this emulator runs as user 0.
    adb shell dumpsys package "$pkg" >"$out/$flavor-package-dump.txt" 2>&1 || true
    uid="$(tr -d '\r' <"$out/$flavor-package-dump.txt" \
      | sed -nE 's/^[[:space:]]*(userId|appId)=([0-9]+)([[:space:]].*)?$/\2/p' | head -n1 || true)"
  fi
  if ! [[ "$uid" =~ ^[1-9][0-9]*$ ]]; then
    echo "FAIL P5 $flavor app UID unavailable"; failed=1; continue
  fi
  echo "P5 $flavor UID: $uid"
  if ! adb shell ip -o addr show >"$out/$flavor-addresses-raw.txt" 2>&1; then
    echo "FAIL P5 $flavor emulator addresses unavailable"; failed=1; continue
  fi
  tr -d '\r' <"$out/$flavor-addresses-raw.txt" \
    | awk '$3 == "inet" || $3 == "inet6" {sub("/.*", "", $4); print $4}' >"$out/$flavor-addresses.txt"
  printf '%s\n' "$uid" >"$out/$flavor-uid.txt"
  python3 -c 'import time; print(time.time())' >"$out/$flavor-start.txt"
  if ! adb shell dumpsys netstats --poll >"$out/$flavor-poll.txt" 2>&1 \
    || ! grep -q 'Forced poll' "$out/$flavor-poll.txt" \
    || ! adb shell dumpsys netstats --full --uid >"$out/$flavor-before-netstats.txt" 2>&1 \
    || ! grep -q 'UID stats:' "$out/$flavor-before-netstats.txt"; then
    echo "FAIL P5 $flavor initial netstats poll/read failed"; failed=1; continue
  fi
  timeout 300 adb shell am instrument -w -r -e class dev.tvbrowse.browser.engine.P5ProbeTest "$runner" \
    >"$out/$flavor-instrumentation.txt" 2>&1 || true
  if ! grep -q '^OK (1 test)' "$out/$flavor-instrumentation.txt" \
    || grep -qE 'FAILURES!!!|^INSTRUMENTATION_STATUS_CODE: -4' "$out/$flavor-instrumentation.txt"; then
    if [ "$(adb get-state 2>/dev/null | tr -d '\r' || true)" != device ]; then
      echo "BLOCKED (infra) P5 $flavor lost the emulator"; exit 3
    fi
    echo "FAIL P5 $flavor idle path; see $flavor-instrumentation.txt"; failed=1; continue
  fi
  for phase in welcome home; do
    for kind in netstats time; do
      if ! adb exec-out run-as "$pkg" cat "files/p5-$phase-$kind.txt" >"$out/$flavor-$phase-$kind.txt" \
        || [ ! -s "$out/$flavor-$phase-$kind.txt" ]; then
        echo "FAIL P5 $flavor missing $phase $kind evidence"; failed=1
      fi
    done
  done
  # Positive control evidence is fail-closed at finalization (BLOCKED if unavailable or stale).
  for kind in response netstats time error; do
    adb exec-out run-as "$pkg" cat "files/p5-control-$kind.txt" >"$out/$flavor-control-$kind.txt" 2>/dev/null || true
  done
  echo "P5 $flavor collection complete; classification follows after emulator shutdown"
done
adb uninstall "$pkg.test" >"$out/uninstall-final-test.txt" 2>&1 || true
if ! adb install -r "$gms" >"$out/restore-gms.txt" 2>&1 || ! grep -q '^Success' "$out/restore-gms.txt"; then
  echo 'FAIL P5 could not restore the gms debug build'; failed=1
fi
if [ "$failed" -ne 0 ]; then exit 1; fi
