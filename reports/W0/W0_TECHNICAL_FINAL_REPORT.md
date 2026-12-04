# W0 Technical Final Report (D-2) and W0 Closure Record

| Field | Value |
|---|---|
| Author | Lead orchestrator. The founder decides every gate |
| Date | 2026-12-04 |
| Harness state | `main` `356c527` (M2.11.1, PR #42) plus the founder's log upload `b41691e`. The harness is now **frozen**: no more M2.x milestones |
| Device | Haier MatrixTV CE (HRT56EU), Android 14 / API 34, 32-bit userspace, 1.4 GB (not low-RAM), BT remote. WebView 157.0.8103.50 (30 Nov) → **158.0.8127.92** (4 Dec) |
| Status rules | AGENTS.md: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED. Evidence types: **physical-log**, **physical-founder** (founder by hand, no logs), **emulator** (CI), **static** (code reading) |

## 1. Founder decision: W0 closed (2026-12-04)

> "Close W0 and make the plan for starting W1 … if there are any small issues, they will be resolved later." (translated from Roman Urdu)

| Gate | Verdict | Record |
|---|---|---|
| D-1 demand | **DEFERRED** (NOT TESTED, risk accepted) | `D1_DEFERRAL_RECORD.md` |
| D-2 technical | **CLOSED by founder decision, risks accepted.** The evidence disproved no D-2 root cause. Most items are UNVERIFIED or NOT TESTED on the physical device, and they move into W1 as verification tasks (§3) | This file |
| D-3 policy | **GO with changes** (F-D1…F-D4, C-1…C-12) | `D3_LEAD_MEMO.md` §6 |
| D-4 scope freeze | **Open.** PRD/TECH_SPEC v1.3 → founder approval → W1 code | `reports/W1/W1_START_PLAN.md` |

Not a PASS: closing W0 does **not** turn any UNVERIFIED item into PASS. The v1.3 docs must repeat these statuses honestly, for example "Demand (D-1) DEFERRED, not validated" and "A-01 UNVERIFIED".

## 2. D-2 assumptions

IDs and claims come from `docs/validation/W0_Validation_Plan_v1.2.md` §2.

| ID | Claim (short) | Status | Evidence | v1.3 consequence |
|---|---|---|---|---|
| A-01 | BT remote sleep → config change → fullscreen video drop | **UNVERIFIED.** Founder observations are positive; there are no logged physical trials | **physical-founder:** `28848eb`, Locked, fullscreen and playback survived remote sleep (`logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md`). 2026-12-04: the founder tested by hand and reports the remote "perfect" (no counts, no logs). **physical-log, diagnostic only:** 3 ADB trials with idle 348–417 s showed no drop and no recreation; this is not P1 evidence (`P1_DIAGNOSTIC_LEAD_REVIEW.md`). Slow Wi-Fi drops the ADB link, which explains the logcat gaps | Keep D-09 (`configChanges` lock) and FR-13/FR-43 durability as a **defensive** design. Run a logged P1 (10 Locked + 3 Unlocked, physical remote) on the real app **before the closed test** (W15) |
| A-02 | TCL endpoints live / BrowseHere telemetry | **NOT TESTED** | No competitor first-run capture was done | Competitor research only. Our own 0-call first run (NFR-11) is tested in W1 QA (P5) |
| A-03 | `shouldInterceptRequest` gives exact stream headers | **NOT TESTED** | v1.1 gate (MediaSniffer is P1) | Defer to v1.1 |
| A-05 | "95%" and <30/300 ad-block baseline | **UNVERIFIED.** The d3ward benchmark is dead (BLOCKED) | **physical-founder:** plain-WebView control on Turtlecute ×3 = **16 / 9 / 11 %** (median 11 %) on `28848eb`. BrowseHere and TV Bro were not measured | **No "95%" claim anywhere.** v1.3 takes F-H7 (KPI source → Turtlecute plus the plain-WebView control). The empty-200 validity question stays open (`protocols.md` P2) |
| A-12 | Cheap boxes ship an old, non-updatable WebView | **UNVERIFIED** | **physical-log:** the Haier WebView **auto-updated** 157 → 158 between 30 Nov and 4 Dec (session headers), so this device is not affected. No cheap or low-RAM box was available (F-05 open) | Keep the minimum-WebView-version and missing-package guards. Test on a 1–2 GB box by W5 (F-05) |
| A-13 | `saveState` scroll/form restore + need for a **nav-history list** | **UNVERIFIED** (emulator + one physical signal) | **emulator:** M2 tab restore and `SESSION_RESTORE_BUNDLE` sizes. **physical-log:** `STACK_NAV diverges=true` (WebView `m.youtube.com/#searching` vs app stack `m.youtube.com/`) on `356c527`, plus founder finding F2 (Back → stale root page). WebView history alone is not a reliable Back model | Keep FR-13 nav-history (Room) as the **source of truth** for Back. Do not rely on `saveState` |
| A-18 | Safe Browsing on `nogms`: calls / slowdown / GMS dependency | **NOT TESTED** (physical timing) | **static/emulator:** the harness defaults to OFF with a runtime toggle (`SAFE_BROWSING_APPLIED` logged) | D-13 stays a founder decision (default OFF). Measure the timing in W1 QA |
| A-23 | `saveState` Bundle size / `TransactionTooLargeException`, 256 KB cap | **UNVERIFIED** (emulator only) | **emulator:** `SESSION_RESTORE_BUNDLE bundleApproxBytes` logging and the guard (harness README §M2) | Keep the 256 KB cap. App-owned `TabState` in Room is primary and the Bundle is only a hint |
| A-26 | d3ward reproducible on TV WebView (3-run variance) | **BLOCKED** for d3ward (archived, no score). Replacement measured | **physical-founder:** Turtlecute 3 complete runs, range 9–16 % (7 points). The Wi-Fi / Private DNS state was not recorded | F-H7 in v1.3. Record the network/DNS state and the benchmark SHA on every run |

## 3. What W0 taught us (inputs for v1.3 / W1)

| # | Lesson | Source | W1 rule |
|---|---|---|---|
| L1 | `pauseTimers()`/`resumeTimers()` are **process-global**. Per-pool ownership broke YouTube and Turtlecute after a relaunch (R1) | `a9227c5/LEAD_ANALYSIS.md`, fixed in M2.7 | A single process-level WebView lifecycle owner |
| L2 | **Fullscreen media keys must be owned by the browser** (focus on the custom view, plus play/pause/seek), otherwise only Back works (N5) | M2.8 → M2.10.3, founder PASS | Product requirement under FR-14, not cosmetic |
| L3 | Invisible D-pad focus on sites like YouTube (N6) | PR #36 | Browser-drawn focus ring / cursor fallback (Input W3–4) |
| L4 | Stale page and stale URL while a new page loads (N1, N4) | M2.6, M2.8 | Loading state, and the address bar shows the requested URL immediately |
| L5 | WebView history diverges from the app's stack (STACK_NAV, F2) | `356c527` log, founder F2 | Nav-history in Room is the Back model (A-13) |
| L6 | Gates must assert the **user-visible outcome**, not the plumbing | M2.8 N5 gap | Every W1 acceptance test checks what the user sees |
| L7 | Emulator CI is flaky (emulator/adb loss); blind re-runs waste time | M2.11, M2.11.1 F3 | Reuse `ci-adb-guard.sh` classification: BLOCKED (infra) ≠ FAIL |
| L8 | Slow TV network: page commit takes 9–17 s and ADB over Wi-Fi drops | `a9227c5`, `356c527` | Generous timeouts in device tests. Logs come from the on-device JSONL export, not live logcat |
| L9 | The harness feels like "jugaad" (N3): debug UI, global mutable state, a 1,100-line pool | `4789093/FOUNDER_REPORT.md` | **Architecture-first W1.** The harness is a reference only; no code is copied into `app/` without a rewrite and tests |
| L10 | P1 tooling: a deliberate exit leaves the recorder armed (F5); the report does not exclude synthetic input (F6) or flag a missing `P1_ARMED` (F7) | `P1_DIAGNOSTIC_LEAD_REVIEW.md` | Fix only if the harness P1 is reused; otherwise build P1 logging into the app's debug build |

## 4. Carried forward (not blocking W1 start)

| Item | When it is needed |
|---|---|
| Logged physical P1 (A-01) | Before the closed test (W15) |
| Physical P3 (30 min, 10 tabs, meminfo), P4 (renderer crash), P5 (first-run network) | W1–2 (P4, P5) and W5–7 (P3) on the real app |
| F-05 low-RAM 1–2 GB box (A-12, NFR-01/06) | Decision by W5 (tabs/memory phase) |
| D-1 re-entry | Before any paid spend, the closed test, or a public listing (`D1_DEFERRAL_RECORD.md`) |
| QA fills `docs/validation/validation-results.md` from this report | W1-0 (QA-owned file) |
| PR #43 (P1 diagnostic review) | Founder merge |
