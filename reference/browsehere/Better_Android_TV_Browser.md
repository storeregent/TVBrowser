# A Better Android TV Browser than BrowseHere — Expert Answers
> Translated to English on 2026-12-04. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

First, an **important observation** that comes out of your findings, because it shapes all the other answers:

> **BrowseHere is actually not a new browser — it is a TCL fork of the AOSP Stock Browser (`com.android.browser` from Android 4.x).** The class names `Controller`, `TabControl`, `Tab`, `PieControl`, `PieMenu`, `BrowserProvider`, `Bookmarks`, `BrowserWebViewFactory` — these are all literally AOSP Browser class names. On top of it TCL added `MouseControl` for the TV remote, its own homepage and its own telemetry (`SubmitDataService`, `TCLUserCollection` SOAP services). Target SDK 23 and Min SDK 14 confirm this too.

This means:
- The AOSP Browser source is open under the Apache 2.0 license (`platform/packages/apps/Browser` — now deprecated). You can **study** it, but copying a 2012-era architecture would be a mistake.
- The reason it is the "best browser" is not its architecture, but that it comes **pre-installed** on TCL TVs and offers a basic cursor for the TV remote. Building something better than this is realistic.
- Another open-source reference is more useful: **TV Bro** (GitHub, Kotlin, WebView-based, cursor navigation, GeckoView optional). Study it for sure.

Now your questions:

---

## A. Architecture

### 1. Native Android + WebView, in modern Kotlin?

**Yes — this is the right decision**, but do not copy the AOSP Browser structure. Recommended stack:

- **Kotlin + Coroutines + Flow**
- **Single-Activity architecture** (multiple activities cause focus/back-stack problems on TV)
- **MVVM / MVI** — `TabManager`, `NavigationController`, `InputController` as separate layers
- UI: **Jetpack Compose for TV** (`androidx.tv.material3`) or Leanback. Compose for TV is now stable and its focus handling is modern. The WebView will be embedded inside an `AndroidView`.
- DI: **Hilt**
- `androidx.webkit` library — to use modern WebView features in a backward-compatible way

The most important design rule: **keep the WebView behind an interface (`BrowserEngine`)** — the tab UI, tabs, history, ad-block all talk to that interface. This reduces the risk in Question 2.

### 2. Is the System WebView sufficient, or a custom Chromium?

**Start with the System WebView.** Comparison:

| Option | Pros | Cons |
|---|---|---|
| **System WebView** | APK 5–15 MB, hardware video decode, Widevine DRM automatic, auto-update from the Play Store (on GMS devices), zero build complexity | The version is not in your control; on cheap AOSP boxes it is old (Chromium 70–90) and non-updatable; some APIs limited (e.g. request initiator in `shouldInterceptRequest`) |
| **GeckoView (Mozilla)** | Full engine control, extensions (uBlock Origin!) support, consistent version | APK +70–90 MB, not officially supported on TV, weak DRM/hardware decode integration, memory heavy — a problem on 1–2 GB RAM boxes |
| **Custom Chromium build** | Total control | Build infra, 100+ MB APK, maintenance nightmare — realistic only for big companies |

Practical plan: **Phase 1 WebView**, keep an engine abstraction, and if needed in the future add GeckoView as an optional "advanced engine" module (TV Bro does exactly this).

### 3. WebView engine updates in the future?

This is not in your hands, but it can be managed:
- **Google TV / certified devices** — the WebView keeps updating from the Play Store (Chromium ~monthly). You do not need to do anything.
- **Fire TV** — Amazon ships its own WebView, and it updates too.
- **AOSP cheap boxes** — stuck. Here all you can do is: detect the version with `WebViewCompat.getCurrentWebViewPackage()`, show a warning + an "Update Android System WebView" link if it is very old, and degrade features gracefully with `WebViewFeature.isFeatureSupported()`.

You can **not** bundle your own WebView — Android allows only a system-approved WebView provider.

---

## B. Android TV Experience

### 4. Best architecture for remote navigation + mouse pointer

This is the area where you can be clearly better than BrowseHere. **Two modes + a unified `InputController`:**

