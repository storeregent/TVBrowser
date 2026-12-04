#!/usr/bin/env python3
"""M2.11 W0 evidence report generator (draft Markdown table for D-2 assumptions).

Reads exported JSONL logs, device-props, meminfo samples, and .zip/.tar.gz bundles
from one or more directories and prints a draft Markdown summary table covering
all 9 D-2 assumptions (A-01, A-02, A-03, A-05, A-12, A-13, A-18, A-23, A-26).

Safety rules:
- Never writes into docs/validation/ or reports/W0/.
- Uses only AGENTS.md §6 statuses: PASS, FAIL, BLOCKED, NOT TESTED, UNVERIFIED.
- Missing evidence -> NOT TESTED; contradictory / mixed-SHA evidence -> UNVERIFIED.
- Emulator-only evidence is labelled `emulator` and never produces physical PASS.
  - Founder manual Markdown files are listed strictly as `founder-manual (<path>)`
  and never auto-grade an assumption to PASS.
"""

import argparse
from dataclasses import dataclass, field
import hashlib
import io
import json
from pathlib import Path
import re
import statistics
import sys
import tarfile
import zipfile

D2_ASSUMPTIONS: tuple[tuple[str, str, str], ...] = (
    ("A-01", "P1 / T-11", "Fullscreen video survives >=120 s remote idle + wake key without Activity recreation"),
    ("A-02", "P3 / T-05", "Active + standby WebView pool stays within RAM ceiling across 10 tabs / 30 min"),
    ("A-03", "P4 / T-03", "onRenderProcessGone fires on crash/kill and recovers tab under crash-loop guard"),
    ("A-05", "P2, P7 / T-04", "shouldInterceptRequest subresource blocking overhead & service-worker path"),
    ("A-12", "P5 / T-14, T-15", "Zero app-initiated outbound telemetry; Safe Browsing toggle characterized"),
    ("A-13", "T-08", "Virtual cursor dispatches usable pointer/click events on target web UIs"),
    ("A-18", "T-18", "Cold-start first-frame and first-WebView initialization within TV budget"),
    ("A-23", "T-02, T-17", "System WebView package/version facts recorded and missing-package guard"),
    ("A-26", "P8 / C-30", "Popup / target=_blank / redirect / C-30 popunder rules across policies 1-3"),
)

VALID_STATUSES = {"PASS", "FAIL", "BLOCKED", "NOT TESTED", "UNVERIFIED"}
VALID_P1_OUTCOMES = {"forward", "rewind", "toggle", "play", "pause"}
EMULATOR_TOKENS = ("sdk_google", "sdk_gphone", "generic_x86", "generic_arm", "ranchu", "goldfish", "emulator", "emu64")


@dataclass
class StreamRecord:
    source_path: str
    sha: str = "unknown"
    flavor: str = "unknown"
    device_label: str = "unknown"
    is_emulator: bool = False
    events: list[dict] = field(default_factory=list)


@dataclass
class Corpus:
    streams: list[StreamRecord] = field(default_factory=list)
    founder_manuals: list[str] = field(default_factory=list)
    pcap_files: list[str] = field(default_factory=list)
    meminfo_pss_kb: list[tuple[str, int, bool]] = field(default_factory=list)  # (path, total_kb, is_emulator)
    bench_am_ms: list[tuple[str, int, bool]] = field(default_factory=list)  # (path, total_ms, is_emulator)
    props_devices: list[tuple[str, str, bool]] = field(default_factory=list)  # (path, model, is_emulator)


def _detect_emulator(model: str, fingerprint: str, hardware: str = "", explicit_flag: bool | None = None) -> bool:
    if explicit_flag is True:
        return True
    joined = f"{model} {fingerprint} {hardware}".lower()
    if any(tok in joined for tok in EMULATOR_TOKENS):
        return True
    if explicit_flag is False and (model or fingerprint):
        return False
    return "test-keys" in joined and ("generic" in joined or "sdk" in joined)


