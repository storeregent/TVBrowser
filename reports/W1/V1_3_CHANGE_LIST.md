# v1.3 Change List (input for PRD v1.3 and TECH_SPEC v1.3)

| Field | Value |
|---|---|
| Author | Lead orchestrator, 2026-12-04 |
| Status | **Final input for Step 0.3 / 0.4.** The founder approves the resulting v1.3 documents (D-4), not this list |
| Rule | `PRD_v1.3.md` and `TECH_SPEC_v1.3.md` are **new files**. v1.2 is not edited. After D-4 approval, v1.3 is the binding spec and v1.2 is history (F-02) |
| Sources | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md`, `reports/W0/D3_LEAD_MEMO.md`, `docs/research/policy-D3.md`, `reports/W0/D1_DEFERRAL_RECORD.md`, `reports/expert-review/W1_PLAN_REVIEW.md` (PR #44) + Lead disposition (PR #44 comment 7417281544), `reports/project-audit/PROJECT_AUDIT.md` §4, `reports/project-audit/FOUNDER_DECISIONS.md` |
| ID prefixes | **S** = status line · **FD** = founder decision · **P** = D-3 policy (P-C1 = D-3 change C-1) · **W** = W0 result / lesson · **X** = expert review · **AU** = audit conflict (AU-C06 = PROJECT_AUDIT C-06) |
| "Decide by" | **NOW** = written as decided in v1.3. A phase (W3, W5 …) = v1.3 records the open question and its deadline. It does not have to be solved now |

## A. Status lines (top of both v1.3 documents)

| ID | Text to add | Source |
|---|---|---|
| S-1 | "**Demand (D-1) DEFERRED, not validated.** Re-entry triggers: `reports/W0/D1_DEFERRAL_RECORD.md`." | D-1 record |
| S-2 | "W0 closed by founder decision 2026-12-04. D-2 closed with accepted risks: A-01, A-05, A-12, A-13 and A-23 are UNVERIFIED; A-02, A-18 NOT TESTED; A-03 deferred (v1.1)." | W0 final report §1–2 |
| S-3 | "D-3 policy: GO with changes (F-D1…F-D4)." | D-3 memo §6 |
| S-4 | Status words follow AGENTS.md (PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED). No emoji status codes (AU-C21) | AGENTS.md §6 |
| S-5 | Every `W0/...` path is replaced by the real path (`docs/validation/…`, `reports/W0/…`, evidence root `reports/W0/logs/`) (AU-C20) | Audit |

## B. Founder decisions to write in as DECIDED

| ID | Decision | Where in v1.3 | Date |
|---|---|---|---|
| FD-1 (F-D1) | Personal Play developer account. The 12-tester × 14-day closed test near release doubles as the deferred D-1 signal | PRD channels, roadmap | 2026-12-03 |
| FD-2 (F-D2) | Fire OS **sideload-only** in v1. No Amazon Appstore case, Vega not supported (also AU-C09) | PRD §5.2 channels, TECH_SPEC D-08 | 2026-12-03 |
| FD-3 (F-D3) | Keep FR-31 with the P-C4 rules (files only, refuse `.m3u8` / `.mpd` / `blob:`) | FR-31 | 2026-12-03 |
| FD-4 (F-D4) | FR-16 not in v1 (P1 / v1.1). No `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest (also AU-C18: split §4 into v1 / v1.1) | FR-16, §4 permissions | 2026-12-03 |
| FD-5 (F-18, F-22) | **minSdk 26, targetSdk 36, compileSdk 37** (compileSdk ≠ targetSdk is allowed; 36 held back Compose BOM 1.12+ and activity 1.13 in the harness) | NFR-07, §3 stack | 2026-12-04 |
| FD-6 (F-20) | **Safe Browsing ON by default in `gms`**, disclosed in the privacy notice and Settings. In `nogms` it is OFF and shown as "not available on this device type". **`MetricsOptOut=true` in both flavors**. Mechanism: per-WebView setting from one owner (no manifest-only flag) | D-13, NFR-11, §5, PRD §11 #13 | 2026-12-04 |
| FD-7 (F-25) | **Android 16 Back: migrate** to the predictive-back-compatible AndroidX APIs (`OnBackPressedDispatcher`). No temporary opt-out. CI tests Back on API 36 | FR-05, FR-06, NFR-07 (AU-C10) | 2026-12-04 |
| FD-8 (F-30) | **FR-56 covers every `accounts.google.com` sign-in**, including YouTube and Gmail, not only third-party OAuth (AU-C26) | FR-56 | 2026-12-04 |
| FD-9 (F-13) | Brand name / `applicationId`: **placeholder in W1** (`dev.tvbrowse.browser`). The final name and ID are decided **before the first Play upload (≤W15)** | NFR / release plan | 2026-12-04 |
| FD-10 (F-31) | **Play App Signing.** The founder creates the upload key and keeps 2 backups before the first upload. Debug builds use a committed, non-secret debug keystore | §5 security, release plan | 2026-12-04 |
| FD-11 (F-10) | **Closed source, private repo, no F-Droid** in v1 (AU-C13). Revisit before the repo is made public | PRD §5.2, TECH_SPEC §5 | 2026-12-04 |
| FD-12 | **Human expert review, ½–1 day, after W1.1 and before W1.2 merges**, covering TECH_SPEC v1.3 §Architecture plus the W1.1 skeleton PR. The founder picks the reviewer and cost | W1 plan | 2026-12-04 |

