#!/usr/bin/env bash
# M2.11 one-command physical-device automated W0 runner.
# Usage: tools/run-w0-device.sh [--dry-run] <apk-dir> <out>
#
# Installs standard, alt, and benchmark APKs, runs automated M2 + M3 (standard & alt),
# benchmark cold start x3, and P3 10-tab 30-min meminfo sampling, pulls w0logs before
# any app-data clear, records device-props + installed build SHA, and bundles evidence.
# Resumable per section via <out>/.state/<section>.done; failed sections are recorded as
# BLOCKED / NOT TESTED rather than aborting the remaining sections.
# Never modifies device network/radio/DNS settings and never fabricates timestamps.
set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DRY_RUN="${W0H_DRY_RUN:-0}"
POSITIONAL=()
while [ "$#" -gt 0 ]; do
  case "$1" in
    --dry-run|-n)
      DRY_RUN=1
      shift
      ;;
    *)
      POSITIONAL+=("$1")
      shift
      ;;
  esac
done

if [ "${#POSITIONAL[@]}" -lt 2 ]; then
  echo "usage: $0 [--dry-run] <apk-dir> <out>" >&2
  exit 2
fi

APK_DIR="${POSITIONAL[0]}"
OUT="${POSITIONAL[1]}"
if [ "$DRY_RUN" = "1" ]; then
  P3_SAMPLES="${W0H_P3_SAMPLES:-2}"
  P3_INTERVAL_S="${W0H_P3_INTERVAL_S:-0}"
  BENCH_SLEEP_S="${W0H_BENCH_SLEEP_S:-0}"
else
  P3_SAMPLES="${W0H_P3_SAMPLES:-30}"
  P3_INTERVAL_S="${W0H_P3_INTERVAL_S:-60}"
  BENCH_SLEEP_S="${W0H_BENCH_SLEEP_S:-3}"
fi

STD_PKG="dev.tvbrowse.w0harness"
ALT_PKG="dev.tvbrowse.w0harness.alt"
BENCH_PKG="dev.tvbrowse.w0harness.bench"

find_apk() {
  local pattern="$1"
  find "$APK_DIR" -type f -name "$pattern" 2>/dev/null | sort | head -n 1
}

STD_APK="$(find_apk '*standard*debug*.apk')"
ALT_APK="$(find_apk '*alt*debug*.apk')"
BENCH_APK="$(find_apk '*standard*benchmark*.apk')"
if [ -z "$BENCH_APK" ]; then
  BENCH_APK="$(find_apk '*benchmark*.apk')"
fi

mkdir -p "$OUT/.state" "$OUT/w0logs"
RESULTS_TMP="$OUT/.results.work.tsv"
: > "$RESULTS_TMP"

record_section() {
  local status="$1" sec="$2" detail="${3:-}"
  if [ -n "$detail" ]; then
    printf '%s\t%s\t%s\n' "$status" "$sec" "$detail" >> "$RESULTS_TMP"
    echo "[$status] $sec ($detail)"
  else
    printf '%s\t%s\n' "$status" "$sec" >> "$RESULTS_TMP"
    echo "[$status] $sec"
  fi
}

is_done() {
  [ -f "$OUT/.state/$1.done" ]
}

mark_done() {
  printf 'completed\n' > "$OUT/.state/$1.done"
}

pull_pkg_logs() {
  local pkg="$1" dest="$2"
  mkdir -p "$dest"
  adb pull "/sdcard/Android/data/$pkg/files/w0logs/." "$dest/" >/dev/null 2>&1 || true
  if [ -d "$dest" ]; then
    find "$dest" -maxdepth 2 -type f \( -name '*.jsonl' -o -name 'device-info-*.json' -o -name 'export-*.zip' \) -exec cp -n {} "$OUT/w0logs/" \; 2>/dev/null || true
  fi
}

install_apk_section() {
  local sec="$1" apk="$2" pkg="$3"
  if is_done "$sec"; then
    echo "SKIP $sec (already completed)"
    record_section "PASS" "$sec" "resumed"
    return 0
  fi
  if [ -z "$apk" ] || [ ! -f "$apk" ]; then
    record_section "NOT TESTED" "$sec" "missing APK in $APK_DIR"
    return 1
  fi
  if adb install -r "$apk" > "$OUT/$sec.log" 2>&1; then
    mark_done "$sec"
    record_section "PASS" "$sec" "$(basename "$apk")"
    return 0
  fi
  adb uninstall "$pkg" >> "$OUT/$sec.log" 2>&1 || true
  if adb install "$apk" >> "$OUT/$sec.log" 2>&1; then
    mark_done "$sec"
    record_section "PASS" "$sec" "$(basename "$apk"), clean install"
    return 0
  fi
  record_section "BLOCKED" "$sec" "adb install failed"
  return 1
}

