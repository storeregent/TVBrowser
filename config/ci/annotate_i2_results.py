#!/usr/bin/env python3
"""Publish bounded I-2 observations; missing data is never a candidate decision."""
from __future__ import annotations

import sys
from pathlib import Path

MAX_LENGTH = 2800
PREFIX = "INSTRUMENTATION_STATUS: i2_result="
CURSOR_PREFIX = "INSTRUMENTATION_STATUS: cursor_result="
UA_CH_PREFIX = "INSTRUMENTATION_STATUS: ua_ch_result="


def annotations(api: str, out: Path) -> list[str]:
    if api != "36":
        return [f"::notice title=I-2 API {api}::I-2 observations run on API 36."]
    try:
        text = (out / "instrumentation.txt").read_text(encoding="utf-8", errors="replace")
    except OSError:
        return ["::error title=I-2 - BLOCKED::No instrumentation output; no decisions can be made."]
    observations = [line[len(PREFIX):] for line in text.splitlines() if line.startswith(PREFIX)]
    cursor = [line[len(CURSOR_PREFIX):] for line in text.splitlines() if line.startswith(CURSOR_PREFIX)]
    hints = [line[len(UA_CH_PREFIX):] for line in text.splitlines() if line.startswith(UA_CH_PREFIX)]
    hint_lines = ["::warning title=UA-CH - NOT TESTED::No Client Hints observation was reported."]
    if hints:
        hint_lines = ["::notice title=UA-CH::" + hints[-1][:MAX_LENGTH].replace("%", "%25").replace("\r", "")]
    cursor_lines = [
        "::notice title=Cursor measurement::" + row[:MAX_LENGTH].replace("%", "%25").replace("\r", "")
        for row in cursor[:10]
    ]
    if len(cursor) > 10 or any(len(row) > MAX_LENGTH for row in cursor):
        cursor_lines.append("::error title=Cursor measurements - BLOCKED::Observation output exceeds its limit.")
    if not observations:
        return [
            "::error title=I-2 - BLOCKED::No I-2 observations; no decisions can be made.",
            *cursor_lines,
            *hint_lines,
        ]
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
            "baseline", "wide-overview-auto", "display-density-213",
        ) for page in ("meta", "no-meta")),
        *(f"pointer {kind} {target}" for kind in ("A-hover", "A2", "B", "C")
          for target in ("hover-menu", "select", "text", "link", "frame", "close")),
        "IME A2", "IME B", "IME C", "scroll inner", "scroll outer-target", "touch-drag inner", "mouse dispatch",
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
    return lines + cursor_lines + hint_lines


def main() -> int:
    if len(sys.argv) != 3:
        return 2
    print("\n".join(annotations(sys.argv[1], Path(sys.argv[2]))))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
