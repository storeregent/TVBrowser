# D-1 (Demand + Differentiation): Deferral Record

| Field | Value |
|---|---|
| Decision | **D-1 DEFERRED** by the founder (2026-12-03). This is **not** a GO and not a PASS |
| Decided by | Founder (final authority on W0/W1 gates) |
| Recorded by | Lead orchestrator |
| Basis | `docs/validation/W0_Validation_Plan_v1.2.md` §3 (D-1 rule), `reports/W0/W0_NEXT_STEPS.md` §B |
| Reason given | Founder time. D-1 needs a landing page, a 14-day waitlist clock and 5–8 interviews. The founder cannot spend that time now |

## What D-1 required

D-1 asks whether people want this product and whether it beats TV Bro. The pass rule had three parts:
- **≥50** waitlist sign-ups in 14 days;
- **≥5 of 8** interviewees with switching intent, plus 3 repeated pains;
- **≥3 verified differentiators** vs TV Bro (assumption A-30).

## Status of each part at deferral

| Part | Status | Evidence |
|---|---|---|
| Waitlist ≥50 / 14 days | **NOT TESTED** | No landing page (F-09 not decided) |
| Interviews ≥5/8 switching intent | **NOT TESTED** | No interviews (F-04/F-07 not decided) |
| ≥3 differentiators vs TV Bro (A-30) | **NOT TESTED** | No teardown. TV Bro v3 already has a phone companion, DoH, profiles and a player (PRD §5) |
| Qualitative signal | Available, **small** | One founder Reddit post (r/AndroidTVApps, Dec 2026): 7 comments, 1–3 upvotes each. Summary below |

### Reddit signal (qualitative only, not a D-1 metric)

| Ask | Count | Already in v1.2? |
|---|---|---|
| D-pad jumps to the next clickable element; holding the key speeds up | 1 | FR-03 (P0) |
| Phone as an air mouse over Wi-Fi ("biggest frustration is controlling a browser on TV") | 1 | FR-39 (P1, parity with TV Bro) |
| Upload files from the TV to a website (asked as "dual pane / drag-drop") | 1 (3 upvotes) | FR-47 (P1). Dual pane: no |
| Free | 1 | v1 free |
| uBlock Origin Lite, external player, frame-rate matching toggle, DuckDuckGo default | 1 | FR-17/18 (hosts only, weaker than uBO), FR-26 (P0), **not planned** (frame-rate matching), FR-08 |
| Preset "TV sites" bookmarks | 1 | FR-38. Policy risk (A-21) if presets point at piracy sites |
| URL shortener | 1 | Unclear (possibly typing pain, FR-41) |

Candidate differentiators for later checking: frame-rate matching in the native player (FR-23) and file upload (FR-47). Both are **UNVERIFIED** until tested on a TV.

Competitors seen in public threads, missing from the v1.2 comparison: **mrowser** (OSS, HLS to ExoPlayer, A/V sync), **BrowseHere**, Hibrowser/"Browser", Zeus, Bruuxer.

## Accepted risk (founder)

- The audit rated the market **RED** (`reports/project-audit/MARKET_POLICY_AUDIT.md`). W1 will start **without** demand evidence. If demand is weak, W1–W16 effort is at risk.
- "Better than TV Bro" is **unproven**, so marketing must not claim differentiators until A-30 is checked.
- PRD/TECH_SPEC v1.3 must carry this line at the top: *"Demand (D-1) DEFERRED, not validated."*

## Re-entry (when D-1 must be reopened)

D-1 must be reopened **before whichever comes first**:
1. any paid spend (devices beyond F-05, ads, paid services);
2. the Play closed test (12 testers × 14 days, A-27). That test is also a free demand signal;
3. the public store listing (W17).

**Cheap work that can continue without founder time:**
- Leave the Reddit post up and reply when convenient.
- A research agent can do the TV Bro v3 / mrowser / BrowseHere teardown (A-30) from public sources at any time. The founder does not have to do it.

## What this record does not change

- The D-1 rule in `W0_Validation_Plan_v1.2.md`.
- `docs/validation/validation-results.md` (QA-owned). The QA agent records "D-1: DEFERRED (founder decision, see this file)" during A4.
