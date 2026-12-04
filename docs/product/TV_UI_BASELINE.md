# TV UI Baseline — TVBrowse (v1.3 input)

**Owner:** Product agent (X-9). **Companion:** `PRD_v1.3.md`, `TECH_SPEC_v1.3.md`.
**Purpose:** Fixed visual + interaction baseline so the W1.3 Shell UI (FR-07 HUD, FR-08 URL/search, FR-37 Home, error states, Back) and the **one approved mock image** (Home + browser HUD on a TV) are built from one spec. All values are design targets; the mock must match them.

> All dimensions in **dp** (density-independent pixels) unless noted; type in **sp**. Designed for 1920×1080 (10-foot viewing). Assume a 5% overscan unless the TV reports none.

---

## 1. Overscan safe area

- Keep all **chrome (HUD, Home, dialogs, error screens)** inside a safe rectangle: **≥5% margin on every edge, minimum 48 dp**.
- Full-bleed web/video content may extend to the edge, but the HUD, cursor and focus ring never sit in the overscan zone.
- Center column max width ≈ 1600 dp; center horizontally.

## 2. 10-foot type scale

| Token | Size (sp) | Weight | Use | Min contrast |
|---|---|---|---|---|
| `type-hero` | 28 | 600 | URL bar text, primary heading | text ≥ 4.5:1 |
| `type-title` | 24 | 600 | HUD title, card title | text ≥ 4.5:1 |
| `type-body` | 20 | 400 | search results, list rows, body | text ≥ 4.5:1 |
| `type-caption` | 16 | 400 | secondary text, hints | text ≥ 4.5:1 |
| `type-micro` | 14 | 400 | legal/hint footnotes (**absolute floor**) | text ≥ 4.5:1 |

- Line-height 1.3–1.4. Never go below 14 sp for any user-facing text.
- Large text (≥24 sp) needs ≥ 3:1; everything else ≥ 4.5:1 against its background.

## 3. Colour palette

| Token | Hex | Use |
|---|---|---|
| `bg-base` | `#0B0E14` | App background (TV OLED-friendly near-black) |
| `surface` | `#141A24` | Cards, Home tiles, error panels |
| `surface-elevated` | `#1C2430` | HUD bar, dialogs, focused card |
| `accent` | `#FFC83D` | **Focus ring, primary buttons, active tab, progress** |
| `accent-2` | `#4DA3FF` | Links, secondary highlights |
| `text-primary` | `#F5F7FA` | Body text on dark surfaces |
| `text-secondary` | `#AEB6C2` | Hints, captions |
| `error` | `#FF6B6B` | Error icon, error title |
| `warning` | `#FFB020` | "Not secure" (HTTP) indicator |
| `success` | `#4CD964` | "Page loaded", ad-block on |

- Text on `surface`/`surface-elevated` meets ≥ 4.5:1. Accent `#FFC83D` on near-black meets ≥ 4.5:1 for large/UI elements.
- Dark theme only in v1 (no light theme toggle in P0).

## 4. Focus ring (browser-drawn)

The app draws the focus ring (see W-6: drawn even when a site hides D-pad focus, so it works on arbitrary web content).

- **Shape:** rounded-rect outline, radius = element corner radius + 4 dp.
- **Stroke:** `accent` `#FFC83D`, **3 dp**, with a **1 dp dark outer edge (`#000000` 60%)** so the ring is visible on both light and dark pages.
- **Offset (gap):** 2 dp between the element and the ring.
- **Min focusable size:** 56 dp tall / 56 dp wide (TV 10-foot); never smaller.
- **Motion:** ring appears on focus with a 120 ms ease; no pulsing.
- **Contrast:** ring stroke vs underlying content ≥ 3:1 in all common cases (the dark outer edge guarantees separation).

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

- First-run in airplane mode is **not** an error: bundled homepage + favicons still render (NFR-11); only an active navigation with no route shows "No connection".

