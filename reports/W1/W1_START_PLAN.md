# W1 Start Plan, v2

| Field | Value |
|---|---|
| Author | Lead orchestrator. v1 2026-12-04 (PR #43), **v2 2026-12-04** after the expert review (PR #44) and the founder's answers |
| Status | **Step 0 is authorised.** The founder accepted all Lead recommendations (2026-12-04: "all recommendations are fine", translated from Roman Urdu). W1 **code** (Step 1) starts only after D-4, when the founder approves v1.3 |
| Inputs | `reports/W1/V1_3_CHANGE_LIST.md` (what v1.3 must contain), `reports/expert-review/W1_PLAN_REVIEW.md` + Lead disposition (PR #44 comment 7417281544), `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` |
| Rules | Architecture first. Every fix comes with a fail-first test. Lead reviews line by line. The founder merges only after Lead ACCEPT. No two agents edit the same file. Every agent ends with the AGENTS.md §9 report |

## What changed from v1

1. The change list now has a "decide by" column and the open audit items (X R-1).
2. Founder decisions are made: SDK levels, Safe Browsing, Back, FR-56, placeholder ID, signing, licence, human review (X R-2).
3. AGENTS.md / README update is planned at D-4 (X R-3).
4. W1.2 is smaller: 1 live WebView, in-memory tabs, plus security defaults (X R-4).
5. The human expert review moved to after W1.1, and 0.5 now comes after 0.4 (X R-5).
6. Budgets are about 1 day / 6–8 CI runs per milestone, and the project starts with 5 modules (X R-6).
7. W1.1 gets the release-like build, flavors, checks and a debug keystore (X R-7).
8. Kotlin instrumented tests, with an API 36 emulator on every PR and API 26 per milestone (X R-8).
9. Diagnostics panel, and P5 checked through a proxy (X R-9).
10. TV UI baseline before W1.3 (X R-10).
11. FR-56 detects redirects too (X R-11).
12. Optional teardown runs in parallel (X R-12).

## Overview

```
Step 0 (documents)                                                        Step 1 (code in app/)
 0.1 QA: validation-results + P10 ─────────────────────┐
 0.2 Lead: V1_3_CHANGE_LIST.md  ✔ (this PR)            │
 0.3 Product: PRD_v1.3.md + TV_UI_BASELINE.md ─────────┼─> 0.6 Lead cross-check ─> 0.7 Founder D-4 ─> AGENTS.md §4/§5 ─> W1.1 ─> human review ─> W1.2 ─> W1.3 ─> W2 gate
 0.4 Tech: TECH_SPEC_v1.3.md (architecture, Back table) ┘
 0.5 Research (optional): A-30 TV Bro / mrowser teardown (parallel, no founder time)
```

## Step 0: documents only (about 2–3 days of agent work, plus about 1 h of founder reading)

| # | Owner | Work | Output | Prompt |
|---|---|---|---|---|
| 0.1 | QA agent | Fill `docs/validation/validation-results.md` from the W0 records (statuses unchanged, no upgrades). Rewrite P10 in `protocols.md` (P-C9) | 1 PR | `reports/W1/briefs/W1-0_AGENT_PROMPTS.md` §1 |
| 0.2 | Lead | v1.3 change list | `reports/W1/V1_3_CHANGE_LIST.md` (done) | — |
| 0.3 | Product agent | `docs/product/PRD_v1.3.md` and `docs/product/TV_UI_BASELINE.md` | 1 PR | §2 |
| 0.4 | Tech agent | `docs/technical/TECH_SPEC_v1.3.md`, including §Architecture, the navigation/Back table, security defaults and the test strategy | 1 PR | §3 |
| 0.5 | Research agent (optional) | A-30 teardown of TV Bro v3.1 / mrowser from public sources → `docs/research/A30-teardown.md` | 1 PR | §4 |
| 0.6 | Lead | Check both v1.3 files against the change list: every row applied, and FR IDs, P0 counts and phases match | Review comments | — |
| 0.7 | Founder | Read the v1.3 summary and approve = **D-4** | Decision | — |

0.1, 0.3, 0.4 and 0.5 run **in parallel**, because each agent owns different files.

Two follow-ups when D-4 is approved:
- The **UI mock** (one image of Home plus the browser HUD on a TV) is made from `TV_UI_BASELINE.md`, and the founder picks it.
- The Lead updates **AGENTS.md §4/§5**: stage = W1, `app/` code allowed under a Lead brief, binding spec = v1.3. The founder authorised this with the plan.

## Step 1: W1–2 core shell (first production code in `app/`)

| Milestone | Work | Acceptance (what the user sees) | Builder budget |
|---|---|---|---|
| **W1.1 Skeleton** | 5 modules (X-1), Hilt, `gms`/`nogms` flavors, placeholder ID `dev.tvbrowse.browser`, compileSdk 37 / target 36 / min 26. Release-like build type plus a committed debug keystore. CI: build, unit, lint, "`android.webkit` only in `:engine:webview`", permission allow-list, pseudolocale, API 36 emulator smoke (infra = BLOCKED). `BrowserEngine` + `FakeEngine`. Strings in resources. Root README | The APK installs on the Haier **over the previous build without uninstalling** and opens an empty Home. CI is green. Release-like build: 5× cold start number recorded | ≈1 day / 6–8 CI runs |
| **Human review** | ½–1 day external Android TV / WebView reviewer: TECH_SPEC v1.3 §Architecture plus the W1.1 PR (FD-12) | Review report; Lead triage | Founder picks the reviewer |
| **W1.2 Engine** | `SystemWebViewEngine`, process-level `WebViewProcessOwner` (W-4), exactly 1 live WebView with an in-memory tab (X-2), `configChanges` lock, renderer recovery plus crash-loop guard, security defaults plus a unit test (X-3), WebView missing/minimum guard, Safe Browsing per flavor plus `MetricsOptOut` (FD-6), diagnostics panel (X-7) | D-pad opens a page. `chrome://crash` typed in the URL bar: the page reloads and the app stays alive (emulator + Haier, panel photo). Back-exit → relaunch → YouTube still plays (L1 regression) | ≈1 day / 6–8 CI runs |
| **W1.3a Navigation shell** | Brief: `reports/W1/briefs/W1-3_SHELL_BRIEF.md` Part A. Following `TV_UI_BASELINE.md` v1.1: Home with a focused search box, HUD toolbar (FR-07) with immediate URL and loading state, HUD access by long-press OK / unhandled UP / Menu key (Lead decision L-1), URL entry (FR-08), the 4 Back cases with predictive-back APIs (FD-7, case 3 new), FR-56 on navigations **and** redirects (FD-8, X-10), network and SSL error panels, the non-web-scheme dialog, FR-48 location message. Visual style per FD-14 | Founder on the Haier, remote only: a site opens in ≤3 interactions, no stale page or URL, the 4 Back cases behave as the table says, the Google sign-in page shows the message, FD-14 sofa check | ≈1.5 days / 8–10 CI runs |
| **W1.3b First run and settings** | Brief Part B: one-time Welcome with the engine choice and no preselection (FD-15), suggestions preference ON and disclosed (FD-16), search with the chosen engine, Settings (engine, suggestions, Safe Browsing, privacy, About), `:core:data` with DataStore, P5 zero-call check on the CI emulator (S-3) | Founder on the Haier: fresh first run, each engine opens results, Settings works, airplane-mode first launch shows Welcome with no error | ≈1 day / 6–8 CI runs |
| **W2 gate** | Lead review. Founder checklist (5–10 lines) plus a panel photo. P4 on the Haier. P5 on the CI emulator behind a proxy, plus an airplane-mode first launch on the Haier (X-8) | PASS, or a short fix list | Founder ≈30 min |

Next phase after W2: W3–4 Input (cursor, context menu on long-press OK over links, link-to-link focus help N6 in the FD-14 style, fullscreen media keys W-5). Long-press OK detection itself starts in W1.3a (HUD menu). The founder's W1.2 Haier check (O-1, O-2: no cursor, focus not visible on web pages) makes the cursor and the page focus help the first items of W3–4. It is planned at the W2 gate.

## How we work

1. The Lead writes one brief per milestone in `reports/W1/briefs/`.
2. One Builder per milestone, in a fresh session from `main`. The Backup agent (F-H6) takes over only on the S1–S5 triggers.
3. Builder: fail-first tests → code → CI → §9 report. It does not merge.
4. Lead line-by-line review → ACCEPT or a fix list. The founder merges.
5. The founder runs a short remote-only check on the Haier and sends a photo of the diagnostics panel. No adb is needed.
6. Small leftovers go on a "later" list. They block the next milestone only if they break its acceptance.

## Carried items (not blocking W1 start)

| Item | When |
|---|---|
| Logged physical P1 (A-01) | Before the closed test |
| F-05 low-RAM box and AU-C06 | By W5 |
| Final app name / `applicationId` (FD-9), upload key (FD-10) | Before the first Play upload (≤W15) |
| D-1 re-entry | Before paid spend, the closed test or a public listing |
| PR #44 (expert review file) merge | Founder |
