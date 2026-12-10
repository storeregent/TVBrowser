#!/usr/bin/env python3
"""Classify P5 only after emulator shutdown flushes the whole packet capture."""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from p5_netstats import deltas, total_bytes
from p5_pcap import read_pcap
from p5_report import classify


def finalize(out: Path, capture: Path, proxy: Path, expected: Path) -> int:
    try:
        categories = json.loads(expected.read_text(encoding="utf-8"))["categories"]
        if not isinstance(categories, dict) or not all(isinstance(v, str) for v in categories.values()):
            raise ValueError("P5 categories must be a descriptive mapping")
        if set(categories) != {"dns_resolver", "connectivity_check", "play_services_push", "google_endpoints"}:
            raise ValueError("missing P5 background traffic categories")
    except (OSError, ValueError, KeyError, TypeError) as error:
        print(f"FAIL P5 category documentation: {error}")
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
          "Destinations are INFO, not proof of OS or Play services ownership.")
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
            before_stats = (out / f"{flavor}-before-netstats.txt").read_text()
            welcome_stats = (out / f"{flavor}-welcome-netstats.txt").read_text()
            home_stats = (out / f"{flavor}-home-netstats.txt").read_text()
            welcome_bytes, home_bytes = deltas(before_stats, welcome_stats, home_stats, uid)
            for phase, start_at, end_at, count in (
                ("welcome", start, middle, welcome_bytes), ("home", middle, end, home_bytes),
            ):
                result = classify(count, capture, proxy, start_at, end_at, guest)
                entry = {"status": result.status, "uid": uid, "uid_bytes": result.app_bytes,
                         "destinations_info": result.observed}
                print(f"P5 {flavor} {phase}: {json.dumps(entry, sort_keys=True)}")
                statuses.append(result.status)
            try:
                response = (out / f"{flavor}-control-response.txt").read_text().strip()
                control_time = float((out / f"{flavor}-control-time.txt").read_text())
                control_stats = (out / f"{flavor}-control-netstats.txt").read_text()
                control_bytes = total_bytes(control_stats, uid) - total_bytes(home_stats, uid)
                if (control_time < end or control_bytes <= 0
                        or not response.startswith(("HTTP/1.1 200", "HTTP/1.0 200"))):
                    raise ValueError(f"response={response!r}, UID delta={control_bytes}, control time={control_time}")
                entry = {"status": "PASS", "uid": uid, "uid_bytes": control_bytes}
                print(f"P5 {flavor} app-UID positive control: {json.dumps(entry, sort_keys=True)}")
            except (OSError, ValueError, TypeError) as error:
                print(f"BLOCKED (evidence) P5 {flavor} app-UID positive control: {error}")
                statuses.append("BLOCKED")
        except (OSError, ValueError, KeyError, TypeError, json.JSONDecodeError) as error:
            print(f"FAIL P5 {flavor} evidence: {error}")
            statuses.append("FAIL")
    return 1 if "FAIL" in statuses else 3 if "BLOCKED" in statuses else 0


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