## 7. Definition of one "interaction" (for FR-08 "≤3 interactions")

One **interaction** = one discrete, *committed* user action that advances the task of opening a page **from Home**. Only top-level navigation steps are counted; in-page actions are not.

Counted as interactions (max 3):
1. **Open** the URL/Search field from Home (one OK on the URL bar or its Home shortcut).
2. **Enter** the query/URL — one committed entry, *regardless of how many characters* and *regardless of input method* (on-screen keyboard, voice, or phone-remote paste). Typing the characters is **not** separately counted.
3. **Submit** (one OK on the Search/Go button).

Not counted: D-pad movement to focus a result, scrolling, Back, opening the HUD, or switching tabs.

Typical best path = **Open → Enter → Submit = 3 interactions**. If the URL bar is pre-focused on Home (single-key open), the path is **2** (Enter → Submit). **Target: a site opens in ≤3 interactions.**

## 8. Home screen (text description for the mock)

**W1.3 scope (TECH_SPEC §9.2 T-2):** build only the Home search box and Settings entry, HUD Back/Forward/URL/Reload, and error + loading states. The mock may depict later elements only with the phase labels below; they are not W1.3 deliverables.

- **Layout:** dark `bg-base`; content centered in the safe area, max width ~1600 dp.
- **Top:** minimal wordmark "TVBrowse" left; right side small `Settings` (gear, W1.3) and `Bookmarks` (icon, W5–7) — focusable when available, with the focus ring.
- **Center:** a single **search box** ("Search or enter URL") at `type-hero` (28 sp), with a `type-caption` hint "Press OK to type". Below it, a one-line suggestion row (recent/history, W5–7) in `type-body`.
- **Speed dial (W5–7; P-C5 neutral):** a row of **neutral letter-tiles or user-added site tiles** — **no piracy/IPTV/"TV sites" or brand presets, no bundled third-party brand favicons, no movie/poster art**. Only tiles the user adds (empty state: "Add a site" tile).
- **Bottom bar:** `Bookmarks` · `History` · `Downloads` (later elements, W5–7) · `Settings` (W1.3), as focusable icons with `type-caption` labels when available. Downloads functionality (FR-31) arrives in W13–14.
- **First-run / offline:** Home works without a network call. Any later demo tiles are neutral and bundled locally: no brand tiles, piracy/IPTV/"TV sites" presets, or bundled third-party favicons (P-C5).

## 9. Browser HUD (text description for the mock)

- **Position:** top auto-reveal bar (FR-07), appears on cursor-to-top or Back; hides after 3.5 s idle (1.5 s during video). Drawn on `surface-elevated`, within safe area.
- **Left → right elements:** `[ ◀ Back ]` · `[ ▶ Forward ]` · **URL/Search bar** (shows the requested URL immediately while loading, per §5) · `[ ⟳ Reload ]` · `[ ▦ Tabs (n) ]` (W5–7) · `[ 🛡 AdBlock: ON ]` (W8–9) · `[ ☰ Menu ]` (later, not W1.3).
- **Focus model:** one element focused at a time with the §4 focus ring; default focus = Back (or URL bar if just opened).
- **Bottom hint line (transient):** `type-micro` "OK select · Back = previous page" — shows on first HUD reveal, fades. Add "Hold OK menu" when the context menu arrives in W3–4.
- **Fullscreen video (W3–4, FR-14b):** HUD hidden; minimal transport (play/pause/seek) via FR-14b media keys; cursor auto-hides on `SOURCE_MOUSE`.
- **Menu (long-press OK; W3–4, FR-06):** New tab · New background tab · Download · Copy URL · (Incognito hidden in v1, FR-35/P1). All D-pad navigable when their features are available (tabs W5–7; downloads W13–14).

---

*This baseline is the single source for the Home + HUD mock. Any deviation in the mock must be approved by the Lead before W1.3.*
