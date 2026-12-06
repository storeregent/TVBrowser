#!/usr/bin/env python3
"""Find StrictMode policy violations that come from the app package in an `adb logcat -d` dump.

TECH_SPEC v1.3.1 §3.3 rule 5 and §3.6 (P-3): debug builds log StrictMode violations (`penaltyLog`), and the
instrumented CI run fails on every violation whose stack contains the app package.

Usage:
    python3 config/ci/strictmode_scan.py LOGCAT [--package dev.tvbrowse]

Exit code: 0 = no app violations, 1 = app violations found, 2 = usage error.

How it works: logcat lines with the tag `StrictMode` are grouped into one block per process. A block starts
at a line that is not a stack line (`at ...`, `Caused by: ...`, `... N more`, `Suppressed: ...`, a throwable class line) and holds
the stack lines that follow from the same process. A block is an app violation if any of its lines contains
the package. This covers the API 28+ format ("StrictMode policy violation ...: android.os.strictmode.*")
and the API 26 format (thread violations, and VM violations logged as "A resource was acquired ...").
This runs in the emulator job, which has no Gradle build (it uses the fast job's APKs).
"""

from __future__ import annotations

import argparse
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

TAG = "StrictMode"
DEFAULT_PACKAGE = "dev.tvbrowse"

# threadtime: "12-05 14:22:01.123  1234  1250 D StrictMode: message"
_THREADTIME = re.compile(r"^\S+\s+\S+\s+(?P<pid>\d+)\s+\d+\s+[VDIWEFS]\s+(?P<tag>.*?)\s*: (?P<msg>.*)$")
# brief: "D/StrictMode( 1234): message"
_BRIEF = re.compile(r"^[VDIWEFS]/(?P<tag>[^(]*?)\(\s*(?P<pid>\d+)\): (?P<msg>.*)$")
_STACK_LINE = re.compile(
    r"^\s*(at |Caused by: |Suppressed: |\.\.\. \d+ more)"
    # The throwable line of an API 26 VM violation: "java.lang.Throwable: Explicit termination method ..."
    r"|^[A-Za-z_$][\w$]*(\.[\w$]+)*\.[\w$]*(Throwable|Exception|Error|Violation)(: |$)",
)


@dataclass
class Violation:
    pid: str
    lines: list[str] = field(default_factory=list)

    @property
    def header(self) -> str:
        return self.lines[0].strip()

    def first_frame(self, package: str) -> str | None:
        return next((line.strip() for line in self.lines if package in line), None)


def _parse(line: str) -> tuple[str, str, str] | None:
    match = _THREADTIME.match(line) or _BRIEF.match(line)
    if match is None:
        return None
    return match.group("pid"), match.group("tag").strip(), match.group("msg")


def strictmode_blocks(lines: list[str]) -> list[Violation]:
    """Every StrictMode block in the log, in order, whether or not it comes from the app."""
    blocks: list[Violation] = []
    current: dict[str, Violation] = {}
    for raw in lines:
        parsed = _parse(raw.rstrip("\r\n"))
        if parsed is None:
            continue
        pid, tag, msg = parsed
        if tag != TAG:
            continue
        block = current.get(pid)
        if block is None or not _STACK_LINE.match(msg):
            block = Violation(pid)
            blocks.append(block)
            current[pid] = block
        block.lines.append(msg)
    return blocks


def app_violations(lines: list[str], package: str = DEFAULT_PACKAGE) -> list[Violation]:
    """The StrictMode blocks whose header or stack contains [package]."""
    return [block for block in strictmode_blocks(lines) if any(package in line for line in block.lines)]


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("logcat", type=Path)
    parser.add_argument("--package", default=DEFAULT_PACKAGE)
    args = parser.parse_args(argv)
    if not args.logcat.is_file():
        print(f"strictmode_scan: no such file: {args.logcat}", file=sys.stderr)
        return 2

    lines = args.logcat.read_text(encoding="utf-8", errors="replace").splitlines()
    blocks = strictmode_blocks(lines)
    violations = app_violations(lines, args.package)
    if not violations:
        print(f"StrictMode: 0 violations from {args.package} ({len(blocks)} StrictMode block(s) in the log)")
        return 0
    print(f"StrictMode: {len(violations)} violation(s) from {args.package}:")
    for violation in violations:
        print(f"  pid {violation.pid}: {violation.header} | {violation.first_frame(args.package)}")
    return 1


if __name__ == "__main__":
    sys.exit(main())
