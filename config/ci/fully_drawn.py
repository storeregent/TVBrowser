#!/usr/bin/env python3
"""Extract Android's reportFullyDrawn duration for an exact component from a logcat snapshot."""

from __future__ import annotations

import re
import sys
from pathlib import Path

DURATION = re.compile(r"^(?:(\d+)m)?(?:(\d+)s)?(?:(\d+)ms)?$")


def millis(duration: str) -> int:
    """Android formats durations as e.g. 432ms, 1s230ms, or 1m2s3ms."""
    match = DURATION.fullmatch(duration.removeprefix("+"))
    if match is None or not any(match.groups()):
        raise ValueError(f"invalid duration: {duration}")
    minutes, seconds, milliseconds = (int(part or 0) for part in match.groups())
    value = minutes * 60_000 + seconds * 1_000 + milliseconds
    if value <= 0:
        raise ValueError(f"invalid duration: {duration}")
    return value


def extract(log: str, component: str) -> int:
    prefix = f"Fully drawn {component}: "
    matching = [line.split(prefix, 1)[1].split()[0] for line in log.splitlines() if prefix in line]
    if not matching:
        raise ValueError(f"no fully drawn report for {component}")
    return millis(matching[-1])


def main() -> int:
    try:
        print(extract(Path(sys.argv[1]).read_text(), sys.argv[2]))
    except (IndexError, OSError, ValueError) as error:
        print(error, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