**Mode 1 — Virtual Cursor (default, like BrowseHere but better):**
- An overlay `View` in which the cursor is drawn, on top of the WebView
- Cursor moves on D-pad press — an **acceleration curve** is mandatory (speed increases on hold; otherwise dragging the cursor across a 1080p screen is torture)
- OK button → dispatch a synthetic `MotionEvent` to the WebView (`ACTION_DOWN` + `ACTION_UP`, `TOOL_TYPE_MOUSE` or touch)
- **Auto-scroll** when the cursor gets close to the screen edge
- **Long-press OK** → scroll mode or context menu
- Fade out when the cursor is idle for 3–4 seconds

**Mode 2 — Spatial / Focus Navigation (jump between links):**
- Inject JavaScript to select focusable elements (`a`, `button`, `input`, `[tabindex]`) according to the D-pad direction — as Smart TV browsers (Tizen/webOS) do
- Much faster than the cursor on text-heavy sites and forms
- Chromium's `--enable-spatial-navigation` flag is not available in WebView, so it must be implemented yourself (TV Bro and some Android TV browsers do this)

**Common layer:**
- Intercept all keys in `Activity.dispatchKeyEvent()`
- Also support a real USB/Bluetooth mouse, air mouse and gamepad (detect via `InputDevice.getSources()`)
- Media keys (Play/Pause) → control the page's `<video>` via JS
- Back key priority: exit fullscreen video → close popup/menu → WebView `goBack()` → close tab → exit app
- Give special attention to the **on-screen keyboard** — text input is the biggest pain point on TV. Build your own optimized URL/search entry screen that shows suggestions.

### 5. Is a custom Pie Menu necessary?

**No.** The pie menu is a 2012 UI pattern from the AOSP Browser; TCL simply kept it. Modern alternative:
- An **overlay toolbar** that appears on the Menu key / moving the cursor to the top / Back-hold: URL bar, back/forward, tabs, bookmarks, zoom, desktop-mode toggle, settings
- A small radial/quick-action popup on **long-press OK** (context actions: open in new tab, copy link, download) — this is optional

The one benefit of the pie menu was that it worked on remotes with few buttons — you can get that benefit from the toolbar + long-press as well.

### 6. Supporting different manufacturers / remotes

Fragmentation is real. Rules:
- **Normalize key codes:** `KEYCODE_DPAD_CENTER`, `KEYCODE_ENTER`, `KEYCODE_NUMPAD_ENTER`, `KEYCODE_BUTTON_A` → all "select"
- **Do not assume a Menu key** — the Google TV reference remote (Chromecast) and the Fire TV remote have no Menu. Every action must be reachable with D-pad + OK + Back.
- Colored buttons (RED/GREEN/YELLOW/BLUE), channel up/down, page up/down → shortcuts (configurable)
- Provide a **key remapping settings** screen — the user sets "Blue button = new tab" themselves
- Manifest: `<uses-feature android:name="android.hardware.touchscreen" android:required="false"/>`, `android.software.leanback`
- **No-GMS build variant** (for Fire TV + AOSP boxes) — keep the Play Services dependency optional
- Test matrix: Chromecast with Google TV (2 GB RAM — memory discipline test), Nvidia Shield, Xiaomi Mi Box/Stick, Fire TV Stick (4K + Lite), Sony/TCL/Hisense built-in Google TV, one cheap AOSP box, and the Android TV emulator API 30–34

---

## C. Video Playback

### 7. Is WebView sufficient for HTML5 video + fullscreen?

**Mostly yes**, with caveats:
- HTML5 `<video>` hardware decode (MediaCodec) is automatic in WebView
- Implement `onShowCustomView` / `onHideCustomView` properly: hide system UI, `FLAG_KEEP_SCREEN_ON`, put the custom view in a full-screen container, forward media keys
- Set `mediaPlaybackRequiresUserGesture = false` (autoplay)
- **DRM:** WebView supports EME + Widevine (via MediaDrm), but many sites (Netflix, Prime, Hotstar) block the browser through **User-Agent/device detection** or give only SD. This is a service-policy limitation, not an engine one — no TV browser can break it.
- **YouTube:** the desktop site runs in WebView; `youtube.com/tv` works with some UAs but Google restricts it regularly — do not depend on it.
- Add **Picture-in-Picture** (Android 8+) for video — this is a differentiator among TV browsers

### 8. Integrate Media3/ExoPlayer?

**Yes, but in the right role.** ExoPlayer cannot replace the page's video inside the WebView. Its role:
1. **Direct media URLs** — when a `.mp4`, `.mkv`, `.m3u8`, `.mpd` is clicked or a video MIME arrives in `onDownloadStart` → open it in a native ExoPlayer screen (WebView does not handle HLS well)
2. **"Play in native player" / video sniffing** — detect the page's `<video>` src and play it in the native player (a Puffin TV, TV Bro style feature; users like it a lot because seek/subtitles/audio-track control is better in a native player)
3. **Local files** (USB) playback

