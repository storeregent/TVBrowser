#!/usr/bin/env python3
"""Readable failure details from the emulator smoke output, for GitHub annotations (Lead review R-2 of #62).

Neither the Lead nor the agents can download job logs or artifacts, so the annotations must carry the evidence:

  tests OUT_DIR    one line with the outcome of every instrumented test (from instrumentation.txt);
  details OUT_DIR  the failing instrumented tests with their first assertion or exception line, the end of an
                   aborted instrumentation run, every FATAL EXCEPTION in logcat.txt with its process and first
                   stack lines, and what the T-8 window dumps show;
  history OUT_DIR  can_go_back of every HistoryChanged event for test page B in diagnostics-events.jsonl, the
                   evidence for T-2's Back walk (Lead review R-5 of #62).

Prints plain text lines; prints nothing when there is nothing to report. Never fails because a file is missing.
"""

from __future__ import annotations

import json
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import urlsplit

import strictmode_scan

STACK_LINES = 5
MAX_FATAL_BLOCKS = 6
MAX_TEXTS = 8
# am instrument -r status codes (android.app.Instrumentation / AndroidJUnitRunner).
OUTCOMES = {"0": "PASS", "-1": "ERROR", "-2": "FAIL", "-3": "IGNORED", "-4": "SKIP"}
STATUS = re.compile(r"^INSTRUMENTATION_STATUS: (\w+)=(.*)$")
STATUS_CODE = re.compile(r"^INSTRUMENTATION_STATUS_CODE: (-?\d+)")
RUNTIME = re.compile(r"AndroidRuntime\s*:\s?(.*)$")
THREADTIME_PID = re.compile(r"^\d\d-\d\d\s+\S+\s+(\d+)\s+\d+\s+\w\s")


@dataclass
class TestResult:
    name: str
    outcome: str
    stack: str = ""


@dataclass
class FatalBlock:
    pid: str | None
    lines: list[str] = field(default_factory=list)


def _read(path: Path) -> str:
    try:
        return path.read_text(errors="replace").replace("\r", "")
    except OSError:
        return ""


def parse_instrumentation(text: str) -> list[TestResult]:
    """Every finished test of an `am instrument -r` run, in order."""
    results: list[TestResult] = []
    status: dict[str, str] = {}
    last_key = ""
    for line in text.splitlines():
        code = STATUS_CODE.match(line)
        if code:
            outcome = OUTCOMES.get(code.group(1))
            if outcome and "test" in status:
                name = f"{status.get('class', '?').rsplit('.', 1)[-1]}.{status['test']}"
                results.append(TestResult(name, outcome, status.get("stack", "")))
            status, last_key = {}, ""
            continue
        match = STATUS.match(line)
        if match:
            last_key = match.group(1)
            status[last_key] = match.group(2)
        elif last_key and not line.startswith("INSTRUMENTATION_"):
            status[last_key] += "\n" + line
    return results


def first_cause(stack: str) -> str:
    """The first assertion or exception line of a stack trace, plus the first app frame if there is one."""
    lines = [line.strip() for line in stack.splitlines() if line.strip()]
    if not lines:
        return "no stack trace reported"
    cause = lines[0]
    app_frame = next((line for line in lines if line.startswith("at dev.tvbrowse.")), None)
    detail = f"{cause} ({app_frame})" if app_frame else cause
    frames = [line for line in lines if line.startswith("at ")][:3]
    if len(frames) > 1:
        detail += "; top frames: " + " | ".join(frames)
    return detail


def run_end(text: str) -> list[str]:
    """How the run ended when it did not end normally: a crash or an aborted instrumentation."""
    lines = []
    for line in text.splitlines():
        if line.startswith(("INSTRUMENTATION_RESULT: shortMsg=", "INSTRUMENTATION_RESULT: longMsg=")):
            lines.append(line.split(": ", 1)[1])
        elif line.startswith("INSTRUMENTATION_FAILED") or line.startswith("Tests run:"):
            lines.append(line.strip())
    return lines


