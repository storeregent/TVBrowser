#!/usr/bin/env python3
"""Publish P5 results and the complete endpoint list as bounded GitHub annotations."""
from __future__ import annotations

import json
import sys
from pathlib import Path

MAX_LENGTH = 3000


def escape(text: str) -> str:
    return text.replace("%", "%25").replace("\r", "").replace("\n", "%0A")


def chunks(text: str) -> list[str]:
    return [text[index:index + MAX_LENGTH] for index in range(0, len(text), MAX_LENGTH)]


def annotations(api: str, out: Path) -> list[str]:
    if api != "36":
        return [f"::notice title=P5 API {api}::P5 runs on API 36; API {api} runs applicable regression tests."]
    try:
        status = (out / "p5-exit.txt").read_text().strip()
        summary = (out / "p5-summary.txt").read_text()
    except OSError:
        return [f"::error title=P5 API {api} - BLOCKED::P5 did not produce an outcome or summary."]
    if status == "1":
        for flavor in ("gms", "nogms"):
            try:
                test_log = (out / "p5" / f"{flavor}-instrumentation.txt").read_text()
            except OSError:
                continue
            causes = [line for line in test_log.splitlines() if line.startswith((
                "INSTRUMENTATION_STATUS: stack=", "INSTRUMENTATION_RESULT: shortMsg=",
                "INSTRUMENTATION_RESULT: longMsg=", "INSTRUMENTATION_FAILED", "Tests run:",
            ))]
            if causes:
                summary += f"\n{flavor} instrumented failure: " + " | ".join(causes[:4]) + "\n"
    parts = chunks(summary)
    lines = [f"::notice title=P5 API {api} (part {n})::{escape(part)}" for n, part in enumerate(parts[:9], 1)]
    results = {}
    try:
        for line in summary.splitlines():
            if line.startswith(("P5 gms welcome: ", "P5 gms home: ", "P5 nogms welcome: ", "P5 nogms home: ")):
                label, payload = line.split(": ", 1)
                if label in results:
                    raise ValueError("duplicate flavor result")
                results[label] = json.loads(payload)
        expected = {f"P5 {flavor} {phase}" for flavor in ("gms", "nogms") for phase in ("welcome", "home")}
        passed = len(parts) <= 9 and set(results) == expected and all(
            value.get("status") == "PASS" and not value.get("unclassified")
            and (not label.endswith("welcome") or value.get("uid_bytes") == 0)
            for label, value in results.items()
        )
    except (ValueError, AttributeError, TypeError):
        passed = False
    if status == "0" and passed:
        lines.append(
            f"::notice title=P5 API {api} - PASS::Both Welcome UID deltas were zero; "
            "all destinations were reviewed; Home UID deltas are reported.",
        )
    elif status in ("0", "1"):
        lines.append(
            f"::error title=P5 API {api} - FAIL::Unreviewed traffic, Welcome UID bytes, "
            "an idle-path failure, or incomplete results; see summary.",
        )
    else:
        lines.append(
            f"::error title=P5 API {api} - BLOCKED::Capture, attribution, or destination review is incomplete.",
        )
    return lines


def main() -> int:
    if len(sys.argv) != 3:
        return 2
    print("\n".join(annotations(sys.argv[1], Path(sys.argv[2]))))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
