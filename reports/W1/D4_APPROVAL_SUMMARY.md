# D-4 — v1.3 Approval Summary (for the founder)

| Field | Value |
|---|---|
| Author | Lead orchestrator, 2026-12-05 |
| Result | **APPROVED by the founder on 2026-12-05** ("D-4 Approved") |
| Decision asked | **D-4: approve PRD v1.3 + TECH_SPEC v1.3 as the binding spec** (`reports/W1/W1_START_PLAN.md` v2, step 0.7) |
| Documents | `docs/product/PRD_v1.3.md` (PR #53) · `docs/technical/TECH_SPEC_v1.3.md` (PR #49) · `docs/product/TV_UI_BASELINE.md` (PR #53) · `docs/validation/validation-results.md` (PR #46) · `docs/research/A30-teardown.md` (PR #48) |
| Lead review | All five documents were reviewed and accepted by the Lead (PR comments on #46, #48, #49, #53). They agree with each other on the P0 count, the phases and the decisions below |

---

## 1. What v1.3 is, in one paragraph

An Android TV browser that works well with the remote. Four things are central:
- a URL/search-first Home;
- a fast cursor;
- fullscreen video that the remote can control;
- a renderer crash that reloads the page instead of killing the app.

There are two flavors: `gms` (Google Play) and `nogms` (sideload, including Fire OS). There is no telemetry and the permission list is minimal. **36 P0 features are built in W1–W16.** Then come the Play closed test (12 testers × 14 days), Play's production-access review (about 7 days) and at least 1 week of buffer.

## 2. Plan

| Weeks | Phase | P0 features | What the founder sees at the end |
|---|---|---|---|
| W1–2 | Core shell | 8 | App installs, Home opens, a site opens in ≤3 remote interactions, Back works in the 4 cases, `chrome://crash` reloads the page and the app stays alive, the Google sign-in page shows the honest message |
| W3–4 | Input | 8 | Smooth cursor, focus ring, fullscreen video controlled by the remote (FR-14b) |
| W5–7 | Tabs / data | 10 | 10 tabs, history/bookmarks saved, desktop mode, low-RAM box test |
| W8–9 | Ad-block | 5 | Ad-block with a measured Turtlecute score (target ≥70 %) |
| W10–12 | Media | 4 | HLS video and subtitles in both flavors |
| W13–14 | Downloads + store text | 1 | File downloads only (streams refused) and a store-text check against the banned-word list |
| W15–16 | Stores | — | Play TV listing, `nogms` sideload package, Fire OS sideload, accessibility audit |

**W1 is split into three milestones, each with a founder check:**
- **W1.1:** skeleton. Includes a ½–1 day human expert review (FD-12).
- **W1.2:** the WebView engine.
- **W1.3:** the Shell UI.

## 3. Decisions already taken by the founder (recorded, no new decision needed)

| ID | Decision |
|---|---|
| FD-1…FD-4 | Personal Play account · Fire OS sideload only, no Amazon Appstore, no Vega · FR-31 file downloads only · no background media in v1 |
| FD-5 | minSdk 26 · targetSdk 36 · compileSdk 37 |
| FD-6 | Safe Browsing ON in `gms` (disclosed), OFF in `nogms` |
| FD-7 | New Android 16 Back system, no opt-out |
| FD-8 | Honest "Google sign-in not supported" message on every Google sign-in page |
| FD-9 | Placeholder app ID `dev.tvbrowse.browser`; final name before the first Play upload (≤W15) |
| FD-10 | Play App Signing; the founder makes the upload key with 2 backups |
| FD-11 | Closed source, private repo |
| FD-12 | Human expert review after W1.1 |

## 4. What the founder approves with D-4

1. **PRD v1.3 + TECH_SPEC v1.3 become the binding spec.** v1.2 becomes history.
2. **Five small W1 scope moves** proposed by the Tech agent and confirmed by the Lead (TECH_SPEC §9.2):

   | ID | Change | Why |
   |---|---|---|
   | T-1 | URL suggestions from history move from W1–2 to W5–7 | The history database arrives in W5–7 |
   | T-2 | W1–2 Home = search box only; saved tiles and saved site permissions come in W5–7 | Same reason |
   | T-3 | Basic fullscreen enter/exit moves from W10–12 to W3–4 | FR-14b (remote control in fullscreen) needs it |
   | T-4 | "Video pauses when you leave the app" becomes a v1 must | Google's TV quality rules require it |
   | T-5 | `chrome://` test addresses work only in debug builds | Security; it is only needed for the crash test |

3. **The new module layout** (TECH_SPEC §3): 5 modules from W1.1 (`:app`, `:core:engine`, `:engine:webview`, `:core:ui`, `:feature:browser`), plus 3 later ones. There is one owner each for WebView lifecycle, tabs and remote input (D-15). The live WebView history is the source of truth for Back (D-16).

## 5. What D-4 does NOT decide (stays open, with a deadline)

| Item | By | Owner |
|---|---|---|
| **Differentiation focus:** A-30 found that fewer than 3 of our 6 differentiators are clearly different from TV Bro / mrowser on public evidence. Lead proposal: remote-friendly fullscreen video, fewer clicks with a stable UI, measured long-session stability, privacy in writing, LAN phone remote (v1.1) | **W3** | Founder |
| Single-process WebView on old 32-bit low-RAM boxes: a renderer crash there may close the app. Define the supported device range | W5 | Tech + founder |
| One memory metric and the low-RAM box test | W5 | Tech + QA |
| Ad-block target confirmation (≥70 % Turtlecute) | W8 | Tech + founder |
| Other recorded items | See PRD §12 / TECH_SPEC §9 | — |

**Demand validation (D-1) stays DEFERRED.** It must be reopened before any paid spend, before the Play closed test, or before a public store listing, whichever comes first (`reports/W0/D1_DEFERRAL_RECORD.md`).

## 6. What happens after approval

1. **Lead:** update `AGENTS.md` §4/§5 (stage = W1, technical direction = v1.3).
2. **One mock image** (Home + browser HUD) from `TV_UI_BASELINE.md`, for founder approval.
3. **Lead:** W1.1 brief and the Android agent prompt. Then W1 code starts (Step 1).

**Founder answer needed:** "D-4 approved" (or name the part to change).