def _parse_jsonl_bytes(raw: bytes, source_label: str, seen_hashes: set[str], default_emu: bool = False) -> StreamRecord | None:
    digest = hashlib.sha256(raw).hexdigest()
    if digest in seen_hashes:
        return None
    seen_hashes.add(digest)

    events: list[dict] = []
    sha = "unknown"
    flavor = "unknown"
    model = ""
    fingerprint = ""
    hardware = ""
    explicit_emu: bool | None = None

    for line in raw.decode("utf-8", errors="replace").splitlines():
        line = line.strip()
        if not line:
            continue
        if not line.startswith("{") and "{" in line:
            line = line[line.index("{"):]
        if not line.startswith("{"):
            continue
        try:
            obj = json.loads(line)
        except ValueError:
            continue
        if not isinstance(obj, dict) or "event" not in obj:
            continue
        events.append(obj)
        ev = obj.get("event")
        data = obj.get("data") if isinstance(obj.get("data"), dict) else {}
        if ev == "SESSION_HEADER":
            dev = data.get("device") if isinstance(data.get("device"), dict) else {}
            har = data.get("harness") if isinstance(data.get("harness"), dict) else {}
            app = data.get("app") if isinstance(data.get("app"), dict) else {}
            model = str(dev.get("model") or model)
            fingerprint = str(dev.get("fingerprint") or fingerprint)
            hardware = str(dev.get("hardware") or hardware)
            if "isEmulator" in dev and isinstance(dev["isEmulator"], bool):
                explicit_emu = dev["isEmulator"]
            sha_cand = har.get("gitSha") or app.get("gitSha") or data.get("gitSha")
            if sha_cand:
                sha = str(sha_cand)
            flav_cand = har.get("flavor") or app.get("flavor")
            if flav_cand:
                flavor = str(flav_cand)
        elif ev == "FULLSCREEN_READY":
            if sha == "unknown" and data.get("sha"):
                sha = str(data["sha"])
            if flavor == "unknown" and data.get("flavor"):
                flavor = str(data["flavor"])

    if not events:
        return None
    is_emu = _detect_emulator(model, fingerprint, hardware, explicit_emu) or (default_emu and not model)
    label = f"emulator ({model or 'AVD'})" if is_emu else (model or "physical-unknown")
    return StreamRecord(
        source_path=source_label,
        sha=sha,
        flavor=flavor,
        device_label=label,
        is_emulator=is_emu,
        events=events,
    )


def _parse_props_text(text: str) -> tuple[str, bool]:
    model = ""
    qemu = ""
    fp = ""
    hw = ""
    for line in text.splitlines():
        m = re.match(r"\[([^\]]+)\]:\s*\[([^\]]*)\]", line.strip())
        if not m:
            continue
        k, v = m.group(1), m.group(2)
        if k == "ro.product.model":
            model = v
        elif k == "ro.kernel.qemu":
            qemu = v
        elif k == "ro.build.fingerprint":
            fp = v
        elif k == "ro.hardware":
            hw = v
    is_emu = (qemu == "1") or _detect_emulator(model, fp, hw, None)
    return (model or "unknown", is_emu)


def _extract_total_pss_kb(text: str) -> int | None:
    m = re.search(r"TOTAL(?:\s+PSS)?:\s*(\d+)", text)
    return int(m.group(1)) if m else None


