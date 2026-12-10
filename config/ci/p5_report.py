#!/usr/bin/env python3
"""Fail-closed P5 classification helpers; a proxy or pcap alone does not prove process attribution."""
from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path

from p5_pcap import Endpoint, read_pcap


@dataclass(frozen=True)
class P5Result:
    status: str
    app_bytes: int
    unclassified: tuple[str, ...]
    observed: tuple[str, ...]


def classify(
    app_bytes: int,
    pcap: Path,
    proxy_log: Path,
    start: float,
    end: float,
    guest_addresses: set[str],
    expected_non_app: set[str],
    require_zero: bool = True,
) -> P5Result:
    """Classify UID byte deltas and report all other destinations for review.

    `app_bytes` must be supplied by netstats UID deltas. Proxy logs and pcaps
    do not carry UID ownership; non-app is only assigned from a Lead-reviewed expected set. A missing
    input or unreviewed endpoint is not a pass. Home reports bytes without asserting ownership.
    """
    if app_bytes < 0 or not guest_addresses or end <= start:
        raise ValueError("invalid UID evidence, guest addresses or capture interval")
    endpoints: set[Endpoint] = read_pcap(pcap, start, end)
    observed = {
        f"ip:{item.destination}:{item.protocol}:{item.port if item.port is not None else '*'}"
        for item in endpoints
        if item.source in guest_addresses
    }
    for line in proxy_log.read_text(encoding="utf-8").splitlines():
        item = json.loads(line)
        if start <= item["time"] <= end:
            observed.add(f"proxy:{item['host']}:{item['port']}")
    unknown = tuple(sorted(observed - expected_non_app))
    status = "FAIL" if unknown or (require_zero and app_bytes) else "PASS"
    return P5Result(status, app_bytes, unknown, tuple(sorted(observed)))
