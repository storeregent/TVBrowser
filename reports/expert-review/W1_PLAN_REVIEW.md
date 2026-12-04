# Expert Review: W1 Start Plan (for the Lead)

| Field | Value |
|---|---|
| Reviewed document | `reports/W1/W1_START_PLAN.md` (PR #43 head, Lead draft 2026-12-04), as summarised by the founder in chat |
| Also read | `AGENTS.md`, `README.md`, PRD/TECH_SPEC v1.2, W0 plan, `protocols.md`, `validation-results.md`, the 4 audits + `PROJECT_AUDIT.md`, `CODE_REVIEW_e1467ad.md` + `LEAD_TRIAGE_e1467ad.md`, `W0_TECHNICAL_FINAL_REPORT.md` (PR #43), `D1_DEFERRAL_RECORD.md`, `D3_LEAD_MEMO.md`, `policy-D3.md`, `FOUNDER_DECISIONS.md`, all M1–M3 founder reports and Lead analyses, harness README / `libs.versions.toml` / CI workflow |
| Reviewer | Independent reviewer, requested by the founder (2026-12-04). It has no authorship of the briefs or the harness |
| Method | **Static review only.** Nothing was built, run or tested. Every claim below is either cited to a repo file or labelled **ENG-JUDGMENT (UNVERIFIED)** |
| Scope rule | Read-only. No PRD/TECH_SPEC, `docs/validation/*` or Lead-owned file was edited. This file is the only change |

## 0. Founder context (read first)

The founder closed the rest of W0 himself because the agents spent too much time on W0. W1 is starting.

**This review does not reopen W0. It asks for no new W0 test, no harness milestone and no protocol rework.** Every recommendation is one of two things:
- a **W1-0 document item** (it goes into the v1.3 change list or a founder decision), or
- a **W1 task** inside a milestone that is already planned (W1.1, W1.2, W1.3 or the W2 gate).

Where W0 left something UNVERIFIED (A-01, A-12, A-13, memory, cold start), the recommendation is to measure it **in the real app during W1**, not in the harness.

## 1. Verdict

**The plan's structure is right. Six points must be fixed before the first line of `app/` code.**

What is good and should be kept:
- architecture first, then code;
- user-visible acceptance for every milestone (L6);
- the CI rule "`android.webkit` only in `:engine:webview`";
- the YouTube relaunch regression test in W1.2 (L1 / R1);
- small milestones with a short founder check on the Haier, remote only.

## 2. Findings

Severity: **Critical** = blocks a correct W1 start · **High** = will cause rework or wasted agent time in W1 · **Medium** = quality improvement.

### R-1 (Critical): the v1.3 change list misses items the plan itself requires

The founder summary of Step 0 lists only "D-3 changes, W0 lessons, ad-block KPI". `W1_START_PLAN.md` line 24 also has "D-1 DEFERRED" wording and the A-01/A-12 risk notes. These must not be lost:

| Item | Source |
|---|---|
| Top line in PRD/TECH_SPEC v1.3: *"Demand (D-1) DEFERRED, not validated."* | `D1_DEFERRAL_RECORD.md` "Accepted risk" |
| A-01 UNVERIFIED and A-12 UNVERIFIED as risk notes, not as PASS | `W0_TECHNICAL_FINAL_REPORT.md` §1, §2 |
| Still-open audit conflicts not covered by D-3: C-06 (single-process WebView), C-07 (popup needs a 3rd WebView), C-10 (Android 16 Back), C-14 (W1–2 depends on W5–7 data), C-15 (standby meaning, global `pauseTimers`), C-16/C-17 (memory metric and method), C-19 (Safe Browsing default + `MetricsOptOut`), C-20 (broken `W0/` paths), C-25 (JS bridge rule), C-26 (FR-56 guard is the only OAuth control), C-27 (FR-33 phase), C-37 (FR-42 reserved) | `PROJECT_AUDIT.md` §4 |

**Recommendation:** in `V1_3_CHANGE_LIST.md`, give every item a **"decide by"** column. Only the items that block W1 are decided in Step 0 (see R-2). The rest are written down with their phase, so v1.3 does not have to solve everything now: popups (C-07) by W8, standby (C-15) and memory metric (C-17) by W5, downloads (C-05) by W13.

Owner: Lead. When: Step 0.2.

### R-2 (Critical): some decisions cannot be changed later, so they must come before W1.1

| # | Decision | Why it must come before W1.1 | Ref |
|---|---|---|---|
| D1 | Brand name and `applicationId` | A Play package name can never change after the first upload | F-13, F-31 |
| D2 | Release signing key: who creates it, where it is stored, backup | A lost key means the app can never be updated. It is also needed for 2027 developer verification | F-31; `MARKET_POLICY_AUDIT.md` §0 item 6 |
| D3 | License: closed or OSS | It decides the LICENSE file, whether the repo can be public, and the F-Droid channel (PRD §5.2) | F-10, C-13 |
| D4 | minSdk 26 / targetSdk 36 confirmed; **compileSdk 37** | The harness pinned compileSdk 36, which held back the Compose BOM and activity versions (harness README line 355). compileSdk does not have to equal targetSdk | F-18, F-22 |
| D5 | Android 16 Back: migrate to the predictive-back APIs, or use the temporary opt-out | W1.3 ships Back. The Android 16 case of T-07 was never tested (M1.1 Lead analysis, T-07 row) | F-25, C-10 |
| D6 | Safe Browsing default (OFF or ON with disclosure), the mechanism (manifest flag vs per-WebView), and `MetricsOptOut=true` | These go into the W1.1 manifest, and the W2 gate's P5 (zero app network calls) depends on them | F-20, C-19, PRD §11 #13 |
| D7 | FR-56 scope: only third-party OAuth, or every `accounts.google.com` sign-in (incl. YouTube/Gmail) | W1.3 builds the message. With a desktop UA (FR-33) this guard is the only OAuth control | F-30, C-26 |

**Recommendation:** the Lead sends these 7 to the founder as **one short form with a Lead recommendation for each** (about 30 minutes of founder time). Record the answers in `FOUNDER_DECISIONS.md`. Do not start W1.1 without D1–D4.

Owner: Lead → founder. When: Step 0, in parallel with 0.3/0.4.

### R-3 (Critical): AGENTS.md and README still say "audit only"

`AGENTS.md` line 64: *"W1 production development is blocked…"*. Line 66: *"The current initial assignment is PROJECT AUDIT ONLY."* Root `README.md` is 1 byte.

Every new W1 builder agent reads AGENTS.md first (§2). It will either refuse to write `app/` code or break the rule. Both waste a session.

**Recommendation:**
- When D-4 is approved, update AGENTS.md §4 (stage = W1; `app/` code allowed under a Lead brief) and §5 (point to v1.3). This is a founder-authorised edit.
- Add a real root README in W1.1 (what the project is, how to build, where the docs are).
- Merge PR #43 first, so the v1.3 change list can cite the W0 final report.

Owner: Lead (founder authorises). When: Step 0.6 / W1.1.

### R-4 (High): W1.2 Engine is overloaded and depends on later phases

1. **Data dependency (C-14).** FR-43 asks to restore tabs "from `TabState`", but Room and `TabState` are W5–7 (PRD §8). W1.2's acceptance "the tab recovers" cannot be met as written.
   **Recommendation:** v1.3 states that in W1–2 the tab model is **in memory only** (current URL + nav list). Room persistence arrives in W5–7.
2. **No standby in W1–2.** `W1_START_PLAN.md` line 42 puts "prewarm" in `WebViewProcessOwner`. The meaning of standby is still undefined (C-15 / F-26), and T-05 never ran.
   **Recommendation:** W1–2 = **exactly 1 live WebView**. Standby comes in W5–7 with the tab work. Fewer moving parts means fewer bugs during the first device checks.
3. **Back / navigation model.** Lesson L5 (`W0_TECHNICAL_FINAL_REPORT.md`) says the Room nav-history is the source of truth for Back. **ENG-JUDGMENT (UNVERIFIED), I disagree for the live session:**
   - In the `356c527` log, WebView history had `m.youtube.com/#searching`, and the **app** stack was the stale one (`m.youtube.com/`).
   - F2 came from the app's own design: Home loaded every URL into the same tab.
   - So the safer rule is: while the app is running, **WebView's own back/forward list is the truth**, and the app mirrors it (`doUpdateVisitedHistory` / `copyBackForwardList`). The app's copy (memory now, Room later) is used **only to restore** after a renderer crash or process death.

   **Recommendation:** TECH_SPEC v1.3 gets a small "navigation and Back model" table. It must cover: Back on a page, Back at the first page, Home → open a new site (new tab or same tab, and what happens to history), and restore after a renderer crash. W1.3's "Back works as expected" then has a testable meaning.
4. **Security defaults in W1.2, not later** (TECH_SPEC §5):
   - file and content access off;
   - `onReceivedSslError` → `cancel()`;
   - mixed content `NEVER_ALLOW`;
   - confirm before `intent://` / `market://`;
   - strict URL validation, with no `file://` from the address bar (`LEAD_TRIAGE_e1467ad.md` row 6).

   Add a unit test for the settings table.

Owner: Tech agent (v1.3), Lead (W1.2 brief). When: Step 0.4 / W1.2.

### R-5 (High): expert-review timing and independence

The plan recommends (b) a fresh AI agent now, and (a) a human before W5 (`W1_START_PLAN.md` line 87).

The decisions that are hardest to undo (module layout, `BrowserEngine` contract, WebView ownership, state model, Back model) are fixed in **W1.1–W1.2**. By W5 a lot of code depends on them. Also, an AI review of an AI-written spec does not give the founder the independent answer he asked for in N3 ("jugaad").

**Recommendation:** a human Android TV / WebView reviewer, **½–1 day**, scoped to two things:
1. TECH_SPEC v1.3 §Architecture plus the navigation/Back table;
2. the **W1.1 skeleton PR** (real code, not only documents).

If the budget does not allow that now, at the latest **after W1.2**, not W5. The budget is the founder's decision.

Small fix: the plan diagram (line 16) shows 0.5 running in parallel from 0.2. The review needs TECH_SPEC v1.3, so it can only start **after 0.4**.

### R-6 (High): builder budgets are below what W0 showed

W1.1 = "≈3 h / 3 CI runs" (line 59). That covers about 8 modules, Hilt, CI with an emulator boot, and a fake engine. In W0, harness CI needed many runs and emulator/adb flakes cost hours (L7; M2.x history, PRs #12–#42). With budgets this low the S1 "stuck" trigger (`BACKUP_AGENT_PROTOCOL.md` §2) fires on normal work, and Backup takeovers start for no real reason.

**Recommendation:**
- W1.1 ≈ **1 working day / 6–8 CI runs**; W1.2 and W1.3 similar.
- **Start with 5 modules:** `:app`, `:core:engine` (pure Kotlin + `FakeEngine`), `:engine:webview`, `:core:ui`, `:feature:browser`. Add `:core:data`, `:feature:home` and `:feature:settings` when a milestone needs them. The boundary that matters is the `android.webkit` import rule, and it already works with this set.

### R-7 (Medium): W1.1 should also include

| Item | Why | Ref |
|---|---|---|
| A **release-like build type** (R8 on, non-debuggable, CI key) plus 5× cold start on the Haier | Cold start was only ever measured on debug: median ~6.9–7.0 s. The bench APK was never run. NFR-03 target is <2 s | M2 `d9f9ae6` and `254b46d` Lead analyses, T-18 rows |
| A **fixed debug keystore** as a CI secret | In W0 every new build needed an uninstall, which also wiped logs and settings | M1.1 Lead analysis I-5; `P1_DIAGNOSTIC_LEAD_REVIEW.md` F8 |
| `gms` / `nogms` flavors from day 1 | Cheap now, expensive later | TECH_SPEC D-08 |
| CI check of the manifest permission allow-list | One script; prevents silent permission drift | NFR-10 |
| Pseudolocale check | FR-53 acceptance | FR-53 |

### R-8 (Medium): test strategy for W1

The harness relied on 20+ bash/adb scripts, several of which counted D-pad presses blindly. That was a main source of flakes (`4789093/FOUNDER_REPORT.md` N3; M2 `d9f9ae6` analysis, "test-driver issue").

**Recommendation:**
- W1 emulator tests are **Kotlin instrumented tests** (Compose UI test / UiAutomator) with **debug-only** hooks. No new shell scripts that count key presses.
- Keep the per-PR emulator suite small and deterministic, and classify infra failures as BLOCKED, not FAIL (L7).
- Add CI emulator images for **API 26** (minSdk) and **API 36** (Back behaviour, D5). The Haier is API 34 only.

### R-9 (Medium): W2 gate evidence

1. **P5 cannot be proven from the app's own log.** The log only sees what the app routes through it. It cannot show that no other app code made a call, and WebView itself makes calls (NFR-11 excludes those, but they must be separated).
   **Recommendation:** run P5 on the CI emulator behind a capturing proxy. On the Haier, check only the first launch in airplane mode: Home and icons appear with no error.
2. **Founder evidence without adb.** Most W0 founder reports came with "no logs attached".
   **Recommendation:** the debug build shows an **on-screen diagnostics panel**, for example `Build abc1234 · Renderer crashes recovered: 1 · App restarts: 0 · WebView 158`. A phone photo of that panel is the gate evidence. The JSONL export stays for deeper analysis.

### R-10 (Medium): a TV UI baseline before W1.3

The founder's main complaint about W0 was the "jugaad" feel (N3, L9). If W1.3 starts without a visual baseline, the builder improvises again.

**Recommendation:** a 1–2 page **TV UI baseline** in Step 0 or early W1.1, plus one mock the founder approves. It should cover focus ring, type sizes for 10-foot viewing, overscan safe area, colours, loading state, and error states (no network, SSL error, HTTP error, page not found). The harness had no main-frame error handling until M2.6 (N2). Also define "interaction" for FR-08's "≤3 interactions" (C-41).

### R-11 (Medium): Google sign-in message must be tested with the UA that will ship

FR-56 is in W1.3. FR-33 (desktop UA default) is in W2 / W6. With the default WebView UA, Google already returns `disallowed_useragent`, so the guard looks fine. With a desktop UA the guard is the **only** control (C-26).

**Recommendation:** the W1.3 brief detects sign-in on main-frame navigations **and** redirects (not only `shouldOverrideUrlLoading`). FR-56 acceptance is re-run whenever the default UA changes.

### R-12 (Low): useful parallel work that needs no founder time

`D1_DEFERRAL_RECORD.md` says a research agent can do the TV Bro v3.1 / mrowser teardown (A-30) from public sources at any time. Running it during Step 0 shows which features are actually different, so v1.3 can order the W3+ work around them. It does not reopen D-1 and it does not block W1.

## 3. Revised plan (summary)

**Step 0 (documents only):**
1. Merge PR #43.
2. QA fills `validation-results.md` (statuses unchanged, no upgrades).
3. Lead writes the v1.3 change list with a "decide by" column (R-1).
4. Founder answers the 7-item decision form D1–D7 (R-2).
5. Product agent: PRD v1.3. Tech agent: TECH_SPEC v1.3 with architecture, the navigation/Back table (R-4) and the TV UI baseline (R-10). The Lead checks that FR IDs, counts and phases match between the two files.
6. Human architecture review, ½–1 day (R-5). Optional: A-30 teardown (R-12).
7. Founder approves v1.3 (D-4). AGENTS.md §4/§5 updated (R-3).

**Step 1 (W1–2):**
- **W1.1:** 5 modules, flavors, Hilt, CI (build, unit, lint, import rule, permission check, pseudolocale), release-like build plus a cold-start number, fixed debug keystore, README.
- **W1.2:** 1 live WebView, in-memory tab model, process-level lifecycle owner, renderer recovery with crash-loop guard, security defaults, WebView-missing guard, YouTube relaunch test.
- **W1.3:** shell UI following the UI baseline (HUD, URL/search, Home, loading and error states), Back per the v1.3 table, FR-48 geolocation message, FR-56 message.
- **W2 gate:** remote-only checklist (5–10 lines) plus a photo of the diagnostics panel. P4 on the Haier via `chrome://crash` typed in the URL bar. P5 on the CI emulator with a proxy, plus an airplane-mode first launch on the Haier.

## 4. Checklist for the Lead

| # | Action | Finding |
|---|---|---|
| 1 | Add D-1 DEFERRED, A-01/A-12 notes and the open C-items with a "decide by" column to the change list | R-1 |
| 2 | Send the founder the D1–D7 decision form with recommendations | R-2 |
| 3 | Plan the AGENTS.md / README update for D-4 | R-3 |
| 4 | Brief the tech agent: in-memory tab model in W1–2, 1 live WebView, navigation/Back table, security defaults | R-4 |
| 5 | Put the expert-review timing/scope question to the founder; fix the 0.5 dependency in the diagram | R-5 |
| 6 | Raise the W1.x budgets; start with 5 modules | R-6 |
| 7 | Add the release-like build, keystore, flavors and checks to the W1.1 brief | R-7 |
| 8 | W1 test rule: Kotlin instrumented tests, API 26 + 36 emulators | R-8 |
| 9 | W2 gate: P5 via CI proxy; on-screen diagnostics panel | R-9 |
| 10 | TV UI baseline before W1.3 | R-10 |
| 11 | FR-56 detection scope and UA coupling in the W1.3 brief | R-11 |
| 12 | Optional A-30 teardown in parallel | R-12 |

The Lead may accept, change or reject each finding. Disagreements (for example on R-4 point 3) should be recorded with a reason, so the founder can decide.

## 5. Task completion report (AGENTS.md §9)

| Item | Detail |
|---|---|
| Assigned task | Independent expert review of the W1 start plan, written as a file the Lead can check (founder request, 2026-12-04) |
| Work completed | Read the repo documents, audits, reviews, device reports, harness config and PR #43. Wrote findings R-1…R-12, a revised plan and a Lead checklist |
| Files created or modified | Created `reports/expert-review/W1_PLAN_REVIEW.md`. No other file changed |
| Evidence and references | Repo file and line references throughout. Items without a file reference are labelled ENG-JUDGMENT (UNVERIFIED) |
| Tests performed | None. Static review only |
| Test status | NOT TESTED (no build, emulator or device work) |
| Unresolved issues | Founder decisions D1–D7; expert-review budget; Lead disposition of R-1…R-12 |
| Dependencies | PR #43 merge; founder answers to D1–D7 |
| Recommended next action | Lead reviews this file, records ACCEPT / CHANGE / REJECT for each finding, and updates `W1_START_PLAN.md` before Step 0.3/0.4 start |
