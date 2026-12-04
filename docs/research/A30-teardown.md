# A-30: Public-Source Teardown of TV Bro and mrowser

| Field | Value |
|---|---|
| Brief | `reports/W1/briefs/W1-0_AGENT_PROMPTS.md` §4 (A-30). Authorised under `reports/W1/W1_START_PLAN.md` v2, step 0.5 (optional, runs in parallel) |
| Scope | Documents only. **This does not reopen D-1** (`reports/W0/D1_DEFERRAL_RECORD.md`) |
| Method | Desk study of public sources only: the GitHub repos at a fixed tag, GitHub release pages, GitHub issues, the Google Play listing and the Data safety page. **No one was contacted. No device was used. No APK was installed.** |
| Code rule | TV Bro is **study only** (F-13). Its licence is custom (GitHub reports `NOASSERTION`). **No TV Bro code is copied here.** This file has file-path citations and one-line paraphrases only. mrowser is MIT, but nothing from it is copied either |
| Date read (all sources) | **2026-12-04** (UTC) |
| Snapshot read | TV Bro **v3.1.1**, tag `v3.1.1`, commit `4cc2040d09375a54d5a078e281e7abebfd749d88`. mrowser **v1.5.0**, tag `v1.5.0`, commit `1639d3a5ddf8dd5e7cc9b7c736524ddd3ad39a52` |
| Statuses | AGENTS.md §6: PASS · FAIL · BLOCKED · NOT TESTED · UNVERIFIED. "unknown" is used in matrix cells, as the brief allows |

> **What "PASS (source)" means here:** the claim is read directly in a primary public source: the app's own repo at the stated tag, its own release page, or its own store listing. It is **not** a device test. Every claim about runtime behaviour (smoothness, A/V sync quality, memory, crash recovery that actually works) stays **NOT TESTED**. Where the only source is a secondary page, user text or a store blurb, the claim is marked **UNVERIFIED**.

---

## 0. Source register

All sources were read on 2026-12-04. Code links point to the exact tag, so the line numbers stay valid.

**TV Bro** (`truefedex/tv-bro`, app id `com.phlox.tvwebbrowser`)

