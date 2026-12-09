#!/usr/bin/env bash
# P5 collection. Both builds use the same package/UID and are installed sequentially. A UID-owner
# counter attributes direct outbound packets; proxy/pcap destinations require explicit Lead review.
# Exit 0: collection completed; 1: idle-path failure; 3: missing attribution evidence.
# Final classification runs only after the emulator exits and flushes its packet capture.
set -Eeuo pipefail

gms="$1"
gms_test="$2"
nogms="$3"
nogms_test="$4"
out="$5"
proxy="$6"
capture="$7"
pkg=dev.tvbrowse.browser
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
mkdir -p "$out"
uid=""

cleanup() {
  if [ -n "$uid" ]; then
    for tool in iptables ip6tables; do
      adb shell "$tool" -w -D OUTPUT -m owner --uid-owner "$uid" -j TVBROWSE_P5 >/dev/null 2>&1 || true
      adb shell "$tool" -w -F TVBROWSE_P5 >/dev/null 2>&1 || true
      adb shell "$tool" -w -X TVBROWSE_P5 >/dev/null 2>&1 || true
    done
  fi
}
trap cleanup EXIT

# An unprivileged or unsupported emulator cannot supply UID attribution. Do not interpret that as zero.
timeout 30 adb root >"$out/adb-root.txt" 2>&1 || true
if ! timeout 30 adb wait-for-device; then
  echo 'BLOCKED (infra) P5 lost the emulator while requesting UID access'
  exit 3
fi
root_id="$(adb shell id -u 2>/dev/null | tr -d '\r[:space:]' || true)"
if [ "$root_id" != 0 ]; then
  echo 'BLOCKED (infra) P5 requires a rooted emulator for UID-aware packet counters'
  exit 3
fi
if [ ! -f "$proxy" ] || [ ! -s "$capture" ]; then
  echo 'BLOCKED (infra) P5 proxy log or emulator packet capture is missing'
  exit 3
fi

failed=0
blocked=0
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
    failed=1
    continue
  fi
  uid="$(adb shell dumpsys package "$pkg" | tr -d '\r' | sed -nE 's/.*userId=([0-9]+).*/\1/p' | head -n1 || true)"
  if ! [[ "$uid" =~ ^[0-9]+$ ]] || [ "$uid" -le 0 ]; then
    echo "BLOCKED (infra) P5 $flavor app UID was not available"
    blocked=1
    uid=""
    continue
  fi
  # The chain has exactly one counter and never blocks a packet. Both IPv4 and IPv6 are mandatory.
  cleanup
  setup_ok=1
  for tool in iptables ip6tables; do
    if ! adb shell "$tool" -w -N TVBROWSE_P5 \
      || ! adb shell "$tool" -w -A TVBROWSE_P5 -j RETURN \
      || ! adb shell "$tool" -w -I OUTPUT 1 -m owner --uid-owner "$uid" -j TVBROWSE_P5; then
      setup_ok=0
      break
    fi
  done
  if [ "$setup_ok" -ne 1 ]; then
    echo "BLOCKED (infra) P5 $flavor could not install both UID-owner counters"
    blocked=1
    cleanup
    continue
  fi
  start="$(python3 -c 'import time; print(time.time())')"
  timeout 300 adb shell am instrument -w -r -e class dev.tvbrowse.browser.engine.P5ProbeTest "$runner" \
    >"$out/$flavor-instrumentation.txt" 2>&1 || true
  end="$(python3 -c 'import time; print(time.time())')"
  if ! grep -q '^OK (1 test)' "$out/$flavor-instrumentation.txt" \
    || grep -qE 'FAILURES!!!|^INSTRUMENTATION_STATUS_CODE: -4' "$out/$flavor-instrumentation.txt"; then
    if [ "$(adb get-state 2>/dev/null | tr -d '\r' || true)" != device ]; then
      echo "BLOCKED (infra) P5 $flavor lost the emulator during the idle path"
      blocked=1
    else
      echo "FAIL P5 $flavor idle path; see $flavor-instrumentation.txt"
      failed=1
    fi
    cleanup
    continue
  fi
  counters_ok=1
  for tool in iptables ip6tables; do
    if ! adb shell "$tool" -w -S OUTPUT >"$out/$flavor-$tool-rules.txt" \
      || ! adb shell "$tool" -w -L TVBROWSE_P5 -n -v -x >"$out/$flavor-$tool-counters.txt"; then
      counters_ok=0
      break
    fi
  done
  if [ "$counters_ok" -ne 1 ]; then
    echo "BLOCKED (infra) P5 $flavor UID counter readback failed"
    blocked=1
    cleanup
    uid=""
    continue
  fi
  if ! adb shell ip -o addr show >"$out/$flavor-addresses-raw.txt" 2>&1; then
    echo "BLOCKED (infra) P5 $flavor emulator addresses unavailable"
    blocked=1
    cleanup
    uid=""
    continue
  fi
  tr -d '\r' <"$out/$flavor-addresses-raw.txt" \
    | awk '$3 == "inet" || $3 == "inet6" {sub("/.*", "", $4); print $4}' >"$out/$flavor-addresses.txt"
  if [ ! -s "$out/$flavor-addresses.txt" ]; then
    echo "BLOCKED (infra) P5 $flavor has no emulator addresses"
    blocked=1
    cleanup
    uid=""
    continue
  fi
  printf '%s\n' "$start" >"$out/$flavor-start.txt"
  printf '%s\n' "$end" >"$out/$flavor-end.txt"
  printf '%s\n' "$uid" >"$out/$flavor-uid.txt"
  echo "P5 $flavor collection complete; destination classification follows after emulator shutdown"
  cleanup
  uid=""
done
# Leave the gms debug build installed for the existing no-uninstall releaseLike upgrade check.
adb uninstall "$pkg.test" >"$out/uninstall-final-test.txt" 2>&1 || true
if ! adb install -r "$gms" >"$out/restore-gms.txt" 2>&1 || ! grep -q '^Success' "$out/restore-gms.txt"; then
  echo 'FAIL P5 could not restore the gms debug build'
  failed=1
fi
if [ "$failed" -ne 0 ]; then exit 1; fi
if [ "$blocked" -ne 0 ]; then exit 3; fi
