# TECH SPEC — Next-Gen Android TV Browser (Engineering)
> Translated to English on 2026-12-03. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

**Version:** 1.2 (W0-start edition) · **Date:** 2026-11-27 · **Companion:** `PRD_v1.2.md`, `W0_Validation_Plan_v1.2.md`
**Status:** W1 (coding) after the W0 gate. **Legend (canonical):** `P0 = v1 (W1–W16)` · `P1 = v1.1 (after RC)` · `P2 = v2/explore`. Every FR has a `Phase` column. **P0 = 35 FR** (there were 34 in v1.1; +FR-56 = 35; FR-33b was P1 and was deleted, so the P0 count is not affected).

---

## 0. Fix summary (what changed in this version)

| Review item | Fix location |
|---|---|
| Legend vs Roadmap / P1 items in W12–16 | Section 1 legend + all P1 in v1.1 only; `PRD` Section 6/8 |
| FR-45 vs FR-19 duplicate + gesture popunder | FR-19 = cross-origin **redirect** guard only; FR-45 = sole owner of new windows, **confirm on cross-origin even with a gesture** |
| Permissions contradictions | **Section 4** (full allow-list), FR-48, NFR-10 |
| NFR-05 vs metrics | NFR-05 + `PRD` Section 7 |
| NFR-01 vs W4–6 gate | NFR-01 = **10 tabs @ ≤250MB**; same in both places |
| W0b load / W17–18 SLA / count / changelog / date | `PRD` 8/12, `W0_Validation_Plan`, `CHANGELOG_v1.2.md` |
| `READ_MEDIA_*`, FGS types, Android 15 dataSync, TV notifications | Section 4, FR-16/31/39 |
| Google sign-in policy | **FR-56**, FR-33 guardrail, A-07 now a policy item, `PRD` 2/5 |
| FR-41 predictive keyboard | FR-41 = snippets/shortcuts only (P0); **FR-41b custom IME = P1** |
| FR-43 shared renderer | FR-43 acceptance |
| FR-13 back/forward history | Own nav-history list in FR-13 |
| Filter license / 100k domains | FR-17 + A-17 + NFR-01 |
| D-10 DFM complexity | **D-10 revised: Media3 bundled in both flavors**; NFR-08 one target |
| Safe Browsing tradeoff | `PRD` Section 11 decision 13 |
| NFR-11 favicons | FR-37 |
| Unmeasurable metrics / form-time | `PRD` 7 + `W0/protocols.md` |

---

## 1. Functional requirements

### 1.1 Core / Input

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-01 | Single-Activity shell + WebView `AndroidView`, behind the `BrowserEngine` interface | P0 | W1–2 | Fake-engine unit test; no direct `android.webkit` import in UI | E Q1 |
| FR-02 | Virtual cursor: `Choreographer` 60fps velocity, 150ms micro-precision → cubic accel → friction | P0 | W3–4 | ≥55fps, no >32ms frame; a small `[X]` is clickable | C#15A |
| FR-03 | Spatial/focus mode: directional jump via JS to `a`,`button`,`input`,`[tabindex]` | P0 | W3–4 | 5 links selectable with the D-pad | E Q4 |
| FR-04 | Auto-hide after 3.5s idle (video 1.5s); hide at once on `SOURCE_MOUSE`, back on D-pad | P0 | W3–4 | With a hardware mouse there are **never 2 cursors** | C#14 |
| FR-05 | Key normalization (`DPAD_CENTER`/`ENTER`/`NUMPAD_ENTER`/`BUTTON_A`→select); no dependency on the Menu key | P0 | W3–4 | Both Google TV + Fire remote | E Q6 |
| FR-06 | Back priority: fullscreen → popup/menu → `goBack()` → tab close → exit; long-press OK = context menu. **"Open in Incognito" item HIDDEN in v1 (comes with FR-35/P1)** | P0 | W3–4 | v1 menu: new/background tab, download, copy URL | E Q4, C#6 |
| FR-07 | Top auto-reveal HUD toolbar (cursor at top edge or Back). **No Pie Menu** | P0 | W1–2 | Fully navigable with the D-pad | E Q5, C#6 |
| FR-08 | Search-first URL entry with Room FTS suggestions + engine picker | P0 | W1–2 | URL/search ≤3 interactions; suggestions <100ms | E Q4, C#2 |
| FR-09 | Configurable key remapping | P1 | v1.1 | "Blue = new tab" | E Q6 |
| FR-10 | Media keys → `<video>` JS; adaptive scrub (10s→30s→1min hold) | P1 | v1.1 | YouTube-style scrub bar | C#15B |
| FR-41 | **Typing mitigation (scope reduced): saved text snippets + URL/search shortcuts + suggestions ONLY.** No custom IME / JS text-injection | P0 | W3–4 | In the **5 users × 3 forms** usability test, median completion time ≥30% lower than the W0 baseline (`W0/protocols.md`) | C#2,#16,#27 |
| FR-41b | Custom predictive on-screen IME (the system IME appears for WebView input; selection, password fields, autofill, JS injection would all have to be handled) | P1 | v1.1 | Separate spec + usability test; not in v1 at all | Review §2 |
| FR-46 | Edge auto-scroll (smooth scroll when the cursor is at the edge) + scroll-only mode | P0 | W3–4 | At 1080p, reach the page end without 20+ clicks | E Q4 |
| FR-56 | **Google sign-in honest fallback:** detect the `accounts.google.com` OAuth URL → clear message *"Google sign-in is not supported in this browser. Use the native app or another device."* No UA-based bypass | P0 | W1–2 | No `disallowed_useragent` workaround on the Google OAuth flow; message dismissable with the D-pad [S16][S17][S18] | Review §2 |