run_suite_section() {
  local sec="$1" runner="$2" pkg="$3" sub_out="$4"
  if is_done "$sec"; then
    echo "SKIP $sec (already completed)"
    record_section "PASS" "$sec" "resumed"
    return 0
  fi
  mkdir -p "$sub_out"
  if [ "$DRY_RUN" = "1" ]; then
    if adb logcat -d > "$sub_out/dry-logcat.txt" 2>&1; then
      pull_pkg_logs "$pkg" "$OUT/w0logs-$sec"
      mark_done "$sec"
      record_section "PASS" "$sec" "dry-run"
      return 0
    fi
    record_section "BLOCKED" "$sec" "dry-run logcat failed"
    return 1
  fi
  if "$SCRIPT_DIR/$runner" "$pkg" "$sub_out" > "$OUT/$sec.driver.log" 2>&1; then
    pull_pkg_logs "$pkg" "$OUT/w0logs-$sec"
    mark_done "$sec"
    record_section "PASS" "$sec"
    return 0
  fi
  local rc=$?
  pull_pkg_logs "$pkg" "$OUT/w0logs-$sec"
  record_section "BLOCKED" "$sec" "rc=$rc"
  return 1
}

# 1. Device properties
if is_done "device_props"; then
  echo "SKIP device_props (already completed)"
  record_section "PASS" "device_props" "resumed"
else
  if "$SCRIPT_DIR/device-props.sh" "$OUT/device-props.txt" > "$OUT/device-props.run.log" 2>&1 && \
     [ -s "$OUT/device-props.txt" ]; then
    mark_done "device_props"
    record_section "PASS" "device_props"
  else
    record_section "BLOCKED" "device_props" "adb unreachable or empty props"
  fi
fi

# 2. Install APKs
STD_READY=0
ALT_READY=0
BENCH_READY=0
install_apk_section "install_standard" "$STD_APK" "$STD_PKG" && STD_READY=1
install_apk_section "install_alt" "$ALT_APK" "$ALT_PKG" && ALT_READY=1
install_apk_section "install_benchmark" "$BENCH_APK" "$BENCH_PKG" && BENCH_READY=1

# 3. Automated M2 run (pull w0logs immediately before M3 runs pm clear)
if [ "$STD_READY" -ne 1 ] && ! is_done "run_m2"; then
  record_section "BLOCKED" "run_m2" "standard APK not installed"
else
  run_suite_section "run_m2" "run-m2.sh" "$STD_PKG" "$OUT/m2"
fi

# 4. Automated M3 run (standard flavor)
if [ "$STD_READY" -ne 1 ] && ! is_done "run_m3_standard"; then
  record_section "BLOCKED" "run_m3_standard" "standard APK not installed"
else
  run_suite_section "run_m3_standard" "run-m3.sh" "$STD_PKG" "$OUT/m3-standard"
fi

# 5. Automated M3 run (alt flavor)
if [ "$ALT_READY" -ne 1 ] && ! is_done "run_m3_alt"; then
  record_section "BLOCKED" "run_m3_alt" "alt APK not installed"
else
  run_suite_section "run_m3_alt" "run-m3.sh" "$ALT_PKG" "$OUT/m3-alt"
fi

# 6. Benchmark cold start x3 (T-18 / A-18)
if is_done "benchmark_cold_start"; then
  echo "SKIP benchmark_cold_start (already completed)"
  record_section "PASS" "benchmark_cold_start" "resumed"
elif [ "$BENCH_READY" -ne 1 ]; then
  record_section "BLOCKED" "benchmark_cold_start" "benchmark APK not installed"