| ID | Source | What it shows |
|---|---|---|
| T1 | https://github.com/truefedex/tv-bro/blob/v3.1.1/gradle/libs.versions.toml (L2–5, L14, L23, L26) | `android-minSdk = "24"`, `targetSdk = "37"`, `compileSdk = "37"`; androidx.webkit 1.18.0; GeckoView 157; Media3 1.11.1 |
| T2 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/build.gradle.kts (L58–95) | Flavor dimensions `appstore` (generic / google / foss) × `webengine` (geckoIncluded / geckoExcluded). `geckoIncluded` has `applicationIdSuffix = ".gecko"` ("a separate app: it can be installed next to the WebView one") and `minSdk = 26`. The `google` flavor turns PiP off and turns built-in auto-update off |
| T3 | https://github.com/truefedex/tv-bro/blob/v3.1.1/latest_version.json | v3.1.1 is versionCode 87, plus the changelog history. The previously read update feed gives minAPI 24 and minAPI 26 for `geckoIncluded` |
| T4 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/webengine/webview/WebViewEx.kt (L551–556) and `.../webview/WebViewWebEngine.kt` (L479–489) | `onRenderProcessGone` is overridden and returns `true`. The engine leaves fullscreen, drops and destroys the dead view, and shows a crash page in a new view. A background tab gets a new view, restored from its saved state, when it is shown |
| T5 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/net/dns/DohResolver.kt and `.../net/dns/DnsRelay.kt`, `LocalSocksRelay.kt`, `DotTransport.kt` | DoH (RFC 8484) resolver. WebView has no DNS setting, so its traffic goes through an in-process local SOCKS5 relay that resolves through the chosen DoH server. A DoT transport also exists |
| T6 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/send/LocalSendServer.kt (L27–38), `CloudInbox.kt` (L17–26), `SendLinks.kt` (L6–11), `LegacySync.kt` (L8–11) | "Send to TV Bro": a plain-HTTP LAN server on the TV ("The traffic is not encrypted"). It accepts `POST /text` (opened as if typed into the address bar) and `PUT /file` (saved as a download). A cloud inbox in Firebase Realtime Database via REST lets pages on `tvbro.phlox.dev/send` reach the TV from any network, through a QR code or short code. The **phone sync of the 3.0 betas has been removed** (only migration code is left) |
| T7 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/activity/main/UiModeSelector.kt (L25–37), `PhoneShell.kt`, `TvShell.kt` | **One APK** picks a TV shell or a touch (phone/tablet) shell at runtime, from the UI mode, the leanback feature and the touchscreen |
| T8 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/activity/main/VideoModeController.kt (L13–23) | "Video mode" for fullscreen page video: the cursor hides; Left/Right seek (held = accelerating); OK plays/pauses; Up gives the cursor back; Back leaves fullscreen; media keys keep working; an OSD seek bar is shown |
| T9 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/activity/main/PlayerChoice.kt (L7–22), `.../player/PlayerTracks.kt` (L11–20), `.../player/NativePlayer.kt` (L107, L251–255), `.../player/FrameRateSwitcher.kt` (L6–11), `.../activity/main/PageVideoHintController.kt` | Built-in Media3 player. Rules switch a fullscreen page video to it unless the video is DRM, too short, or has no known stream. The menu has quality, audio track and subtitles (page subtitle files plus CEA-608/708). The display mode switches to the video's frame rate. PiP is supported (generic/foss flavors) |
| T10 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/utils/ExternalVideoPlayer.kt (L10–21) | "Open in a video player app" via the Android chooser. It passes Referer, User-Agent, cookies and the title in the extras that MX Player and Just Player read |
| T11 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/browser/adblock/FilterListCatalog.kt (L9–18) and https://github.com/truefedex/tv-bro/tree/v3.1.1/adblock | Own ad-block module with an ABP-syntax parser. Lists: EasyList, EasyPrivacy, one regional list, and a custom list URL |
| T12 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/AndroidManifest.xml (L8–23, L139, L149) | Permissions: POST_NOTIFICATIONS, RECORD_AUDIO, MODIFY_AUDIO_SETTINGS, WAKE_LOCK, ACCESS_COARSE_LOCATION, CAMERA, READ/WRITE_EXTERNAL_STORAGE (write ≤29), REQUEST_INSTALL_PACKAGES, FOREGROUND_SERVICE + FOREGROUND_SERVICE_DATA_SYNC, QUERY_ALL_PACKAGES, WRITE_EPG_DATA (home channels). `supportsPictureInPicture` depends on the flavor; there is a `dataSync` FGS |
| T13 | https://github.com/truefedex/tv-bro/blob/v3.1.1/PRIVACY.md (updated 2026-11-10) | "The current version … **does not transmit analytics or usage data**". Older releases may have had Firebase Crashlytics. Search suggestions go to the chosen engine (Google by default) |
| T14 | https://github.com/truefedex/tv-bro/blob/v3.1.1/app/src/main/java/com/phlox/tvwebbrowser/webengine/webview/SiteViewUserAgent.kt (L88), `.../browser/TabFilesStore.kt` (L51–62), `.../res/values/strings.xml` (L181, L412–413, L467) | `accounts.google.com` gets the mobile view. Tab state is saved and restored from files. Per-site settings cover "View, zoom, ad and popup blocking". There is a direct navigation mode (keys go to the page, cursor hidden) |
| T15 | Releases: https://github.com/truefedex/tv-bro/releases/tag/v3.1.1, …/v3.1.0, …/v3.0.5, …/v2.1.4 (GitHub API) | v3.1.1 and v3.1.0 are both published **2026-12-01**. v3.1.0 is the first release with DoH and the kids profile behind a PIN. v3.0.5 brought the redesign, the Gecko variant split into a separate app, the TV ad blocker, resumable downloads and the embedded player. v2.1.4 (published 2026-04-15) added the "Contextual menu on long press", "Direct navigation mode" and "Dropped Android 7.x support (only GeckoView-containing build)" |
| T16 | https://play.google.com/store/apps/details?id=com.phlox.tvwebbrowser | **3.7★, 9.8K reviews; 5M+ downloads**; TV-device rating 3.6 (2.41K). Updated Dec 1, 2026. The blurb says: "now there's also a version for phones, with support for tabs and bookmarks exchange". A separate listing exists for "TV Bro (GeckoView version)", `com.phlox.tvwebbrowser.gecko` |
| T17 | https://play.google.com/store/apps/datasafety?id=com.phlox.tvwebbrowser | "No data shared with third parties". **Collected: App interactions (Analytics), Crash logs (Analytics).** "Data can't be deleted" |
| T18 | https://api.github.com/repos/truefedex/tv-bro (and the issues endpoint) | Licence `NOASSERTION`; 1975 stars; 114 open issues; last pushed 2026-12-01 |

