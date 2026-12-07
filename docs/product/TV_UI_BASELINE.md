# TV UI Baseline — TVBrowse v1.1

**Owner:** Product agent (X-9). **Companion:** `PRD_v1.3.md`, `TECH_SPEC_v1.3.md`.
**Purpose:** Visual and interaction baseline for W1.3 and later phases. The prototype is a design reference, not production code; it must be corrected for FD-14 and U-2/U-4/U-5 before it fully matches this baseline. Source: `reports/design/ui-mockups-2026-12/LEAD_REVIEW.md` (D-1…D-7), founder decisions FD-14…FD-16, and `reports/expert-review/external-2026-12/LEAD_TRIAGE.md` (S-2).

> **D-1:** Design artboard 960 × 540 dp (a 1920 × 1080 physical-pixel TV at xhdpi: 1 dp = 2 px); this is a reference canvas, not a claim that every TV has the same density. Dimensions are in **dp**, type in **sp**. Assume 5% overscan unless the TV reports none.

---

## 1. Overscan safe area

- Keep all **chrome (HUD, Home, dialogs, error screens)** inside a safe rectangle: **≥5% margin on every edge, minimum 48 dp**.
- Full-bleed web/video content may extend to the edge, but HUD, cursor and focus indications remain out of the overscan zone.
- Center column max width ≈ 800 dp on the reference artboard; center horizontally (D-1).

## 2. Unified design tokens (D-1, D-3, D-4; U-4)

Prototype colour, type and spacing tokens are consolidated here. The design-system page in `reports/expert-review/external-2026-12/TVBrowse-Design-system.html` and the UI prototype are visual references; FD-14 and U-4 override their conflicting focus and small-text examples. Spacing/radius values are dp and type sizes are sp on the reference canvas.

| Category | Token | Value | Use |
|---|---|---|---|
| Colour | `bg-base` | `#0B0E14` | App background |
| Colour | `surface` | `#141A24` | Cards, Home tiles, error panels |
| Colour | `surface-elevated` | `#1C2430` | HUD and dialogs |
| Colour | `raised` | `#253041` | Focused fills and hairlines (D-4) |
| Colour | `sunken` | `#080A0F` | Wells (D-4) |
| Colour | `stroke` | `#263041` | Dividers and surface boundaries, not focus outlines |
| Colour | `accent` | `#FFC83D` | Focused icons, primary buttons, active tab, progress (FD-14) |
| Colour | `accent-2` | `#4DA3FF` | Links, secondary highlights |
| Colour | `text-primary` | `#F5F7FA` | Main text |
| Colour | `text-secondary` | `#AEB6C2` | Secondary text |
| Colour | `error` | `#FF6B6B` | Error icon and title |
| Colour | `warning` | `#FFB020` | “Not secure” (HTTP) indicator; never an SSL proceed option |
| Colour | `success` | `#4CD964` | Success status |
| Type | `type-display` | 36 sp / 600 | Welcome and empty states (D-3) |
| Type | `type-hero` | 28 sp / 600 | Search/URL text and primary heading |
| Type | `type-title` | 24 sp / 600 | HUD, card and dialog titles |
| Type | `type-body` | 20 sp / 400 | List rows, buttons, results |
| Type | `type-caption` | 16 sp / 400 | Secondary text and hints (U-4) |
| Type | `type-micro` | 14 sp / 400 | Legal and footnotes; absolute floor (U-4) |
| Space | `space-1` / `space-2` / `space-3` / `space-4` | 4 / 8 / 12 / 16 dp | Four-dp base scale |
| Space | `space-6` / `space-8` / `space-12` / `space-18` | 24 / 32 / 48 / 72 dp | Larger gaps and safe-area layout |
| Shape | `radius-key` / `radius-row` | 8 / 14 dp | Keys and letter tiles / buttons and rows |
| Shape | `radius-tile` / `radius-dialog` | 16–20 / 24 dp | Tiles, search, HUD / dialogs, sheets |
| Motion | `focus` | 180 ms, 1.02× | Brighter surface and lift (FD-14); reduced motion suppresses scale |

## 3. Type, colour and spacing rules (U-4)

- No user-facing chrome text is below **14 sp**; secondary text, including the HUD hint strip and badges, is **16 sp**, not 14 sp. The 14 sp token is reserved for legal text and footnotes (U-4).
- Use 1.3–1.4 line height; tracking −1.5% at ≥28 sp; tabular figures for times, counts and percentages. Text contrast is ≥4.5:1, or ≥3:1 for large text (≥24 sp); UI component contrast ≥3:1.
- Use the 4 dp spacing scale. All chrome respects §1. Dark theme only in v1; status uses an icon plus a word, never colour alone.
- The prototype uses Figtree; bundling a font and its licence still needs Lead approval for the W1.3 PR. Prototype assets are references, not automatically approved dependencies.

## 4. Focus style and acceptance (FD-14, U-1, W-6)

