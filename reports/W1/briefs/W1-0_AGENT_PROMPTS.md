# W1 Step 0: Agent Prompts (copy-paste)

**How to use:** open a **fresh agent session from `main`** for each prompt below and paste that section as written. The 4 agents can run at the same time because each one owns different files.

**Common rules (already included in every prompt):**
- Read `AGENTS.md` first. Note that AGENTS.md §4 still says "audit only". This Step 0 work is **documents only** and is authorised by the founder (`reports/W1/W1_START_PLAN.md` v2).
- Edit only the files the prompt names. Never edit `docs/product/PRD_v1.2.md`, `docs/technical/TECH_SPEC_v1.2.md` or `app/`.
- Never invent results, measurements or approvals. Use only the AGENTS.md statuses.
- Open a PR from your task branch. **Do not merge.** End with the AGENTS.md §9 report in the PR description.

---

## §1. QA agent: validation-results + P10

```
Role: QA agent for TVBrowse (repo storeregent/TVBrowser). Fresh session from main. Read AGENTS.md first.
AGENTS.md §4 says "audit only". This task is documents only and is authorised by the founder
(reports/W1/W1_START_PLAN.md v2, step 0.1).

Task: record the closed W0 results. Do not upgrade any status.

Files you own (edit only these):
- docs/validation/validation-results.md
- docs/validation/protocols.md (only the P10 section, plus a status-word mapping note at the top)

Inputs (read-only):
- reports/W0/W0_TECHNICAL_FINAL_REPORT.md
- reports/W0/D1_DEFERRAL_RECORD.md
- reports/W0/D3_LEAD_MEMO.md
- docs/research/policy-D3.md
- reports/W1/V1_3_CHANGE_LIST.md
- reports/W0/logs/** (founder reports and Lead analyses)

Do this:
1. Replace the emoji status codes with the AGENTS.md statuses PASS/FAIL/BLOCKED/NOT TESTED/UNVERIFIED
   (audit item C-21). Put a short mapping note at the top.
2. Section A (assumptions):
   - fill every A-ID that has evidence, with the status, a 1-line result and the evidence path,
     exactly as in the W0 final report §2 and the D-3 memo;
   - A-01, A-05, A-12, A-13, A-23 → UNVERIFIED; A-02, A-18 → NOT TESTED; A-03 → NOT TESTED (v1.1 gate);
     A-26 → BLOCKED (d3ward dead) + the Turtlecute numbers;
   - fill the D-3 rows from the D-3 memo §6 and policy-D3.md;
   - leave rows with no evidence as NOT TESTED.
3. Section B (technical tests): log paths for P1 (founder-manual + Codex diagnostic, NOT P1 evidence),
   P2 (plain-WebView control 16/9/11 %), and cold start (debug median ≈6.9 s, not representative).
   Leave the rest NOT TESTED.
4. Section D: D-1 = DEFERRED (risk accepted), with a link to the deferral record. Do not fill numbers.
5. Section G gates:
   - D-1 DEFERRED (2026-12-03);
   - D-2 CLOSED by founder decision with risks accepted (2026-12-04);
   - D-3 GO with changes (2026-12-03);
   - D-4 open.
6. protocols.md P10: rewrite the FGS demo-video script per policy-D3.md change C-9 (no PiP step;
   FR-31 file download only).

Rules:
- No other file. No PRD/TECH_SPEC edits.
- Never write PASS for founder-manual-only evidence.
- Open a PR "QA: W0 results recorded (docs only)". Do not merge.
- End with the AGENTS.md §9 report.
```

---

## §2. Product agent: PRD v1.3 + TV UI baseline