def _scan_archive_bytes(raw: bytes, label: str, corpus: Corpus, seen_hashes: set[str], default_emu: bool) -> None:
    if label.endswith(".zip"):
        try:
            with zipfile.ZipFile(io.BytesIO(raw)) as zf:
                names = sorted(zf.namelist())
                local_emu = default_emu
                for name in names:
                    if name.endswith("device-props.txt"):
                        model, is_emu = _parse_props_text(zf.read(name).decode("utf-8", errors="replace"))
                        local_emu = is_emu
                        corpus.props_devices.append((f"{label}!{name}", model, is_emu))
                for name in names:
                    if name.endswith(".jsonl"):
                        rec = _parse_jsonl_bytes(zf.read(name), f"{label}!{name}", seen_hashes, local_emu)
                        if rec:
                            corpus.streams.append(rec)
                    elif name.endswith("-meminfo.txt"):
                        pss = _extract_total_pss_kb(zf.read(name).decode("utf-8", errors="replace"))
                        if pss is not None:
                            corpus.meminfo_pss_kb.append((f"{label}!{name}", pss, local_emu))
        except zipfile.BadZipFile:
            return
    elif label.endswith(".tar.gz") or label.endswith(".tgz"):
        try:
            with tarfile.open(fileobj=io.BytesIO(raw), mode="r:gz") as tf:
                members = [m for m in tf.getmembers() if m.isfile()]
                local_emu = default_emu
                for m in members:
                    if m.name.endswith("device-props.txt"):
                        f = tf.extractfile(m)
                        if f:
                            model, is_emu = _parse_props_text(f.read().decode("utf-8", errors="replace"))
                            local_emu = is_emu
                            corpus.props_devices.append((f"{label}!{m.name}", model, is_emu))
                for m in members:
                    f = tf.extractfile(m)
                    if not f:
                        continue
                    data = f.read()
                    if m.name.endswith(".jsonl"):
                        rec = _parse_jsonl_bytes(data, f"{label}!{m.name}", seen_hashes, local_emu)
                        if rec:
                            corpus.streams.append(rec)
                    elif m.name.endswith("-meminfo.txt"):
                        pss = _extract_total_pss_kb(data.decode("utf-8", errors="replace"))
                        if pss is not None:
                            corpus.meminfo_pss_kb.append((f"{label}!{m.name}", pss, local_emu))
        except tarfile.TarError:
            return


def load_corpus(dirs: list[Path]) -> Corpus:
    corpus = Corpus()
    seen_hashes: set[str] = set()
    for base in dirs:
        base = Path(base)
        if not base.exists():
            continue
        files = [base] if base.is_file() else sorted(p for p in base.rglob("*") if p.is_file())
        default_emu = False
        for p in files:
            if p.name == "device-props.txt":
                model, is_emu = _parse_props_text(p.read_text(errors="replace"))
                default_emu = is_emu
                corpus.props_devices.append((str(p.name), model, is_emu))

        # Group meminfo per sample folder when present.
        sample_totals: dict[Path, tuple[int, bool]] = {}
        for p in files:
            rel = str(p.relative_to(base)) if p != base else p.name
            low = p.name.lower()
            if p.suffix == ".md" and ("founder" in low or "manual" in low):
                corpus.founder_manuals.append(rel)
            elif p.suffix in (".pcap", ".pcapng"):
                corpus.pcap_files.append(rel)
            elif p.suffix == ".jsonl":
                rec = _parse_jsonl_bytes(p.read_bytes(), rel, seen_hashes, default_emu)
                if rec:
                    corpus.streams.append(rec)
            elif p.name.endswith(".zip") or p.name.endswith(".tar.gz") or p.name.endswith(".tgz"):
                _scan_archive_bytes(p.read_bytes(), rel, corpus, seen_hashes, default_emu)
            elif p.name.endswith("-meminfo.txt"):
                pss = _extract_total_pss_kb(p.read_text(errors="replace"))
                if pss is not None:
                    prev_kb, _ = sample_totals.get(p.parent, (0, default_emu))
                    sample_totals[p.parent] = (prev_kb + pss, default_emu)
            elif p.parent.name == "benchmark-cold-start" and p.name.startswith("run-") and p.suffix == ".txt":
                m = re.search(r"TotalTime:\s*(\d+)", p.read_text(errors="replace"))
                if m:
                    corpus.bench_am_ms.append((rel, int(m.group(1)), default_emu))

        for sample_dir, (kb, is_emu) in sorted(sample_totals.items()):
            rel = str(sample_dir.relative_to(base)) if sample_dir != base else sample_dir.name
            corpus.meminfo_pss_kb.append((rel, kb, is_emu))
    return corpus


