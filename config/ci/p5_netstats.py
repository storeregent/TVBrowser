#!/usr/bin/env python3
"""Parse untagged per-UID network history; netstats has no per-connection attribution."""
from __future__ import annotations

import re


def total_bytes(text: str, uid: int) -> int:
    if uid <= 0 or "UID stats:" not in text:
        raise ValueError("missing UID stats or invalid UID")
    # The UID tag section duplicates traffic by socket tag, so count only the untagged UID section.
    section = text.split("UID stats:", 1)[1].split("UID tag stats:", 1)[0]
    if "Complete history:" not in section:
        raise ValueError("missing complete UID history")
    active = False
    total = 0
    for line in section.splitlines():
        if "uid=" in line and "ident=" in line:
            match = re.search(r"\buid=(-?\d+)\b.*\btag=(\S+)", line)
            if not match:
                raise ValueError("unrecognized netstats UID identity")
            active = int(match.group(1)) == uid and match.group(2) in ("0x0", "0")
        elif active and ("st=" in line or "bucketStart=" in line):
            rx = re.search(r"\b(?:rb|rxBytes)=(\d+)\b", line)
            tx = re.search(r"\b(?:tb|txBytes)=(\d+)\b", line)
            if not rx or not tx:
                raise ValueError("unrecognized netstats history bucket")
            total += int(rx.group(1)) + int(tx.group(1))
    return total


def deltas(before: str, welcome: str, home: str, uid: int) -> tuple[int, int]:
    values = [total_bytes(snapshot, uid) for snapshot in (before, welcome, home)]
    if values != sorted(values):
        raise ValueError("netstats counters decreased")
    return values[1] - values[0], values[2] - values[1]
