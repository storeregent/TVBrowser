# Lead review: UI prototype (December 2026)

| Field | Value |
|---|---|
| Reviewed | `TVBrowse-Prototype.html` (23 screens, interactive). Also the "Design system" page of the external dossier (`reports/expert-review/external-2026-12/`), which defines the tokens the prototype uses |
| Against | `docs/product/TV_UI_BASELINE.md`, PRD v1.3, TECH_SPEC v1.3.1 (FR-08, FR-23, FR-33, FR-56, NFR-05, NFR-11, FD-6) |
| Method | Every screen rendered in headless Chromium. The prototype draws the TV on a 960 × 540 dp stage, so CSS px = dp/sp. Text sizes and the distance of all chrome text from the screen edges were measured on that stage. Evidence class: **static** (no TV, no device) |
| Verdict | **Adopt as the design direction from W1.3 on, after the required changes below.** Update 2026-12-06: U-1 closed by founder decision FD-14 (focus style without a ring, with a device check); U-3 decided by FD-15 (the user chooses the engine on first launch) and FD-16 (suggestions ON, disclosed on first run). U-2, U-4 and U-5 stay open |

## 1. What is strong

- **It follows our specs.** Every screen names its FR and phase (for example "Home · W1.3 · tiles W5–7").
  - The Google sign-in dialog uses the exact FR-56 text, with OK as the only button.
  - Downloads refuses `.m3u8` streams and offers "Play instead" (policy-D3, FR-25/FR-31).
  - Home has no brand presets (P-C5).
  - Tabs show "2 live · 3 sleeping" (FR-11).
  - The native player offers Auto/1080p/720p/480p/360p (FR-23).
  - The Desktop/Mobile switch is the FR-33 per-site setting.
- **The safe area is respected.** Home, Tabs, Downloads, full-screen video and the native player keep all chrome text ≥ 48 dp from every edge. Only lists that scroll go past the bottom edge.
- **Search-first Home:** the search field is focused on arrival, so a site opens in 2 interactions (baseline target ≤ 3).
- **Honest copy style:** "say what happened, then what to do", no exclamation marks, no "95 %" claims. This matches FR-21 and D-3.
- **One input model** for page/cursor, links, lists and full-screen video, plus a Back priority chain that matches FR-06 / FD-7.
- **Status uses an icon plus a word**, never colour alone (Live / Ready / Sleeping, Not secure).
- **It found a real ambiguity in our baseline (its D-1).** `TV_UI_BASELINE.md` asks for a "≈1600 dp" centre column, but a 1080p TV is 960 dp wide (xhdpi), so the column must be ≈ 800 dp.

## 2. Required changes

| ID | Problem (evidence) | Required change | Owner |
|---|---|---|---|
| U-1 | **Focus ring removed.** The dossier's design system says: "Focus is never drawn as a ring or border … No yellow borders, focus outlines, rings or glow effects anywhere". Focus is only an icon colour change or a 1.02× scale with a brighter surface. This breaks `TV_UI_BASELINE.md` §4, a rule that comes from the W0 device finding W-6: sites hide D-pad focus, so the browser must draw its own ring. It is **not listed** in the dossier's own deviation table (D-1…D-7). On a white web page a 2 % lift is not visible from 3 m. The prototype is also inconsistent: "Resume 5 tabs" and "Desktop" are drawn with a yellow outline | Keep the baseline ring: 3 dp `accent` plus a 1 dp dark outer edge. It is **mandatory on web content** (link mode, page controls) and on text controls in the chrome. The colour change and lift may be added on top of it. Check it on the Haier at 3 m in W1.3 | Product (baseline), Builder (W1.3) |
| U-2 | **Privacy copy contradicts the product.** Settings says "What TVBrowse sends about you: nothing. No analytics, no crash reports". But:<br>• the same screen turns on Safe Browsing (sends checks to Google, FD-6) and search suggestions (sends typed text to the search engine);<br>• `gms` uses Play vitals crash data (NFR-05).<br>The Play Data safety form must match the app | Write: "TVBrowse has no account and no analytics. Two features talk to other services, and you can turn them off: Safe Browsing (Google) and search suggestions (your search engine)." Then name crash reporting as NFR-05 defines it | Product |
| U-3 | **Undecided product defaults are shown as decided.** The default search engine is DuckDuckGo, and search suggestions are ON by default. Neither is decided in PRD v1.3 (FR-08 only says "engine picker"; NFR-11 says no network call by default) | Product decision (founder) before W1.3: (a) the default engine; (b) suggestions ON only after the first-run disclosure, or OFF by default | Founder → Product |
| U-4 | **Text below the baseline sizes** (measured on the stage):<br>• HUD key-hint keycaps 12 sp;<br>• tab-count badge 12–13 sp;<br>• LIVE / READY / SLEEPING badges 12 sp;<br>• bookmark domains 13 sp;<br>• the Home "OK" keycap 13 sp.<br>These are below the 14 sp absolute floor. Many secondary lines are 14 sp, where the baseline wants `type-caption` 16 sp (14 sp is only for footnotes) | No chrome text below 14 sp. Secondary text 16 sp | Product (tokens), Builder |
| U-5 | **The HUD hint strip covers the page.** "OK select · BACK previous page · HOLD OK menu" sits over the page headline on "Page + HUD" and over the error panels | Keep it as the baseline says: shown on the first HUD reveals only, then it fades, inside the HUD area, never over the page title | Builder (W1.3) |

