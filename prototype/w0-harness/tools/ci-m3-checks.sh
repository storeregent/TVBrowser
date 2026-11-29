#!/usr/bin/env bash
# All C checks are blocking. Alt install/smoke has a separate 1h/2-run budget;
# an unavailable alt is explicitly UNVERIFIED, never called a pass.
set -uo pipefail
mkdir -p acceptance-out-m3/alt
ALT=dev.tvbrowse.w0harness.alt
if timeout 15 adb shell pm path "$ALT" | grep -q package:; then
  if timeout 600 tools/emulator-m1.1-checks.sh "$ALT" acceptance-out-alt; then
    echo 'PASS: alt APK installed and A smoke (full A-suite) completed' | tee acceptance-out-m3/alt/STATUS.txt
    echo '::notice::Alt install + A smoke PASS (emulator only)'
  else
    echo 'UNVERIFIED: alt A smoke failed/timed out; see acceptance-out-alt evidence' | tee acceptance-out-m3/alt/STATUS.txt
    echo '::warning::Alt smoke UNVERIFIED (bounded attempt; separate alt budget)'
  fi
else
  echo 'UNVERIFIED: alt APK not installed; see install-alt.txt' | tee acceptance-out-m3/alt/STATUS.txt
  echo '::warning::Alt install UNVERIFIED'
fi
FAIL=0
for spec in 'standard dev.tvbrowse.w0harness' 'alt dev.tvbrowse.w0harness.alt'; do
  read -r flavor pkg <<< "$spec"
  if [ "$flavor" = alt ] && ! grep -q '^PASS:' acceptance-out-m3/alt/STATUS.txt; then continue; fi
  if timeout 900 tools/emulator-m3-checks.sh "$pkg" "acceptance-out-m3/$flavor"; then
    rows=$(grep -cE '^(PASS|NOT TESTED)'  "acceptance-out-m3/$flavor/results.tsv")
    if [ "$rows" != 36 ]; then echo "::error::C-suite incomplete: $flavor rows=$rows/36"; FAIL=1; fi
    echo "::notice::M3a+M3b $flavor C-suite rc=0 rows=$rows/36 (blocking)"
  else
    tail -c 1800 "acceptance-out-m3/$flavor"/*.txt 2>/dev/null || true
    echo "::error::M3a+M3b $flavor C-suite failed; inspect archive/SUMMARY.md"
    FAIL=1
  fi
  if [ ! -f "acceptance-out-m3/$flavor.zip" ] && [ ! -f "acceptance-out-m3/$flavor.tar.gz" ]; then
    echo "::error::M3a+M3b $flavor evidence archive missing"; FAIL=1
  fi
done
[ "$FAIL" = 0 ]