else
  mkdir -p "$OUT/benchmark-cold-start"
  bench_ok=1
  for run_idx in 1 2 3; do
    if ! adb shell am force-stop "$BENCH_PKG" > "$OUT/benchmark-cold-start/stop-$run_idx.txt" 2>&1 || \
       ! adb shell am start -W -n "$BENCH_PKG/dev.tvbrowse.w0harness.EntryActivity" > "$OUT/benchmark-cold-start/run-$run_idx.txt" 2>&1; then
      bench_ok=0
      break
    fi
    if [ "$BENCH_SLEEP_S" != "0" ]; then
      sleep "$BENCH_SLEEP_S"
    fi
    adb shell input keyevent 3 >/dev/null 2>&1 || true
    if [ "$BENCH_SLEEP_S" != "0" ]; then
      sleep 1
    fi
  done
  pull_pkg_logs "$BENCH_PKG" "$OUT/w0logs-benchmark"
  if [ "$bench_ok" -eq 1 ]; then
    mark_done "benchmark_cold_start"
    record_section "PASS" "benchmark_cold_start" "3 cold starts"
  else
    record_section "BLOCKED" "benchmark_cold_start" "cold start launch failed"
  fi
fi

# 7. P3 meminfo session (10 tabs, 30 min = 30 x 60 s host + renderer dumpsys meminfo)
if is_done "p3_meminfo"; then
  echo "SKIP p3_meminfo (already completed)"
  record_section "PASS" "p3_meminfo" "resumed"
elif [ "$STD_READY" -ne 1 ]; then
  record_section "BLOCKED" "p3_meminfo" "standard APK not installed"
else
  mkdir -p "$OUT/p3-meminfo"
  p3_ok=1
  if ! adb shell am force-stop "$STD_PKG" > "$OUT/p3-meminfo/setup.log" 2>&1 || \
     ! adb shell am start -W -n "$STD_PKG/dev.tvbrowse.w0harness.EntryActivity" \
         --es w0h.url "https://appassets.androidplatform.net/assets/m2-scroll.html?tab=1" >> "$OUT/p3-meminfo/setup.log" 2>&1; then
    p3_ok=0
  else
    if [ "$DRY_RUN" != "1" ]; then sleep 2; fi
    for tab_idx in 2 3 4 5 6 7 8 9 10; do
      if ! adb shell am broadcast \
          -a dev.tvbrowse.w0harness.ADB_HOOK \
          --es w0h.action open_tab \
          --es w0h.url "https://appassets.androidplatform.net/assets/m2-scroll.html?tab=$tab_idx" \
          -p "$STD_PKG" >> "$OUT/p3-meminfo/setup.log" 2>&1; then
        p3_ok=0
        break
      fi
      if [ "$DRY_RUN" != "1" ]; then sleep 0.3; fi
    done
  fi

  if [ "$p3_ok" -eq 1 ]; then
    for sample_idx in $(seq 1 "$P3_SAMPLES"); do
      sample_dir="$OUT/p3-meminfo/sample-$(printf '%02d' "$sample_idx")"
      if ! "$SCRIPT_DIR/meminfo.sh" "$STD_PKG" "$sample_dir" >> "$OUT/p3-meminfo/meminfo.log" 2>&1; then
        p3_ok=0
        break
      fi
      if [ "$sample_idx" -lt "$P3_SAMPLES" ] && [ "$P3_INTERVAL_S" != "0" ]; then
        sleep "$P3_INTERVAL_S"
      fi
    done
    adb shell input keyevent 3 >/dev/null 2>&1 || true
    if [ "$DRY_RUN" != "1" ]; then sleep 1; fi
    pull_pkg_logs "$STD_PKG" "$OUT/w0logs-p3"
  fi

  if [ "$p3_ok" -eq 1 ]; then
    mark_done "p3_meminfo"
    record_section "PASS" "p3_meminfo" "$P3_SAMPLES samples"
  else
    record_section "BLOCKED" "p3_meminfo" "tab setup or meminfo sampling failed"
  fi
fi

mv "$RESULTS_TMP" "$OUT/results.tsv"

python3 - "$OUT" <<'PYSHA' > "$OUT/installed-build-sha.txt"
import pathlib, re, sys
root = pathlib.Path(sys.argv[1])
shas = set()
for p in root.rglob("*"):
    if p.is_file() and p.suffix in (".jsonl", ".txt", ".log"):
        txt = p.read_text(errors="replace")
        shas.update(re.findall(r'"gitSha"\s*:\s*"([^"]+)"', txt))
        for line in txt.splitlines():
            if '"FULLSCREEN_READY"' in line:
                shas.update(re.findall(r'"sha"\s*:\s*"([^"]+)"', line))
print(", ".join(sorted(shas)) if shas else "UNVERIFIED")
PYSHA

python3 "$SCRIPT_DIR/bundle-evidence.py" "$OUT" --rc 0
