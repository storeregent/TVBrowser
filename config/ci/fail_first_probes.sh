#!/usr/bin/env bash
# Fail-first probes (ES-6.1) for the two checks that are compiler or Lint settings, not Gradle tasks of our own:
# Lint HardcodedText (FR-53) and Kotlin allWarningsAsErrors (P-1). Each probe task MUST fail, and its log
# (or Lint report) must show the expected reason. Every other check proves itself with a *FailFirstProof task.
set -euo pipefail

out_dir="build/fail-first-probes"
mkdir -p "$out_dir"
status=0

# probe NAME TASK PATTERN [EXTRA_FILE]: TASK must fail and PATTERN must appear in its log or in EXTRA_FILE.
probe() {
  local name="$1" task="$2" pattern="$3" extra="${4:-}"
  local log="$out_dir/$name.log"
  if ./gradlew --console=plain -Ptvbrowse.failFirstProbes=true "$task" >"$log" 2>&1; then
    echo "::error::fail-first probe '$name' is broken: $task passed"
    grep -E '^w: ' "$log" | head -n 20 || true
    status=1
    return
  fi
  if grep -Eq -- "$pattern" "$log" || { [ -n "$extra" ] && [ -f "$extra" ] && grep -Eq -- "$pattern" "$extra"; }; then
    echo "::notice title=fail-first probe $name::PASS - $task failed as expected ($pattern)"
  else
    echo "::error::fail-first probe '$name' failed for another reason; log tail:"
    tail -n 40 "$log"
    config/ci/annotate_gradle_log.sh "$log" "probe $name"
    status=1
  fi
}

probe lint ":probe-lint:lintDebug" 'HardcodedText' \
  "config/test-fixtures/probes/lint/build/reports/lint-results-debug.xml"
probe kotlin-warning ":probe-kotlin-warning:compileKotlin" 'warnings found and -Werror specified'

exit "$status"