def parse_fatal_exceptions(text: str) -> list[FatalBlock]:
    """Every `FATAL EXCEPTION` block of the AndroidRuntime tag, with the lines of the same process after it."""
    blocks: list[FatalBlock] = []
    current: FatalBlock | None = None
    for line in text.splitlines():
        runtime = RUNTIME.search(line)
        pid_match = THREADTIME_PID.match(line)
        pid = pid_match.group(1) if pid_match else None
        if runtime and "FATAL EXCEPTION" in runtime.group(1):
            current = FatalBlock(pid, [runtime.group(1).strip()])
            blocks.append(current)
        elif runtime and current is not None and (current.pid is None or pid == current.pid):
            current.lines.append(runtime.group(1).rstrip())
        else:
            current = None
    return blocks


def describe_fatal(block: FatalBlock) -> str:
    header = block.lines[0]
    process = next((line.strip() for line in block.lines if line.strip().startswith("Process:")), "Process: ?")
    start = next((i + 1 for i, line in enumerate(block.lines) if line.strip().startswith("Process:")), 1)
    stack = [line.strip() for line in block.lines[start:] if line.strip()][:STACK_LINES]
    return "\n".join([f"{header}; {process}", *[f"    {line}" for line in stack]])


def describe_window(path: Path) -> str:
    """What a uiautomator dump shows: the focused node, the text field and the first texts on screen."""
    raw = _read(path)
    if not path.exists():
        return f"{path.name}: not written"
    if "<hierarchy" not in raw:
        return f"{path.name}: {len(raw.encode())} bytes, no window hierarchy (uiautomator dump failed)"
    try:
        root = ET.fromstring(raw[raw.index("<hierarchy") :].split("</hierarchy>")[0] + "</hierarchy>")
    except ET.ParseError as error:
        return f"{path.name}: {len(raw.encode())} bytes, not parseable XML ({error})"
    nodes = list(root.iter("node"))
    focused = [n for n in nodes if n.get("focused") == "true"]
    fields = [n for n in nodes if n.get("class") == "android.widget.EditText"]
    texts = [n.get("text") for n in nodes if n.get("text")][:MAX_TEXTS]

    def node(n: ET.Element) -> str:
        return f"{n.get('class')} text='{n.get('text', '')}' package={n.get('package')}"

    parts = [
        f"{path.name}: {len(nodes)} nodes",
        "focused: " + ("; ".join(node(n) for n in focused) if focused else "nothing"),
        "text fields: "
        + ("; ".join(f"text='{n.get('text', '')}' focused={n.get('focused')}" for n in fields) if fields else "none"),
        "texts: " + (" | ".join(texts) if texts else "none"),
    ]
    return "; ".join(parts)


def tests_line(out: Path) -> str:
    results = parse_instrumentation(_read(out / "instrumentation.txt"))
    if not results:
        return ""
    return "instrumented test results: " + "; ".join(f"{r.outcome} {r.name}" for r in results)


def details(out: Path) -> list[str]:
    lines: list[str] = []
    strict_log = _read(out / "logcat-debug-run.txt")
    for violation in strictmode_scan.app_violations(strict_log.splitlines()):
        frames = [line.strip() for line in violation.lines if line.strip().startswith("at dev.tvbrowse.")][:5]
        class_match = re.search(r"[\w.$]+(?:Violation|Exception|Error|Throwable)\b", " ".join(violation.lines))
        class_name = class_match.group() if class_match else "class not reported"
        frame_text = " | ".join(frames) if frames else "no app frames reported"
        lines.append(f"StrictMode pid {violation.pid}: {class_name}; {violation.header} | {frame_text}")
    instrumentation = _read(out / "instrumentation.txt")
    failed = [r for r in parse_instrumentation(instrumentation) if r.outcome in ("FAIL", "ERROR")]
    lines += [f"{r.outcome} {r.name}: {first_cause(r.stack)}" for r in failed]
    if instrumentation and ("FAILURES!!!" in instrumentation or "OK (" not in instrumentation):
        lines += [f"instrumentation: {line}" for line in run_end(instrumentation)]
    first_run = _read(out / "first-run-instrumentation.txt")
    first_run_failed = [r for r in parse_instrumentation(first_run) if r.outcome in ("FAIL", "ERROR")]
    lines += [f"T-19 {r.outcome} {r.name}: {first_cause(r.stack)}" for r in first_run_failed]
    if first_run and ("FAILURES!!!" in first_run or "OK (" not in first_run):
        lines += [f"T-19 instrumentation: {line}" for line in run_end(first_run)]
    nogms = _read(out / "nogms-privacy-instrumentation.txt")
    nogms_failed = [r for r in parse_instrumentation(nogms) if r.outcome in ("FAIL", "ERROR")]
    lines += [f"nogms {r.outcome} {r.name}: {first_cause(r.stack)}" for r in nogms_failed]
    if nogms and ("FAILURES!!!" in nogms or "OK (" not in nogms):
        lines += [f"nogms instrumentation: {line}" for line in run_end(nogms)]
    fatal = parse_fatal_exceptions(_read(out / "logcat.txt"))
    lines += [describe_fatal(block) for block in fatal[:MAX_FATAL_BLOCKS]]
    if len(fatal) > MAX_FATAL_BLOCKS:
        lines.append(f"... and {len(fatal) - MAX_FATAL_BLOCKS} more FATAL EXCEPTION block(s) in logcat.txt")
    # t8-window.xml exists only when T-8 failed; t8-before.xml shows the window before the keys were sent.
    if (out / "t8-window.xml").exists():
        lines += [describe_window(out / "t8-before.xml"), describe_window(out / "t8-window.xml")]
    return lines