```
Role: Product agent for TVBrowse (repo storeregent/TVBrowser). Fresh session from main. Read AGENTS.md first.
AGENTS.md §4 says "audit only". This task is documents only and is authorised by the founder
(reports/W1/W1_START_PLAN.md v2, step 0.3).

Task: write two NEW files.
1. docs/product/PRD_v1.3.md: start from a copy of docs/product/PRD_v1.2.md and apply every row of
   reports/W1/V1_3_CHANGE_LIST.md that targets the PRD (sections A, B, C, D, E, F).
2. docs/product/TV_UI_BASELINE.md: 1–2 pages (change-list row X-9):
   - focus ring (size, colour, contrast);
   - 10-foot type scale;
   - overscan safe area;
   - colour palette;
   - loading state;
   - error states (no network, SSL error, HTTP error, page not found);
   - definition of one "interaction" for FR-08's "≤3 interactions";
   - a text description of the Home screen and the browser HUD, detailed enough for one mock image.

Files you own (edit only these): the two new files above.
Do NOT edit PRD_v1.2.md, TECH_SPEC_*, docs/validation/*, reports/*, app/.

Rules for PRD_v1.3.md:
- Top of file: status lines S-1…S-5 from the change list, verbatim in meaning.
  In particular "Demand (D-1) DEFERRED, not validated."
- Founder decisions FD-1…FD-12 are written as DECIDED. Section F items are listed in a
  "Open items with deadline" table. Do not solve them.
- Keep FR IDs. Do not renumber. The only new FR ID allowed is FR-14b (browser-owned fullscreen media keys, W3–4).
  FR-42 is marked "reserved".
- Roadmap (§8):
  - W1–2 = 1 live WebView + in-memory tabs (X-2);
  - Room/standby in W5–7;
  - FR-14b in W3–4;
  - the P-C11 schedule buffer after W16.
  Fix the Tabs row count (audit C-34).
- Remove every "95%" claim. The ad-block KPI follows row W-1 (Turtlecute app vs plain-WebView control).
- Channels: Google TV + AOSP primary; Fire OS sideload-only; Vega not supported; no F-Droid (FD-11).
- Add a CHANGELOG section at the end: one line per change-list row ID applied. If a row was not applied, say why.
- Mark the TECH_SPEC-only rows as "see TECH_SPEC v1.3" instead of copying engineering detail.

Open a PR "Product: PRD v1.3 + TV UI baseline (docs only)". Do not merge.
End with the AGENTS.md §9 report, listing every change-list row ID and whether it was applied.
```

---

## §3. Tech agent: TECH_SPEC v1.3

