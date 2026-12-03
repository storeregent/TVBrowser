# W0 Harness M2.11 Assignment: W0 Closure Kit (Lead → Builder agent)

| Field | Value |
|---|---|
| Owner | Builder agent (the agent that delivered M2.10.2–M2.10.3 on PR #36) |
| Precondition | **PR #36 (M2.10.4) is ACCEPTED and merged by the founder.** Do not start before; no two open harness PRs |
| Base | `main` after the #36 merge |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 3 h / 4 CI runs. Founder re-runs of the same SHA for known flakes (K-1, M2.9 `metadata_not_ready_after_20s`, adb) do not count. S1–S5 apply |
| PR title | `W0 harness M2.11: P1 trial recorder, one-command device run, evidence report` |
| Version | `0.4.8-m2.11` (code 16) |

## Why

N5 (fullscreen remote keys) is now **PASS on the Haier TV** (founder manual report, M2.10.3 `5d432d8`). What still blocks the technical gate D-2 is **evidence**, not features:

- **A1, P1 sleep/wake (A-01):** 10 Locked + 3 Unlocked trials. Today the founder has to note every trial by hand.
- **A2, device runs:** `run-m2.sh` / `run-m3.sh` / benchmark / meminfo on the TV, never done on a post-R1 build.
- **A3, technical final report:** every D-2 assumption (A-01/02/03/05/12/13/18/23/26) needs PASS / FAIL / BLOCKED / NOT TESTED with evidence.

M2.11 makes these cheap and honest. The app records the P1 trials itself, one adb command collects everything, and a script turns the logs into a draft evidence table. **No new product features.**

## Required

### A. P1 trial recorder (no adb needed by the founder)
1. Add a Tests entry: **"P1 sleep/wake trials (local clip)"**. It opens the bundled local clip with the HUD visible.
2. While the recorder is armed, track the time since the last key (any source). On the **first key after ≥120 s of no keys**, log `P1_TRIAL` with:
   - `trial`, `idleS`, `keyCode`, `source`, `deviceId`;
   - `variant`: locked or unlocked;
   - `cursor`: on or off;
   - `fullscreenBefore` / `fullscreenAfter`;
   - `playingBefore` / `playingAfter`, from the existing passive media diagnostics;
   - `activityRecreated`: an `ACTIVITY_CREATE` since arming or since the previous trial;
   - `customViewHidden`: a `FULLSCREEN_HIDE` during the idle window;
   - `configChanged`: a `CONFIGURATION_CHANGED` during the idle window, with its fields;
   - `firstKeyReachedApp` (true when this log exists);
   - `firstKeyResult`: the matching `FULLSCREEN_ROUTE`/`FULLSCREEN_MEDIA` outcome, or `none`.
3. Show a small on-screen counter in fullscreen, using the existing label style: `P1 trial n · drops k`.
   - A **drop** = fullscreen lost, playback stopped, activity recreated, or the first key ignored or dropped.
4. The recorder must **not change** any key, focus or lifecycle behaviour; it only observes. Prove this with a test: the existing M2.9 and M2.10 gates stay green with the recorder armed.
5. Pure logic (idle detection, trial classification) goes in a JVM-tested reducer, like `LongOkPolicy` and `FullscreenKeyRouter`.

### B. One-command device run for Codex (A2)
1. Add `tools/run-w0-device.sh <apk-dir> <out>`. It installs the standard, alt and benchmark APKs, then runs the existing `run-m2.sh`, `run-m3.sh`, the benchmark cold start ×3 and the P3 meminfo session.
   - P3 = 10 tabs, 30 min, host + renderer `dumpsys meminfo` every 60 s, using the existing `meminfo.sh`.
   - Then it pulls `w0logs` and calls `bundle-evidence.py`.
2. Record the device facts from `device-props.sh` and the installed build SHA (from `FULLSCREEN_READY`/`SESSION_HEADER`) in the bundle, so evidence can never be attributed to the wrong build.
3. The script must be resumable per section, and must **record a section as NOT TESTED / BLOCKED on failure instead of aborting everything**.
4. Do **not** change Wi-Fi, airplane mode or Private DNS. Do not fabricate timestamps.
5. Add a short Codex runbook section to the README: prerequisites, the one command, the upload path `reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/w0-device/`.

### C. Evidence report generator (input for the Lead's A3)
1. Add `tools/w0-evidence-report.py <evidence-dir>…`. It reads exported JSONL and bundles and writes a **draft** Markdown table: one row per D-2 assumption.
2. Each row has: the status computed **only from present evidence**, the evidence file paths and key numbers, the build SHA, and the device.
3. Rules:
   - Missing evidence → `NOT TESTED`.
   - Contradictory evidence → `UNVERIFIED`.
   - Emulator-only evidence is labelled `emulator` and can never produce a physical `PASS`.
   - Founder manual reports may be listed only as `founder-manual` with a file path.
4. P1 rows are computed from `P1_TRIAL` (pass rule from `docs/validation/protocols.md` P1: **0/10 video drops**, plus the 3 Unlocked trials).
5. Add host tests with fixtures: no evidence; emulator only; a physical pass; a physical drop; mixed builds (must flag that the SHAs differ).
6. The output is a draft for the Lead. It is **not** written into `docs/validation/validation-results.md` (QA-owned) or `reports/W0/` (Lead-owned).

### D. Small, already-known items
1. `tv_banner.png` still says "validation build - M1". Regenerate it from the existing source and style with `W0 harness` (no version text, so it never goes stale). Keep the same colours and size (320×180).
2. In `docs` of the harness README only: document **K-1** (emulator Chromium spatial-nav Right drop in setup, ~1/4) and the M2.10.4 mitigation.

## Tests
- JVM: P1 idle/trial reducer, covering:
  - the exact 120 s boundary;
  - a key during the window resets it;
  - drop classification for each cause;
  - Locked vs Unlocked tagging.
- Emulator, blocking: arm the recorder, simulate idle by injecting the reducer clock through a **debug-only** clock hook (no wall-clock 120 s waits in CI; the hook must not exist in benchmark builds), then press Right, and assert one `P1_TRIAL` with `firstKeyReachedApp=true` and no drop. Run the M2.9/M2.10 gates with the recorder armed.
- Host: `w0-evidence-report.py` fixtures (above); `run-w0-device.sh` with `bash -n` + shellcheck, and a dry-run mode tested against a fake `adb`.
- All existing gates stay green on both push and PR at the final head. The M2.7 advisory stays last.

## Rules
- No production code in `app/`; do not edit PRD/TECH_SPEC v1.2, `docs/validation/*` or `reports/W0/*`.
- No change to `mediaPlaybackRequiresUserGesture`, no site-specific (YouTube) hooks, no focus-ring injection (N6 is a separate founder decision).
- No physical-device claims; the founder and Codex run the device steps.
- Status words only PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED. Never write "proven", "100%" or "verified" without an executed check or log line that shows it.
- AGENTS.md §9 report in the PR body. Do not merge.

## Founder steps after merge (≈2 sessions, no adb)
1. Install `harness-standard-debug.apk` only (uninstall old icons first). Settings → cursor **OFF**, variant **Locked**.
2. Tests → "P1 sleep/wake trials" → Play → Go fullscreen.
3. Put the remote down for **≥5 minutes** (no keys). Then press **D-pad Right** once.
4. Repeat step 3 until the counter shows **trial 10**. Note any drop the counter shows.
5. Settings → variant **Unlocked**, then repeat ×3.
6. Settings → Export all, then upload the zip to `reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/p1/`.
