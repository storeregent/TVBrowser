#!/usr/bin/env python3
"""Classify P5 only after emulator shutdown flushes the whole packet capture."""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from p5_pcap import read_pcap
from p5_report import classify
from p5_uid import packets


def finalize(out: Path, capture: Path, proxy: Path, expected: Path, probe_port: int) -> int:
    try:
        allowlists = json.loads(expected.read_text(encoding="utf-8"))
        if not isinstance(allowlists, dict) or set(allowlists) != {"gms", "nogms"}:
            raise ValueError("expected destinations must list both distribution flavors")
        if any(not isinstance(items, list) or any(not isinstance(item, str) for item in items)
               for items in allowlists.values()):
            raise ValueError("each flavor's expected destinations must be a list of strings")
    except (OSError, ValueError, KeyError, TypeError) as error:
        print(f"BLOCKED (evidence) P5 destination review: {error}")
        return 3
    try:
        first_start = min(float((out / f"{flavor}-start.txt").read_text()) for flavor in ("nogms", "gms"))
        guests = set().union(*(
            set((out / f"{flavor}-addresses.txt").read_text().splitlines()) for flavor in ("nogms", "gms")
        ))
        entries = [json.loads(line) for line in proxy.read_text().splitlines() if line.strip()]
        proxy_control = any(
            event["time"] < first_start and event["host"] == "10.0.2.2" and event["port"] == probe_port
            for event in entries
        )
        packets_before = read_pcap(capture, 0, first_start)
        pcap_control = any(
            item.source in guests and item.destination == "10.0.2.2" and item.protocol == 6 and item.port == probe_port
            for item in packets_before
        )
        if not proxy_control or not pcap_control:
            raise ValueError("the local page-server control was not observed by both proxy and packet capture")
    except (OSError, ValueError, KeyError, TypeError, json.JSONDecodeError) as error:
        print(f"BLOCKED (evidence) P5 capture control: {error}")
        return 3
    statuses = []
    for flavor in ("nogms", "gms"):
        try:
            start = float((out / f"{flavor}-start.txt").read_text())
            end = float((out / f"{flavor}-end.txt").read_text())
            if end - start < 120:
                raise ValueError("capture is shorter than both required 60-second idle periods")
            uid = int((out / f"{flavor}-uid.txt").read_text())
            guest = set((out / f"{flavor}-addresses.txt").read_text().splitlines())
            ipv4 = packets(uid, (out / f"{flavor}-iptables-rules.txt").read_text(),
                           (out / f"{flavor}-iptables-counters.txt").read_text())
            ipv6 = packets(uid, (out / f"{flavor}-ip6tables-rules.txt").read_text(),
                           (out / f"{flavor}-ip6tables-counters.txt").read_text())
            result = classify(ipv4 + ipv6, capture, proxy, start, end, guest, set(allowlists[flavor]))
            entry = {"status": result.status, "app_packets": result.app_packets,
                     "observed": result.observed, "unclassified": result.unclassified}
            print(f"P5 {flavor}: {json.dumps(entry, sort_keys=True)}")
            statuses.append(result.status)
        except (OSError, ValueError, KeyError, TypeError, json.JSONDecodeError) as error:
            print(f"BLOCKED (evidence) P5 {flavor}: {error}")
            statuses.append("BLOCKED")
    return 1 if "FAIL" in statuses else 3 if "BLOCKED" in statuses else 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--capture", type=Path, required=True)
    parser.add_argument("--proxy", type=Path, required=True)
    parser.add_argument("--expected", type=Path, required=True)
    parser.add_argument("--probe-port", type=int, required=True)
    args = parser.parse_args()
    return finalize(args.out, args.capture, args.proxy, args.expected, args.probe_port)


if __name__ == "__main__":
    raise SystemExit(main())