Size impact ~2–4 MB. It can also be made a **dynamic feature module**.

### 9. Codecs, DRM, streaming formats

- **Codecs:** Depend on the device's MediaCodec — HEVC/VP9/AV1 are hardware-dependent. Read capabilities from `MediaCodecList` and show a clear "Unsupported codec" message. Do not bundle software decoders (TV CPUs are weak).
- **DRM:** `FrameworkMediaDrm` (ExoPlayer) for Widevine — automatic in WebView. L1 vs L3 depends on the device. **Never attempt a DRM bypass** — Play policy and legal issue.
- **Streaming:** HLS/DASH → native ExoPlayer support. Provide subtitles (WebVTT/SRT) and an audio track selection UI.
- **Fallback:** Always keep an "Open with" intent (VLC, MX Player, Kodi) available.

---

## D. Browser Features

### 10. Efficient architecture for multiple tabs

TV devices have 1–2 GB RAM and each WebView instance can take 50–150 MB. Therefore:
- Keep the tab model (URL, title, favicon, thumbnail, saved state) in a **`TabManager`** — the WebView instance is an *optional* part of the tab
- Keep **only 2–3 WebViews live** (current + recently used). For the other tabs save `webView.saveState(bundle)` + a screenshot thumbnail and `destroy()` the WebView
- Lazy restore on tab switch (`restoreState`) — the user sees the thumbnail at once, the page loads in the background
- Aggressive eviction on `onTrimMemory()`
- `onPause()` + `pauseTimers()` on background tabs
- A single `FrameLayout` container in which the WebView is swapped — no ViewPager/multiple containers
- A max tabs limit (8–12) and a grid-style tab switcher with D-pad focus

### 11. Storage for bookmarks, history, downloads

- **Room (SQLite)** — bookmarks (with folders), history (with FTS4 full-text search so URL bar suggestions are fast), downloads metadata
- **DataStore** — settings
- Favicons/thumbnails → files in `cacheDir`, only the path in the DB
- **Downloads:** The system `DownloadManager` works on TV but its UI is not accessible. Better: your own downloader (OkHttp + Foreground Service + notification + resume support) or WorkManager. Files in `MediaStore.Downloads` (API 29+) or an app-specific dir. Build your own Downloads screen.
- Bookmarks export/import (HTML Netscape format + JSON) — users get a backup even without sync

### 12. Ad blocking — the reliable way

This can be the biggest differentiator. Implementation:
- **Network-level blocking:** match every request against the filter in `shouldInterceptRequest()`; if blocked, return an empty `WebResourceResponse`
- **Filter lists:** parse EasyList + EasyPrivacy (ABP syntax); at the start a **hosts-based list** (e.g. StevenBlack) is simpler and covers 70–80% of ads
- **Matching engine performance is critical:** `shouldInterceptRequest` arrives on the IO thread and needs <1 ms per request. Keep rules in a compiled/trie structure, load at startup, weekly remote update (mirror the lists on your own CDN/GitHub)
- **Cosmetic filtering** (element hiding): `shouldInterceptRequest` cannot do it — inject CSS rules via `evaluateJavascript`, or use `WebViewCompat.addDocumentStartJavaScript()` (where supported) so there is no flicker
- **Limitation:** WebView does not reliably report the request's initiator/first-party — treat the current page URL as the first party and approximate `$third-party` rules
- Existing options: eyeo's adblock-android SDK (heavy), or Brave's `adblock-rust` via JNI (fast, but needs a native build). Building your own lightweight Kotlin engine is realistic.
- Provide a per-site whitelist and a blocked count indicator
- Check licenses (EasyList CC BY-SA/GPL)

### 13. Incognito / Private browsing

Here WebView has a big limitation: **`CookieManager` and storage are process-wide globals.** Solutions:
1. **Best (modern):** the `androidx.webkit` **Profile API** (`ProfileStore`, `WebViewFeature.MULTI_PROFILE`) — a separate cookie jar/storage in the same process. Available on new WebView versions.
2. **Fallback (old devices):** run incognito tabs in a **separate Android process** (`android:process`), set `WebView.setDataDirectorySuffix("incognito")` in that process, and delete the data directory on process exit
3. In both cases: no saving to history/bookmarks, `setSaveFormData(false)`, cache clear on close, tab thumbnails memory-only, optional `FLAG_SECURE`