def history_line(out: Path) -> str:
    """`url -> can_go_back` for each HistoryChanged event of page B, in journal order; torn lines are skipped."""
    pairs = []
    for raw in _read(out / "diagnostics-events.jsonl").splitlines():
        try:
            event = json.loads(raw)
        except ValueError:
            continue
        if not isinstance(event, dict) or event.get("event") != "HistoryChanged":
            continue
        url = urlsplit(str(event.get("url") or ""))
        if url.path.endswith("/b.html"):
            path = url.path + (f"?{url.query}" if url.query else "")
            pairs.append(f"{path} -> {str(event.get('can_go_back')).lower()}")
    if not pairs:
        return "page B in the JSONL: no HistoryChanged event for b.html"
    return "page B in the JSONL (HistoryChanged url -> can_go_back): " + "; ".join(pairs)


I1_CASES = (
    "pushState", "pushStateSignals", "pushStateHistory", "href", "replace", "server302", "pending", "hrefDelayed", "hrefAssertion", "hrefSignals",
    "userSignals", "userDelayedSignals",
)


def i1_results(out: Path) -> list[str]:
    """Report every I-1 case, including cases aborted before instrumentation emitted a result."""
    results: dict[str, str] = {}
    for line in _read(out / "instrumentation.txt").splitlines():
        prefix = "INSTRUMENTATION_STATUS: i1_result="
        if line.startswith(prefix):
            case, separator, value = line[len(prefix):].partition(": ")
            if separator and case in I1_CASES:
                results[case] = value
    return [line for case in I1_CASES for line in split_observation(
        f"I-1 {case}", results.get(case, "NOT TESTED (no result reported)")
    )]


def split_observation(label: str, value: str) -> list[str]:
    """Keep each callback trace within the per-annotation size, without truncating its beginning or end."""
    chunks: list[str] = []
    current = ""
    for event in value.split("; "):
        if current and len(current) + len(event) + 2 > 2000:
            chunks.append(current)
            current = ""
        current = f"{current}; {event}" if current else event
    if current:
        chunks.append(current)
    return [f"{label}: {chunk}" for chunk in chunks]


def shell_results(out: Path) -> list[str]:
    """Record T-17/T-18 observations, including unavailable signals and skipped tests."""
    found: dict[str, str] = {}
    prefix = "INSTRUMENTATION_STATUS: shell_result="
    for line in _read(out / "instrumentation.txt").splitlines():
        if line.startswith(prefix):
            case, separator, value = line[len(prefix):].partition(": ")
            if separator and case in ("T-15 DNS", "T-15 refused", "T-17", "T-18", "F-2"):
                found[case] = value
    cases = ("T-15 DNS", "T-15 refused", "T-17", "T-18", "F-2")
    return [line for case in cases for line in split_observation(
        case, found.get(case, "NOT TESTED (no result reported)")
    )]


MODES = {
    "tests": lambda out: [tests_line(out)],
    "details": details,
    "history": lambda out: [history_line(out)],
    "i1": i1_results,
    "shell": shell_results,
}


def main(argv: list[str]) -> int:
    if len(argv) != 2 or argv[0] not in MODES:
        print("usage: emulator_failure_details.py tests|details|history|i1 OUT_DIR", file=sys.stderr)
        return 2
    out = Path(argv[1])
    output = MODES[argv[0]](out)
    for line in output:
        if line:
            print(line)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
