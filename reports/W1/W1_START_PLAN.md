# W1 Start Plan (Lead draft for founder approval)

| Field | Value |
|---|---|
| Author | Lead orchestrator, 2026-12-04 |
| Status | **DRAFT. Waiting for founder approval.** Nothing in this plan starts until the founder says "go" |
| Basis | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` (W0 closed), `reports/W0/D3_LEAD_MEMO.md` (D-3 GO with changes), PRD/TECH_SPEC v1.2 roadmap (W1–2 core shell) |
| Agreed rules | Architecture first. Every fix comes with a fail-first test. Lead reviews line by line. The founder merges only after Lead ACCEPT. Expert review before W1 code. No two agents edit the same file. Every agent ends with the AGENTS.md §9 report |

## Overview

```
Step 0 (W1-0, ≈1 week, documents only)       Step 1 (W1–2, ≈2 weeks, first real app code)
 0.1 QA: validation-results.md ─┐
 0.2 Lead: v1.3 change list ────┼─> 0.3 PRD v1.3 + 0.4 TECH_SPEC v1.3 ─> 0.6 Founder: D-4 approve ─> 1.1 Skeleton ─> 1.2 Engine ─> 1.3 Shell UI ─> W2 gate
                                └─> 0.5 Expert review (architecture) ─┘
```

## Step 0: W1-0, gate to code (documents only, no `app/` code)

| # | Owner | Work | Output | Effort |
|---|---|---|---|---|
| 0.1 | QA agent | Fill `docs/validation/validation-results.md` from the W0 final report and the D-1/D-3 records. Same statuses, no upgrades | PR (QA-owned file) | ≈1 h |
| 0.2 | Lead | **v1.3 change list:** C-1…C-12 (D-3), R1 (fallback range API 26–33), F-D1…F-D4, F-H7 (ad-block KPI → Turtlecute plus control), W0 lessons L1–L10, "D-1 DEFERRED" wording, and the A-01/A-12 risk notes | `reports/W1/V1_3_CHANGE_LIST.md` | Lead |
| 0.3 | Product agent | Write `docs/product/PRD_v1.3.md` (new file; v1.2 is not edited) from 0.2 | PR | ≈2–3 h |
| 0.4 | Tech agent | Write `docs/technical/TECH_SPEC_v1.3.md` (new file) from 0.2, plus the **architecture section** (below) | PR | ≈3–4 h |
| 0.5 | Expert reviewer | Independent review of TECH_SPEC v1.3 §Architecture and the harness lessons (`reports/W0/EXPERT_REVIEW_BRIEF.md`, updated for the architecture) | Review report | Founder decides who |
| 0.6 | Founder | Read and approve v1.3 = **D-4**. Then W1 code may start | Decision | ≈1 h reading |

Steps 0.3 and 0.4 are done by two different agents on two different files, so they can run in parallel. The Lead reviews both against 0.2.

### Architecture to be fixed in TECH_SPEC v1.3 (architecture first, as agreed)

- **Modules (Gradle):**
  - `:app` holds the single Activity, navigation and DI.
  - `:core:engine` holds the `BrowserEngine` interface plus `FakeEngine` for tests.
  - `:engine:webview` holds `SystemWebViewEngine`, the only module that imports `android.webkit`.
  - `:core:data` holds Room (`TabState`, nav-history, FTS) and DataStore.
  - `:feature:browser`, `:feature:home`, `:feature:settings` hold the Compose-for-TV UI.
  - `:core:ui` holds the design system and focus utilities.
- **Single owners** (W0 lesson L1, no global mutable `AppState`):
  - `WebViewProcessOwner`: timers, prewarm, renderer recovery for every instance;
  - `TabManager`: tabs, nav-history, Back model;
  - `InputController`: D-pad, long-OK, cursor, fullscreen keys.
- **State:** MVI per screen with immutable `UiState`. Hilt for DI. Coroutines/Flow.
- **Quality gates in CI:**
  - unit tests (engine faked) and lint;
  - an "android.webkit only in `:engine:webview`" check;
  - emulator tests that assert **user-visible outcomes** (L6);
  - `ci-adb-guard.sh`-style infra classification (L7).
- **Debug build** has the session JSONL log and an export (as in the harness). The release build has no logging and no network calls (NFR-11).

## Step 1: W1–2, core shell (the first production code in `app/`)

Scope = PRD v1.2 roadmap row "Core shell", FR-01/07/08/37/43/48/53-structure/56. This is updated by v1.3, for example C-2 (FR-56 message) and C-5 (FR-37 neutral speed dial).

| Milestone | Work | Acceptance (user-visible) | Builder budget |
|---|---|---|---|
| **W1.1 Skeleton** | Modules, Gradle, Hilt, CI (build, unit, lint, emulator boot), app icon/banner placeholders, string resources only (FR-53), `BrowserEngine` + `FakeEngine` (FR-01) | APK installs on the Haier and opens an empty Home. CI is green. Fake-engine unit tests pass | ≈3 h / 3 CI runs |
| **W1.2 Engine** | `SystemWebViewEngine`, `WebViewProcessOwner` (process-level timers, L1), `configChanges` lock (D-09), renderer recovery for every instance plus crash-loop guard (FR-43), WebView missing/minimum-version guard (A-12) | A page loads with the D-pad. `chrome://crash` → the tab recovers and the app stays alive (emulator plus Haier). Relaunch → YouTube still works (L1 regression test) | ≈4 h / 4 CI runs |
| **W1.3 Shell UI** | HUD toolbar (FR-07) with immediate URL and loading state (L4), URL/search entry (FR-08), local Home/speed dial (FR-37, C-5), geolocation "not supported" (FR-48), Google sign-in honest message (FR-56, C-2) | The founder on the Haier, remote only: open a site in ≤3 interactions, no stale page or URL, Back works as expected, the Google sign-in page shows the message | ≈4 h / 4 CI runs |
| **W2 gate** | Lead review, founder device test (one short checklist), physical P4 (renderer crash) and P5 (first-run network: 0 app calls) with logs exported from the app | PASS on the Haier, or a fix list | Founder ≈30 min |