Also provide a "Clear data on exit" option in normal mode.

---

## E. Backend and Costs

### 14. Is a completely offline/local architecture possible?

**Yes, absolutely.** All of TCL's endpoints (user collection, user logs, favorites web-service, homepage zip, nav config) were for **telemetry and remote-config** — not needed for the browser's core functionality. Your browser needs the network only for these things:
- Web pages (obviously)
- Filter list updates — static files (free hosting)
- Search suggestions — directly from the search engines' public suggest endpoints (Google `suggestqueries.google.com`, DuckDuckGo `duckduckgo.com/ac/`, Bing) — optional and user-selectable
- App updates — Play Store/Amazon Appstore

No account, no server-side user data. Better privacy, and a lower compliance burden too.

### 15. Search, voice, homepage — paid APIs?

**No:**
- **Search:** just build the URL — `https://www.google.com/search?q=...`. Offer Google/Bing/DuckDuckGo/Brave/Startpage options. No API key.
- **Voice search:** Android `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` — free, handled by the Google app on GMS devices (this is what BrowseHere uses). Limitation: not available on Fire TV and non-GMS boxes → fallback: on-screen keyboard, or **Vosk** (offline, open-source, ~40–50 MB model, optional download) if you are serious.
- **Homepage:** local HTML (via WebViewAssetLoader) or a pure Compose speed-dial. No need to replicate BrowseHere's obfuscated/eval-packed JS.

Actual costs: Google Play developer account $25 (one-time), Amazon Appstore free, optional domain/CDN ~$10–15/year.

### 16. Build our own lightweight backend?

**Not at the start.** When it is needed, keep it **static/serverless**:
- Static JSON config (default search engines, featured sites, filter list URLs, announcements) → GitHub Pages / Cloudflare Pages (free)
- Filter list mirror → same
- Crash reporting → Firebase Crashlytics (free) or Sentry — opt-in
- If bookmark sync is needed in the future, think about a server then (or use the Google Drive app-data folder — no server)

Principle: **config-driven app, zero user data collection by default.**

### 17. Alternatives to the TCL backend integrations

| TCL component | Purpose | Your alternative |
|---|---|---|
| `TCLUserCollection/*WebService` (SOAP) | User registration, logs, favorites upload | Nothing / opt-in anonymous analytics |
| `SubmitDataService` | Telemetry | Crashlytics (opt-in) |
| `browserZip.zip` / `LocalPageDownloadService` | Remote homepage update | In-app assets + static JSON config |
| `findPageConfig` (my7v) | Search/nav config | Local defaults + static JSON |
| `com.tcl.tvmanager`, `android.tclwidget`, `com.tcl.tvos.addon` | TCL TV hardware hooks (volume, picture mode, etc.) | Standard APIs: `AudioManager`, PiP, `WindowInsets`; these TCL libs are not needed |

---

## F. Security and Compatibility

### 18. Unnecessary permissions

BrowseHere's list is from the Android 4.x era. For a modern browser:

**Remove (unnecessary / deprecated / Play policy risk):**
`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` (no GPS on TV; if wanted, only at runtime when a site asks), `GET_ACCOUNTS`, `USE_CREDENTIALS`, `MANAGE_ACCOUNTS`, `READ_CONTACTS`, `READ_PROFILE`, `NFC`, `WRITE_SETTINGS`, `READ/WRITE_SYNC_SETTINGS`, `SET_WALLPAPER`, `com.android.browser.permission.*` (no longer exists), `INSTALL_SHORTCUT`, `WRITE_EXTERNAL_STORAGE` (API 29+ scoped storage), `ACCESS_WIFI_STATE` (not needed)

**Keep:**
`INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` (downloads, Android 14), `POST_NOTIFICATIONS` (Android 13+), `WAKE_LOCK` (or just `FLAG_KEEP_SCREEN_ON` — no permission needed), `RECORD_AUDIO` only if you use `SpeechRecognizer` directly (not needed for RecognizerIntent), `READ_MEDIA_*` only for the file upload feature

Extra permissions can cause a rejection in Play Store review.

### 19. HTTPS, certificates, cookies, data security

