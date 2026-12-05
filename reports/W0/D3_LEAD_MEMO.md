# D-3 (Policy / Platform): Lead Memo

| Field | Value |
|---|---|
| Input | PR #40, `docs/research/policy-D3.md` @ `7b86722` (research agent) |
| Brief | `reports/W0/D3_POLICY_BRIEF.md` |
| Lead verdict on the research | **ACCEPT.** Complete against the brief. 6/6 A-items answered with official quotes, carried conflicts re-verified, word list, change list C-1…C-12, 4 founder decisions |
| D-3 gate status | **GO with changes** (founder accepted all four Lead recommendations, 2026-12-03). C-1…C-12 and the §2 findings go into v1.3 (D-4) |

## 1. How the research was checked

- I re-fetched 5 key quotes on the official pages myself (2026-12-03). All 5 match verbatim:

| Source | Quote checked | Result |
|---|---|---|
| Google OAuth 2.0 Policies, "Use secure browsers" | "must not direct a Google OAuth 2.0 authorization request to an embedded user-agent under the developer's control" | Match |
| Play Policy, Intellectual Property | "Streaming apps that allow users to download a local copy of copyrighted content without authorization." | Match |
| Android TV, Multitasking on TV | "…in particular any playback of media content, are not allowed in picture-in-picture mode on TV." | Match |
| Amazon, Device Filtering (moved to `/docs/app-submission/…`) | "Amazon restricts the publication of third-party browser apps on Fire tablets and Fire TV devices…" | Match |
| Play Console, Get started | "Step 6: Meet testing requirements and device verification requirements (Personal accounts only)"; "US$25 one-time" | Match |

- Status words are used correctly. "PASS (desk)" is defined as "an official page answers it", not as an approval. Gaps are left honest: organization exemption and the UIDT declaration are UNVERIFIED, and the review SLA is UNKNOWN.
- Scope: one new file. No edits to PRD/TECH_SPEC, `docs/validation/*` or `reports/*`. Nobody was contacted.

## 2. Findings (non-blocking, fix when applying C-4 / C-7 in v1.3)

1. **API range in C-4 / C-7.** The fallback is described as "API 31–33". Our minSdk is **26** (NFR-07), so the `dataSync`/WorkManager fallback covers **API 26–33**. The declaration need is unchanged, because it depends on targetSdk, not on the device.
2. **TV-NP contradiction.** The table says video "must be paused", but the change note says pausing is "recommended". Treating it as **must** is the correct, conservative reading. Keep it.
3. **FR-16 is already P1 (v1.1)** in PRD §6. So decision F-D4 is mostly answered by the existing scope: no `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest.

## 3. What D-3 changes (to be applied in v1.3, not now)

| Change | Effect |
|---|---|
| C-1 | FR-16: **no PiP for video on TV**; background is audio only; video pauses on leave |
| C-2 / C-8 | FR-56: honest "Google sign-in can't open here" message; no UA trick, no "open in another browser" |
| C-3 / C-4 | FR-25 sniffer is **play-only**, never download. FR-31 downloads **files only**, refusing `.m3u8`/`.mpd`/`blob:` streams |
| C-5 | No preset "TV sites", piracy or brand bookmarks (also answers the Reddit request) |
| C-6 / §2 | Store-copy banned-word list becomes a release gate |
| C-7 | Permissions table updated (incl. `RUN_USER_INITIATED_JOBS`) |
| C-9 | P10 FGS video script rewritten (no PiP step) |
| C-10 | Fire TV wording: "Vega not supported" |
| C-11 | Schedule buffer: personal account = 14-day closed test + ~7 days access review + ≥1 week review buffer |
| C-12 | Updated source links |

## 4. Founder decisions (Lead recommendation; the founder decides)

| # | Decision | Lead recommendation | Why |
|---|---|---|---|
| **F-D1** (A-27) | Play account: personal or organization | **Personal**, unless a registered company already exists | Organization needs a legal entity, a D-U-N-S number (up to 30 days) and a public business phone/address. The personal account's 12-tester × 14-day closed test only happens near release, and it doubles as the deferred D-1 demand signal |
| **F-D2** (A-20) | Amazon / Fire TV channel for v1 | **(b) Sideload-only on Fire OS, no Amazon store case in v1** | Amazon restricts browsers, and the PRD wedge is Google TV + AOSP. New Fire TVs run Vega, which can't run APKs. Revisit after v1 |
| **F-D3** (A-21) | Downloader in the Play build | **Keep FR-31 with the C-4 rules** (files only, refuse streams) | Matches the policy text. Downloads are a user pain point (PRD §2). Removing them costs a feature for no proven gain |
| **F-D4** | FR-16 background audio in v1 | **Not in v1** (it is already P1/v1.1). No `mediaPlayback` FGS in the v1 manifest | Removes one FGS declaration and one demo video from the release path |

## 5. After the decisions

1. The founder answers F-D1…F-D4. A reply such as "all recommendations are fine" (translated from Roman Urdu) is enough.
2. The Lead records them here, and D-3 = **GO with changes**.
3. QA records D-3 in `docs/validation/validation-results.md` (QA-owned).
4. C-1…C-12, plus the findings in §2, go into the v1.3 change list (D-4).

## 6. Founder decisions (recorded)

On 2026-12-03 the founder replied "all your recommendations are fine" (translated from Roman Urdu; all recommendations accepted):

| # | Decision |
|---|---|
| F-D1 (A-27) | **Personal** Play developer account. The 12-tester × 14-day closed test runs near release and also serves as the deferred D-1 demand signal |
| F-D2 (A-20) | **Fire OS sideload-only** in v1. No Amazon Appstore case in v1; Vega not supported |
| F-D3 (A-21) | **Keep FR-31 with the C-4 rules:** files only, refuse stream/manifest downloads |
| F-D4 | **FR-16 not in v1** (stays P1/v1.1). No `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest |

**D-3 = GO with changes.** Next: QA records D-3 in `docs/validation/validation-results.md`. The Lead carries C-1…C-12 and the §2 findings into the v1.3 change list.