## 3. Deviations proposed by the dossier (D-1…D-7)

| ID | Proposal | Lead |
|---|---|---|
| D-1 | Declare the artboard as 960 × 540 dp; the centre column ≈ 800 dp | **Accept** (correct) |
| D-2 | "Home" goes into the HUD menu | Accept |
| D-3 | Add `type-display` 36 sp for Welcome and empty states | Accept |
| D-4 | Add `raised` `#253041` and `sunken` `#080A0F` tokens | Accept |
| D-5 | Home top-right shows status (ad-block state, clock); destinations live in the bottom dock | Accept. Ad-block status shows only from W8–9 |
| D-6 | The pointer/link switch lives in the HUD menu and Settings → Remote | Accept |
| D-7 | One-time Welcome screen carrying the privacy promise and the FD-6 Safe Browsing disclosure | Accept in principle. It needs a PRD entry (it is not P0 today), and its copy must follow U-2 |
| (unlisted) | No focus ring | **Reject**: see U-1 |

## 4. What W1.3 builds from this prototype (everything else stays in its later phase)

- **Home:** wordmark, search field focused on arrival, bottom dock with Settings only. No tiles, recents or "Resume tabs": those need history and tabs (W5–7).
- **Search & address:** the system keyboard and the field. No suggestions until FR-29 (W5–7).
- **Loading, Page + HUD:** the requested URL is shown at once (W-7), default focus is Back, and the hint strip follows U-5.
- **Google sign-in dialog** (FR-56).
- **Error screens:** No connection, Connection not private, Page not found (404). Crash recovery is W1.2.

The screens that come later: tabs, bookmarks, history, downloads, cursor, context menu, pop-up guard, site shield, the media screens and the phone remote (v1.1). They stay design references until their phase.

## 5. What we need from the designer

1. The icon set as **SVG source files** (the 65 "TVB Glyphs"). The Builder converts them to VectorDrawables.
2. The **tokens as a JSON file**: colour, type, spacing, radius, motion.
3. The **Figtree** font files and their licence (SIL OFL). Bundling a font is a new asset and needs Lead approval in the W1.3 PR.
4. An **English-only export** of the dossier. Its Overview page contains a Roman Urdu summary, and the repo rule (`AGENTS.md` §7) is English only.
5. The changes U-1, U-4 and U-5 applied in the prototype, so the reference matches what we build.

The prototype is a React web simulation. It is a visual and behaviour reference, not code to copy. The production UI is Compose for TV, built from the tokens.

## 6. Next steps

1. The founder answers U-3 (default search engine; suggestions default).
2. The Product agent updates `TV_UI_BASELINE.md` to v1.1 with D-1…D-7, U-1 (the ring is kept), U-2, U-4 and the tokens. Then this prototype becomes the cited visual reference for W1.3.
3. The W1.3 brief cites `TV_UI_BASELINE.md` v1.1 and the screens listed in §4.