**mrowser** (`m-salehi-v/mrowser`, app id `net.mrowser`)

| ID | Source | What it shows |
|---|---|---|
| M1 | https://github.com/m-salehi-v/mrowser/blob/v1.5.0/README.md | Sideload-only Android TV browser. It sniffs HLS, DASH and plain video files and hands them to a native Media3 player "for correct A/V sync". Subtitles can be retimed live. D-pad virtual cursor. **"there are no tabs"**. Host-based ad-block (~90k hosts). Downloads. Desktop site and zoom per site. No Play Services. `minSdk 23`. A daily update check against GitHub |
| M2 | https://github.com/m-salehi-v/mrowser/blob/v1.5.0/app/build.gradle.kts (L17–24, L62–65) | compileSdk 36, **minSdk 23**, **targetSdk 34**, versionName 1.5.0. Media3 exoplayer, hls, dash and ui |
| M3 | https://github.com/m-salehi-v/mrowser/blob/v1.5.0/app/src/main/AndroidManifest.xml (L3–21) | Permissions: INTERNET, WRITE_EXTERNAL_STORAGE (≤28), REQUEST_INSTALL_PACKAGES. Leanback and touchscreen both `required="false"` |
| M4 | https://github.com/m-salehi-v/mrowser/blob/v1.5.0/app/src/main/kotlin/net/mrowser/stream/SniffingWebViewClient.kt (L116–120) and `.../MainActivity.kt` (L279–285) | `onRenderProcessGone` is implemented; the activity removes the dead WebView and records the crashed URL |
| M5 | https://github.com/m-salehi-v/mrowser/blob/v1.5.0/THIRD-PARTY-NOTICES.md (L3–14) | The bundled block lists **oisd small** and **HaGeZi Pop-Up Ads** are **GPL-3.0**, inside an MIT app |
| M6 | https://github.com/m-salehi-v/mrowser/blob/v1.5.0/LICENSE and https://api.github.com/repos/m-salehi-v/mrowser | **MIT** confirmed. Created 2026-06-18; 84 stars; latest release v1.5.0 (2026-11-14); last pushed 2026-12-03 (dependabot PRs) |
| M7 | https://github.com/m-salehi-v/mrowser/issues?q=is%3Aissue | 12 issues in total; 1 open (#65) |

**Not reachable:** Reddit (`https://www.reddit.com/r/AndroidTV/search/?q=tv+bro`) returned **HTTP 403** to the fetch tool, so Reddit is **BLOCKED** for this study and no Reddit claims are made. XDA was not tried.

---

## 1. Feature matrix: TV Bro v3.1.1 vs mrowser v1.5.0 vs our PRD v1.2 P0

Cells cite the source IDs above, all read on 2026-12-04. Our column cites `docs/technical/TECH_SPEC_v1.2.md` §1 (P0 rows). Every competitor cell is source-read only and is **NOT TESTED** on a device.