### 1.2 Tabs / memory / lifecycle

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-11 | `TabManager`: tab model separate from the WebView; **hard ceiling 2 live = 1 active + 1 optional prewarmed standby** | P0 | W5–7 | With 10 tabs ≤2 live, both within the NFR-01 budget | E Q10, C#4 |
| FR-12 | Only 1 active WebView renders; the rest `destroy()`; `onTrimMemory` eviction; `onPause()`+`pauseTimers()` | P0 | W5–7 | **10 tabs @ ≤250MB total PSS idle**; 0 LMK kills in a 30-min scripted session | C#4,#7,#18,#20,#23 |
| FR-13 | **Disk-based state**: `TabState` Room row + `tab_state.json` + thumbnail PNG + **own nav-history list (URL stack + index) in Room**. `saveState()` Bundle in memory only, never in `onSaveInstanceState`/Parcel, skip >256KB. Scroll restore on SPA/infinite scroll is **approximate** (written in acceptance) | P0 | W5–7 | Home→10min→restore: page + scroll + zoom + **back/forward** come back; large-Bundle test passes; no `TransactionTooLargeException` | C#4, Review §2 |
| FR-14 | `configChanges` lock + do not touch the WebView/CustomView in `onConfigurationChanged` | P0 | W5 | No video drop across 10x BT remote sleep (per A-01) | C#1 |
| FR-15 | Grid tab switcher, max 8–12 tabs, focus visible | P0 | W5–7 | Focus visible at 10 feet | E Q10 |
| FR-16 | MediaSession + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` FGS (+ Play Console FGS declaration with demo video [S3b]); **PiP bonus only** | P1 | v1.1 | State survives even without PiP | C#4 |
| FR-43 | **`onRenderProcessGone` P0:** multiple WebViews of one app usually **share a single renderer process** → the callback runs for **every affected instance**. Remove+destroy every dead WebView, clear references, recreate both active **and** standby from `TabState`; `return true`; crash-loop guard (max 2). API 26+ | P0 | W1–2 | `chrome://crash` **with 2 WebViews** + forced memory pressure: no app crash, both tabs come back [S23] | Review §2 |