## C. D-3 policy changes (from `docs/research/policy-D3.md` §4, exact text there)

| ID | Change | Target |
|---|---|---|
| P-C1 | No media PiP on TV. Background is audio only (v1.1), and video pauses when the user leaves the app (TV-NP, treated as **must**) | FR-16 (also AU-C08) |
| P-C2 | FR-56 message from the draft. No "open in another browser" button, no UA change, focusable OK | FR-56 |
| P-C3 | FR-25 sniffer is play-only, never "save/download" for a detected stream | FR-25 (v1.1) |
| P-C4 | FR-31: download only for page-initiated files (`setDownloadListener` / `Content-Disposition: attachment`). Refuse stream manifests. **Fallback range API 26–33** (memo finding 1, not 31–33). UIDT (API 34+) needs `RUN_USER_INITIATED_JOBS` in the allow-list (also AU-C05) | FR-31, §4 |
| P-C5 | Default speed dial is neutral: no piracy, IPTV, "TV sites" or brand presets, and no bundled third-party favicons | FR-37 |
| P-C6 | Store-copy banned-word list (`policy-D3.md` §2) becomes a release gate | FR-55 |
| P-C7 | Permissions table: FGS media playback = v1.1 background audio only; FGS dataSync / UIDT rows as in P-C4 | §4 |
| P-C8 | Security note: the verbatim OAuth "secure browsers" sentence. Device flow is for our own client only | §5 |
| P-C9 | P10 FGS demo video script rewritten (no PiP step). QA-owned file `protocols.md` | QA |
| P-C10 | Persona / Fire TV wording ("Fire OS: sideload; Vega not supported") | PRD persona A, channels |
| P-C11 | Schedule buffer: 14-day closed test + ≈7 days production-access review + ≥1 week review buffer (no SLA) | PRD §8 roadmap |
| P-C12 | Updated source links (S3 → `answer/18265346`, Amazon device-filtering URL) | Sources |

## D. W0 results and lessons

