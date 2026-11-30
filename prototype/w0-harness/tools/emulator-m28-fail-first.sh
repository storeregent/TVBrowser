#!/usr/bin/env bash
# Negative tests must fail at the specific shared assertion, not setup/adb.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APK="$1"
PKG="${2:-dev.tvbrowse.w0harness}"
OUT="${3:-acceptance-out-m28-baseline}"
mkdir -p "$OUT"
timeout 120 adb install -r -d "$APK" > "$OUT/install.txt" 2>&1
for mode in a b; do
  rc=0
  "$SCRIPT_DIR/emulator-m28-checks.sh" "$PKG" "$OUT/$mode" "$mode" > "$OUT/$mode-driver.txt" 2>&1 || rc=$?
  [ "$rc" != 0 ] || { echo "::error::M28 baseline $mode unexpectedly passed"; exit 1; }
  case "$mode" in a) assertion=a ;; b) assertion=focus ;; esac
  grep -q "M28_${assertion^^}_ASSERT_FAIL" "$OUT/$mode/$assertion-assertion.txt" || {
    echo "::error::M28 baseline $mode failed setup, not expected assertion"
    echo "::error::M28 baseline details $(tail -c 3500 "$OUT/$mode-driver.txt" | tr '\n' ' ')"; exit 1;
  }
  echo "::notice::M28 baseline $mode FAIL-FIRST confirmed at shared assertion, rc=$rc"
done
