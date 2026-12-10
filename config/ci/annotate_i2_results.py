#!/usr/bin/env python3
"""Publish bounded I-2 observations; missing data is never a candidate decision."""
from __future__ import annotations

import sys
from pathlib import Path

MAX_LENGTH = 2800
PREFIX = "INSTRUMENTATION_STATUS: i2_result="


def annotations(api: str, out: Path) -> list[str]:
    if api != "36":
        return [f"::notice title=I-2 API {api}::I-2 observations run on API 36."]
    try:
        text = (out / "instrumentation.txt").read_text(encoding="utf-8", errors="replace")
    except OSError:
        return ["::error title=I-2 - BLOCKED::No instrumentation output; no decisions can be made."]
    observations = [line[len(PREFIX):] for line in text.splitlines() if line.startswith(PREFIX)]
    if not observations:
        return ["::error title=I-2 - BLOCKED::No I-2 observations; no decisions can be made."]
    parts: list[str] = []
    current = ""
    oversized = False
    for observation in observations:
        if len(observation) > MAX_LENGTH:
            oversized = True
            if current:
                parts.append(current)
                current = ""
            parts.extend(observation[index:index + MAX_LENGTH] for index in range(0, len(observation), MAX_LENGTH))
        elif current and len(current) + 1 + len(observation) > MAX_LENGTH:
            parts.append(current)
            current = observation
        else:
            current = f"{current}\n{observation}" if current else observation
    if current:
        parts.append(current)
    lines = [f"::notice title=I-2 observations (part {index})::"
             + part.replace("%", "%25").replace("\r", "").replace("\n", "%0A")
             for index, part in enumerate(parts[:10], 1)]
    labels = {item.split(": ", 1)[0] for item in observations}
    expected = {
        *(f"viewport {trial} {page}" for trial in (
            "baseline", "wide-overview-auto", "wide-overview-100", "wide-overview-150", "density-160", "density-240",
        ) for page in ("meta", "no-meta")),
        *(f"pointer {kind} {target}" for kind in ("A-hover", "A2", "B", "C")
          for target in ("hover-menu", "select", "text", "link", "frame", "close")),
        "IME A2", "IME B", "IME C", "scroll inner", "scroll outer-target", "mouse dispatch",
    }
    missing = sorted(expected - labels)
    if missing:
        lines.append("::error title=I-2 - BLOCKED::Missing observations: " + ", ".join(missing))
    if oversized:
        lines.append("::error title=I-2 - BLOCKED::An observation exceeded the per-part limit and was split.")
    if len(parts) > 10:
        lines.append(
            "::error title=I-2 - BLOCKED::Observations exceed annotation capacity; see job log and fix output.",
        )
    return lines


def main() -> int:
    if len(sys.argv) != 3:
        return 2
    print("\n".join(annotations(sys.argv[1], Path(sys.argv[2]))))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
