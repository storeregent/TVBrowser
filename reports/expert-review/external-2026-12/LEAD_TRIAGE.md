# Lead triage: external product dossier (December 2026)

| Field | Value |
|---|---|
| Source | `TVBrowse-Design-system.html` in this folder: one dossier bundle ("Product Dossier · Rev 01") with six pages (Overview, Code audit, Market, Strategy, Design system, Prototype), reached through its navigation. The founder uploaded four copies of the same bundle; three were deleted on 2026-12-06 with founder approval (§5) |
| Snapshot reviewed by the dossier | `main` @ `2fcc715` (5 Dec 2026). That is **before W1.1 merged** (#59, `cc7ba2f`), so statements such as "0 lines of production code", "README is 1 byte" and "app/ is empty" are out of date |
| Method | All pages rendered and read in full. Code findings re-checked against the harness source where marked. Evidence class: static |
| Design system and prototype | Reviewed separately: `reports/design/ui-mockups-2026-12/LEAD_REVIEW.md` |

**Overall:** a high-quality, honest review. It uses our status words, cites file and line, and separates verified from reported facts. Most code findings repeat the internal review (`reports/expert-review/CODE_REVIEW_2026-12.md`, CR-xx) and agree with it. The new value is in the spec gaps, the market page and the strategy page.

## 1. Code audit findings (A-01…A-13)

All of them are about the frozen W0 harness, which never ships. What matters is that W1 does not repeat them.

| ID | Finding | Lead check | Status in W1 | Owner / when |
|---|---|---|---|---|
| A-01 | The exported launcher forwards extras that run debug hooks (= CR-01) | Agrees with CR-01 | **Closed in W1.1:** the launcher reads no extras, and a CI check proves that `releaseLike` has no debug classes (P-10) | Done |
| A-02 | WebView security settings never configured | Agrees with the internal review | **W1.2:** `SecurityDefaults`, `SecurityDefaultsTest` and the readback test (TECH_SPEC §5.1) | Builder, W1.2 brief |
| A-03 | Address bar accepts `file://` and `data:` | **Verified** (`UrlNormalizer.kt:14`) | **W1.2:** address input allows `http`/`https` only; `chrome://` test URLs only in `debug` (§5.1 row "Address bar") | Builder, W1.2 brief |
| A-04 | Worker-thread read of a UI-thread map (= CR-10) | Agrees | Rule ES-6.1 (fail-first test for every triaged bug) and the single-owner rules apply from W1.2 | Builder, ongoing |
| A-05 | Two god classes (1,233 and 938 lines) | Agrees | Replaced by the §3.4 single owners; W1.1 already has the module split | Done in design; W1.2 must keep classes small |
| A-06 | Process-global mutable `object AppState` | Agrees | W1.1 uses an immutable `UiState` in a ViewModel. The proposed detekt rule against app-state `object`s is noted for the Builder (optional in W1.2) | Builder |
| A-07 | `Thread.sleep(8000)` in main source | **Verified** (`WebViewPool.kt:1114`) | W1.1 source policy bans `Thread.sleep` in main sources | Done |
| A-08 | URLs in logs in all builds; tab state on external storage | **Verified** (`TabPersistence.kt:19`, `SessionLog.kt:41` use `getExternalFilesDir`) | P-7 release-logging rule (TECH_SPEC §5.4). W1.2 adds app-private storage only and the logger | Builder, W1.2 brief |
| A-09 | No instrumented tests; sleep-based shell acceptance | Agrees | W1.1 has Compose UI tests and a polling emulator script. A Macrobenchmark cold-start module is a new dependency: deferred, see §4 | Done / deferred |
| A-10 | No static analysis; cache-busting build stamps | Agrees | **Closed in W1.1** (detekt, ktlint, Lint as errors, `ValueSource` SHA, warm job 2–5 min) | Done |
| A-11 | Harness UI breaks the baseline (sizes, padding, blue focus) | Agrees | W1.3 builds from the new tokens (TV_UI_BASELINE v1.1) | Product, then Builder W1.3 |
| A-12 | Empty README; 35 MB raw evidence in the repo | README: **closed in W1.1**. Evidence: true | Raw evidence stays in the repo, export-ignored (Task C plan, HD-3). Moving it to Releases/LFS is a founder decision at export time | Founder (later) |
| A-13 | `!!` and broad catches in harness code | Agrees | detekt rules are on in W1.1 (`UnsafeCallOnNullableType`, `TooGenericExceptionCaught` are part of the default set) | Done |

## 2. Spec gaps (dossier page 01 §F)

| Gap | Lead decision |
|---|---|
| Canvas units ambiguous ("≈1600 dp" column) | **Accept** (= design deviation D-1): the artboard is 960 × 540 dp and the column is ≈ 800 dp. Goes into TV_UI_BASELINE v1.1 |
| Home is far away from deep pages | **Accept** (= D-2): "Home" item in the HUD menu. TV_UI_BASELINE v1.1; W1.3 |
| Duplicate entry points on Home | **Accept** (= D-5): status top-right, destinations in the bottom dock |
| Default search engine unspecified | **Decided by the founder:** FD-15 (the user chooses on first launch) and FD-16 (suggestions ON, disclosed on first run) |
| Pointer-mode switch undefined | **Accept** (= D-6): HUD menu plus Settings → Remote. Needed in W3–4 (FR-02/03) |
| Demand deferred, not validated | **Founder decision needed** (see §4, item S-1) |

## 3. Market page

- **Useful and consistent with our research:**
  - TV Bro is the real rival (5M+ installs, 3.7★);
  - Puffin is cloud-rendered and paid;
  - BrowseHere is preinstalled on TCL;
  - the user quotes (fullscreen bug #135, "more clicks" #300, pop-ups #208).

  These match `docs/research/A30-teardown.md`, which the dossier cites.
- **The market claims are not re-verified by the Lead in this triage:** install counts, ratings, the Kraken numbers, JioSphere. They come from public pages at one point in time. Before any of them is used in store copy or a pitch, the Research agent re-checks them with a date and a link. Status: UNVERIFIED.
- The "six openings" match the PRD differentiators. The caveat (fewer than three verified differentiators today, A-30) is stated honestly.

## 4. Strategy page: what we take, and what needs a decision

| ID | Proposal | Lead view | Next step |
|---|---|---|---|
| S-1 | **"D-1 lite":** a landing page plus a waitlist in weeks 1–3, and 5 interviews with users who left TV Bro v3 | Cheap, and it reduces the biggest business risk (16 weeks of build before any demand signal). It does not block engineering | **Founder decision.** If yes: the Research/Product agent writes a one-page plan (copy, waitlist questions, interview script); the founder runs it |
| S-2 | **Press budget per task**, enforced by Compose UI tests that count key events | Strong. It turns the "≤ 3 interactions" promise into a CI check | Add to the W1.3 acceptance (open a site from Home), then one test per new task in later phases. Product adds the press-budget table to TV_UI_BASELINE v1.1 |
| S-3 | **Zero app network calls on first launch, proven in CI with a proxy** | Already NFR-11 (method: capturing proxy + packet capture). FD-16 keeps first launch clean (suggestions start after first run) | Emulator job check in **W1.3**, when first run and the address bar exist |
| S-4 | **"Stable UI contract":** big layout changes ship behind "Try the new layout" for two releases; screenshot tests guard the layout | Good product policy against the TV Bro v3 backlash. Screenshot tests need a tool choice (new dependency) | Product proposes a PRD line. Tool choice for screenshot tests: Tech, by W5 |
| S-5 | **KPI table:** rating ≥ 4.2★, day-7 retention ≥ 25 %, crash ≤ 0.3 %, Turtlecute ≥ 70 %, cold start < 2 s, memory ≤ 250 MB, first-run calls 0, presses ≤ 3 | Most rows already exist in PRD/TECH_SPEC. Rating and retention are new business targets | Product adds the two new rows to the PRD success metrics, marked as targets, not promises |
| S-6 | **Anti-goals:** no cloud rendering, no piracy presets, no UA tricks, no ads or IAP in v1, no GeckoView in v1, no feature race | All match current decisions (P-C5, FR-56, FD-11, PRD v1) | None; Product may quote them in the PRD |
| S-7 | Macrobenchmark cold start with `reportFullyDrawn()` | `reportFullyDrawn()` is cheap and already named in NFR-03. Macrobenchmark is a new module and dependency | `reportFullyDrawn()` in W1.2 (the brief asks for it). Macrobenchmark: Tech proposal, not before W2 |
| S-8 | Monetisation later: a one-time "Supporter" unlock in v2, never ads or a subscription | v2 topic | None now |
| S-9 | Process note: "more words than product; flip to small vertical slices" | Fair. W1.1 shipped as code with CI, and W1.2 is a vertical slice (a real page on the TV) | The Lead keeps briefs short and milestone-sized |

## 5. Repository hygiene

- The four uploaded HTML files were **the same 2.5 MB bundle**: byte-identical apart from the `<title>` and the start page (`window.__TVBROWSE_EXPORT_PAGE__`), checked by hash after normalising those two values. **Done 2026-12-06 (founder approval):** `TVBrowse-Code-audit.html`, `TVBrowse-Market.html` and `TVBrowse-Strategy.html` were deleted (7.7 MB). `TVBrowse-Design-system.html` is kept: it opens on the Design system page and reaches all six pages through its navigation (checked by rendering).
- **Design assets:** the Design system page holds the 65 "TVB Glyphs" icons as inline SVG. They were extracted unchanged (only `xmlns` added, display size set to the 24 dp grid) into `reports/design/ui-mockups-2026-12/glyphs/`, one file per glyph, so that W1.3 can convert them into vector drawables. `back10` and `fwd10` contain a `<text>` element that must become a path during that conversion.
- The bundle contains a Roman Urdu summary in a box on its Overview page, so it is listed in `tools/repo/language_exceptions.txt` until an English-only export arrives (`LEAD_REVIEW.md` §5 item 4).
- `/reports` is export-ignored, so none of these files reach the product export.