### 1.3 Ad-block / popups / windows

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-17 | **v1 filter list:** curated `hosts.txt` bundled in the APK — **permissive-only subset** (only MIT / CC BY / CC0 sources; from the source-license table in the official StevenBlack README [S21]). The repo/script is MIT, but the aggregated data also includes CC BY-NC-SA / "non-commercial with attribution" → **do not write "MIT" as final until A-17 is resolved**. In-app `NOTICE` + attribution + version/date. `shouldInterceptRequest` trie. **In v1, updates come only with app releases; no network call. An in-memory set of 100k+ domains counts in NFR-01** → so a subset cap (target ≤20k entries) and memory measurement | P0 | W8–9 | <1ms/request p95; per-site whitelist; blocked-count; list size + RAM delta report; `NOTICE` pass | E Q12, C#28 |
| FR-18 | Cosmetic filtering (`addDocumentStartJavaScript` + fallback) | P1 | v1.1 | No flicker | C#9 |
| FR-19 | **Cross-origin REDIRECT guard only** (gesture timestamp + 800ms + toast "Press Back to allow"). `onCreateWindow` / new-window logic **lives only in FR-45** — no duplicate here | P1 | v1.1 | Ad redirect stopped on a streaming site; no overlap with FR-45 | C#17 |
| FR-20 | EasyList/EasyPrivacy + signed weekly mirror (user-triggered/opt-in, never on first run); `adblock-rust` JNI only when the benchmark or p95 is a bottleneck; **re-check non-commercial source terms before v2 Pro** | P2 | v2 | License review pass | C#28 |
| FR-21 | **A single benchmark = d3ward AdBlock Test (%)**; canyoublockit qualitative secondary | P0 | W0/W8–9 | v1 ≥70% (final after W0 baseline); 3 runs, desktop UA + JS on + whitelist off; **no "95%" claim** | C#28 |
| FR-44 | Service-worker coverage: `ServiceWorkerControllerCompat` + `SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST` guard, set before the first WebView; on unsupported, skip + disclose coverage | P0 | W8–9 | Blocked count rises on an SW site; no crash on old WebView [S24][S25] | Review §2 (v1.1) |
| FR-45 | **Sole owner of `window.open`/`target=_blank` (P0):** gesture + **same-origin** → new tab; gesture + **cross-origin** → **confirmation prompt** ("Site wants to open [domain] — Allow/Block") *even with a gesture*; gesture age >800ms (delayed popunder) or non-gesture → block + toast; per-site allow-list. `onCreateWindow` handled here | P0 | W8–9 | 5 test pages incl. delayed popunder: no ad tab/redirect chain; no duplicate with FR-19 | Review §1 |
| FR-55 | Honest ad-block copy: in-app + listing say **YouTube / first-party ads are not blocked** (same content domains; DNS/hosts breaks playback [S22]). GeckoView+uBlock P2 explore | P0 | W13–14 + W15–16 | Store copy review pass; no misleading claim | Review §2 (v1.1) |