| Row | TV Bro v3.1.1 (WebView build unless noted) | mrowser v1.5.0 | PRD/TECH_SPEC v1.2 P0 |
|---|---|---|---|
| **Engine** | System WebView in the default APK. GeckoView 157 ships as a **separate app** (`.gecko`, own Play listing), not as a switch inside one app [T1, T2, T16] | System WebView only [M1, M2] | System WebView behind a `BrowserEngine` interface (FR-01) |
| **minSdk / targetSdk** | **24 / 37**. The Gecko variant has minSdk 26 [T1, T2, T3] | **23 / 34** [M2] | minSdk 26 (proposal, D-11/NFR-07), target 36 |
| **Input: cursor** | Virtual cursor, configurable speed (v2.1.4). New in v3.1.0: "act as a mouse or a finger". Direct navigation mode sends D-pad keys to the page's own focus. CH+/CH− page up/down. Long-press Back is configurable [T14, T15] | D-pad virtual cursor with adjustable speed. MENU or a held BACK opens the chrome bar [M1] | 60fps `Choreographer` cursor physics (FR-02), JS spatial jump (FR-03), auto-hide (FR-04), key normalisation (FR-05), Back priority (FR-06), edge auto-scroll (FR-46) |
| **Input: fullscreen video keys** | "Video mode": cursor hidden; Left/Right seek (held = faster); OK play/pause; Up = cursor back; Back exits; media keys work; OSD seek bar [T8] | Inside the WebView: no fullscreen key map found in source (grep for `KEYCODE_` hits only cursor, menu and chrome code). Once handed off: the default Media3 player controls [M1, M4 tree]. Exact key behaviour: **unknown** | FR-22 fullscreen custom view, plus FR-06 Back priority (fullscreen first). No seek-key map is specified in P0 |
| **Tabs** | Yes: tabs, previews, tab state saved to files. Background tabs restore from saved state [T4, T14]. A hard ceiling on live WebViews: **unknown** (none found by grep) | **No tabs.** Pop-ups load in the current window [M1] | `TabManager` with a hard ceiling of 2 live views (FR-11/12), disk state (FR-13), grid switcher (FR-15) |
| **Ad-block / popups** | Own ABP-syntax engine; EasyList + EasyPrivacy + regional + custom URL; popup and window blocking; per-site ad/popup toggle [T11, T14, T15] | Host-based, ~90k hosts (oisd small + HaGeZi Pop-Up, **GPL-3.0**); stand-in 200 responses; per-site allow; blocked counter; refuses ad `window.open` [M1, M5] | Bundled permissive-only hosts list (FR-17), d3ward benchmark (FR-21), SW interception (FR-44), `window.open` policy (FR-45), honest copy (FR-55) |
| **Downloads** | Resumable downloads, custom folder (v3.0.5); `dataSync` FGS in the manifest [T12, T15] | Saves to `Downloads/` after a confirm; progress page; APK install; no HLS/DASH download [M1] | User-initiated data-transfer job / WorkManager with in-app progress (FR-31) |
| **Media handoff** | Built-in Media3 player (HLS/DASH) with quality, audio and subtitle menus; frame-rate matching; PiP (generic/foss, not in the Play flavor); "Open with" an external player, passing headers [T2, T9, T10] | Core feature: sniffs `.m3u8`, `.mpd` and video files; auto-handoff to Media3 with UA/Referer/cookies; quality, audio, speed; live subtitle retime; display-mode matching. **No external "Open with" for streams found** (ACTION_VIEW only for downloaded files) [M1] | Media3 bundled (FR-23), subtitles + track UI (FR-24), "Open with" VLC/MX/Kodi (FR-26) |
| **DoH** | **Yes, since v3.1.0.** Cloudflare, Google, AdGuard, Quad9, DNS.SB or custom, through a local SOCKS relay for WebView [T5, T15] | **No** (grep finds "doh" only inside the bundled block list) [M1, M4 tree] | Not in the v1.2 P0 list (not found in TECH_SPEC §1) |
| **Companion / phone** | **Same APK** with a phone/tablet touch shell [T7]. "Send to TV Bro": any phone browser sends text, links or files over a LAN HTTP page or a Firebase cloud inbox (QR / short code). No live keyboard, trackpad or media remote was found in `send/` [T6]. The Play blurb's "tabs and bookmarks exchange" matches the **removed** 3.0-beta phone sync, so the blurb is stale [T6 `LegacySync.kt`, T16] (**UNVERIFIED** as to what the Play build exposes) | None [M1] | FR-39 phone web-remote (live keyboard/trackpad/send link/media, LAN only, no FGS) is **P1**, not P0 |
| **Renderer crash** | `onRenderProcessGone` implemented [T4] | `onRenderProcessGone` implemented [M4] | FR-43 P0 (every affected instance) |
| **Permissions / telemetry** | Broad permission set [T12]. PRIVACY.md says no analytics [T13], but Play Data safety declares App interactions + Crash logs for analytics [T17]. These two disagree | 3 permissions [M3]; no Play Services; daily GitHub update check [M1]. No privacy-policy document found in the repo; a policy hosted elsewhere is **unknown** | Zero telemetry, minimal permissions (PRD §5.1 #4) |
| **Distribution** | Play (google flavor), GitHub APKs (generic, with auto-update), `foss` flavor [T2, T16]. F-Droid request still open (issue #134). Amazon Appstore: **unknown** | Sideload only (GitHub Releases, Obtainium) [M1] | Play + Amazon, `gms` + `nogms` (PRD §5.1 #6) |
| **Per-site settings** | View (mobile/desktop), zoom, ad and popup blocking per site [T14] | Desktop site and zoom 50–200% remembered per site; per-site ad allow [M1] | FR-33 per-domain profile, desktop UA, zoom 50–300% |
| **Google sign-in** | Sends `accounts.google.com` to the mobile view [T14]. Whether sign-in works: **unknown / NOT TESTED** (issue #53, "Problem with sign in Google account!", is open) | unknown | FR-56 honest "not supported" fallback |

---

## 2. Corrections to `PROJECT_AUDIT.md` §4 C-22 (and the PRD/TECH_SPEC lines it names)

C-22 is correct on every point. The sources below confirm it. The corrections apply to the outdated text in PRD v1.2 L16, L109, §5.1 and TECH_SPEC D-11 L167. **This file does not edit those docs** (the Lead applies them in v1.3).

| # | Outdated claim (where) | Correct fact | Source | Status |
|---|---|---|---|---|
| C22-a | "TV Bro `minAPI 26`" (TECH_SPEC D-11 L167, from S29) | **minSdk 24** for the WebView app. **26 only for the separate GeckoView app** (`geckoIncluded`, `.gecko`). Android 7.x was dropped for the Gecko build only, in v2.1.x | T1 L4, T2 L81–85, T3, T15 (v2.1.4) | PASS (source) |
| C22-b | "phone companion app" (PRD L16, L109, L199) | **There is no separate companion app.** There is one APK with a phone/tablet touch shell. Phone→TV sending works from **any browser**, via a LAN page served by the TV or the `tvbro.phlox.dev/send` cloud inbox. The 3.0-beta phone sync has been removed. The Play blurb ("version for phones … tabs and bookmarks exchange") looks stale against the code | T6, T7, T16 | PASS (source) for the code. UNVERIFIED for what the Play build shows |
| C22-c | DoH and PIN profiles "v3.0.x (Nov 2026)" (PRD L16, L109) | **DoH (custom DNS) and the kids profile behind a PIN arrived in v3.1.0**, published 2026-12-01 per the GitHub API. Note: the earlier audit had a 26-Nov date for v3.1.0; the API now shows 2026-12-01 for both v3.1.0 and v3.1.1 | T15, T3 | PASS (source); release-date discrepancy recorded |
| C22-d | "no documented `onRenderProcessGone` policy" (translated from Roman Urdu) (PRD §5.1 #2) | **Implemented.** It returns `true`, destroys the dead view, shows a crash page for the current tab, and background tabs restore from saved state when shown. mrowser implements it too. v3.1.1 also lists "Fixed: pages showed a crash error after returning to the app" | T4, T15, M4 | PASS (source). Recovery quality: NOT TESTED |
| C22-e | "contextual menu" listed as a v3.0.x finding (PRD L109) | **Contextual menu on long press and direct navigation mode came in v2.1.x** (release page v2.1.4) | T15 (v2.1.4) | PASS (source) |
| C22-f (extra) | "WebView+GeckoView" as one app (PRD L16) | **Two separate apps**, with separate package and separate Play listing. Each variant has one engine | T2 L80–95, T16 | PASS (source) |
| C22-g (extra) | Ad blocker, resumable downloads and embedded player as "Nov 2026 v3.0.x" (PRD L109) | All three are in **v3.0.5**. TV Bro also lists EasyList/EasyPrivacy lists and per-site ad/popup toggles | T15, T11, T14 | PASS (source) |

---

## 3. Differentiators: PRD §5.1 #1–#6 and FR-39

Gate rule from PRD §5.1: "If ≥3 differentiators are not verified → redefine the product." (translated from Roman Urdu) This is desk evidence only. Which ones a user would actually notice is **NOT TESTED**.

| # | Hypothesis | TV Bro v3.1.1 | mrowser v1.5.0 | Verdict |
|---|---|---|---|---|
| 1 | URL/search-first UI + 60fps cursor physics / spatial jump | Address bar with search suggestions [T13]; cursor modes; direct navigation (D-pad to page focus) [T14]. Cursor frame rate: unknown | Address bar takes a URL or a search; home has favourites [M1] | **Partly done already.** URL/search-first is **parity**. Direct navigation is close to a spatial mode, but it gives the D-pad to the page rather than doing a JS jump to targets (FR-03). A 60fps cursor is only a differentiator if measured: **UNVERIFIED** (needs A-xx device benchmarks on both apps) |
| 2 | Renderer-kill + process-death resilience + explicit RAM budget | `onRenderProcessGone` done; tab state on disk [T4, T14]. No live-view ceiling found; open issues #197 (white screen after long use) and #299 (slowness and crashes) | `onRenderProcessGone` done; one WebView only (no tabs) [M1, M4] | **Callback = already done by both.** What may still differ: a *documented and measured* RAM budget with tabs (≤2 live, NFR-01). **UNVERIFIED** until we and they are measured on the same device |
| 3 | TV-grade native HLS player: resolution, audio and subtitle UI | Media3 with quality, audio and subtitles; frame-rate switching; external player with headers [T9, T10] | Media3 with auto-handoff, quality, audio, speed, live subtitle retime [M1] | **Already done by both.** Not a differentiator. mrowser's live subtitle nudge goes beyond FR-24 |
| 4 | Zero telemetry + minimal permissions, **in writing** | Broad permissions (camera, mic, location, QUERY_ALL_PACKAGES, install packages, FGS) [T12]. Cloud inbox via Firebase [T6]. PRIVACY.md and Play Data safety disagree on analytics [T13, T17] | 3 permissions, no Play Services [M3], but sideload-only, a daily GitHub call [M1], and no privacy-policy document in the repo at v1.5.0 (searched for "privacy"; only block-list and design-note hits) | **Still different vs TV Bro.** Vs mrowser it holds only as a *store-listed* minimal-permission app with a written policy; mrowser is already minimal in permissions |
| 5 | Per-site rendering profiles + honest ad-block reporting | Per-site view, zoom, ad and popup [T14]; EasyList-based engine [T11] | Per-site desktop and zoom, per-site ad allow, blocked counter, an FAQ that says YouTube and first-party ads are not blocked [M1] | **Already done** (parity), especially in mrowser. Only the published d3ward score (FR-21) would be new, and it has no claim value until measured |
| 6 | Maintained `nogms` build on both stores | Play + GitHub generic + `foss` flavor [T2]. Amazon: unknown | Sideload only [M1] | **Possibly still different**, if neither is on Amazon. Amazon presence is **UNVERIFIED** (only secondary sources so far; nothing was fetched from Amazon in this study) |
| FR-39 | Phone web-remote (live keyboard/trackpad/send link/media) | Send text/links/files only, over LAN HTTP (unencrypted) or the cloud [T6] | None | **Send-link = parity** (as PRD L109 already says). **Live trackpad/keyboard/media control, LAN-only with no cloud, is still different** from both. It is P1 |

**Count (desk only):** clearly still different = #4 (vs TV Bro) and FR-39 live-remote (P1). Conditional or UNVERIFIED = #1 (measured cursor), #2 (measured RAM budget) and #6 (Amazon). Already done = #3 and #5. **Fewer than 3 are verified as different on public evidence.** Under the PRD's own rule, this is input for the Lead/founder on the redefine question. **This study makes no decision and does not reopen D-1.**

Notes the Lead may want:
- mrowser is the closest match to our media thesis (D1 record L41). It is MIT, so it is open for *study*. But its bundled block lists are **GPL-3.0** [M5], which conflicts with FR-17's permissive-only rule if anything were reused.
- TV Bro turns PiP off in its Play flavor, citing TV quality guidelines [T2 L70]. This matches the D-3 finding D-07 in `docs/research/policy-D3.md`.

---

## 4. Top user complaints (public)

Quotes are verbatim user text (shortened with "…"). They are unverified user reports, not facts about the apps.

**TV Bro: GitHub issues** (sorted by comments, plus the newest; read 2026-12-04)

| Theme | Quote | Link |
|---|---|---|
| Fullscreen video broken (most-commented open issue, 21 comments) | "when I click the full screen button the screen blinks and then nothing happens" | https://github.com/truefedex/tv-bro/issues/135 |
| Fullscreen video size | "the player fills the screen but the video stays the same size" | https://github.com/truefedex/tv-bro/issues/205 |
| v3 redesign rejected | "I am very disappointed with the new TV Bro interface. The previous interface was much better…" | https://github.com/truefedex/tv-bro/issues/294 |
| v3 redesign: more clicks | "Some workflows in the old interface suited me better—they required fewer clicks on the remote." | https://github.com/truefedex/tv-bro/issues/300 |
| Slowness and crashes | "the browser is slow to respond right from the start, and scrolling is jerky… The only solution is to force-quit the application." | https://github.com/truefedex/tv-bro/issues/299 |
| Long-session white screen (kiosk use) | "When it open for long time in Android Tv then Browser not works and see white screen." (v2.0.1) | https://github.com/truefedex/tv-bro/issues/197 |
| Popups hard to close | "At the moment I must press back, down and then enter to close. 3 actions." | https://github.com/truefedex/tv-bro/issues/208 |
| Search captcha loop | "When I try to search something I get this page immediately before even seeing the results." | https://github.com/truefedex/tv-bro/issues/295 |
| Other long-open titles | "Unable to exit incognito/private browsing mode" (#94) · "\"Remove sandbox attributes on the iframe tag\" error on streaming sites" (#140) · "Problem with sign in Google account!" (#53) · "Direct navigation mode: cannot start a video with OK…" (#301) | https://github.com/truefedex/tv-bro/issues/94 · /140 · /53 · /301 |

**TV Bro: Google Play reviews.** The fetched listing showed only the top reviews, so this is a small and possibly biased sample. Rating 3.7★ / 9.8K reviews; 3.6★ on TV devices [T16].

| Quote | Link |
|---|---|
| "was the best browser for Android TV. but since the update it is horrendous it's not worth using anymore. change it back to how it was. I have had to install an old version" (developer reply dated November 17, 2026) | https://play.google.com/store/apps/details?id=com.phlox.tvwebbrowser |
| "After updating to TV Bro v3.0.5 (standard WebView build), the Nvidia Shield remote can no longer control the cursor or navigate the app." (developer reply dated November 19, 2026: "Fix on the way") | same |
| Positive, for balance: "definitely the best of all browsers for your tv… light on resources." | same |

**mrowser: GitHub issues** (12 in total)

| Theme | Quote | Link |
|---|---|---|
| Handoff fails on some sites | "I clicked on \"Play synced\" and after waiting, I got the \"Stream error\" error." (closed) | https://github.com/m-salehi-v/mrowser/issues/51 |
| Lost position between page and player | "If I click \"Play Synced\" button to go back to the player, it loses the progress and start to play from beginning." (closed; the fix is in #54) | https://github.com/m-salehi-v/mrowser/issues/49 |
| Zoom / desktop mode | "I have tried many for make the website desktop mode. But it is not happening." (closed; added in v1.5.0) | https://github.com/m-salehi-v/mrowser/issues/64 |
| Fire OS layout (open) | "Configuration screens get cropped on Fire OS 7" | https://github.com/m-salehi-v/mrowser/issues/65 |

**Reddit:** BLOCKED (HTTP 403). No Reddit complaints are included.

**Takeaway for us (input only):** the most frequent public pain is **fullscreen video** and **v3 UI churn / more remote clicks** for TV Bro, and **handoff reliability** for mrowser. These line up with FR-22 / FR-06 (fullscreen and Back) and with the "≤3 interactions" acceptance criterion of FR-08. All of these stay NOT TESTED on our side.

---

## 5. Open items

- Amazon Appstore presence for TV Bro and mrowser: **UNVERIFIED** (not fetched here).
- TV Bro cursor frame rate, memory with N tabs, and crash-recovery behaviour: **NOT TESTED** (they need a device; see the W1 device plan).
- What the Play build exposes for "phones … tabs and bookmarks exchange": **UNVERIFIED** (the code says the sync was removed; the blurb says otherwise).
- TV Bro's Play Data safety (analytics) vs PRIVACY.md (no analytics): this is a public inconsistency. We report it and do not draw any conclusion from it.