- **SSL errors:** in `onReceivedSslError`, **default `handler.cancel()`** + an interstitial that shows the user the details. Never a blanket `proceed()` — the Play Store rejects it.
- **HTTPS-first mode:** try `https://` first; if it fails, `http://` with a "Not secure" indicator. Mixed content: `MIXED_CONTENT_COMPATIBILITY_MODE` or `NEVER_ALLOW`.
- **WebView settings hardening:** `allowFileAccess=false`, `allowFileAccessFromFileURLs=false`, `allowUniversalAccessFromFileURLs=false`, `allowContentAccess=false`, `geolocationEnabled=false` (default). No `file://` for the local homepage — use **`WebViewAssetLoader`** (`https://appassets.androidplatform.net/`).
- **JavaScript bridges:** `@JavascriptInterface` only on your own pages and with an origin check; communication with sites via `WebMessageListener` with an allowed-origins list
- **Safe Browsing:** `setSafeBrowsingEnabled(true)` + handle `onSafeBrowsingHit` (on GMS devices)
- **Cookies:** third-party cookies off by default (`setAcceptThirdPartyCookies(false)`), `CookieManager.flush()` on pause
- **Intent/URL handling:** in `shouldOverrideUrlLoading` auto-load only `http/https`; user confirmation for `intent://`, `market://` etc.; after `Intent.parseUri`, `setComponent(null)`, `setSelector(null)`, and only exported activities — to avoid intent-scheme hijacking
- **Downloads:** sanitize filenames, no APK auto-open, show a warning
- **Passwords:** WebView has no password manager; if you build one, use Android Keystore + EncryptedSharedPreferences — otherwise skip this feature
- **App-level:** `allowBackup=false` (or exclude WebView data), `debuggable=false`, `usesCleartextTraffic` is unavoidable for a browser but keep your own config endpoints HTTPS-only
- **Signing:** your own new key, use Play App Signing (BrowseHere's SHA1withRSA cert is irrelevant)

### 20. Modern Android TV / Google TV compatibility

- **targetSdk 34/35** (Play requirement), **minSdk 23** is practical (Android 6; WebView updatable; devices below this are negligible)
- Manifest: `LEANBACK_LAUNCHER` category, TV banner (320×180), `touchscreen required=false`, `leanback required=true` (TV-only) or `false` (if phones are also targeted)
- Follow the **Google TV quality checklist**: the whole app navigable with the D-pad only, overscan-safe margins (~5%), 10-foot UI text sizes, focus always visible
- **Memory:** test with Chromecast with Google TV (2 GB) and Fire TV Stick Lite (1 GB) as the baseline — tab eviction will be proven here
- **Rendering:** WebView gives a default mobile UA + small viewport, which looks odd on TV. Keep a default **desktop UA + ~1280px viewport width**, with a per-site toggle. Even on 4K TVs WebView renders at 1080p density — offer an option to adjust `textZoom`
- **Fire TV:** separate build flavor (no GMS), Amazon Appstore submission, test Fire OS 7/8 (Android 9/11 based)
- **Android 13/14 changes:** notification permission, foreground service types, `BroadcastReceiver` export flags
- Support **PiP** and **Leanback accessibility (TalkBack)**
- `WebViewFeature.isFeatureSupported()` before every advanced WebView API — no crash on old WebView, graceful degrade

---

## Summary: Recommended Stack + Priority

**Stack:** Kotlin · Compose for TV · Single Activity · System WebView via `BrowserEngine` interface · `androidx.webkit` · Room + DataStore · Media3 (optional module) · OkHttp (downloads/filter updates) · Hilt · No mandatory backend.

**Where you will be clearly better than BrowseHere:**
1. Cursor acceleration + spatial navigation + proper on-screen URL/search entry (biggest UX win)
2. Built-in ad blocking (BrowseHere has none at all)
3. Real tab management with memory discipline
4. Native player for direct streams + PiP
5. Incognito, HTTPS-first, modern security defaults
6. Minimal permissions, zero telemetry — privacy as a selling point
7. Works on Google TV, Fire TV, and generic boxes — without TCL-specific libraries

**Suggested build order:** Core shell + WebView + cursor/D-pad input → URL entry/search → tabs with eviction → bookmarks/history → downloads → ad block (hosts list first, EasyList later) → incognito → Media3 player → voice → polish/compat testing.

If you want, as the next step I can write a concrete Kotlin design/skeleton for the `InputController` (cursor + spatial nav) or the `TabManager` (WebView eviction) — these two are the components that make or break a TV browser.