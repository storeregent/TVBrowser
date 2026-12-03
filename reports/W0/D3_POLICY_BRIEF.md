# D-3 (Policy / Platform Gate): Brief for the Research Agent

| Field | Value |
|---|---|
| Owner | **Research agent** (desk research only; no code, no app changes) |
| Reviewer | Lead orchestrator → D-3 memo for the founder |
| Decides | Founder (A-27 account type, A-20 Amazon channel, final D-3 sign-off) |
| Gate rule | `docs/validation/W0_Validation_Plan_v1.2.md` §3: **A-07 / A-20 / A-21 / A-27 / A-28 / A-31 clear; store copy and permissions finalised** |
| Starting point | `reports/project-audit/MARKET_POLICY_AUDIT.md` §5–§7 (rows G1–G18, A1–A8). About two thirds of D-3 is already answered there. **Do not redo it.** Re-check each quote and close only the gaps below |
| Budget | 3 h. Stop and report (AGENTS.md §9) if a question cannot be answered from public official pages |
| Output | One new file: `docs/research/policy-D3.md`, in a docs-only PR. Do not edit PRD/TECH_SPEC v1.2, `docs/validation/*` or other `reports/*` files |

## What D-3 is

D-3 checks that the planned features and store copy will not get the app **rejected by Google Play or Amazon**, and that no rule forces a design change before W1. It is desk research from official policy pages. It needs no TV and no code.

## The 6 questions and what is still open

| ID | Question | Already known (audit) | Still to do | W1 impact |
|---|---|---|---|---|
| **A-07** | Google sign-in inside a WebView | Partially VERIFIED. Google blocks embedded WebViews (`disallowed_useragent`); a UA trick breaks policy (G15) | Re-fetch S16–S18 and quote the exact blocking rule and error. Draft the FR-56 user message ("Google sign-in doesn't work inside TV browsers; use …"). State plainly that no compliant workaround exists, or list one if official docs offer it (e.g. device-code flow is only for the app's own sign-in, not for websites) | FR-56 copy only |
| **A-20** | Can a third-party browser be published on the Amazon Appstore / register as a browser? | VERIFIED: Amazon **restricts** third-party browsers, case by case via Developer Support (A1). Downloader was suspended after registering as a browser (A2) | Re-check the Amazon Device Filtering page is still current. List the exact options: (a) Amazon store via a Developer Support case (F-15); (b) sideload-only on Fire OS, like TV Bro; (c) skip Fire OS in v1. Note Vega OS devices cannot run APKs at all (A3) | Founder channel decision |
| **A-21** | Stream sniffer + downloader + `.m3u8` features and copy: rejection risk on Play/Amazon | **UNVERIFIED** (G16): IP policy page not fetched | **Main gap.** Fetch Play policy [S3] (Intellectual Property; "unauthorised streaming/downloading" examples) and Amazon content policy. Produce: (1) banned/risky words list for store copy, (2) FR-25 (sniffer) and FR-31 (downloader) wording that stays inside policy, (3) features to drop or gate. Include preset bookmarks: no piracy or "TV sites" presets | Store copy, FR-25/31 guardrails |
| **A-27** | Play account: personal (12 testers × 14 days closed test) or organization (exempt?) | Partially VERIFIED: personal accounts after 13 Nov 2023 need ≥12 testers for 14 days (G13). Organization exemption only implied | Find the official line on whether organization accounts are exempt, and what an organization account needs (D-U-N-S number, cost, verification time). Give a side-by-side table so the founder can choose | **Founder decision**, affects release timeline |
| **A-28** | Is there an official Play / TV review-time SLA? | UNKNOWN: none found (G17) | One more search of official Play Console Help. "No official number exists" is a valid answer if the search is logged. Recommend the schedule buffer | Planning buffer only |
| **A-31** | What the Play FGS declaration needs for `mediaPlayback` (+ `dataSync` fallback / UIDT) | Partially VERIFIED: description, user impact and a **demo video** are required (G8) | Re-fetch S3b and S26–S27. List the form fields and the video requirements. Confirm whether user-initiated data transfer (UIDT) jobs need a declaration. Update the P10 video script needs | FR-16/FR-31, W13 prep |

## Already-found conflicts to carry into the D-3 memo (re-verify the quotes)

These are not on the D-3 list, but they are policy facts that change the spec. The research agent re-checks the quotes only:
- **G6:** media playback in **PiP is not allowed on TV**. This conflicts with TECH_SPEC FR-16 "PiP bonus".
- **G7:** **video must pause** when the user leaves the app. Background **audio** only, with Now Playing.
- **G5:** browser menus must be fully **D-pad navigable without a virtual mouse**. The cursor is allowed only for page content.
- **G11:** on 1 GB low-RAM TVs, total memory **≤280 MB**. This links to F-05.
- **G1, G4, G10, G14:** self-update only in `nogms`; JS bridge only for own assets; AAB + 16 KB pages; Data safety must match the privacy policy.

## Rules

- Official sources first: Google Play Console Help / Policy Center, developer.android.com, developers.google.com, developer.amazon.com.
- Secondary sources (AFTVnews, blogs, Reddit) only as labelled `secondary`, never as the sole basis.
- Every claim needs the URL, the access date and a short quote.
- Statuses: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED (plus UNKNOWN for "no official answer exists"). No "100 %", "guaranteed" or "approved".
- Do not open an Amazon Developer Support case or contact anyone. That is the founder's call (F-15).
- End with an AGENTS.md §9 report in the PR body. Do not merge.

## Output format (`docs/research/policy-D3.md`)

1. A table with one row per A-item: answer, status, sources (with quotes), and the impact on PRD/TECH_SPEC.
2. A banned/risky store-copy word list (A-21).
3. A list of spec changes for v1.3 (e.g. drop "PiP bonus", FR-56 text, FR-25/31 guardrails).
4. **Founder decisions needed:**
   - A-27: personal or organization account.
   - A-20: Amazon store attempt, sideload-only, or skip Fire OS for v1.
   - Anything else that blocks.

## After the research agent

| Step | Who | Output |
|---|---|---|
| 1 | Research agent | `docs/research/policy-D3.md` (PR) |
| 2 | Lead | Line-by-line review. D-3 memo: GO / changes needed, plus the v1.3 change list |
| 3 | Founder | A-27 and A-20 decisions, D-3 sign-off |
| 4 | QA agent | Record D-3 in `docs/validation/validation-results.md` (QA-owned) |