- The app draws focus **without a ring, outline or glow**, including browser-managed focus when a page hides its own indication. Focused icons turn `accent` `#FFC83D`. Focused text controls, cards and the search field get a brighter surface plus a **1.02× lift over 180 ms** (FD-14). No pulsing; respect reduced motion.
- Keep focusable controls at least 56 × 56 dp, preserve the safe area as the element lifts, and ensure focus is visible on both light and dark backgrounds. The style is a design target, not proof it works on every page.
- **Acceptance (FD-14, U-1):** at **every milestone that adds focusable UI**, check on the Haier from the sofa (about **3 m**) that the focused element can be identified within **1 second**, including over a **white web page**. In **W3–4**, run a separate link-to-link web-content focus check (FR-03). Record actual device evidence; if any check fails, the founder decides again with the evidence. Status until performed: **NOT TESTED**.

## 5. Loading state

- **URL shown immediately (W-7):** the moment the user submits, the **requested URL appears in the URL bar before navigation commits** — no blank wait.
- **Progress:** thin `accent` line (3 dp) under the URL bar; HUD shows a small spinner left of the URL while loading.
- **No stale page (W-7 / N1):** on navigation start, the content area shows a loading state on `surface` with "Loading <host>…" and the progress line, never the previous page (or Home). Keep the old page visible only for same-document navigations.
- **Controls during load:** Back and Reload are focusable; cursor visible.
- **Long load (>3 s):** keep the progress line and "Loading <host>…" caption in `type-caption`.

## 6. Error states

Show the site’s own page whenever a main-frame HTTP error response includes a body; do not replace it with our panel. Use our panel only for network-level failures (no network, DNS, timeout, SSL) and main-frame HTTP errors with an empty body.

All browser-owned error screens: centered panel on `surface`, within safe area, D-pad navigable, focus on the **primary** action, high contrast, `type-title` heading, `type-caption` detail. No telemetry sent.

| State | Title | Detail | Primary action | Secondary |
|---|---|---|---|---|
| **No network** | "No connection" | "Wi-Fi or Ethernet is off. Check your connection, then retry." | `[ Retry ]` | `[ Open homepage ]` |
| **DNS failure** | "Address not found" | "The address <host> could not be resolved." | `[ Retry ]` | `[ Open homepage ]` |
| **Timeout** | "Connection timed out" | "The site took too long to respond." | `[ Retry ]` | `[ Open homepage ]` |
| **SSL error** | "Connection not private" | "This site's certificate is invalid or expired (host: <host>). Info you send could be intercepted." | `[ Back ]` | `[ Details ]` (policy: always `cancel()`, no proceed option) |
| **HTTP error** (main-frame 5xx / generic, empty body) | "This page can't be displayed" | "The server returned HTTP <code>. Try again later." | `[ Retry ]` | `[ Open homepage ]` |
| **Page not found** (main-frame HTTP 404, empty body) | "Page not found (404)" | "We couldn't find <url>." | `[ Search "<term>" ]` | `[ Retry ]` · `[ Open homepage ]` |

- First-run in airplane mode is **not** an error: the local Welcome / Home still renders without third-party favicons (NFR-11, P-C5); only an active navigation with no route shows "No connection".

## 7. Definition of one "interaction" (for FR-08 "≤3 interactions")

One **interaction** = one discrete, *committed* user action that advances the task of opening a page **from Home**. Only top-level navigation steps are counted; in-page actions are not.

Counted as interactions (max 3):
1. **Open** the URL/Search field from Home (one OK on the URL bar or its Home shortcut).
2. **Enter** the query/URL — one committed entry, *regardless of how many characters* and *regardless of input method* (on-screen keyboard, voice, or phone-remote paste). Typing the characters is **not** separately counted.
3. **Submit** (one OK on the Search/Go button).

Not counted: D-pad movement to focus a result, scrolling, Back, opening the HUD, or switching tabs.

Typical best path = **Open → Enter → Submit = 3 interactions**. If the URL bar is pre-focused on Home (single-key open), the path is **2** (Enter → Submit). **Target: a site opens in ≤3 interactions.**

### Press budget (S-2; distinct from FR-08 interactions above)

These are maximum remote-key targets for the named task, not measured results. Count every remote key event, including D-pad moves and Back, from the stated start to completion; a long-press OK counts as one action. Character-by-character entry within the system IME is excluded from the open-site budget and is reported separately. This key-event budget does **not** redefine FR-08's committed-interaction metric above. Compose UI tests count the key events: W1.3 covers opening a site, and each later task gets a test when its feature arrives (S-2). All are **NOT TESTED** until those tests run.

