#!/usr/bin/env bash
# I-2 changes display density temporarily. Reset and verify, including on a failed smoke run.
set -Eeuo pipefail
adb shell wm density reset >/dev/null
state="$(adb shell wm density | tr -d '\r')"
if [[ "$state" != *'Physical density:'* || "$state" == *'Override density:'* ]]; then
  echo "BLOCKED: display density was not reset: $state" >&2
  exit 1
fi
echo "I-2 display density reset: $state"