```
Role: Tech/architecture agent for TVBrowse (repo storeregent/TVBrowser). Fresh session from main.
Read AGENTS.md first. AGENTS.md §4 says "audit only". This task is documents only and is authorised
by the founder (reports/W1/W1_START_PLAN.md v2, step 0.4).

Task: write ONE NEW file, docs/technical/TECH_SPEC_v1.3.md. Start from a copy of
docs/technical/TECH_SPEC_v1.2.md and apply every row of reports/W1/V1_3_CHANGE_LIST.md that
targets the TECH_SPEC.

Read also:
- reports/expert-review/W1_PLAN_REVIEW.md (on main, or PR #44 if it is not merged yet)
- reports/W0/W0_TECHNICAL_FINAL_REPORT.md §3 (lessons L1–L10; L5 is corrected by change-list W-8)
- reports/expert-review/LEAD_TRIAGE_e1467ad.md
- prototype/w0-harness/README.md (reference only, not a code base to copy)

File you own: docs/technical/TECH_SPEC_v1.3.md only. Do NOT edit v1.2 files, the PRD, docs/validation/*,
reports/*, prototype/*, app/.

Must contain:
1. Status lines S-1…S-5. Founder decisions FD-1…FD-12 as DECIDED. In particular:
   - FD-5: minSdk 26 / targetSdk 36 / compileSdk 37;
   - FD-6: Safe Browsing ON in gms with disclosure, OFF in nogms, MetricsOptOut=true;
   - FD-7: predictive-back migration;
   - FD-8: FR-56 covers all accounts.google.com sign-ins;
   - FD-9: placeholder applicationId dev.tvbrowse.browser.
2. §3 Architecture, rewritten:
   - the 5 starting modules (X-1) and when the other 3 are added;
   - the dependency rules (android.webkit only in :engine:webview);
   - single owners: WebViewProcessOwner (process-level timers, renderer recovery for every instance),
     TabManager, InputController;
   - MVI with an immutable UiState, Hilt, coroutines/Flow;
   - one diagram.
3. Navigation/Back model table (W-8 / X-4). WebView's back/forward list is the live truth; the app copy is
   for restore only. Cover the 4 cases: Back on a page, Back at the first page, Home → open a new site,
   restore after a renderer crash.
4. Security defaults table (X-3) with the unit test that enforces it.
5. W1–2 scope: 1 live WebView + in-memory tab model (X-2). FR-43 W1–2 acceptance as in X-2.
6. FR-12 rewritten for process-level timers (W-4). New FR-14b: browser-owned fullscreen media keys
   (W-5, phase W3–4), with user-visible acceptance.
7. §4 permissions split into v1 and v1.1 (FD-4, P-C4, P-C7). RUN_USER_INITIATED_JOBS for UIDT.
   Fallback range API 26–33.
8. NFR updates:
   - NFR-03 measured on the release-like build (W-10);
   - NFR-07 = FD-5;
   - NFR-11 separates app calls from WebView/OS calls, incl. Safe Browsing (X-8);
   - NFR-01 metric marked "decide by W5" (section F).
9. A new "Test strategy" section (X-6, X-7, X-8):
   - Kotlin instrumented tests;
   - API 36 emulator per PR, API 26 per milestone;
   - infra loss = BLOCKED;
   - the debug diagnostics panel;
   - P5 via a CI proxy.
10. Section F items go into an "Open items with deadline" table. Do not solve them,
    except AU-C27: pick the FR-33 phase (Lead proposal W5–7, with the FR-56 re-test X-10).
11. A CHANGELOG section at the end: one line per change-list row ID applied, or why it was not applied.

Rules:
- Keep FR IDs (no renumbering; only FR-14b is new; FR-42 "reserved").
- Every claim about Android/WebView behaviour that is not already in the repo must cite an official
  developer.android.com / chromium.org source, or be labelled UNVERIFIED.
- Acceptance criteria describe what the user sees (W-9).

Open a PR "Tech: TECH_SPEC v1.3 (docs only)". Do not merge.
End with the AGENTS.md §9 report, listing every change-list row ID and whether it was applied.
```

---

## §4. Research agent (optional): A-30 teardown

```
Role: Research agent for TVBrowse (repo storeregent/TVBrowser). Fresh session from main. Read AGENTS.md first.
This is documents only, authorised by the founder (reports/W1/W1_START_PLAN.md v2, step 0.5).
It does NOT reopen D-1 (see reports/W0/D1_DEFERRAL_RECORD.md).

Task: public-source teardown of TV Bro (latest v3.x, GitHub + Play listing) and mrowser (MIT, GitHub).
Write ONE NEW file: docs/research/A30-teardown.md.

Content:
1. A feature matrix: TV Bro vs mrowser vs our PRD v1.2 P0 list. Cover:
   - input/cursor and fullscreen video keys;
   - tabs, ad-block, downloads, media handoff;
   - DoH, companion features, minSdk, engine (WebView/Gecko).
   Every cell has a source (URL + date read) or "unknown".
2. Correct the outdated TV Bro facts listed in reports/project-audit/PROJECT_AUDIT.md §4 C-22
   (minAPI, companion, DoH/PIN version, onRenderProcessGone). Give a source for each.
3. Which of the PRD §5.1 differentiator hypotheses are still different from both apps,
   and which are already done by them.
4. Top user complaints from public Play reviews / GitHub issues (quote + link). Reddit may be blocked;
   if so, say so.

Rules:
- Only public sources. Do not contact anyone. No code copying (TV Bro = study only, F-13).
- Use the AGENTS.md statuses. Use UNVERIFIED where a source is secondary.
- Open a PR "Research: A-30 TV Bro / mrowser teardown (docs only)". Do not merge.
- End with the AGENTS.md §9 report.
```
