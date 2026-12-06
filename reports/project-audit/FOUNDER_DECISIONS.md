# Founder Decisions Log

Maintained by the Lead Orchestrator. Each entry records **what the founder decided, when, and where**. IDs refer to `PROJECT_AUDIT.md` §9. Decisions that are not listed here are still **OPEN**.

| ID | Decision | Date | Recorded from | Notes |
|---|---|---|---|---|
| — | Audit PRs #1–#5 accepted and merged into `main` (`71357ce`) | 2026-11-27 | GitHub merge history | — |
| F-01 | **W0 may start.** The founder will run all physical-device tests himself | 2026-11-27 | Founder chat ("I will perform all tests on my own physical devices" (translated from Roman Urdu)) | Scope of W0 is otherwise unchanged |
| F-03 | **Isolated validation harness authorised** in `prototype/` (full W0 harness scope: P1, P3, P4, P5, P7, P8 + device diagnostics) | 2026-11-27 | Founder chat (option "Full W0 harness") | No code in `app/`. Brief: `prototype/HARNESS_BRIEF.md` |
| F-H1 | Harness built by a **separate Android agent** from a Lead-written brief | 2026-11-27 | Founder chat (option "a") | Matches the orchestrator role |
| F-H2 | Harness UI technology: **Compose for TV + System WebView** | 2026-11-27 | Founder chat | Also exercises the Compose↔WebView focus risk (R-11) |
| F-H3 | APKs built by **GitHub Actions**; debug artifacts only | 2026-11-27 | Founder chat | Partially covers F-28 (CI platform) for the harness only; production CI is still open |
| F-H4 | Founder's test devices: **Google TV / Android TV** | 2026-11-27 | Founder chat | Exact models, RAM and Android version still pending (H-IN-1) |
| F-H4a | First test device: **Haier MatrixTV CE (HRT56EU)**, Android 14 / API 34, 32-bit userspace, 1.4 GB RAM (not low-RAM), WebView 157, **Bluetooth remote** | 2026-11-28 | Founder device reports + founder chat (remote type: "Bluetooth / voice remote") | Multiprocess WebView, so R-02 is not reproducible on this device (F-05 still open). Cannot show the Android 16 Back behaviour |
| — | Harness PRs **#7 (M1)** and **#8 (M1 checklist + M1.1 brief)** merged | 2026-11-28 | GitHub merge history | M1.1 = PR #9 |
| F-H5 | **Benchmark build approved**: a non-debuggable, R8-on, profileable `benchmark` build type (suffix `.bench`, CI debug key) for representative cold-start/T-18 numbers. Amends HARNESS_BRIEF §7 "No release builds" for this build type only | 2026-11-28 | Founder chat (option "Yes, approve", translated from Roman Urdu) | Still no Play upload or publishing. Spec: `prototype/HARNESS_M1_1_FIX_BRIEF.md` H-6 |
| F-H6 | **Backup Android agent approved.** When the Android Engineer is stuck, the founder stops it and a Backup agent completes the task (ownership moves; the two never work at once) | 2026-11-28 | Founder chat ("Keep 1 Backup Agent…" (translated from Roman Urdu)) | Protocol: `prototype/BACKUP_AGENT_PROTOCOL.md`. First use: M2 / PR #12, handoff `prototype/handoffs/M2_HANDOFF.md` |
| — | **First takeover under F-H6:** the Primary was stopped at `142a3d4` (PR #12, merged). The Backup delivered M2.2 as PR #14, in about 1 h and 3 CI runs | 2026-11-29 | Founder chat + GitHub | Lead review: ACCEPT, R4 waived (pre-existing video-fullscreen emulator flake). M2.3 follow-up assigned to the Backup |
| — | **D-1 deferred** (NOT TESTED, risk accepted; re-entry triggers recorded) | 2026-12-03 | Founder chat | `reports/W0/D1_DEFERRAL_RECORD.md` |
| F-D1…F-D4 | **D-3 GO with changes:** personal Play account; Fire OS sideload-only (no Amazon store in v1, no Vega); FR-31 kept with C-4 rules; FR-16 not in v1 | 2026-12-03 | Founder chat ("all your recommendations are fine" (translated from Roman Urdu)) | `reports/W0/D3_LEAD_MEMO.md` §6 |
| — | **W0 closed** (D-2 closed with risks accepted; A-01 UNVERIFIED on founder-manual evidence) and a W1 start plan requested; small issues are resolved later | 2026-12-04 | Founder chat ("Close W0 and make the plan for starting W1" (translated from Roman Urdu)) | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md`, `reports/W1/W1_START_PLAN.md` (awaiting approval) |
| F-18, F-22 | **minSdk 26, targetSdk 36, compileSdk 37** | 2026-12-04 | Founder chat ("all recommendations are fine" (translated from Roman Urdu)) on the Lead's W1 decision table | `reports/W1/V1_3_CHANGE_LIST.md` FD-5 |
| F-20 | **Safe Browsing ON by default in `gms`** (disclosed), OFF in `nogms`; WebView `MetricsOptOut=true` in both | 2026-12-04 | Same | FD-6 |
| F-25 | **Android 16 Back: migrate** to predictive-back-compatible APIs; no opt-out | 2026-12-04 | Same | FD-7 |
| F-30 | **FR-56 covers every `accounts.google.com` sign-in** (incl. YouTube/Gmail) | 2026-12-04 | Same | FD-8 |
| F-13 | App name / `applicationId`: placeholder in W1; final before the first Play upload (≤W15) | 2026-12-04 | Same | FD-9 |
| F-31 | **Play App Signing**; the founder creates the upload key with 2 backups before the first upload | 2026-12-04 | Same | FD-10 |
| F-10 | **Closed source, private repo, no F-Droid** in v1 | 2026-12-04 | Same | FD-11 |
| — | **Human expert review ½–1 day after W1.1** (reviewer and cost chosen by the founder) | 2026-12-04 | Same | FD-12 |
| — | Expert review of the W1 plan accepted with the Lead's dispositions; **W1 Step 0 (documents) authorised**. W1 code waits for D-4 | 2026-12-04 | Same | `reports/W1/W1_START_PLAN.md` v2 |
| — | **English only:** every repo file in English (docs, code, comments, commits, PRs); the repo stays clean and export-ready; one Expert Agent translates the repo, reviews the code deeply and prepares export hygiene | 2026-12-04 | Founder chat | `AGENTS.md` §7 (PR #50), `reports/W1/briefs/EXPERT_AGENT_BRIEF.md` |
| — | **One Expert Agent does Task A → B → C in one session**, one PR per task, a new branch after each merge | 2026-12-04 | Founder chat | PR #51 |
| — | **Product agent replaced** after it stopped; the new agent took over PR #47 as PR #53 and stays the Product agent | 2026-12-04 | Founder chat | PR #53 (supersedes #47, closed) |
| D-4 | **D-4 approved:** PRD v1.3 + TECH_SPEC v1.3 are binding (v1.2 = history), including the scope moves T-1…T-5 and the module layout. W1 Step 1 may start after the mock and the W1.1 brief | 2026-12-05 | Founder chat ("D-4 Approved") | `reports/W1/D4_APPROVAL_SUMMARY.md` |
| — | **Engineering Standards approved** (`docs/technical/ENGINEERING_STANDARDS.md`, PR #55): binding for every W1+ PR. TECH_SPEC proposals **P-1…P-12 approved**, including the build-only tools detekt + ktlint (via detekt `formatting`) and, for the remaining Python/shell tooling only, ruff + shellcheck as CI-only tools (P-8). Coverage gate 80 % line / 70 % branch for `:core:*` | 2026-12-05 | Founder chat ("Approved") | TECH_SPEC amendment by the Tech agent |
| FD-13 | **Faster CI, APK still from GitHub:** every push runs a fast job (build both flavors, unit tests, static analysis, source/manifest checks) with Gradle caching and uploads the APKs as before. The emulator job runs only at milestone acceptance or on Lead request (PR label `run-emulator` or manual run), not on every push. The founder keeps installing the APK downloaded from GitHub. This replaces "API 36 emulator on every PR" in TECH_SPEC §7.2 | 2026-12-05 | Founder chat ("Approved"; "let GitHub do it, as before") | TECH_SPEC amendment; W1.1 brief |
| FD-14 | **Focus style (founder-directed):** the app draws focus without a ring or outline. Focused icons turn `accent` `#FFC83D`; focused text controls, cards and the search field get a brighter surface and a 1.02× lift (180 ms). This is the design-system rule from the external dossier, which the founder commissioned. It **replaces `TV_UI_BASELINE.md` §4** (rounded ring, 3 dp `accent`). The Lead review item U-1 is closed by this decision. **Lead condition (recorded with the decision):** W-6 showed that sites hide D-pad focus. So (a) every milestone that adds focusable UI checks on the Haier, from the sofa (about 3 m), that the focused element is identifiable within 1 s, including over a white web page; (b) link-to-link focus on web content (FR-03, W3–4) gets its own check. If a check fails, the founder decides again with the evidence | 2026-12-06 | Founder chat ("I changed the focus ring myself", translated from Roman Urdu) | TV_UI_BASELINE v1.1 (Product); W1.3 and W3–4 briefs |
| FD-15 | **Default search engine: the user chooses on first launch.** No engine is preselected. The first-run screen offers the engine list (FR-08 engine picker); the choice can be changed in Settings. Until the user chooses, bare words in the address bar open the picker instead of a search | 2026-12-06 | Founder chat (translated from Roman Urdu) | PRD (FR-08, first-run screen D-7); TV_UI_BASELINE v1.1; W1.3 brief |
| FD-16 | **Search suggestions ON by default, disclosed on the first-run screen.** The first-run screen says that typed text is sent to the chosen search engine for suggestions, and offers to turn it off. Suggestions start only after first run, so the first launch still makes no app network call (NFR-11). The privacy copy must name this flow and Safe Browsing (Lead review U-2) | 2026-12-06 | Founder chat (translated from Roman Urdu) | PRD (FR-08, NFR-11, first-run screen); Settings copy; W1.3 brief |

> **Date correction (Lead, 2026-12-05):** the rows above for F-18…F-31, FD-12 and the Step 0 authorisation were first written as 2026-12-05. That date was a Lead error. GitHub timestamps show that PR #45, which recorded these decisions, was created on 2026-12-04 at 16:29 UTC. The decisions were therefore made on 2026-12-04. The same correction was applied in `reports/W1/`, PRD v1.3, TECH_SPEC v1.3 and `validation-results.md`.

## Still open, needed soon

| ID | Decision | Why now |
|---|---|---|
| F-02 | Binding status of PRD/TECH_SPEC | **Resolved by D-4 (2026-12-05):** v1.3 is binding, v1.2 is history |
| F-04 | Named owners beyond the founder (Android developer, recruitment) | W0-1 tasks other than device tests |
| F-05 | Device budget / channel | Google TV only may not cover the single-process WebView case (R-02) |
| F-07 | D-1 thresholds + differentiator rubric | Before interviews and the waitlist |
| F-09 | Landing-page service + privacy notice | Starts the 14-day waitlist clock |
| F-11 | W0-2 scope: add missing D-2 protocols (A-03/A-12/A-13/A-23) | The harness provides tooling, but QA must still write the protocols |
| F-12 | Doc-hygiene PR (paths, `.gitignore`, status mapping) | Evidence root `reports/W0/logs/` |
| F-15 | Amazon Developer Support case | Fire OS channel decision |
