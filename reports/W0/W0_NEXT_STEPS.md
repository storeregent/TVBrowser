# W0: What Is Left, and How (Lead plan, 2026-11-30)

> **Superseded (2026-12-04): W0 is closed by the founder.** See `W0_TECHNICAL_FINAL_REPORT.md` and `reports/W1/W1_START_PLAN.md`. This file is kept as history.

| Field | Value |
|---|---|
| Owner | Lead orchestrator (plan). The founder decides every gate |
| Basis | `docs/validation/W0_Validation_Plan_v1.2.md` §1, §3 and §6; `reports/project-audit/FOUNDER_DECISIONS.md`; harness state on main `a9227c5` |
| Rule | W1 does **not** start until D-4 (PRD + TECH_SPEC v1.3), and only on the founder's decision (F-01) |

## Where we are

W0 has **4 tracks**. Only one has been worked so far.

| Track | What it is | State |
|---|---|---|
| W0-2 technical spike (device) | Harness and device tests (P1–P8) | **About 85%.** M2.7 fixed R1 (confirmed on the device). Local clip, YouTube and P2 (median 11%) are measured. Still open: P1 with counts, the Codex adb rows, and the cosmetic N4 (M2.8) |
| W0-1 procure + recruit | Low-RAM device, testers, Play account, landing page | **Not started.** Only the Haier device exists |
| W0-3 demand + teardown + policy | D-1 waitlist and interviews, TV Bro teardown, policy questions | **Not started.** The audit rated the market **RED**, so this is now the biggest risk |
| W0-4 v1.3 | PRD/TECH_SPEC v1.3 from the results | Waits for the other tracks |

## Steps

### A. Close the technical spike (≈3–5 days)

| # | Who | What | Output |
|---|---|---|---|
| A0 | Builder → Lead → Founder | **N5 fullscreen remote keys: PASS on the Haier TV** (founder manual report, M2.10.3 `5d432d8`, PR #36; local clip + YouTube). PR #36 still needs M2.10.4 (emulator flake K-1) and a paired green run before ACCEPT → merge #36, close #35. New findings: **N6** invisible D-pad focus on the YouTube page (pre-existing, W1 design input); **N6a** a top-left border box in fullscreen with cursor mode on (cosmetic, cause UNVERIFIED) | Merge #36 |
| A1 | Founder (+ Codex for logs) | **P1 protocol:** Settings → cursor OFF; Locked variant; local clip fullscreen + playing; do not touch the remote for ≥5 min; then press **D-pad Right** (never Back/OK); write: fullscreen yes/no, playing yes/no, worked on first press yes/no. ×10 Locked, then ×3 Unlocked. Codex pulls the logs afterwards | Counts + log zip. **M2.11** (`prototype/handoffs/M2_11_W0_CLOSE_ASSIGNMENT.md`) adds an in-app P1 trial recorder, so no manual notes or adb are needed |
| A2 | Codex (adb) | Run `tools/run-m3.sh` + `tools/run-m2.sh` on `28848eb` (or the M2.8 build), benchmark APK included. Covers checklist §2, §4, §6, §8.1, §8.2, §8.4 (P3: 10 tabs, 30 min `meminfo`) and T-18 cold start. Upload to `reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/` | Logs + zip. **M2.11** adds `tools/run-w0-device.sh`: one command, each section recorded as NOT TESTED/BLOCKED on failure instead of aborting |
| A3 | Lead | **W0 technical final report**: each D-2 assumption (A-01/02/03/05/12/13/18/23/26) → PASS / FAIL / BLOCKED / NOT TESTED, with evidence and what changes in the TECH_SPEC | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md`. **M2.11** adds `tools/w0-evidence-report.py` (a draft table computed only from present evidence) |
| A4 | QA agent | Fill `docs/validation/validation-results.md` from A3 (QA-owned file) | PR |
| A5 | Founder | **F-05 decision.** The Haier is 1.4 GB with a multiprocess WebView, so the low-RAM / single-process risk (R-02, NFR-01/06) **cannot be tested** on it. Buy or borrow a 1–2 GB Android TV / Google TV box, or accept the risk explicitly | Decision |

### B. Demand gate D-1: **DEFERRED by the founder (2026-12-03)**

> Not a GO and not a PASS. Status: NOT TESTED; risk accepted. Record, Reddit signal and re-entry triggers: `reports/W0/D1_DEFERRAL_RECORD.md`. The steps below are kept for when D-1 is reopened (before any paid spend, the Play closed test, or the public listing).


The pass rule from the plan: **≥50 waitlist sign-ups in 14 days**, **≥5 of 8 interviewees with switching intent**, 3 repeated pains, and **≥3 verified differentiators vs TV Bro**.

| # | Who | What |
|---|---|---|
| B1 | Founder | **F-07:** confirm these thresholds. **F-09:** choose the landing-page service (free tier is fine) and approve the privacy notice |
| B2 | Product agent (Lead brief) | Landing page copy + waitlist form + privacy notice. Founder publishes, and the 14-day clock starts |
| B3 | Founder | 5–8 interviews with Android TV users (30 min each). Product agent prepares the script and the notes template |
| B4 | Research agent | TV Bro v3 teardown + review mining (Play reviews, Reddit) → `W0/demand-and-competitor.md`, a differentiator matrix with sources |
| B5 | Lead | D-1 verdict memo for the founder: GO, or the W0-4 rework path |

### C. Policy gate D-3 (desk research): **next track**

> Brief: `reports/W0/D3_POLICY_BRIEF.md`. About two thirds is already answered in `reports/project-audit/MARKET_POLICY_AUDIT.md`. The research agent closes the gaps (mainly A-21, A-27, A-31) in about 3 h. Founder decisions: A-27 (account type), A-20 (Amazon channel).


| # | Who | What |
|---|---|---|
| C1 | Research agent | A-07 (Google sign-in in a WebView), A-20, A-21 (downloader / stream sniffer policy), A-27, A-28 (Play TV review time), A-31 (FGS declaration). Official sources only |
| C2 | Lead | Review → D-3 recommendation: store copy, permissions, features to drop or keep |

### D. Independent expert review (decision pending)

Brief: `reports/W0/EXPERT_REVIEW_BRIEF.md`. Best timing is after A3 and before D-4, so the W1 architecture uses it.

### E. Scope freeze D-4 → W1 decision

| # | Who | What |
|---|---|---|
| E1 | Lead | Change-request list from A/B/C/D, incl. pending **F-H7** (P2 benchmark → Turtlecute + plain-WebView control) |
| E2 | Product + tech agents | Draft `PRD_v1.3.md` / `TECH_SPEC_v1.3.md` (new files; v1.2 is not edited) |
| E3 | Founder | Approve v1.3 → **W1 go/no-go** |

## Rough timeline (if decisions come quickly)

| Week | Work |
|---|---|
| This week | A1–A3, B1–B2 (landing page live), C1 |
| Next week | A4–A5, B3–B4, C2, D |
| Week 3 | B5 (after 14 days), E1–E2 |
| Week 3–4 end | E3: W1 decision |

## Decisions needed from the founder now

1. **F-07 + F-09:** D-1 thresholds and landing-page service.
2. **F-05:** low-RAM test device (buy/borrow, or accept the risk).
3. **Expert review:** who and what budget.
4. **F-04:** who does the interviews and recruitment (founder alone?).
