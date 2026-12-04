#!/usr/bin/env python3
"""M2.11 blocking emulator verification for P1_TRIAL and armed M2.9/M2.10 gates."""
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

REQUIRED_TRIAL_KEYS = {
    "trial",
    "idleS",
    "keyCode",
    "source",
    "deviceId",
    "variant",
    "cursor",
    "fullscreenBefore",
    "fullscreenAfter",
    "playingBefore",
    "playingAfter",
    "activityRecreated",
    "customViewHidden",
    "configChanged",
    "firstKeyReachedApp",
    "firstKeyResult",
}


def parse_rows(path: Path) -> list[dict]:
    rows = []
    for line in path.read_text(errors="replace").splitlines():
        if "{" not in line:
            continue
        try:
            rows.append(json.loads(line[line.index("{"):]))
        except ValueError:
            pass
    return rows


def verify_trial(nav_path: Path, ui_after: Path, expected_sha: str) -> dict:
    rows = parse_rows(nav_path)
    armed = [r["data"] for r in rows if r.get("event") == "P1_ARMED"]
    assert armed and armed[-1].get("variant") == "locked" and armed[-1].get("cursor") == "off", armed
    ready = [r["data"] for r in rows if r.get("event") == "FULLSCREEN_READY"]
    assert ready and ready[-1].get("sha") == expected_sha and ready[-1].get("hudVisible") is True, ready
    clocks = [r["data"] for r in rows if r.get("event") == "P1_DEBUG_CLOCK"]
    assert clocks and clocks[-1].get("advanceMs", 0) >= 120000, clocks

    counters = [r["data"] for r in rows if r.get("event") == "P1_COUNTER"]
    assert [c.get("text") for c in counters] == [
        "P1 trial 0 · drops 0",
        "P1 trial 1 · drops 0",
    ], f"unexpected P1_COUNTER sequence: {counters}"
    assert all(c.get("visible") is True and c.get("focusable") is False for c in counters), counters

    trials = [r["data"] for r in rows if r.get("event") == "P1_TRIAL"]
    assert len(trials) == 1, f"expected 1 P1_TRIAL, got {len(trials)}: {trials}"
    t = trials[0]
    missing = REQUIRED_TRIAL_KEYS - set(t.keys())
    assert not missing, f"missing keys {missing} in {t}"
    assert t["trial"] == 1, t
    assert t["idleS"] >= 120, t
    assert t["keyCode"] == 22, t
    assert isinstance(t["source"], int) and isinstance(t["deviceId"], int), t
    assert t["variant"] == "locked" and t["cursor"] == "off", t
    assert t["fullscreenBefore"] is True and t["fullscreenAfter"] is True, t
    assert t["playingBefore"] is True and t["playingAfter"] is True, t
    assert t["activityRecreated"] is False and t["customViewHidden"] is False, t
    assert t["configChanged"] == {}, t
    assert t["firstKeyReachedApp"] is True and t["firstKeyResult"] == "forward", t
    assert t.get("drop") is False and t.get("drops") == 0 and t.get("dropReasons") == [], t

    after_nodes = [
        n for n in ET.parse(ui_after).iter("node")
        if (n.get("text") or "") == "P1 trial 1 · drops 0"
    ]
    assert after_nodes and all(n.get("focusable") == "false" for n in after_nodes), (
        "missing non-focusable 'P1 trial 1 · drops 0' TextView in paused fullscreen UI dump"
    )
    return t


def verify_armed(nav_path: Path) -> dict:
    rows = parse_rows(nav_path)
    armed = [r["data"] for r in rows if r.get("event") == "P1_ARMED"]
    assert armed, f"expected P1_ARMED in {nav_path}"
    trials = [r["data"] for r in rows if r.get("event") == "P1_TRIAL"]
    assert not trials, f"unexpected P1_TRIAL without >=120s idle in {nav_path}: {trials}"
    return {"armed": armed[-1], "trials": len(trials)}


def verify_restart(nav_path: Path) -> dict:
    """M2.11.1 F1: force-stop while armed -> exactly one process_restarted drop in a NEW session."""
    rows = parse_rows(nav_path)
    trials = [r for r in rows if r.get("event") == "P1_TRIAL"]
    restarts = [r for r in trials if "process_restarted" in (r.get("data", {}).get("dropReasons") or [])]
    assert len(restarts) == 1, f"expected exactly 1 process_restarted P1_TRIAL, got {len(restarts)}: {trials}"
    before = [r for r in trials if r not in restarts]
    assert before, "no P1_TRIAL before the restart"
    prev, rec = before[-1], restarts[0]
    d = rec["data"]
    assert rec.get("session") and rec.get("session") != prev.get("session"), ("restart drop not in a new session", rec, prev)
    assert d.get("previousSession") == prev.get("session"), ("previousSession mismatch", d, prev.get("session"))
    assert d.get("drop") is True and d.get("trial") == prev["data"]["trial"] + 1, d
    assert d.get("drops") == prev["data"]["drops"] + 1, ("restart drop not counted", d)
    assert d.get("variant") == prev["data"].get("variant"), d
    return d


def main() -> None:
    cmd = sys.argv[1]
    if cmd == "verify-trial":
        out = verify_trial(Path(sys.argv[2]), Path(sys.argv[3]), sys.argv[4])
        print(json.dumps(out, sort_keys=True))
    elif cmd == "verify-restart":
        out = verify_restart(Path(sys.argv[2]))
        print(json.dumps(out, sort_keys=True))
    elif cmd == "verify-armed":
        out = verify_armed(Path(sys.argv[2]))
        print(json.dumps(out, sort_keys=True))
    else:
        raise SystemExit(f"unknown subcommand: {cmd}")


if __name__ == "__main__":
    main()
