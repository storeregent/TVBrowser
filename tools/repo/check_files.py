#!/usr/bin/env python3
"""Block build outputs, keystores and large binaries from entering the repository.

Usage:
    python3 tools/repo/check_files.py --base <commit>   # files added/changed since <commit> (PR mode)
    python3 tools/repo/check_files.py --all             # every file tracked at HEAD
    python3 tools/repo/check_files.py --all --rev <ref> # every file tracked at <ref>

Rules (a path listed in tools/repo/file_allowlist.txt is exempt from all of them):
  1. Build outputs and caches: any path segment in BUILD_DIRS (build/, .gradle/, .kotlin/, ...)
     or a file suffix in BUILD_SUFFIXES (.apk, .aab, .dex, .class, .pyc, ...) or local.properties.
  2. Keystores and signing material: suffix in KEYSTORE_SUFFIXES (.jks, .keystore, .p12, .pfx, .pepk)
     or the file name keystore.properties.
  3. Binary files larger than 1 MiB (1,048,576 bytes). A file is binary if its first 8,000 bytes
     contain a NUL byte (the same heuristic git uses).
Text files larger than 1 MiB are reported as a notice only (raw evidence logs are text).

Content and sizes are read from git objects at the given revision, not from the working tree.
In PR mode only added, copied, modified, renamed or type-changed files are checked
(`git diff --diff-filter=ACMRT <base>...<rev>`), so files that are already on the base branch
never fail a PR.

Exit code: 0 = clean, 1 = violations, 2 = usage or git error.
When GITHUB_ACTIONS=true, violations are also printed as ::error annotations.
"""
from __future__ import annotations

import argparse
import fnmatch
import os
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ALLOWLIST_FILE = Path(__file__).resolve().parent / "file_allowlist.txt"

MAX_BINARY_BYTES = 1024 * 1024
BINARY_SNIFF_BYTES = 8000

BUILD_DIRS = {
    "build", ".gradle", ".kotlin", ".cxx", ".externalNativeBuild", "captures",
    "__pycache__", ".pytest_cache", ".ruff_cache", ".mypy_cache", ".venv", "node_modules",
}
BUILD_SUFFIXES = {".apk", ".aab", ".apks", ".ap_", ".dex", ".class", ".pyc", ".pyo", ".hprof", ".iml"}
BUILD_NAMES = {"local.properties"}
KEYSTORE_SUFFIXES = {".jks", ".keystore", ".p12", ".pfx", ".pepk"}
KEYSTORE_NAMES = {"keystore.properties"}


@dataclass(frozen=True)
class Finding:
    path: str
    rule: str
    detail: str


def git(*args: str, binary: bool = False) -> str | bytes:
    result = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, check=False)
    if result.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)} failed: {result.stderr.decode(errors='replace').strip()}")
    return result.stdout if binary else result.stdout.decode()


def load_allowlist(path: Path = ALLOWLIST_FILE) -> list[str]:
    """One path or glob per line; text after '#' is the reason. Globs use fnmatch (`*` crosses '/')."""
    if not path.exists():
        return []
    patterns = []
    for raw in path.read_text(encoding="utf-8").splitlines():
        entry = raw.split("#", 1)[0].strip()
        if entry:
            patterns.append(entry)
    return patterns


def is_allowed(path: str, patterns: list[str]) -> bool:
    return any(fnmatch.fnmatchcase(path, pattern) for pattern in patterns)


def classify_path(path: str) -> Finding | None:
    """Rules 1 and 2: decided by the path alone."""
    parts = path.split("/")
    name = parts[-1]
    suffix = os.path.splitext(name)[1].lower()
    for segment in parts[:-1]:
        if segment in BUILD_DIRS:
            return Finding(path, "build-output", f"inside a build/cache directory '{segment}/'")
    if suffix in BUILD_SUFFIXES or name in BUILD_NAMES:
        return Finding(path, "build-output", f"build output or local file ('{suffix or name}')")
    if suffix in KEYSTORE_SUFFIXES or name in KEYSTORE_NAMES:
        return Finding(path, "keystore", "keystore or signing material")
    return None