### 1.4 Media

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-22 | `onShowCustomView`/`onHideCustomView`, system UI hide, `FLAG_KEEP_SCREEN_ON`, autoplay gesture off | P0 | W10–12 | Fullscreen in/out stable | E Q7 |
| FR-23 | Direct/**user-provided** media URLs → **Media3/ExoPlayer bundled in the APK of every flavor** (no dynamic feature module / SplitCompat / two packaging paths — D-10 revised) | P0 | W10–12 | HLS resolution (Auto/360/720/1080), audio track, seek; works in both `gms` + `nogms` | C#8,#13 |
| FR-24 | Subtitles: in-stream VTT/SRT + local file pick; track UI | P0 | W10–12 | 1 click on/off | C#13 |
| FR-25 | Stream sniffer only for **"Play in native player"**; whatever headers are available; fallback. **Guardrails:** no auth/DRM bypass, no "download this stream" button on streaming sites, no piracy keyword in store copy | P1 | v1.1 | A-03 + A-21 pass | C#21 |
| FR-26 | "Open with" intent (VLC/MX/Kodi) always | P0 | W10–12 | Clear message on unsupported codec | E Q9 |
| FR-27 | Netflix/Prime URL → `ACTION_VIEW` deep-link; otherwise a clean message | P1 | v1.1 | No black screen | C#12 |
| FR-28 | OpenSubtitles API (key/quota/ToS → conflicts with "no paid APIs") | P2 | v2 | A-08 | C#13 |

### 1.5 Data / downloads / compat / privacy

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-29 | Room (bookmarks, history+FTS4, downloads, `TabState`, nav-history), DataStore, thumbnails `cacheDir` | P0 | W5–7 | Suggestions <100ms | E Q11 |
| FR-30 | Bookmarks import/export (Netscape HTML + JSON) | P0 | W5–7 | Chrome export → TV import | C#5 |
| FR-31 | **Downloader redesigned:** `setDownloadListener` → **user-initiated data transfer job (API 34+) / WorkManager** + **in-app progress UI** (practically no notification shade on TV). FGS `dataSync` only as fallback with the **Android 15 6h/24h cap** + `Service.onTimeout()` handling; Play Console FGS declaration + demo video [S3b][S26][S27]. Guardrails: user-initiated only, filename sanitize, no auto "download stream" flow | P0 | W13–14 | Download does not stop when the browser closes; progress shown in-app; graceful stop at the 6h timeout | C#11, Review §2 |
| FR-31b | Multi-thread + SAF `ACTION_OPEN_DOCUMENT_TREE` (USB/SD) + custom folder | P1 | v1.1 | File is written to USB | C#11 |
| FR-32 | APK "Install" helper — **`nogms`/sideload only**, no `REQUEST_INSTALL_PACKAGES` in the Play build | P2 | v2 | A-09 | C#11 |
| FR-33 | Per-site rendering: **default desktop UA + ~1280px viewport + zoom 50–300% + `textZoom`**, per-domain profile in Room, 1-click site-settings. **UA for LAYOUT only — not for Google OAuth bypass (FR-56)**. `; wv` removal experiment (FR-33b) **deleted** | P0 | W2 (defaults) + W6 (persistence) | Facebook readable; profile remembered on revisit; FR-56 runs on `accounts.google.com` | C#3,#10,#22, Review §2 |
| FR-34 | 10-foot Reader Mode (`Readability.js`) | P1 | v1.1 | 28sp dark view | C#27 |
| FR-35 | Incognito: `MULTI_PROFILE` → fallback `setDataDirectorySuffix` separate process; the FR-06 menu item comes with this | P1 | v1.1 | No cookie leak | E Q13 |
| FR-36 | Voice search `RecognizerIntent` — **P1, `gms` only**; hidden in `nogms` | P1 | v1.1 | No crash on Fire TV | E Q15 |
| FR-37 | Local homepage: Compose speed-dial or `WebViewAssetLoader`; **default speed-dial favicons bundled in the APK** (otherwise the first homepage makes a network call → breaks NFR-11); no remote `browserZip.zip` | P0 | W1–2 | **Airplane mode + first-run**: 0 app network calls, homepage + favicons shown | E Q14/17, Review §2 |
| FR-38 | Customization: engine picker, OLED theme, cursor size/color/speed, wallpaper, speed-dial grid | P1 | v1.1 | Settings via D-pad | C#19 |
| FR-39 | Phone web-remote (local WebSocket + QR + PWA): live keyboard/trackpad/send link/media. **No FGS — the server is bound only while the app is in the foreground**; opt-in, no cloud. **Now a parity feature (TV Bro v3 has a companion app), not a killer claim** | P1 | v1.1 | 30-min Doze test; form text from phone to TV | C#2,#16,#26 |
| FR-40 | Cloud sync — `gms` only, opt-in | P2 | v2 | Privacy disclose | C#26 |

### 1.6 Browser basics

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-47 | File upload `onShowFileChooser` + SAF `ACTION_OPEN_DOCUMENT` — **no `READ_MEDIA_*`** | P1 | v1.1 | File select on 3 forms | Review §2 |
| FR-48 | Site permission prompts: **geolocation unsupported in v1** (no location permission declared; if a site asks, a clear "not supported" message — a runtime request is impossible without the manifest entry). Notifications, `onPermissionRequest` (camera/mic) → user prompt + per-site allow/deny persisted. Declare `CAMERA`/`RECORD_AUDIO` + `<uses-feature ... required=false>` (Section 4) | P0 | W1–2 | No silent grant; deny/revoke works; Play TV devices are not filtered out | Review §1/§2 |
| FR-49 | Clear browsing data UI (cookies/cache/history/form/site settings) | P0 | W5–7 | No residual cookie after clearing | E Q19 |
| FR-50 | History UI: FTS search, delete individual/range | P0 | W5–7 | <100ms with 1,000 entries | E Q11 |
| FR-51 | Default-browser intent filter (`VIEW` http/https + `BROWSABLE`) — **rely on it only on Google TV**; no assumption on Fire OS because of Amazon policy | P1 | v1.1 only | Link opens on Android TV; Fire TV graceful | Review §1 |
| FR-52 | Sideload updates: user-triggered "Check for updates" → static `version.json` + signed SHA-256 → install intent; no auto-download/first-run call | P1 | v1.1 only | Tampered APK reject | Review §3 |
| FR-53 | **No hardcoded string from W1**, all user-facing strings in resources (structure only) | P0 | W1 | Pseudolocale test pass | Review §3 |
| FR-53b | `ur` (RTL) translation | P1 | v1.1 | RTL layout + 10-foot sizes | Review §3 |
| FR-54 | Find-in-page (D-pad friendly) | P1 | v1.1 only | Highlight + next/prev | E Q4 |

> **Legend check:** FR-47/51/52/54 and `ur` are **nowhere in the W1–W16 roadmap** — all in v1.1. FR-41b is also P1.

---

## 2. Non-functional requirements

| ID | Metric | Target | Measurement |
|---|---|---|---|
| NFR-01 | **Total PSS = app + WebView renderer + GPU + filter-list in-memory set** | **≤250MB idle with 10 tabs** (1 active + 1 standby), ≤400MB 1080p HLS (2GB device), ≤300MB peak (1GB device). Final after W0 baseline | `dumpsys meminfo` all PIDs + `gfxinfo` + filter-set delta |
| NFR-02 | Cursor pacing | ≥55fps, no >32ms frame | Choreographer/Perfetto |
| NFR-03 | Cold start | <2s | `reportFullyDrawn()` |
| NFR-04 | Ad-block overhead | <1ms/request p95 | instrumented callback |
| NFR-05 | **Two separate metrics:** (a) **internal quality target = user-perceived crash rate ≤0.3%** (`gms`, Play vitals); (b) `nogms` = opt-in ACRA **sample** crash-free sessions (not a population claim). **1.09% / 0.47% / 8% = Play penalty floors, NOT TARGETS** [S3a] | ≤0.3% · ACRA opt-in labeled | Play Console + self-hosted ACRA |
| NFR-06 | 30-min scripted LMK session: 10 tabs → 3 loads → 10min 1080p → Home/restore x3 → BT sleep x10 + `chrome://crash` 2 WebViews | **0 kills, 0 app exits** | `W0/protocols.md` |
| NFR-07 | minSdk **26** (A-22) · targetSdk **36** [S1] | Gradle + Play Console | — |
| NFR-08 | **One single size target, both flavors:** APK ≤20MB (Media3 bundled) — no DFM/split target | `apkanalyzer` | — |
| NFR-09 | D-pad-only coverage 100% | TalkBack + audit | — |
| NFR-10 | Permissions only from the **Section 4** allow-list (including `CAMERA`, `RECORD_AUDIO`, FGS types, `uses-feature`) | Manifest diff in CI | — |
| NFR-11 | **Zero first-run network calls from app code** — default favicons bundled (FR-37), filter list bundled (FR-17), Safe Browsing opt-in/`gms`/default-OFF. OS/WebView components excluded, documented in A-18 | 0 | mitmproxy |
| NFR-12 | No crash on old WebView | `WebViewFeature` guards | — |

---

## 3. Architecture & decisions

```
UI (Compose for TV, Single Activity) → InputController → Domain
  TabManager(Room: TabState + nav-history) · AdBlockEngine · ServiceWorkerGuard
  RendererRecovery (every WebView instance) · MediaSniffer(P1)
→ BrowserEngine (interface) → SystemWebViewEngine [P2: GeckoViewEngine]
→ Room+FTS4 · DataStore · OkHttp · Media3 (bundled, both flavors) · ACRA(nogms)
```

**Stack:** Kotlin · Coroutines/Flow · Compose for TV · Single Activity · MVVM/MVI · Hilt · `androidx.webkit` · Room/DataStore · OkHttp · Media3 (bundled) · `WebViewAssetLoader` · ACRA (opt-in, self-hosted). Do not copy AOSP `Controller`/`TabControl`/`PieMenu`; **TV Bro = code reference + competitor**.

| # | Decision | Reason / revisit |
|---|---|---|
| D-01 | v1 = System WebView. Android does not let an app ship its own *system WebView provider* — **but an app can bundle its own engine (GeckoView)** (TV Bro/TV Akhi) | P2 gate: uBlock-grade demand or ≥3 top sites break |
| D-02 | Engine abstraction mandatory | P2 path of D-01 |
| D-03 | Permissive-only curated hosts subset first; EasyList/Rust only when the benchmark/p95 is a bottleneck | A-17 license result; re-check before v2 Pro |
| D-04 | No backend/account/telemetry/IAP in v1 | v2 separate decision |
| D-05 | PiP is a bonus; state-restore + renderer-recovery are the real fix | Device matrix |
| D-06 | No Pie Menu, HUD + long-press | — |
| D-07 | No DRM bypass / Netflix-in-WebView / **Google-OAuth UA bypass** / YouTube-ad-block | Policy [S3][S16][S17] |
| D-08 | `nogms` from day one; **Google TV + AOSP primary, legacy Fire OS secondary** | Vega + Amazon policy |
| D-09 | `configChanges` lock workaround; durability via FR-13 + FR-43 | A-01 |
| **D-10 (revised)** | **Media3 bundled in both flavors.** DFM/SplitCompat/two packaging paths save only 2–4MB and add a lot of complexity [S28] | — |
| D-11 | minSdk 26 proposal (`onRenderProcessGone` API 26+, ServiceWorker, PiP; TV Bro `minAPI 26` [S29]) | A-22 |
| **D-12 (new)** | Google sign-in unsupported + honest message; UA for layout only | [S16][S17][S18] |
| **D-13 (new)** | Safe Browsing default OFF = conscious privacy↔security tradeoff → founder decision (`PRD` 11) | A-18 |

---

## 4. ⚠️ Permissions allow-list (canonical — full fix)

**Declare (manifest):**

| Permission / declaration | For what | Note |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | pages, filter mirror (P1) | — |
| `FOREGROUND_SERVICE` | base | — |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | **FR-16 MediaSession/PiP (P1)** | Play Console FGS declaration form + demo video [S3b] |
| `FOREGROUND_SERVICE_DATA_SYNC` | **FR-31 fallback only** | Android 15: 6h/24h cap, `onTimeout()` [S26][S27]; primary = user-initiated data transfer job |
| `POST_NOTIFICATIONS` (API 33+) | download/playback notification | No shade on TV → **progress in-app** (FR-31) |
| `CAMERA` | FR-48 `onPermissionRequest` video capture | **`<uses-feature android:name="android.hardware.camera" android:required="false"/>` mandatory**, otherwise Play TV devices will be filtered out |
| `RECORD_AUDIO` | FR-48 audio capture + (P2) direct `SpeechRecognizer` | `uses-feature microphone required=false`; not needed for `RecognizerIntent` |
| `<uses-feature android:name="android.hardware.touchscreen" android:required="false"/>`, leanback launcher, 320×180 opaque banner | TV | [S4][S5][S6] |

**Never:**
- `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` — **removed**. File upload goes through SAF `ACTION_OPEN_DOCUMENT`, which needs no permission; Play photo/video policy asks for a declaration + justification [S30].
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` — **geolocation unsupported in v1**; "runtime if a site asks" was impossible without a manifest declaration → contradiction resolved. (To add geolocation in P1: declare both + runtime prompt + the FGS location type separately.)
- `GET_ACCOUNTS`/`USE_CREDENTIALS`/`MANAGE_ACCOUNTS`, contacts/profile, NFC, `WRITE_SETTINGS`, sync settings, wallpaper, launcher shortcut, `com.android.browser.permission.*`, `WRITE_EXTERNAL_STORAGE`, `ACCESS_WIFI_STATE`, `WAKE_LOCK` (`FLAG_KEEP_SCREEN_ON` is enough), `REQUEST_INSTALL_PACKAGES` on `gms`.
- **No `FOREGROUND_SERVICE_SPECIAL_USE` / no FGS for FR-39** — the phone-remote server is bound only to the foreground Activity (FR-39).

**NFR-10 CI rule:** block the merge of any permission/uses-feature outside the allow-list above. Prepare the Play Console FGS declaration form (description + user-impact + **video**) in W13–14, [S3b].

---

## 5. Security / privacy baseline

`onReceivedSslError` → `cancel()` + interstitial · HTTPS-first + "Not secure" · mixed content `NEVER_ALLOW` · `allowFileAccess/ContentAccess/UniversalAccessFromFileURLs=false` · `geolocationEnabled=false` (FR-48 honest message) · JS bridge only for our own origin + `WebMessageListener` allow-list · third-party cookies off · `WebViewAssetLoader` · confirm on `intent://`/`market://` + `setComponent(null)` · filename sanitize, no APK auto-open · `allowBackup=false`, `debuggable=false`, new signing key.

**Safe Browsing (NFR-11 conflict fix):** the GMS-based implementation needs up-to-date Play Services; M126+ makes real-time server checks [S31]. `gms` = **opt-in, default OFF** with `WebViewFeature.SAFE_BROWSING_ENABLE` guard + disclosure; `nogms` = fully disabled + "unavailable" note (HTTPS-first + SSL interstitial instead). **Tradeoff = founder decision 13.** Actual behavior A-18.

**Google sign-in:** embedded WebViews are blocked by Google OAuth 2.0 policies (`disallowed_useragent`) [S16][S17][S18]. **No UA trick** — FR-56 honest message. The default desktop UA (FR-33) is for layout only and will not be used to bypass OAuth; guard on `accounts.google.com`.

**Data:** everything on-device. No first-run network call, device ID, or analytics by default. Crash: Play vitals (`gms`) + ACRA (`nogms`, opt-in, self-hosted, F-Droid-friendly); Crashlytics only as `gms` opt-in, not in the F-Droid build.

---

## 6. Traceability (complaint → FR)

| Complaints | FR |
|---|---|
| #1 | FR-14, A-01 |
| #2/#16/#26 | FR-41(P0), FR-39(P1 parity), FR-40(P2), FR-08 |
| #3/#10/#22 | FR-33(P0 layout-only), **FR-56 (OAuth policy)**, A-07 |
| #4/#7/#18/#20/#23 | FR-11…15, FR-43, NFR-01/05/06 |
| #5 | FR-30 |
| #6 | FR-06/07/15 |
| #8/#13/#21/#24 | FR-22…28, A-03 |
| #9/#17/#28 | FR-17/19/21/44/**45**/55, A-05 |
| #11 | FR-31/31b/32, A-09, A-21 |
| #12 | FR-27 |
| #14 | FR-04 |
| #15 | FR-02/10/46 |
| #19 | FR-38 |
| #25 | `PRD` 5.2, A-20/A-25 |
| #27 | FR-34/39/41 |
| Review §2/§3 | FR-41b, FR-43, FR-13 nav-history, FR-17 license, FR-45, FR-47…54, FR-56, Section 4 |

---

### Sources (official; full list in `W0/procurement-and-sources.md`)
[S1] Play target API · [S2] closed testing · [S3] Play policy / [S3a] Android vitals / [S3b] FGS declaration · [S4–S6] TV form factor + quality + assets · [S16–S18] Google Identity embedded-WebView policy · [S21] StevenBlack README · [S22] AdGuard (YouTube ads) · [S23] `WebViewClient.onRenderProcessGone` · [S24][S25] ServiceWorkerController/Compat · [S26][S27] FGS changes/timeouts, user-initiated data transfer · [S28] Play Feature Delivery (why we avoided it) · [S29] TV Bro GitHub · [S30] Play photo/video permissions · [S31] Chromium Safe Browsing README.
