#!/usr/bin/env bash
# Blocking emulator C-suite. run-m3 is the same local-only sequence used on TV;
# this wrapper labels provenance without inventing any physical W0 status.
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT="${2:-acceptance-out-m3}"
mkdir -p "$OUT"
printf 'Emulator evidence only — API 34 TV; not physical-device validation.\n' > "$OUT/PROVENANCE.txt"
exec "$SCRIPT_DIR/run-m3.sh" "${1:-dev.tvbrowse.w0harness}" "$OUT"
