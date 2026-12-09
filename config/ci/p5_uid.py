#!/usr/bin/env python3
"""Validate a UID-specific iptables observation used by P5; never infer UID from a packet capture."""
from __future__ import annotations

import re

CHAIN = "TVBROWSE_P5"


def packets(uid: int, output_rules: str, chain_counters: str) -> int:
    """Return packet count only when the owner hook and its single counter rule are both verifiable."""
    if uid <= 0:
        raise ValueError("invalid app UID")
    expected = f"-A OUTPUT -m owner --uid-owner {uid} -j {CHAIN}"
    hooks = [line.strip() for line in output_rules.splitlines() if f"-j {CHAIN}" in line]
    if hooks != [expected]:
        raise ValueError("missing, ambiguous or unexpected UID-specific OUTPUT hook")
    lines = chain_counters.splitlines()
    if not lines or not re.match(rf"^Chain {CHAIN} \(\d+ references?\)", lines[0]):
        raise ValueError("missing or unexpected P5 chain")
    entries = []
    for line in lines:
        match = re.match(r"^\s*(\d+)\s+(\d+)\s+(\S+)\s+", line)
        if match:
            entries.append((int(match.group(1)), match.group(3)))
    if len(entries) != 1 or entries[0][1] != "RETURN":
        raise ValueError("missing, ambiguous or unexpected P5 packet counter")
    return entries[0][0]
