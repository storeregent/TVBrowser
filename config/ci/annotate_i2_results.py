#!/usr/bin/env python3
"""Publish bounded I-2 observations; missing data is never a candidate decision."""
from __future__ import annotations

import sys
from pathlib import Path

MAX_LENGTH = 2800
PREFIX = "INSTRUMENTATION_STATUS: i2_result="
CURSOR_PREFIX = "INSTRUMENTATION_STATUS: cursor_result="
UA_CH_PREFIX = "INSTRUMENTATION_STATUS: ua_ch_result="
UA_CH_HIGH_PREFIX = "INSTRUMENTATION_STATUS: ua_ch_high_result="
I3_PREFIX = "INSTRUMENTATION_STATUS: i3_result="


def annotations(api: str, out: Path) -> list[str]:
    if api != "36":
        return [f"::notice title=I-2 API {api}::I-2 observations run on API 36."]
    try:
        text = (out / "instrumentation.txt").read_text(encoding="utf-8", errors="replace")
    except OSError:
        return ["::error title=I-2 - BLOCKED::No instrumentation output; no decisions can be made."]
    observations = [line[len(PREFIX):] for line in text.splitlines() if line.startswith(PREFIX)]
    if not observations:
        return [
            "::error title=I-2 - BLOCKED::No I-2 observations; no decisions can be made.",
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
    return lines


def auxiliary_annotations(api: str, out: Path, prefix: str, title: str) -> list[str]:
    if api != "36":
        return [f"::notice title={title} API {api}::Observations run on API 36."]
    try:
        text = (out / "instrumentation.txt").read_text(encoding="utf-8", errors="replace")
    except OSError:
        text = ""
    rows = [line[len(prefix):] for line in text.splitlines() if line.startswith(prefix)]
    if not rows:
        return [f"::warning title={title} - NOT TESTED::No observation was reported."]
    if title in ("UA-CH", "UA-CH high entropy"):
        rows = rows[-1:]
    lines = [f"::notice title={title}::" + row[:MAX_LENGTH].replace("%", "%25").replace("\r", "")
             for row in rows[:10]]
    if len(rows) > 10 or any(len(row) > MAX_LENGTH for row in rows):
        lines.append(f"::error title={title} - BLOCKED::Observation output exceeds its limit.")
    return lines


def ua_ch_annotations(api: str, out: Path) -> list[str]:
    return (auxiliary_annotations(api, out, UA_CH_PREFIX, "UA-CH")
            + auxiliary_annotations(api, out, UA_CH_HIGH_PREFIX, "UA-CH high entropy"))


def i3_annotations(api: str, out: Path) -> list[str]:
    if api != "36":
        return [f"::notice title=I-3 API {api}::I-3 live-site probes run on API 36 only."]
    try:
        text = (out / "instrumentation.txt").read_text(encoding="utf-8", errors="replace")
    except OSError:
        return ["::error title=I-3 - BLOCKED::No instrumentation output; P-1/P-2/P-3 were not observed."]
    rows = [line[len(I3_PREFIX):] for line in text.splitlines() if line.startswith(I3_PREFIX)]
    if not rows:
        return ["::error title=I-3 - BLOCKED::No I-3 observations; P-1/P-2/P-3 were not observed."]

    chunks: list[str] = []
    current = ""
    oversized = False
    for row in rows:
        if len(row) > MAX_LENGTH:
            oversized = True
            if current:
                chunks.append(current)
                current = ""
            chunks.extend(row[index:index + MAX_LENGTH] for index in range(0, len(row), MAX_LENGTH))
        elif current and len(current) + 1 + len(row) > MAX_LENGTH:
            chunks.append(current)
            current = row
        else:
            current = f"{current}\n{row}" if current else row
    if current:
        chunks.append(current)
    notices = [f"::notice title=I-3 measurements (part {index})::" +
               chunk.replace("%", "%25").replace("\r", "").replace("\n", "%0A")
               for index, chunk in enumerate(chunks[:10], 1)]
    expected = ("P1 DDG 213", "P1 DDG default", "P2", "P3")
    missing = [label for label in expected if not any(row.startswith(label) for row in rows)]
    if missing:
        notices.append("::error title=I-3 - BLOCKED::Missing observations: " + ", ".join(missing))
    if oversized:
        notices.append("::error title=I-3 - BLOCKED::An observation exceeded the per-part limit and was split.")
    if len(chunks) > 10:
        notices.append("::error title=I-3 - BLOCKED::Observations exceed annotation capacity; see job log.")
    return notices


def main() -> int:
    if len(sys.argv) != 4 or sys.argv[3] not in ("i2", "cursor", "ua-ch", "i3"):
        return 2
    api, out, section = sys.argv[1], Path(sys.argv[2]), sys.argv[3]
    lines = (annotations(api, out) if section == "i2" else
             auxiliary_annotations(api, out, CURSOR_PREFIX, "Cursor measurement") if section == "cursor" else
             ua_ch_annotations(api, out) if section == "ua-ch" else i3_annotations(api, out))
    print("\n".join(lines))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