| ID | Change | Target |
|---|---|---|
| W-1 | **Ad-block KPI source (F-H7):** d3ward is dead. KPI = Turtlecute (`adblock.turtlecute.org`) score of the **app build vs the plain-WebView control** on the same network/DNS, 3 runs each. Control baseline measured in W0 = median 11 % (9–16). **No "95%" claim anywhere.** The ≥70 % target and the empty-200 validity question are decided by W8 | FR-21, PRD KPIs (A-05, A-26) |
| W-2 | A-01 UNVERIFIED. FR-14 stays defensive (`configChanges` lock D-09 + FR-13/FR-43). A logged physical P1 on the real app is run before the closed test | FR-14, D-09, release checklist |
| W-3 | A-12 UNVERIFIED (Haier WebView auto-updates). Keep the minimum-version and missing-WebView guards (NFR-12). Low-RAM box test by W5 (F-05) | NFR-12, device matrix |
| W-4 | **Process-level WebView lifecycle owner** (timers are global; L1 / R1). FR-12 is rewritten: no per-WebView `pauseTimers` (AU-C15, first half) | FR-12, §3 |
| W-5 | **Browser-owned fullscreen media keys** (focus on Chromium's `FullScreenView`, OK = play/pause, Left/Right = seek, fallback when the page does not react) (L2). Lead proposal: implement in **W3–4 Input** with the input work | FR-14 / new FR-14b, roadmap |
| W-6 | Browser-drawn focus ring / cursor fallback when a site hides D-pad focus (N6) | FR-03 / Input W3–4 |
| W-7 | Loading state and **requested URL shown immediately** (N1, N4) | FR-07, FR-08 |
| W-8 | **Navigation/Back model (corrected L5, X-4):** during the live session, WebView's own back/forward list is the truth and the app mirrors it (`doUpdateVisitedHistory` / `copyBackForwardList`). The app copy (memory in W1–2, Room in W5–7) is **only for restore** after a renderer crash or process death (AU-C12) | FR-06, FR-13 |
| W-9 | Acceptance criteria must describe what the **user sees**, not internal plumbing (L6) | All FR acceptance |
| W-10 | Cold start was only measured on debug (median ≈6.9 s on the Haier). NFR-03 <2 s is measured on the release-like build from W1.1 | NFR-03 (AU-C33) |

## E. Architecture and W1 scope (expert review, Lead disposition)

| ID | Change | Target |
|---|---|---|
| X-1 | Modules at start (5): `:app`, `:core:engine` (pure Kotlin `BrowserEngine` + `FakeEngine`), `:engine:webview` (only module that imports `android.webkit`), `:core:ui`, `:feature:browser`. `:core:data`, `:feature:home` and `:feature:settings` are added when a milestone needs them | §3 |
| X-2 | **W1–2 = exactly 1 live WebView and an in-memory tab model** (current URL + nav list). Room / `TabState` / standby arrive in W5–7. FR-43 W1–2 acceptance = "the tab reloads its last URL after a renderer crash and the app stays alive" (AU-C14) | FR-11, FR-43, roadmap |
| X-3 | Security defaults in W1.2: file/content access off, `onReceivedSslError` → `cancel()`, mixed content `NEVER_ALLOW`, confirm before `intent://` / `market://`, strict URL validation, no `file://` from the address bar. A unit test covers the settings table | §5, FR-01 |
| X-4 | Navigation/Back table (see W-8) with 4 cases: Back on a page, Back at the first page, Home → open a new site, restore after a renderer crash | FR-06 |
| X-5 | W1.1 also has: release-like build type (R8, non-debuggable), `gms` / `nogms` flavors, permission allow-list CI check (NFR-10), pseudolocale check (FR-53), real root README | NFR-03, NFR-10, FR-53, D-08 |
| X-6 | Test strategy: Kotlin instrumented tests (Compose UI test / UiAutomator) with debug-only hooks. No new key-counting shell scripts. API 36 emulator on every PR, API 26 per milestone. Infra loss = BLOCKED, not FAIL | §Testing (new) |
| X-7 | Debug-build **on-screen diagnostics panel** (build SHA, WebView version, renderer crashes recovered, app restarts). A photo of it is founder gate evidence. Plus JSONL export | Debug tooling (new) |
| X-8 | P5 (zero app network calls) is proven on the CI emulator behind a capturing proxy. On the Haier: airplane-mode first launch only. NFR-11 separates app calls from WebView/OS calls (incl. Safe Browsing, FD-6) | NFR-11, P5 |
| X-9 | **TV UI baseline** (separate doc + one approved mock) before W1.3: focus ring, 10-foot type sizes, overscan safe area, colours, loading and error states (no network, SSL, HTTP error, not found). Defines "interaction" for FR-08 (AU-C41) | New `docs/product/TV_UI_BASELINE.md` |
| X-10 | FR-56 detection on main-frame navigations **and** redirects. Re-run its acceptance whenever the default UA changes (FR-33) | FR-56, FR-33 |

## F. Open items with a deadline (v1.3 records them, no answer needed now)

| ID | Open question | Decide by | Owner |
|---|---|---|---|
| AU-C06 | Single-process WebView (32-bit low-RAM Android 8.1–10): FR-43 "0 app exits" cannot hold there. State the device scope | W5 (with F-05) | Tech + founder |
| AU-C07 | Popups (`onCreateWindow`) need a new WebView; the ceiling is 2. Transient 3rd instance or block | W8 | Tech |
| AU-C15 | Standby meaning (blank prewarm vs MRU live page), F-26, A-16 | W5 | Tech |
| AU-C16 / C-17 / C-38 | One memory metric (host + renderer by PID, PMF) and device qualifier. Align NFR-01 with Play TV-ME (≤280 MB on 1 GB). "0 kills" = "0 app-process exits" | W5 | Tech + QA |
| AU-C25 | JS-bridge rule (own origin only) vs features that need page→app events (focus ring, gesture timing) | W3 | Tech |
| AU-C27 | FR-33 desktop-UA phase (TECH_SPEC W2 + W6 vs roadmap W5–7). Lead proposal: W5–7, with the FR-56 re-test (X-10) | NOW (v1.3 picks one) | Tech |
| AU-C22 / A-30 | TV Bro facts outdated. Fixed from the optional A-30 teardown (research agent, parallel) | W3 | Research |
| AU-C23 | "Play allows ad-block browsers" rests on a 2016 source. Replace with the current official policy text or mark UNVERIFIED | W8 | Research |
| AU-C24 | A-16 (standby latency vs LMK) and A-33 (form-time baseline) have no gate. A-16 → W5, A-33 → W3–4 (FR-41) | NOW (assign phases) | Product |
| AU-C29 | P1 conflates the BrowseHere reproduction with our FR-14 pass. Split P1 and define "video drop" | Before the closed test | QA |
| AU-C30 | Combined FR-19 / FR-45 popunder-redirect test page | W8 | QA |
| AU-C34 / C-35 / C-36 / C-37 / C-42 | Doc hygiene: Tabs row count, FR-55 phase, Safe Browsing reference = D-13, FR-42 "reserved", P10 row | NOW | Product / Tech / QA |
| AU-C31 / C-32 | Reference docs: "non-authoritative" banner, glossary for `E Q…` source tags | NOW (banner), W3 (glossary) | Product |
| AU-C02 / C-03 / C-04 / C-28 | D-1 wedge, thresholds, W0-4, waitlist. **Parked with D-1 (DEFERRED).** Re-opened by the D-1 triggers | D-1 re-entry | Founder |
| AU-C11 | D-2 protocols for A-03/A-12/A-13/A-23. Closed by the W0 closure. Their checks move into W1 milestone acceptance (X-2, X-4, W-3) | Closed | — |
| AU-C01 | "Approved vs open". Solved by F-02: v1.3 is binding after D-4; open items are listed only in this section | NOW | — |

## G. Explicitly unchanged

- D-01 System WebView for v1, D-02 engine abstraction, D-04 no backend/account/telemetry/IAP, D-06 no Pie Menu, D-07 policy limits, D-10 Media3 bundled.
- Roadmap phases W3–W16 stay as in PRD v1.2 §8, except X-2 (data in W5–7), W-5 (media keys in W3–4) and P-C11 (buffer).