def _is_p1_drop(data: dict) -> bool:
    if data.get("drop") is True:
        return True
    if not data.get("fullscreenBefore", False) or not data.get("fullscreenAfter", False):
        return True
    if data.get("customViewHidden", False):
        return True
    if not data.get("playingBefore", False) or not data.get("playingAfter", False):
        return True
    if data.get("activityRecreated", False):
        return True
    if not data.get("firstKeyReachedApp", False):
        return True
    if str(data.get("firstKeyResult", "")) not in VALID_P1_OUTCOMES:
        return True
    return False


def _fmt_meta(streams: list[StreamRecord], fallback_manual: list[str] | None = None) -> tuple[str, str, bool]:
    shas = sorted({s.sha for s in streams if s.sha and s.sha != "unknown"})
    devs = sorted({s.device_label for s in streams if s.device_label and s.device_label != "unknown"})
    mixed = len(shas) > 1
    sha_txt = ("mixed: " + ", ".join(shas)) if mixed else (shas[0] if shas else "—")
    dev_txt = ", ".join(devs) if devs else ("founder-manual" if fallback_manual else "—")
    return sha_txt, dev_txt, mixed


def _eval_a01(corpus: Corpus) -> dict[str, str]:
    rel_streams = [s for s in corpus.streams if any(e.get("event") == "P1_TRIAL" for e in s.events)]
    if not rel_streams:
        if corpus.founder_manuals:
            return {
                "status": "UNVERIFIED",
                "evidence": f"founder-manual ({', '.join(corpus.founder_manuals)}); no P1_TRIAL JSONL",
                "sha": "—",
                "device": "founder-manual",
            }
        return {"status": "NOT TESTED", "evidence": "no P1_TRIAL events", "sha": "—", "device": "—"}

    phys = [s for s in rel_streams if not s.is_emulator]
    emu = [s for s in rel_streams if s.is_emulator]
    target = phys if phys else emu
    sha_txt, dev_txt, mixed = _fmt_meta(target)

    locked = []
    unlocked = []
    files = sorted({s.source_path for s in target})
    for s in target:
        for e in s.events:
            if e.get("event") != "P1_TRIAL":
                continue
            d = e.get("data") if isinstance(e.get("data"), dict) else {}
            if d.get("variant") == "unlocked":
                unlocked.append(d)
            else:
                locked.append(d)

    drops = sum(1 for d in locked if _is_p1_drop(d))
    udrops = sum(1 for d in unlocked if _is_p1_drop(d))
    restarts = sum(1 for d in locked + unlocked if "process_restarted" in (d.get("dropReasons") or []))
    summary = f"{drops}/{len(locked)} locked drops, {udrops}/{len(unlocked)} unlocked drops"
    if restarts:
        summary += f", {restarts} process_restarted"
    summary += f" ({', '.join(files)})"
    if corpus.founder_manuals:
        summary += f"; founder-manual ({', '.join(corpus.founder_manuals)})"
    integrity = _p1_integrity_reasons(target)

    if not phys:
        return {"status": "UNVERIFIED", "evidence": f"emulator only: {summary}", "sha": sha_txt, "device": dev_txt}
    if mixed:
        return {"status": "UNVERIFIED", "evidence": f"mixed build SHAs: {summary}", "sha": sha_txt, "device": dev_txt}
    if drops > 0:
        # A recorded drop is definite; integrity gaps can only hide drops, never create them.
        extra = f"; integrity: {'; '.join(integrity)}" if integrity else ""
        return {"status": "FAIL", "evidence": summary + extra, "sha": sha_txt, "device": dev_txt}
    if integrity:
        return {"status": "UNVERIFIED", "evidence": f"{'; '.join(integrity)}: {summary}", "sha": sha_txt, "device": dev_txt}
    if len(locked) >= 10 and len(unlocked) >= 3:
        return {"status": "PASS", "evidence": summary, "sha": sha_txt, "device": dev_txt}
    return {"status": "UNVERIFIED", "evidence": f"incomplete trial count (need >=10 locked + >=3 unlocked): {summary}", "sha": sha_txt, "device": dev_txt}


