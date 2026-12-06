#!/usr/bin/env bash
# Export the files needed to build and run the app as a zip, using `git archive`.
#
# Usage: tools/repo/export.sh [--ref <commit-ish>] [--out <file.zip>]
#   --ref  what to export (default: HEAD). Only committed content is exported.
#   --out  output zip (default: ${TMPDIR:-/tmp}/tvbrowse-export-<shortsha>.zip).
#          The output must be OUTSIDE the repository, so the export never ends up in git.
#
# What is left out is decided by the `export-ignore` lines in the root .gitattributes
# AS COMMITTED AT <ref> (git archive reads attributes from the archived tree, not from the
# working tree). See reports/repo-hygiene/REPO_HYGIENE_PLAN.md for the classification.
#
# Prints every file in the zip, then a summary (file count, size, SHA-256).
# The script reads the repository only; it never changes, moves or deletes repository files.
set -euo pipefail

usage() { sed -n '2,8p' "$0" | sed 's/^# \{0,1\}//'; }

REF="HEAD"
OUT=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --ref) [ "$#" -ge 2 ] || { usage >&2; exit 2; }; REF="$2"; shift 2 ;;
    --out) [ "$#" -ge 2 ] || { usage >&2; exit 2; }; OUT="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "export.sh: unknown argument: $1" >&2; usage >&2; exit 2 ;;
  esac
done

REPO="$(git rev-parse --show-toplevel)"
SHA="$(git -C "$REPO" rev-parse --verify --quiet "${REF}^{commit}")" || { echo "export.sh: not a commit: $REF" >&2; exit 2; }
SHORT="${SHA:0:7}"
if [ -z "$OUT" ]; then
  OUT="${TMPDIR:-/tmp}/tvbrowse-export-${SHORT}.zip"
fi

OUT_DIR="$(dirname -- "$OUT")"
mkdir -p -- "$OUT_DIR"
OUT_ABS="$(cd -- "$OUT_DIR" && pwd -P)/$(basename -- "$OUT")"
REPO_ABS="$(cd -- "$REPO" && pwd -P)"
case "$OUT_ABS/" in
  "$REPO_ABS"/*) echo "export.sh: refusing to write inside the repository: $OUT_ABS" >&2; exit 2 ;;
esac

if [ "$REF" = "HEAD" ] && ! git -C "$REPO" diff --quiet HEAD -- .gitattributes 2>/dev/null; then
  echo "export.sh: note: .gitattributes has uncommitted changes; the export uses the committed version" >&2
fi

git -C "$REPO" archive --format=zip --prefix="tvbrowse-${SHORT}/" --output="$OUT_ABS" "$SHA"

echo "== Files in $OUT_ABS =="
python3 - "$OUT_ABS" <<'PY'
import sys
import zipfile

with zipfile.ZipFile(sys.argv[1]) as archive:
    names = [i.filename for i in archive.infolist() if not i.is_dir()]
    total = sum(i.file_size for i in archive.infolist() if not i.is_dir())
for name in names:
    print(name)
print(f"== {len(names)} file(s), {total:,} bytes uncompressed ==")
PY
SIZE="$(wc -c < "$OUT_ABS" | tr -d ' ')"
if command -v sha256sum >/dev/null 2>&1; then
  HASH="$(sha256sum "$OUT_ABS" | cut -d' ' -f1)"
else
  HASH="$(shasum -a 256 "$OUT_ABS" | cut -d' ' -f1)"
fi
echo "Export: $OUT_ABS"
echo "Commit: $SHA"
echo "Zip size: $SIZE bytes"
echo "SHA-256: $HASH"
