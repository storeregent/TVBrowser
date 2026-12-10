#!/usr/bin/env python3
"""Classify P5 only after emulator shutdown flushes the whole packet capture."""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from p5_netstats import deltas
from p5_pcap import read_pcap
from p5_report import classify


def finalize(out: Path, capture: Path, proxy: Path, expected: Path) -> int:
    try:
        allowlists = json.loads(expected.read_text(encoding="utf-8"))
        if not isinstance(allowlists, dict) or set(allowlists) != {"gms", "nogms"}:
            raise ValueError("expected destinations must list both distribution flavors")
        if any(not isinstance(items, list) or any(not isinstance(item, str) for item in items)
               for items in allowlists.values()):
            raise ValueError("each flavor's expected destinations must be a list of strings")
    except (OSError, ValueError, KeyError, TypeError) as error:
        print(f"FAIL P5 destination review: {error}")
        return 1
    # Check the sensors separately, even when one file is missing or corrupt.
    errors = []
    proxy_control = pcap_control = False
    try:
        first_start = min(float((out / f"{flavor}-start.txt").read_text()) for flavor in ("nogms", "gms"))
    except (OSError, ValueError) as error:
        first_start = 0
        errors.append(f"control timing: {error}")
    try:
        entries = [json.loads(line) for line in proxy.read_text().splitlines() if line.strip()]
        proxy_control = any(
            event["time"] < first_start and event["host"] == "203.0.113.10"
            and event["port"] == 80 and event.get("control") is True for event in entries
        )
    except (OSError, ValueError, KeyError, TypeError) as error:
        errors.append(f"proxy: {error}")
    try:
        guests = set().union(*(
            set((out / f"{flavor}-addresses.txt").read_text().splitlines()) for flavor in ("nogms", "gms")
        ))
        packets_before = read_pcap(capture, 0, first_start)
        pcap_control = any(
            item.source in guests and item.destination == "203.0.113.10" and item.protocol == 6 and item.port == 80
            for item in packets_before
        )
    except (OSError, ValueError, KeyError, TypeError) as error:
        errors.append(f"pcap: {error}")
    print(f"P5 proxy saw control: {'yes' if proxy_control else 'no'}")
    print(f"P5 pcap saw control: {'yes' if pcap_control else 'no'}")
    if not proxy_control or not pcap_control or errors:
        failed = [name for name, ok in (("proxy", proxy_control), ("pcap", pcap_control)) if not ok]
        print(f"BLOCKED (evidence) P5 capture control: failed sensor(s): {', '.join(failed) or 'none'}"
              + (f"; {'; '.join(errors)}" if errors else ""))
        return 3
    print("P5 attribution: UID deltas are app-wide; endpoint sensors do not establish process ownership. "
          "Reviewed endpoints are expected WebView/OS, not proven process attribution.")
    statuses = []
    for flavor in ("nogms", "gms"):
        try:
            start = float((out / f"{flavor}-start.txt").read_text())
            middle = float((out / f"{flavor}-welcome-time.txt").read_text())
            end = float((out / f"{flavor}-home-time.txt").read_text())
            if middle - start < 60 or end - middle < 60:
                raise ValueError("capture is shorter than the two required 60-second idle periods")
            uid = int((out / f"{flavor}-uid.txt").read_text())
            guest = set((out / f"{flavor}-addresses.txt").read_text().splitlines())
            welcome_bytes, home_bytes = deltas(
                (out / f"{flavor}-before-netstats.txt").read_text(),
                (out / f"{flavor}-welcome-netstats.txt").read_text(),
                (out / f"{flavor}-home-netstats.txt").read_text(), uid,
            )
            for phase, start_at, end_at, count in (
                ("welcome", start, middle, welcome_bytes), ("home", middle, end, home_bytes),
            ):
                result = classify(count, capture, proxy, start_at, end_at, guest, set(allowlists[flavor]),
                                  require_zero=phase == "welcome")
                entry = {"status": result.status, "uid": uid, "uid_bytes": result.app_bytes,
                         "observed": result.observed,
                         "reviewed_webview_os": sorted(set(result.observed) & set(allowlists[flavor])),
                         "unclassified": result.unclassified}
                print(f"P5 {flavor} {phase}: {json.dumps(entry, sort_keys=True)}")
                statuses.append(result.status)
        except (OSError, ValueError, KeyError, TypeError, json.JSONDecodeError) as error:
            print(f"FAIL P5 {flavor} evidence: {error}")
            statuses.append("FAIL")
    return 1 if "FAIL" in statuses else 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--capture", type=Path, required=True)
    parser.add_argument("--proxy", type=Path, required=True)
    parser.add_argument("--expected", type=Path, required=True)
    args = parser.parse_args()
    return finalize(args.out, args.capture, args.proxy, args.expected)


if __name__ == "__main__":
    raise SystemExit(main())