def _p1_integrity_reasons(streams: list[StreamRecord]) -> list[str]:
    """M2.11.1 F1: a re-arm or a process/session change can hide a lost trial (false PASS risk)."""
    events = []
    for s in streams:
        for e in s.events:
            if e.get("event") in ("P1_ARMED", "P1_TRIAL"):
                events.append(e)
    events.sort(key=lambda e: e.get("ts") if isinstance(e.get("ts"), (int, float)) else 0)
    reasons: list[str] = []
    arm_counts: dict[str, int] = {}
    arm_session: dict[str, str] = {}
    changes: list[str] = []
    for e in events:
        d = e.get("data") if isinstance(e.get("data"), dict) else {}
        variant = "unlocked" if d.get("variant") == "unlocked" else "locked"
        session = str(e.get("session") or "")
        if e.get("event") == "P1_ARMED":
            arm_counts[variant] = arm_counts.get(variant, 0) + 1
            arm_session[variant] = session
        elif variant in arm_session and session != arm_session[variant]:
            change = f"{variant}: {arm_session[variant]} -> {session}"
            if change not in changes:
                changes.append(change)
    for variant in sorted(arm_counts):
        if arm_counts[variant] > 1:
            reasons.append(f"re-armed: {arm_counts[variant]} P1_ARMED for variant {variant}")
    if changes:
        reasons.append(f"session change after P1_ARMED ({', '.join(changes)})")
    return reasons


def _eval_a02(corpus: Corpus) -> dict[str, str]:
    tab_streams = [
        s for s in corpus.streams
        if any(e.get("event") in ("TAB_OPENED", "TAB_RESTORED", "TAB_EVICTED") for e in s.events)
    ]
    phys_pss = [(p, kb) for p, kb, is_emu in corpus.meminfo_pss_kb if not is_emu]
    emu_pss = [(p, kb) for p, kb, is_emu in corpus.meminfo_pss_kb if is_emu]
    if not tab_streams and not corpus.meminfo_pss_kb:
        return {"status": "NOT TESTED", "evidence": "no P3 tab/meminfo evidence", "sha": "—", "device": "—"}

    phys_streams = [s for s in tab_streams if not s.is_emulator]
    if not phys_streams and not phys_pss:
        sha_txt, dev_txt, _ = _fmt_meta(tab_streams)
        return {
            "status": "UNVERIFIED",
            "evidence": f"emulator only ({len(emu_pss)} meminfo samples)",
            "sha": sha_txt,
            "device": dev_txt if dev_txt != "—" else "emulator",
        }

    sha_txt, dev_txt, mixed = _fmt_meta(phys_streams)
    max_kb = max((kb for _, kb in phys_pss), default=0)
    ev = f"{len(phys_pss)} physical meminfo samples, peak combined PSS={max_kb} KB"
    if mixed:
        return {"status": "UNVERIFIED", "evidence": f"mixed build SHAs: {ev}", "sha": sha_txt, "device": dev_txt}
    if max_kb > 460_800:
        return {"status": "FAIL", "evidence": f"{ev} (>450 MB ceiling)", "sha": sha_txt, "device": dev_txt}
    if len(phys_pss) >= 30 and phys_streams:
        return {"status": "PASS", "evidence": ev, "sha": sha_txt, "device": dev_txt}
    return {"status": "UNVERIFIED", "evidence": f"partial P3 capture (need 30x60s samples): {ev}", "sha": sha_txt, "device": dev_txt}