After W2, the next phase follows the roadmap: **W3–4 Input** (cursor, long-OK, focus ring for N6, fullscreen media keys L2 if v1.3 keeps them there). It will be planned at the W2 gate.

## How we work in W1 (same as W0, with fixes)

1. The Lead writes one brief per milestone in `prototype/handoffs/` style, under `reports/W1/briefs/`.
2. One Builder agent per milestone, in a fresh session from `main`. The Backup agent takes over if it is stuck (F-H6).
3. The Builder: fail-first tests → code → CI → §9 report. It does not merge.
4. Lead line-by-line review → ACCEPT or a fix list. The founder merges.
5. The founder tests on the Haier with a short checklist (5–10 lines, remote only) and reports back briefly.
6. Small leftovers go to a "later" list, as the founder asked. They do not block the next milestone unless they break the acceptance criteria.

## Not part of W1 start (carried, see W0 final report §4)

- Logged physical P1 (before W15).
- F-05 low-RAM box (decide by W5).
- D-1 re-entry (before paid spend or the closed test).
- PR #43 merge.

## Founder decisions needed to start

| # | Decision | Lead recommendation |
|---|---|---|
| 1 | Approve this plan (Step 0, then Step 1) | **Yes** |
| 2 | Expert review (0.5): (a) human Android TV freelancer, (b) a fresh AI agent with no repo history, (c) both | **(b) now** (fast, free), so it does not delay W1. **(a) before W5**, when the code is real (memory and tabs work) |
| 3 | F-02: v1.3 becomes the binding spec once approved (v1.2 stays as history) | **Yes** |
| 4 | Budget per milestone (Builder hours / CI runs as in the table) | **Approve the table** |