def is_binary(head: bytes) -> bool:
    return b"\0" in head[:BINARY_SNIFF_BYTES]


def changed_files(base: str, rev: str) -> list[str]:
    out = git("diff", "--name-only", "-z", "--no-renames", "--diff-filter=ACMRT", f"{base}...{rev}")
    return [p for p in str(out).split("\0") if p]


def tracked_files(rev: str) -> list[str]:
    out = git("ls-tree", "-r", "-z", "--name-only", rev)
    return [p for p in str(out).split("\0") if p]


def blob_size(rev: str, path: str) -> int:
    return int(str(git("cat-file", "-s", f"{rev}:{path}")).strip())


def blob_head(rev: str, path: str) -> bytes:
    data = git("cat-file", "blob", f"{rev}:{path}", binary=True)
    return bytes(data)[:BINARY_SNIFF_BYTES]


def is_regular_blob(rev: str, path: str) -> bool:
    """Only blob objects are checked; submodule entries (commit objects) are skipped."""
    return str(git("cat-file", "-t", f"{rev}:{path}")).strip() == "blob"


def check(paths: list[str], rev: str, allowlist: list[str]) -> tuple[list[Finding], list[Finding]]:
    errors: list[Finding] = []
    notices: list[Finding] = []
    for path in sorted(set(paths)):
        if not is_regular_blob(rev, path):
            continue
        allowed = is_allowed(path, allowlist)
        by_path = classify_path(path)
        if by_path and not allowed:
            errors.append(by_path)
            continue
        size = blob_size(rev, path)
        if size > MAX_BINARY_BYTES:
            if is_binary(blob_head(rev, path)):
                if not allowed:
                    detail = f"binary file of {size:,} bytes (limit {MAX_BINARY_BYTES:,})"
                    errors.append(Finding(path, "large-binary", detail))
            else:
                notices.append(Finding(path, "large-text", f"text file of {size:,} bytes (notice only)"))
    return errors, notices


def stale_allowlist_entries(allowlist: list[str], rev: str) -> list[str]:
    files = tracked_files(rev)
    return [p for p in allowlist if not any(fnmatch.fnmatchcase(f, p) for f in files)]


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--base", help="check files added/changed since this commit (PR mode)")
    mode.add_argument("--all", action="store_true", help="check every tracked file")
    parser.add_argument("--rev", default="HEAD", help="revision to check (default: HEAD)")
    parser.add_argument("--allowlist", type=Path, default=ALLOWLIST_FILE, help="allow-list file")
    args = parser.parse_args(argv)

    try:
        allowlist = load_allowlist(args.allowlist)
        paths = tracked_files(args.rev) if args.all else changed_files(args.base, args.rev)
        errors, notices = check(paths, args.rev, allowlist)
        stale = stale_allowlist_entries(allowlist, args.rev)
    except RuntimeError as exc:
        print(f"check_files: {exc}", file=sys.stderr)
        return 2

    annotate = os.environ.get("GITHUB_ACTIONS") == "true"
    for finding in notices:
        print(f"NOTICE {finding.rule}: {finding.path}: {finding.detail}")
    for pattern in stale:
        print(f"NOTICE allow-list entry matches no tracked file (yet): {pattern}")
    for finding in errors:
        print(f"ERROR {finding.rule}: {finding.path}: {finding.detail}")
        if annotate:
            print(f"::error file={finding.path},title=repo-hygiene {finding.rule}::{finding.detail}. "
                  f"Remove it, or add the path to tools/repo/file_allowlist.txt with a reason (Lead approval).")
    scope = f"all files at {args.rev}" if args.all else f"changes {args.base}...{args.rev}"
    print(f"check_files: {len(paths)} file(s) checked ({scope}); {len(errors)} violation(s), {len(notices)} notice(s)")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