def _eval_a03(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(e.get("event") in ("CRASH_TRIGGER", "RENDERER_GONE", "TAB_RECOVERED_AFTER_CRASH", "CRASH_LOOP_TRIPPED") for e in s.events)
    ]
    if not rel:
        return {"status": "NOT TESTED", "evidence": "no P4 renderer-exit events", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, mixed = _fmt_meta(target)
    evs = [e.get("event") for s in target for e in s.events]
    gone = evs.count("RENDERER_GONE")
    recov = evs.count("TAB_RECOVERED_AFTER_CRASH")
    tripped = evs.count("CRASH_LOOP_TRIPPED")
    files = ", ".join(sorted({s.source_path for s in target}))
    summary = f"RENDERER_GONE={gone}, recovered={recov}, guardTripped={tripped} ({files})"
    if not phys:
        return {"status": "UNVERIFIED", "evidence": f"emulator only: {summary}", "sha": sha_txt, "device": dev_txt}
    if mixed:
        return {"status": "UNVERIFIED", "evidence": f"mixed build SHAs: {summary}", "sha": sha_txt, "device": dev_txt}
    if "CRASH_TRIGGER" in evs and gone == 0:
        return {"status": "FAIL", "evidence": summary, "sha": sha_txt, "device": dev_txt}
    if gone >= 1 and recov >= 1 and tripped >= 1:
        return {"status": "PASS", "evidence": summary, "sha": sha_txt, "device": dev_txt}
    return {"status": "UNVERIFIED", "evidence": summary, "sha": sha_txt, "device": dev_txt}


def _eval_a05(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(e.get("event") in ("SW_PROBE_RESULT", "SW_PROBE_SKIPPED", "TEST_BLOCKLIST_STATE") for e in s.events)
    ]
    if not rel:
        return {"status": "NOT TESTED", "evidence": "no P2/P7 blocklist or SW probe events", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, _ = _fmt_meta(target)
    sw_res = [e.get("data", {}) for s in target for e in s.events if e.get("event") == "SW_PROBE_RESULT"]
    files = ", ".join(sorted({s.source_path for s in target}))
    prefix = "emulator only: " if not phys else ""
    return {
        "status": "UNVERIFIED",
        "evidence": f"{prefix}SW_PROBE_RESULT={len(sw_res)} ({files}); P2 5-site live timing comparison required",
        "sha": sha_txt,
        "device": dev_txt,
    }


def _eval_a12(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(e.get("event") in ("AIRPLANE_TEST", "NETWORK_SNAPSHOT", "SAFE_BROWSING_TOGGLED") for e in s.events)
    ]
    if not rel and not corpus.pcap_files:
        return {"status": "NOT TESTED", "evidence": "no P5 network/Safe-Browsing/PCAP evidence", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, mixed = _fmt_meta(target)
    counts = [
        int(e.get("data", {}).get("nonLocalRequests", 0))
        for s in target for e in s.events if e.get("event") == "AIRPLANE_TEST"
    ]
    files = ", ".join(sorted({s.source_path for s in target}))
    summary = f"AIRPLANE_TEST nonLocalRequests={counts}, pcaps={len(corpus.pcap_files)} ({files})"
    if not phys:
        return {"status": "UNVERIFIED", "evidence": f"emulator only: {summary}", "sha": sha_txt, "device": dev_txt}
    if mixed or (counts and min(counts) == 0 and max(counts) > 0):
        return {"status": "UNVERIFIED", "evidence": f"contradictory or mixed-SHA: {summary}", "sha": sha_txt, "device": dev_txt}
    if counts and all(c > 0 for c in counts):
        return {"status": "FAIL", "evidence": summary, "sha": sha_txt, "device": dev_txt}
    return {"status": "UNVERIFIED", "evidence": f"{summary}; external OS PCAP review required for P5 sign-off", "sha": sha_txt, "device": dev_txt}


def _eval_a13(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(e.get("event") in ("CURSOR_PAGE_READY", "CURSOR_CLICK", "CURSOR_MOVED") for e in s.events)
    ]
    if not rel and not corpus.founder_manuals:
        return {"status": "NOT TESTED", "evidence": "no T-08 cursor evidence", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, _ = _fmt_meta(target, corpus.founder_manuals)
    clicks = [e for s in target for e in s.events if e.get("event") == "CURSOR_CLICK"]
    parts = []
    if target:
        prefix = "emulator only: " if not phys else ""
        parts.append(f"{prefix}CURSOR_CLICK={len(clicks)} ({', '.join(sorted({s.source_path for s in target}))})")
    if corpus.founder_manuals:
        parts.append(f"founder-manual ({', '.join(corpus.founder_manuals)})")
    return {"status": "UNVERIFIED", "evidence": "; ".join(parts), "sha": sha_txt, "device": dev_txt}


def _eval_a18(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(e.get("event") in ("COLD_START_FIRST_FRAME", "WEBVIEW_FIRST_INIT") for e in s.events)
    ]
    phys_am = [(p, ms) for p, ms, is_emu in corpus.bench_am_ms if not is_emu]
    if not rel and not corpus.bench_am_ms:
        return {"status": "NOT TESTED", "evidence": "no T-18 cold-start timings", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, mixed = _fmt_meta(target)
    if not phys and not phys_am:
        return {"status": "UNVERIFIED", "evidence": "emulator only cold-start logs", "sha": sha_txt, "device": dev_txt or "emulator"}
    if mixed:
        return {"status": "UNVERIFIED", "evidence": "mixed build SHAs across cold-start runs", "sha": sha_txt, "device": dev_txt}
    if len(phys_am) >= 3:
        med = int(statistics.median(ms for _, ms in phys_am))
        paths = ", ".join(p for p, _ in phys_am)
        status = "PASS" if med <= 3500 else "FAIL"
        return {"status": status, "evidence": f"benchmark TotalTime median={med} ms across {len(phys_am)} runs ({paths})", "sha": sha_txt, "device": dev_txt}
    return {"status": "UNVERIFIED", "evidence": f"need >=3 physical benchmark cold-start runs (found {len(phys_am)})", "sha": sha_txt, "device": dev_txt}


def _eval_a23(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(e.get("event") in ("SESSION_HEADER", "WEBVIEW_GUARD") for e in s.events)
    ]
    if not rel:
        return {"status": "NOT TESTED", "evidence": "no T-02/T-17 WebView package metadata", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, _ = _fmt_meta(target)
    pkgs = set()
    for s in target:
        for e in s.events:
            if e.get("event") == "SESSION_HEADER":
                wv = e.get("data", {}).get("webView", {})
                if isinstance(wv, dict) and wv.get("packageName"):
                    pkgs.add(f"{wv.get('packageName')}@{wv.get('versionName')}")
    files = ", ".join(sorted({s.source_path for s in target}))
    prefix = "emulator only: " if not phys else ""
    return {
        "status": "UNVERIFIED",
        "evidence": f"{prefix}WebView={', '.join(sorted(pkgs)) or 'unknown'} ({files}); T-17 missing-package guard manual check pending",
        "sha": sha_txt,
        "device": dev_txt,
    }


def _eval_a26(corpus: Corpus) -> dict[str, str]:
    rel = [
        s for s in corpus.streams
        if any(str(e.get("event", "")).startswith("POPUP_") for e in s.events)
    ]
    if not rel:
        return {"status": "NOT TESTED", "evidence": "no P8 popup events", "sha": "—", "device": "—"}
    phys = [s for s in rel if not s.is_emulator]
    target = phys if phys else rel
    sha_txt, dev_txt, mixed = _fmt_meta(target)
    popup_evs = [e for s in target for e in s.events if str(e.get("event", "")).startswith("POPUP_")]
    files = ", ".join(sorted({s.source_path for s in target}))
    if not phys:
        return {"status": "UNVERIFIED", "evidence": f"emulator only: {len(popup_evs)} POPUP_* events ({files})", "sha": sha_txt, "device": dev_txt}
    if mixed:
        return {"status": "UNVERIFIED", "evidence": f"mixed build SHAs: {len(popup_evs)} POPUP_* events ({files})", "sha": sha_txt, "device": dev_txt}
    return {"status": "UNVERIFIED", "evidence": f"{len(popup_evs)} physical POPUP_* lab events ({files}); live-site P8 check pending", "sha": sha_txt, "device": dev_txt}


EVALUATORS = {
    "A-01": _eval_a01,
    "A-02": _eval_a02,
    "A-03": _eval_a03,
    "A-05": _eval_a05,
    "A-12": _eval_a12,
    "A-13": _eval_a13,
    "A-18": _eval_a18,
    "A-23": _eval_a23,
    "A-26": _eval_a26,
}


def generate_report(dirs: list[Path]) -> str:
    corpus = load_corpus([Path(d) for d in dirs])
    all_shas = sorted({s.sha for s in corpus.streams if s.sha and s.sha != "unknown"})

    lines = [
        "# W0 Draft Evidence Report (D-2 Assumptions)",
        "",
        "Draft generated from local evidence files only; do not paste into `docs/validation/validation-results.md` without review.",
        "",
    ]
    if len(all_shas) > 1:
        lines.append(f"> WARNING: Build SHAs differ across input evidence (mixed builds: {', '.join(all_shas)}).")
        lines.append("")
    if corpus.founder_manuals:
        lines.append(f"- Manual notes detected (`founder-manual`, not auto-graded): {', '.join(corpus.founder_manuals)}")
        lines.append("")

    lines.append("| ID | Protocol / Test | Assumption | Status | Evidence & key numbers | Build SHA | Device |")
    lines.append("|---|---|---|---|---|---|---|")

    for aid, proto, desc in D2_ASSUMPTIONS:
        res = EVALUATORS[aid](corpus)
        status = res["status"]
        assert status in VALID_STATUSES, f"invalid status {status} for {aid}"
        ev = res["evidence"].replace("|", "/")
        sha = res["sha"].replace("|", "/")
        dev = res["device"].replace("|", "/")
        lines.append(f"| {aid} | {proto} | {desc} | {status} | {ev} | {sha} | {dev} |")

    lines.append("")
    return "\n".join(lines)


def parse_table_rows(md: str) -> dict[str, dict[str, str]]:
    out: dict[str, dict[str, str]] = {}
    for line in md.splitlines():
        if not line.startswith("| A-"):
            continue
        cols = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cols) >= 7:
            out[cols[0]] = {
                "protocol": cols[1],
                "assumption": cols[2],
                "status": cols[3],
                "evidence": cols[4],
                "sha": cols[5],
                "device": cols[6],
            }
    return out


def _guard_output_path(out_path: Path) -> None:
    resolved = out_path.resolve()
    repo_root = Path(__file__).resolve().parents[3]
    forbidden_roots = (
        (repo_root / "docs" / "validation").resolve(),
        (repo_root / "reports" / "W0").resolve(),
    )
    for forbidden in forbidden_roots:
        if resolved == forbidden or forbidden in resolved.parents:
            raise SystemExit(f"refusing to write draft report inside protected path: {resolved}")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate a draft W0 D-2 evidence Markdown table.")
    parser.add_argument("evidence_dirs", nargs="+", type=Path, help="Evidence directories, JSONL files, or archives")
    parser.add_argument("-o", "--output", type=Path, default=None, help="Optional draft output path (outside docs/validation and reports/W0)")
    args = parser.parse_args(argv)

    if args.output is not None:
        _guard_output_path(args.output)

    report = generate_report(args.evidence_dirs)
    if args.output is not None:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(report)
    else:
        sys.stdout.write(report)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