| Task | Maximum presses | Test start and intended path | Phase |
|---|---:|---|---|
| Open a site from Home | 3 | After first run and engine choice, Home search focused; open input, enter with the IME, submit. Exclude only IME character entry | W1.3 (FR-08, S-2) |
| Close a pop-up | 1 | Pop-up active; Back closes it | W8–9 (FR-45, S-2) |
| Switch tab | 2 | Tab-switch action directly available; open Tabs, select target | W5–7 (FR-15, S-2) |
| Home from a deep page | 2 | Deep page, Home reached via HUD menu: open menu, select Home | W1.3 (D-2, S-2) |
| Open a link in a new tab | 2 | Link focused; hold OK, select New tab | W5–7 (FR-06 / tabs, S-2) |

The two-press paths are acceptance targets, not a claim that the prototype or current Back handling already achieves them. Test setup must not hide extra navigation presses; Home must not depend on a remote Menu key (FR-05). Exact menu access and default focus require Builder/Lead validation.

## 8. Home screen (text description for the mock)

**W1.3 scope (D-2, D-7, FD-15, FD-16, U-2; TECH_SPEC §9.2 T-2):** one-time Welcome / engine choice and privacy disclosure (§10), Home with search focused and a Settings-only dock, HUD Back/Forward/URL/Reload and menu with Home, FR-56, and error/loading states. No tiles, recents, Resume tabs or suggestions in W1.3. Later elements below are design references, not W1.3 deliverables.

- **Layout (D-1):** dark `bg-base`; centered in the safe area with ~800 dp maximum column width on the reference artboard.
- **Top (D-5):** wordmark “TVBrowse” left; right side shows status and clock, not destination shortcuts. Ad-block status appears only W8–9.
- **Center:** the `type-hero` search box is focused on Home arrival. Recent/history and search suggestions appear only in W5–7; search suggestions are governed by FD-16 (§10).
- **Speed dial (W5–7; P-C5):** neutral letter-tiles or user-added site tiles only; no piracy/IPTV/“TV sites” or brand presets, no bundled third-party favicons or movie/poster art. Empty state: “Add a site”.
- **Bottom dock (D-5):** Settings only in W1.3; Bookmarks / History arrive W5–7. Downloads destination is later; downloader functionality is W13–14 (FR-31). Destinations appear once, in the dock, not in the top-right status area.
- **First-run / offline:** Home works without an app network call. Any later demo tiles are neutral and bundled locally: no brand tiles, piracy/IPTV/“TV sites” presets, or bundled third-party favicons (P-C5).

## 9. Browser HUD (text description for the mock)

- **Position:** top auto-reveal bar (FR-07), appears on cursor-to-top or Back; hides after 3.5 s idle (1.5 s during video). Drawn on `surface-elevated`, within safe area.
- **Left → right elements:** `[ ◀ Back ]` · `[ ▶ Forward ]` · **URL/Search bar** (shows the requested URL immediately while loading, per §5) · `[ ⟳ Reload ]` · `[ ▦ Tabs (n) ]` (W5–7) · `[ 🛡 AdBlock: ON ]` (W8–9) · `[ ☰ Menu ]` (W1.3: Home; other entries follow their phases).
- **Focus model:** one element focused at a time using the §4 FD-14 treatment; default focus = Back (or URL bar if just opened).
- **Hint strip (U-5, U-4):** `type-caption` (16 sp) “OK select · Back = previous page”; appears only on the first HUD reveals and fades. It stays inside the HUD area and **never covers the page or its title, or error panels**. Add “Hold OK menu” when the context menu arrives in W3–4.
- **HUD menu (D-2, D-6):** Home is available in W1.3; the pointer/link switch arrives W3–4 in this menu and Settings → Remote (FR-02/03). Do not rely on a hardware Menu key (FR-05).
- **Fullscreen video (W3–4, FR-14b):** HUD hidden; minimal transport (play/pause/seek) via FR-14b media keys; cursor auto-hides on `SOURCE_MOUSE`.
- **Menu (long-press OK; W3–4, FR-06):** New tab · New background tab · Download · Copy URL · (Incognito hidden in v1, FR-35/P1). All D-pad navigable when their features are available (tabs W5–7; downloads W13–14).

## 10. One-time Welcome (D-7, FD-15, FD-16, U-2)

The W1.3 first-run screen provides the privacy disclosure, an unselected search-engine picker and the suggestions off option. **Continue is allowed without an engine** and completes first run, opening Home with no engine selected. **Back on Welcome exits the app without marking first run complete**; the next launch shows Welcome again. With no engine selected, a bare-word search opens the picker (FD-15; Lead review P-2). The user can choose or change the engine in Settings; the `gms` Safe Browsing default and `nogms` unavailability follow FD-6. There are **zero app-initiated network calls before first run ends**; WebView/OS calls are reported separately. Search suggestions start only after first run, an engine choice and when implemented in W5–7, if enabled (FD-16). See the first-run product copy and acceptance in `PRD_v1.3.md` §5.3.

---

*Any further design deviation needs Lead approval. Physical-device focus acceptance is not replaced by the prototype (FD-14).*
