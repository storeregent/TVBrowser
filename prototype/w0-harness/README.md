# TVBrowse W0 Harness (M1 / M2)

A **throwaway validation harness** for the TVBrowse W0 protocols. It is **not** the
TVBrowse product, not an MVP, and not the start of W1. Nothing in this folder may
be copied into `app/` without a separate founder decision after gate D-4
(`prototype/HARNESS_BRIEF.md`).

**This is the M2 build (v0.2.0-m2).** M1/M1.1 exist so the founder can start
device work early: basic single-WebView browsing with a D-pad HUD, device
diagnostics, session logging/export, the crash-exit detector and the WebView
guard. M2 adds the §5.3 tab manager (≤10 tabs, ≤2 live, standby modes,
switch-latency logging), the §5.4 renderer-recovery triggers with the
crash-loop guard, §5.5 session restore, the fullscreen custom-view container
(§5.2) and the H-6 benchmark build (F-H5 approved). M3a adds popup/network labs (§10); service-worker
probe and cursor mode remain **M3b** placeholders.

---

## 1. What the founder can test with M1

| Test | What the harness provides |
|---|---|
| T-01 / T-02 | **Device Info** screen: full device, OS, memory, WebView provider (package/version), WebView feature matrix, display, input devices; **Export** writes `device_info_<ts>.json` into the log directory |
| T-07 | Back-key counters in Device Info: `KEYCODE_BACK` events seen in `dispatchKeyEvent` + `OnBackPressedCallback` invocations, per session |
| T-17 | **WebView guard**: if the WebView provider is missing/disabled, a D-pad-navigable error screen appears and `WEBVIEW_UNAVAILABLE` is logged; the app must not crash |
| T-18 | Cold start (Application.onCreate → first Home frame via `reportFullyDrawn`) and the first WebView constructor duration, shown in Device Info and logged |
| Basic browsing | Home → URL entry (or bundled test URLs) → single WebView with HUD (Back / Fwd / Reload / Tabs 1/10 / Menu), HUD hides with the Menu key or long-press OK |
| P1 (logger part) | Every lifecycle callback, key event, configuration-change diff, input/display device events, `onTrimMemory`, **Mark step** markers; the two activity variants (`locked` default, `unlocked` for the A-01 reproduction) are switchable in Settings |
| P2 (reference) | The harness makes **zero network requests on its own**; open **P2 adblock reference (Turtlecute)** (`https://adblock.turtlecute.org`) from the bundled test list. It is the plain-WebView baseline (test blocklist is an M3 feature and is off) |

---

## 2. Install

```bash
adb uninstall dev.tvbrowse.w0harness      # uninstall old standard build (removes its data/logs)
adb install harness-standard-debug.apk  # install new standard build from the extracted artifact
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity
```

Pull any needed logs **before uninstalling**. For alt, use
`dev.tvbrowse.w0harness.alt` and `harness-alt-debug.apk` (launch with the fully
qualified class `dev.tvbrowse.w0harness.EntryActivity`). If no old package is
installed, skip the uninstall command.

`INSTALL_FAILED_UPDATE_INCOMPATIBLE` means the installed package and the new
APK have different signing certificates; `adb install -r` cannot replace it.
Uninstall that package first, then install the new APK (app data is lost).
CI artifacts use the first seven characters of the **PR head SHA**, not the
synthetic merge SHA; push/manual runs use their checked-out SHA. Match the
artifact suffix to the PR head before downloading. Never commit a keystore.

### 2.1 Via adb (recommended)

1. On the Google TV device: **Settings → System → About →** click *Android TV OS build* 7× to enable Developer options.
2. **Settings → Device preferences → Developer options →** enable *Network debugging* (or USB debugging) and confirm the on-screen prompt.
3. Find the TV's IP (Settings → Network) and connect from your computer:

   ```bash
   adb connect 192.168.x.x:5555
   adb devices          # must list the TV
   ```

4. Download the two APKs from the GitHub Actions run of this repository
   (workflow **w0-harness**, artifact `w0-harness-<shortSHA>`), then:

   ```bash
   adb install -r harness-standard-debug.apk    # applicationId dev.tvbrowse.w0harness
   adb install -r harness-alt-debug.apk         # applicationId dev.tvbrowse.w0harness.alt
   ```

   Both flavors install side by side as **“TVBrowse W0 Harness”**.

> **Signature note:** CI builds are signed with the runner's default debug key
> **unless** the repository secret `W0H_DEBUG_KEYSTORE_B64` exists (then each
> build reuses that key and `-r` upgrades work). Without the secret every new
> CI build must be installed after uninstalling the previous one:
>
> ```bash
> adb uninstall dev.tvbrowse.w0harness && adb uninstall dev.tvbrowse.w0harness.alt
> ```

### 2.2 Via a sideload app (no computer)

Install any TV-capable sideloader (e.g. *Send Files to TV* on both phone and
TV, or *Downloader* on the TV), copy the APK from the Actions artifact to the TV,
open it with a file manager and confirm the unknown-sources prompt.

### 2.3 Launch

Find **TVBrowse W0 Harness** on the TV launcher (banner 320×180 included). The
launcher activity routes to the activity variant selected in **Settings →
Activity variant** (default: *locked*).

### 2.4 adb automation (M1.1, D-5)

Every M1 test is also drivable over adb via intent extras on the launcher
activity. The only exported component is the launcher; the browser activities
are `exported="false"`, so these hooks work through `am start` (or the app UI).

| Hook | Effect |
|---|---|
| `-e w0h.url <url>` | Open the URL (same path as Go: normalised, logged as `NAV_REQUEST` with `source=adb`) |
| `-e w0h.screen home\|deviceinfo\|logs\|settings\|tests` | Open that screen |
| `-e w0h.action export_deviceinfo\|export_all\|mark_step` | Perform the action, write to the normal `w0logs/` folder, log the output path and show the result on screen. `mark_step` also takes `-e w0h.label <text>` |
| `--ez w0h.locked true\|false` | Pick the Locked or Unlocked activity variant for this launch only (logged) |

Copy-paste commands (package `dev.tvbrowse.w0harness`; add `.alt` for the alt flavor):

```bash
# Open a URL directly
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.url "https://example.com/"

# Open a screen
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.screen deviceinfo
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.screen tests
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.screen logs
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.screen settings

# Exports and marks (results also appear on screen and in the session log)
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.action export_deviceinfo
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.action export_all
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.action mark_step -e w0h.label "P1: remote asleep"

# Pick the activity variant for this launch
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity --ez w0h.locked false   # Unlocked (A-01)
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity --ez w0h.locked true    # Locked (default)
```

### 2.4.1 M2 adb hooks (v0.2.0-m2)

M2 adds tab/crash/standby triggers and M2.2 adds restore decisions. They exist
in two delivery channels:

* **Launch hooks** — the extras below on a **cold** `am start` (force-stop
  first). Verified path: on the API 34 TV emulator a warm `am start` against
  the live `singleTask` task is silently swallowed by the system (it reports
  "intent has been delivered to currently running top-most instance" and the
  app receives nothing), so warm-launch hooks are NOT reliable.
* **In-process broadcast hooks** — `adb shell am broadcast -a
  dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness` with the same
  extras. The live browser activity registers an exported dynamic receiver,
  so repeated triggers hit the SAME process — required for the crash-loop
  guard window and the switch-latency measurement. The receiver exists only
  while the activity is alive; deliver via cold `am start` first if the app
  is not running. **Permission gate (M2.1):** the receiver requires the
  sender to hold `android.permission.DUMP` on **every supported API level**
  (the permission + flags overload is available since API 26; explicit
  `RECEIVER_EXPORTED` is retained on API 33+) — the adb shell uid holds it,
  third-party apps cannot be granted it, so other installed apps cannot fire
  crash/navigation triggers (this also covers the non-debuggable `.bench`
  build). `-p <appId>` directs the broadcast at the harness package.

| Extra | Effect (M2) |
|---|---|
| `-e w0h.action open_tab -e w0h.url <url>` | Open a new tab (≤10), switch to it; logs `TAB_OPENED` |
| `-e w0h.action switch_tab -e w0h.value <n>` | Switch to tab id n; logs `TAB_SWITCH` + `TAB_SWITCH_COMPLETE {latencyMs,completedBy,restoredVia}` |
| `-e w0h.action crash_active` | Load `chrome://crash` in the active tab → real renderer crash → recovery (§5.4) |
| `-e w0h.action terminate_renderer` | `WebViewRenderProcess.terminate()` on the active renderer → clean `RENDER_PROCESS_GONE didCrash=false` |
| `-e w0h.action set_standby -e w0h.value prewarm\|mru\|none` | Set the standby mode (§5.3); logs `STANDBY_MODE_SET` |
| `-e w0h.action restore_session` | **In-process broadcast only, after `RESTORE_OFFERED`**: accept the visible `AppState.restoreOffer` via the same path as the Restore button; logs `RESTORE_APPLIED` |
| `-e w0h.action start_fresh` | **In-process broadcast only, after `RESTORE_OFFERED`**: same path as Start fresh; logs `RESTORE_DISCARDED` |
| `-e w0h.screen tabs` | Open the Tabs screen (list, switch-on-enter, live counts) |

Both restore decisions log `ADB_HOOKS_IGNORED` with `reason=no_restore_offer`
when no offer is visible. Do not cold-launch with these actions: launch hooks
suppress the restore offer. Cold-start without extras, wait for
`RESTORE_OFFERED`, then broadcast **one** decision. B7 still tests OK on the
focused Restore button; `run-m2.sh` uses the deterministic in-process hook.

```bash
# Cold-start launch hook: open a tab
adb shell am force-stop dev.tvbrowse.w0harness
adb shell am start -n dev.tvbrowse.w0harness/.EntryActivity -e w0h.action open_tab -e w0h.url "https://example.com/"

# In-process broadcast hooks: crash the active renderer three times (guard trips on the 3rd)
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action crash_active   # x3
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action set_standby -e w0h.value mru

# With Restore session visible: choose ONE of these decisions
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action restore_session
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action start_fresh
```

**`tools/run-m1.sh`** runs the full M1 sequence non-interactively where
possible (device props → 5× cold start → Device Info export → open each bundled
test URL → Export all → pull logs):

```bash
tools/run-m1.sh                          # standard flavor
tools/run-m1.sh dev.tvbrowse.w0harness.alt   # alt flavor
```

Outputs land in `./m1-run-<timestamp>/`: `device-properties.txt`,
`cold-start-runs.txt`, and the pulled `w0logs/` JSONL session files. Run
`tools/logcat.sh` in a second terminal to capture the `W0H` logcat mirror.

---

## 3. D-pad controls

| Control | Action |
|---|---|
| D-pad OK | Click focused item; **long-press OK toggles the HUD once while held (first matching repeat ≥600 ms or flagged long press)**, with page or HUD-button focus; DPAD_CENTER / ENTER / NUMPAD_ENTER are equivalent |
| **Menu key** | Toggles the HUD anywhere (some remotes map this to a gear/… key) |
| **Blue (PROG_BLUE / keycode 186)** | Toggle cursor ↔ focus mode in Browser (Settings / Tests are alternatives if remote has no color key) |
| D-pad Up/Down | Move focus (HUD buttons / page links, per WebView native focus navigation) |
| **Back** | Inside a page: WebView history back. Otherwise returns to the previous screen. On Home: exits cleanly |
| Text field | Press OK to open the system IME (voice/keyboard); IME *Done* acts as “Go” |
| Mark step | Home button; pick a preset label or type a custom one |

Notes:

* Plain text that does **not** parse as a URL is ignored — the harness never
  calls a search engine (zero-initiated-traffic rule). `example.com` becomes
  `https://example.com`.
* M2.5 acts on the first matching held DOWN at ≥600 ms or with
  FLAG_LONG_PRESS, logs `LONG_OK_DETECTED {durationMs,keyCode,phase:"held"}`,
  and consumes subsequent repeats + UP. Release does not toggle or click.
  The initial Browser DOWN remains buffered (HTML buttons can click on Enter
  DOWN); short UP replays DOWN/UP once, but a held toggle discards it. A stray
  flag/repeat cannot toggle without a matching initial OK DOWN (23/66/160).
  Menu and cursor short-OK behavior are unchanged. See §13 for the Home root fix.
* Typing is easiest with a USB/Bluetooth keyboard, or from your computer:
  `adb shell input text 'example.com'`.

---

## 4. Logging and export (brief §6)

* One **JSONL** file per app session in
  `/sdcard/Android/data/dev.tvbrowse.w0harness/files/w0logs/`
  (alt flavor: `dev.tvbrowse.w0harness.alt`), named
  `w0h_<deviceModel>_<yyyyMMdd-HHmmss>.jsonl`.
* Every line has `ts` (ms epoch), `iso`, `session`, `event`, `data`, and is
  mirrored to logcat under tag **`W0H`**.
* The first line is the **SESSION_HEADER** QA packet: device model + fingerprint,
  OS version, RAM class, WebView provider + version, harness version/flavor/
  git SHA/build time/activity variant, and all current Settings values.
* **Unexpected-exit detector (C-06):** a `session_open` marker is written at
  start and cleared on clean exit. If the process dies (e.g. a single-process
  renderer crash), the next launch logs `PREVIOUS_SESSION_DIED` including the
  last 50 log lines of the dead session.
* **Logs** screen: shows the absolute directory path, all files, and **Export
  all** (writes a single zip into the same directory).

Pull the logs:

```bash
adb pull /sdcard/Android/data/dev.tvbrowse.w0harness/files/w0logs/ ./w0logs/
```

Or capture the live logcat:

```bash
tools/logcat.sh
```

### 4.1 `tools/` scripts (bash; macOS, Linux, Git-Bash)

| Script | Purpose |
|---|---|
| `logcat.sh` | `adb logcat -v time W0H:V ActivityManager:I chromium:W *:S` into a timestamped file |
| `pull-logs.sh [appId]` | Pulls the `w0logs/` directory (pass `dev.tvbrowse.w0harness.alt` for the alt flavor) |
| `device-props.sh` | `getprop ro.config.low_ram`, `ro.product.cpu.abilist`, `ro.build.fingerprint`, `ps -A | grep -i sandboxed` (T-01 cross-check) |
| `meminfo.sh <interval_s> <count> [appId] [out_file]` | Samples `dumpsys meminfo` for the **host PID and renderer PIDs** with timestamps (corrected P3 method; used from M2 on). Renderers are matched to the app via PPID where possible; the device-wide `sandboxed_process` list still includes OTHER apps' renderers — **force-stop other WebView apps first** for clean device runs, and cross-match against the app's renderer PIDs in the Device Info export |
| `run-m2.sh [appId]` | Full M2 scenario driver: standby-mode sweeps, crash-recovery chains, tab-open/switch loops + `meminfo.sh` sampling; pulls evidence into `./m2-run-<timestamp>/` |

---

## 5. Flavors

| | `standard` | `alt` |
|---|---|---|
| applicationId | `dev.tvbrowse.w0harness` | `dev.tvbrowse.w0harness.alt` |
| Safe Browsing | Per-WebView `setSafeBrowsingEnabled(false)` default + runtime toggle (Settings) | Manifest `android.webkit.WebView.EnableSafeBrowsing=false`; the toggle is still shown and the log records whether runtime enabling took effect |
| Back handling | `OnBackPressedDispatcher` only | Manifest `android:enableOnBackInvokedCallback="false"` (legacy opt-out) for the T-07 comparison |
| Activities | `BrowserActivityLocked` (default, configChanges = FR-14 list) and `BrowserActivityUnlocked` (no configChanges, A-01 reproduction) — both flavors ship both | same |

---

## 5.1 Back key at Home (M1.1, D-7)

On the Haier device the **standard** flavor did not exit at Home on adb BACK,
while the alt flavor did. Root cause: the D-1 focus trap — the (then-focused)
Compose text field/IME swallowed the key, so the dispatcher never saw it.

M1.1 behaviour (platform default; HARNESS_BRIEF does not override it):

* If the URL edit mode is open: the first BACK closes edit mode (does **not**
  load), the second BACK closes the IME if the system opened it.
* Otherwise at Home with no web history and no open dialog, BACK falls through
  to the system: the activity finishes (clean exit, marker cleared).
* Every Back decision is logged as `BACK_DISPATCH`
  `{screen, canGoBack, handledBy}` with `handledBy` one of
  `url_edit_exit`, `webview_history`, `screen_navigation`, `activity_finish`.
  When the IME consumes a Back to hide itself, no app-side
  `BACK_DISPATCH` line appears for that press (the `KEY_EVENT` line still
  shows the key), which is the observable difference between the flavors.

## 6. Session log events (M1 / M1.1 / M2)

`SESSION_HEADER`, `APP_START`, `ENTRY_ROUTE`, `ACTIVITY_CREATE/DESTROY`,
`ACTIVITY_STOP` (log flush), `LIFECYCLE`, `CONFIGURATION_CHANGED` (field diff),
`WINDOW_FOCUS_CHANGED`, `KEY_EVENT` (code/action/repeat/device),
`BACK_CALLBACK_INVOKED`, `BACK_DISPATCH` (D-7 decision log), `HUD_TOGGLED`,
`URL_ENTRY_ACCEPTED/IGNORED`, `TEST_URL_SELECTED`, `LOAD_URL`,
`PAGE_STARTED/PAGE_FINISHED`, `RECEIVED_ERROR`, `WEB_GO_BACK/FORWARD`,
`WEB_RELOAD`, `WEBVIEW_PROVIDER_NULL`, `WEBVIEW_UNAVAILABLE` (T-17),
`WEBVIEW_CREATED` (constructor ms, T-18), `WEBVIEW_DESTROY`,
`RENDER_PROCESS_GONE` (didCrash, rendererPriorityAtExit), `CONSOLE`,
`COLD_START_FIRST_FRAME` (T-18), `INPUT_DEVICE_ADDED/REMOVED/CHANGED`,
`DISPLAY_ADDED/REMOVED/CHANGED`, `TRIM_MEMORY`, `SETTING_CHANGED`,
`SAFE_BROWSING_APPLIED/TOGGLED`, `MARK`, `DEVICE_INFO_EXPORTED`, `EXPORT_ALL`,
`SESSION_END`, `PREVIOUS_SESSION_DIED`, `STORAGE_FALLBACK`,
`ADB_HOOKS` (D-5, parsed extras), `ADB_SCREEN_OPENED`, `NAV_REQUEST`
(`source=adb`), `NAV_REQUEST_IGNORED`, `ADB_ACTION_RESULT`, `APP_STOP`,
`UNCAUGHT_EXCEPTION` (crash handler, with a bounded log flush).

M2 additions (v0.2.0-m2): `TAB_OPENED`, `TAB_CLOSE`, `TAB_SWITCH`
(fromTab/toTab/trigger), `TAB_SWITCH_COMPLETE` (`latencyMs`, `completedBy`
`visual_state_callback|page_finished|timeout_fallback`, `restoredVia`
`live|bundle`), `TAB_LIMIT_REACHED`, `WEBVIEW_CREATED/WEBVIEW_DESTROY`
(now with `liveInstances` and M2 `reason`s incl. `standby_mode_none`,
`evicted_mru`, `crash_recovery`), `STANDBY_MODE_SET`, `RENDER_PROCESS_GONE`
(unchanged shape), `RENDERER_TERMINATE_REQUESTED`, `RECOVERY_STARTED`,
`RECOVERY_COMPLETE`, `CRASH_RECOVERY_COUNT` (guard window status),
`CRASH_GUARD_TRIPPED`, `CRASH_GUARD_RESET`, `SESSION_SAVED` (per top-level
nav: `savedAtMs`, `savedPid`, `trigger`, `payloadBytes`), `RESTORE_OFFER_SHOWN`,
`RESTORE_OFFER_SUPPRESSED` (`reason`: `saved by this process` / `launch gate`),
`RESTORE_OFFER_DISMISSED` (`via`), `RESTORE_APPLIED`, `SESSION_RESTORE_BUNDLE`
(`bundleApproxBytes`), `FULLSCREEN_SHOW`, `FULLSCREEN_HIDE`,
`STACK_NAV` (app-owned back/forward walk), `ADB_BROADCAST` (M2 in-process
hook receipt). `SAVE_STATE_FAILED` is also written when the T-24 size probe
(`Parcel.marshall`) hits the binder limit (`stage=size_logging`): a
`TransactionTooLargeException` that escaped uncaught would kill the process
and surface as `PREVIOUS_SESSION_DIED` on the next launch — that is the
observable signature to look for, not a silent drop.

---

## 7. Build info and pinned versions

Builds inject the git short SHA, build time and flavor into `BuildConfig`; every
session header records them.

Pinned in `gradle/libs.versions.toml` (checked against official release pages on
**2026-11-28**):

| Component | Version | Source |
|---|---|---|
| Android Gradle Plugin | **9.5.1** | developer.android.com/build/releases (latest stable; needs Gradle ≥ 9.6.0, JDK 17) |
| Gradle wrapper | **9.6.0** | AGP 9.5 minimum/default |
| Kotlin | **2.4.21** | kotlinlang.org/releases (latest stable; AGP 9 built-in Kotlin, KGP pinned via buildscript classpath) |
| Compose BOM | **2026.06.01** (Compose 1.11.4) | latest stable BOM **compatible with compileSdk 36** — BOM 2026.08.00+ (Compose 1.12) requires compileSdk 37 and 2026.11.01 requires 37.1 per AAR metadata. The brief pins compileSdk 36 (T-07), so the newest satisfying BOM was chosen; flagged to the Lead for confirmation |
| Compose for TV (`androidx.tv:tv-material`) | **1.1.0** | latest stable |
| androidx.webkit | **1.18.0** | latest stable (adds `WebViewFeature.SAVE_STATE`) |
| androidx.activity-compose | **1.12.4** | latest activity line that compiles against compileSdk 36 (1.13.x requires 37) |
| androidx.core-ktx | 1.17.0 | |
| kotlinx-coroutines | 1.11.0, kotlinx-serialization-json | 1.12.0 | latest stable |
| JUnit | 4.13.2 (JVM unit tests only) | |

**Toolchain:** JDK 17 · minSdk 26 · targetSdk/compileSdk **36** · no native code
(no ABI/16 KB-page issues) · `versionCode 3` / `versionName 0.2.0-m2`.

**Build types (since M2):** `standardDebug`/`altDebug` (default) plus the
**H-6 benchmark build** — `benchmarkStandardRelease`/`benchmarkAltRelease`
artifacts from the `.bench` build type (founder-approved as **F-H5**,
2026-11-28): `initWith release`, R8 minify on, `profileable` in the manifest
(macrosquad-style memory sampling without root), `versionNameSuffix .bench`,
CI debug-signing so it installs next to the debug APK. The `.bench` APKs are
**CI artifacts only** (`w0-harness-bench-<short-sha>`), never shipped.

---

## 8. M1 / M1.1 scope, known gaps and honesty notes

* **M1.1 (this build, v0.1.1-m1.1)** fixes the Haier-device run findings
  (`reports/W0/logs/M1/Haier_MatrixTV_CE/LEAD_ANALYSIS.md`):
  D-1 TV-safe URL entry + focus order (initial focus on the first test URL),
  D-2 dark tv-material theme with WCAG-AA-checked pairs, D-3 visible focus
  (bright container + 2 dp light border + 1.05 scale), D-4 async log writer
  (single thread, timestamps at call time, bounded flush on stop/export/crash),
  D-5 adb hooks + `tools/run-m1.sh`, D-6 empty-Go no-op, D-7 `BACK_DISPATCH`
  logging (see §5.1), H-7 README APK names + in-app multiprocess/renderer-PID.
  The H-6 benchmark build (skipped in M1.1 while F-H5 was pending) shipped in
  M2 — see §7.
* Emulator evidence for the D-fixes is produced by CI: the `emulator-acceptance`
  job boots an API 34 TV image (system-images;android-34;android-tv;x86), runs
  `tools/emulator-m1.1-checks.sh` (A1-A8) and uploads screenshots, UI dumps and
  log excerpts as the workflow artifact `w0-harness-emulator-m1.1-<short-sha>`
  (30-day retention). It is **emulator evidence only** — no
  W0 test (T-xx/P-x) is marked PASS by it; device statuses come only from the
  founder's runs.
* **A4 WCAG AA contrast table** (D-2; computed by `util/ContrastTest`, which
  asserts every pair ≥ 4.5:1 — verified green in CI):

  | Pair | Colours | Ratio | AA (≥4.5:1) |
  |---|---|---|---|
  | onBackground on background (body text) | `#E6EDF5` on `#0E1116` | 16.03:1 | PASS |
  | onSurface on surface (cards, HUD, rows) | `#E6EDF5` on `#1A2230` | 13.53:1 | PASS |
  | mutedText on background (labels, notes) | `#9AA5B4` on `#0E1116` | 7.58:1 | PASS |
  | mutedText on surface (secondary text on cards) | `#9AA5B4` on `#1A2230` | 6.40:1 | PASS |
  | onFocusContainer on focusContainer (focused rows/buttons) | `#0B1220` on `#2684FF` | 5.20:1 | PASS |
  | onPrimary on primary (primary-filled states) | `#FFFFFF` on `#1B5FD9` | 5.70:1 | PASS |
  | onSurface on surfaceRaised (button labels, unfocused) | `#E6EDF5` on `#1D2733` | 12.80:1 | PASS |
  | mutedText on surfaceRaised (muted button labels) | `#9AA5B4` on `#1D2733` | 6.05:1 | PASS |
* **M3b features are absent by design:** service-worker
  probe/blocklist and cursor mode. Popup/network/Safe Browsing labs ship in M3a (§10). The Tests screen lists them
  as disabled placeholders.
* M2 features (tab pool, recovery triggers, session restore, fullscreen
  container) are in this build — see §9.
* All device behaviour above is **NOT TESTED** until the founder runs it on
  real hardware; CI success is not device testing (brief §1.7).
* Zero-initiated-traffic guarantee: the Home screen is a Compose screen (not a
  web page), no analytics/telemetry exists, `WebView.MetricsOptOut` is set, and
  pages load only when the tester opens them.

---

## 9. M2 additions (v0.2.0-m2, brief §5.2–§5.5 + H-6)

### 9.1 Tab manager (§5.3)

* `TabState` is a serialisable snapshot `{id, urlStack, index, scrollY, title}`;
  the stack dedupes consecutive pushes of the same top URL.
* `TabManager` enforces **≤10 tabs** (`TAB_LIMIT_REACHED`) and **≤2 live
  WebViews** with an MRU live set. Switching to an evicted tab re-creates it
  from its saved `Bundle` (`restoredVia=bundle`) or re-attaches a live one
  (`restoredVia=live`); evicted tabs keep their bundle in memory.
* **Standby modes** (Settings + adb `set_standby`): `prewarm` (default — one
  detached blank WebView kept ready), `mru` (keep the prewarmed instance and
  evict the least-recently-used tab beyond 2 live), `none` (no standby
  instance; `WEBVIEW_DESTROY reason=standby_mode_none` on switch). T-05's
  three modes are therefore all exercisable from the Settings screen.
* **Switch-latency logging (T-05/P-x support):** every switch logs
  `TAB_SWITCH_COMPLETE {latencyMs, completedBy, restoredVia}` where
  `completedBy` is `visual_state_callback` (`postVisualStateCallback`),
  `page_finished` (`onPageFinished` fallback) or `timeout_fallback` (3 s cap).
* HUD shows live accounting (`Tabs n/10 · k live`); the Tabs screen lists all
  tabs with focus-follows-selection (switch on enter, D-1-safe).

### 9.2 Renderer crash recovery (§5.4)

* `onRenderProcessGone` now destroys all affected live WebViews, recreates the
  active tab from its stored state (`RECOVERY_STARTED` → `RECOVERY_COMPLETE`)
  and returns `true` (app-owned recovery).
* Two triggers are wired: `chrome://crash` (`didCrash=true`,
  adb `crash_active`) and `WebViewRenderProcess.terminate()`
  (`didCrash=false`, adb `terminate_renderer`), both from the Tests screen
  and over adb.
* **Crash-loop guard:** at most 2 recoveries per sliding window (default 60 s,
  configurable in Settings). The 3rd crash trips the guard
  (`CRASH_GUARD_TRIPPED`) and shows a D-pad-dismissible full-screen error page
  instead of recovering again; the window resets via `CRASH_GUARD_RESET`.

### 9.3 Session restore (§5.5)

* Every top-level navigation persists the tab set as JSON
  (`tabs-state.json` in the app-external files dir; `SESSION_SAVED` with
  `savedAtMs`, `savedPid`, `trigger`, `payloadBytes`).
* After an unexpected exit (`am kill` protocol, T-12), the next cold start
  offers **"Restore session"** on Home (Restore / Start fresh / Back —
  D-1-safe, initial focus on Restore). Accepting logs `RESTORE_APPLIED` and
  reloads the active tab; the offer is suppressed when the save came from this
  same process (`savedPid` guard) or when the launch carries adb hooks.
* `saveState` Bundle size is logged (`SESSION_RESTORE_BUNDLE bundleApproxBytes`
  via `Parcel.marshall`) so `TransactionTooLargeException` risk (T-24) is
  measurable per tab.
* App-owned back/forward walks log `STACK_NAV` lines (WebView
  canGoBack/canGoForward divergence visible).

### 9.4 Fullscreen custom-view container (§5.2)

* `onShowCustomView`/`onHideCustomView` attach a dedicated `FrameLayout`
  container **outside Compose** (on the activity's root view) in both activity
  variants — `FULLSCREEN_SHOW`/`FULLSCREEN_HIDE` events; BACK exits
  fullscreen first (§5.1 back order: `fullscreen_exit` → `webview_history` →
  `screen_navigation` → `activity_finish`).
* `assets/m2-fullscreen.html` is a bundled local page (asset origin
  `https://appassets.androidplatform.net/assets/`, served by
  `WebViewAssetLoader` — zero network traffic) that drives
  `requestFullscreen()` from a D-pad-reachable button.
* **HTML5 video (P1/FR-14, F5):** `test-urls.json` gained
  **Big Buck Bunny** — `https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4`
  — © Blender Foundation / Peach open movie, licensed **CC BY 3.0**
  (peach.blender.org); **host:** Internet Archive (`archive.org`); ~10 min and loopable via the player's
  loop control. A second bundled wrapper page `assets/m2-video.html` embeds the
  same video with `preload="none"` (fetches nothing until the tester presses
  Play) plus a D-pad-reachable **Fullscreen** button
  (`video.requestFullscreen()`) so the video fullscreen path is verifiable
  without any traffic.

### 9.5 Emulator evidence (B1–B8)

CI boots the API 34 TV emulator, runs `tools/emulator-m2-checks.sh` (B1–B8)
after the M1.1 A1–A8 suite, and uploads both evidence bundles as
`w0-harness-emulator-m1.1-<short-sha>` (30-day retention):

| Check | Scenario |
|---|---|
| B1 | cold `am start -e w0h.action open_tab -e w0h.url` → `TAB_OPENED` + URL on the app stack |
| B2a/b | `switch_tab` broadcast → `TAB_SWITCH` + `TAB_SWITCH_COMPLETE {latencyMs}` |
| B3a/b | `crash_active` (`chrome://crash`) → `RENDER_PROCESS_GONE didCrash=true` + `RECOVERY_COMPLETE` |
| B4a–c | `terminate_renderer` ×2 → `RENDERER_TERMINATE_REQUESTED`, `didCrash=false`, 2 recoveries inside the guard window |
| B5a/b | 3rd crash inside the window → `CRASH_GUARD_TRIPPED` + D-pad-dismissible guard page (uiautomator) |
| B6a–c | `set_standby mru` → `STANDBY_MODE_SET`, 2 live WebViews; `none` → `WEBVIEW_DESTROY reason=standby_mode_none` |
| B7a–c | HOME → `am kill` → cold start offers Restore → Restore → `RESTORE_APPLIED` + active tab reload |
| B8a/b | bundled fullscreen page → `FULLSCREEN_SHOW`; BACK → `FULLSCREEN_HIDE` |
| B8c/d **advisory (emulator only)** | bundled **video** page (CC BY 3.0 Big Buck Bunny wrapper, preload=none) → `FULLSCREEN_SHOW`; BACK → `FULLSCREEN_HIDE` |

The same CI job also (F4, M2.1): lints every `tools/*.sh` with `bash -n` +
shellcheck; installs the **R8 `.bench` standard APK** on the freshly booted
emulator, cold-starts it 3× and asserts `COLD_START_FIRST_FRAME` each time;
and executes `tools/run-m2.sh` end-to-end **before** the B-suite (marker
assertions included; its evidence lands under `acceptance-out-m2/run-m2/`
inside the artifact).

**M2.3 video isolation (Lead-authorized):** only **B8c/B8d** are advisory in
this emulator script. `emulator-video-checks.sh` runs in its own **90 s timeout
plus 5 s kill grace**, including the video open-tab broadcast, key events,
logcat and screenshot. A wedge cannot terminate the parent suite. Completed
results are preserved; unfinished video checks are recorded as **TIMEOUT**,
not PASS. Ordinary video assertion misses remain **FAIL** results, but are
also advisory. Each result is annotated (`notice` for PASS, `warning` for
FAIL/TIMEOUT) and appears as an explicit `**ADVISORY**` row in SUMMARY.md;
`b8-video-driver.txt` and per-check status/log files are uploaded as evidence.
The video probe clears old fullscreen markers before its action so the prior
B8a/B8b events cannot satisfy its assertions.

**B8a/B8b remain blocking**, as do all other checks. The workflow requires all
three drivers to return zero and SUMMARY counts of **18 A rows / 20 B rows**:
the B rows are **18 blocking + 2 explicitly advisory**. A missing result row,
any blocking `**FAIL**`, or a driver timeout still fails CI. Evidence collection
after the video probe is independently bounded (3 × 60 s). Software-rendered
video on swiftshader is not representative; founder/QA physical-device P1
validation is still required and is not relaxed by this emulator-only policy.

M2.3 host/static regressions run in CI before the build and locally with:

```bash
python3 -B -m unittest discover -s tools/tests -v
```

These check the unconditional DUMP registration, successful-vs-failed Gradle
mapping-task diagnostics, the real video parent/child scripts with mocked adb
(PASS/FAIL/TIMEOUT/partial results), and that B7/B8a/B8b failures and missing
results still fail the workflow gate. They are not Android runtime evidence.

It is **emulator evidence only** — no W0 test (T-xx/P-x) is marked PASS by it;
device statuses come only from the founder's runs. The hook-delivery channel
decision (cold `am start` + in-process broadcast receiver instead of warm
`am start`) is documented in §2.4.1 and was forced by the emulator's system
behaviour; it is flagged to the Lead in the M2 completion report.

## 10. M3a — popup and offline-network lab (v0.3.0-m3a)

M3a only; service-worker/blocklist and cursor work remain **M3b, not implemented**.
All seven popup cases are bundled under `assets/m3/`, served on two **distinct
local HTTPS origins**: `appassets.androidplatform.net` and
`w0-secondary.invalid`. Both are resolved by WebViewAssetLoader, never DNS.
Missing local assets return a local response, not a network fallback. Lab
WebViews block network loads; inline-only CSP forbids external resources and
connects. The existing browser still loads a URL only when the tester explicitly
opens it (brief §1.5); the new M3 driver uses **local pages only**.

### Controls and policy comparisons

Tests → Popup policy cycles **1 transient third WebView / 2 evict standby /
3 actual new tab without WebViewTransport**. Settings has the same selector.
Select a popup case, then press **OK** on the focused page button/link. The app
tracks its **own native OK/Enter timestamp**, accepts ages 0–800 ms, and blocks
the 1200 ms delayed cases. WebView's `isUserGesture` is logged, not trusted.
Cross-origin destinations **always prompt**, even with a recent gesture;
Block is initial focus, Back blocks, Allow explicitly consents. Cross-origin
redirect hops are also held for consent before their content is served.

The seven cases are same-origin open, cross-origin open, delayed popunder,
native target=_blank anchor, redirect chain, delayed popunder + cross-origin
redirect (C-30), and a window.opener/postMessage round-trip. They run under all
three policies. Policies 1/2 preserve the real transport-backed opener round-trip;
policy 3 deliberately records `POPUP_OPENER_UNAVAILABLE` from the actual child
page (the trade-off of **no transport**, not a claimed working opener).

Policy 1 permits **≤3 total live instances** including prewarm; policies 2/3
permit **≤2**. Nested/busy windows are denied. A data-only, local-target-only
`W0Lab.prepare(url)` JS bridge supplies the URL absent from `onCreateWindow` so
policy 3 never needs a throwaway transport view. It cannot open windows or set a
gesture timestamp; it is installed only on the lab opener and removed on exit.
R8 keeps the annotated method name. This is a throwaway comparison lab, not a
production popup implementation or a persistent site allow-list.

Tests → **Airplane test (local)** opens an offline page and logs
`AIRPLANE_TEST {nonLocalRequests:0}`. Network snapshot logs both the counter
since that test and the process-total counter. This measures WebView
`shouldInterceptRequest` attempts, **not OS/provider packets** or a physical
P5 run. No Wi-Fi/device settings are changed. Safe Browsing applies to all live
views and logs `before`, `requested`, `afterReadback`, `featureSupported`,
`runtimeEnableEffective`, and `flavor`; alt's manifest opt-out is retained.
The privacy-policy URL API and explicit Safe Browsing startup APIs are not used.

### adb hooks (same DUMP-gated, package-targeted in-process channel)

```bash
# Cold start without extras first (full component works for both flavors)
adb shell am start -n dev.tvbrowse.w0harness/dev.tvbrowse.w0harness.EntryActivity
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action set_popup_policy -e w0h.value 1
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action popup_scenario -e w0h.value same
# Wait for LAB_PAGE_READY, then real OK (no hook fabricates its timestamp)
adb shell input keyevent 23
# For a visible cross-origin prompt, choose allow OR block:
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action popup_confirm -e w0h.value allow
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action popup_close
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action airplane_test
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action network_snapshot
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action set_safe_browsing -e w0h.value true
```

`popup_scenario` values: `same|cross|delayed|blank|redirect|c30|opener`.
`set_popup_policy`: `1|2|3`; `popup_confirm`: `allow|block`;
`set_safe_browsing`: `true|false`. Invalid values log `ADB_HOOKS_IGNORED`.
All new Tests entries are non-text, D-pad focusable with visible focus styling.

Expected evidence: `POPUP_DECISION` (policy/scenario, own gesture age, decision,
first URL, total live count), `POPUP_WEBVIEW_CREATED` or `POPUP_NEW_TAB`,
`POPUP_FIRST_URL` (observed, not guessed), `POPUP_CONFIRM_OFFERED/RESULT`,
`POPUP_PAGE_FINISHED`, `POPUP_OPENER_ROUNDTRIP/UNAVAILABLE`, `POPUP_CLOSED`,
`SAFE_BROWSING_APPLIED`, `NETWORK_SNAPSHOT`, `AIRPLANE_TEST`.
`url` is the event destination; `firstUrl` is null until observed and then
retains the child's **first** navigation even across redirect hops.
The blocking C-suite asserts native markers, not just successful adb sends.

### One-file evidence and CI

**Pull existing logs first:** `run-m3.sh` explicitly clears the selected app's
data at entry for a deterministic fresh-process/offline baseline. Both run
scripts overwrite their chosen output directory's SUMMARY.md/results.tsv;
use a new directory for each run. `run-m2.sh` retains its M2 sequence but
uses bundled pages instead of its old external example/wiki URLs.

```bash
tools/run-m2.sh dev.tvbrowse.w0harness ./evidence/m2
tools/run-m3.sh dev.tvbrowse.w0harness ./evidence/m3
# alt: use dev.tvbrowse.w0harness.alt
```

Both scripts write `SUMMARY.md` with a marker PASS/FAIL table, the **app session
header's build SHA** (UNVERIFIED if unavailable), and device props. Their EXIT
trap builds **one sibling archive** (`m2.zip`/`m3.zip` when zip is available,
otherwise `.tar.gz`), including summary, logs and PNGs. Nonzero/incomplete runs
are explicitly FAIL, not fabricated passes. Upload that one archive.

CI uploads the archives as `w0-harness-run-archives-<head-sha>` alongside the
existing APK, benchmark and emulator bundles. `emulator-m3-checks.sh` wraps the
same driver with explicit emulator provenance. **All 28 existing C checks remain blocking** (M3b adds eight; see §12):
fresh/offline/Safe Browsing, 21 page×policy cases, explicit cross-origin deny,
Tests D-pad traversal and final zero-network snapshot after normal-tab lab
exit (`about:blank`, no external request), including restored network-setting
state. The R1 regression check opens bundled `m3/normal-blank.html` in a
normal non-lab tab, presses OK, and requires source/target to finish in the same
WebView and tab, multiple windows disabled, and no `POPUP_*` events. Multiple
windows are enabled only on lab opener/child views and disabled on the opener
at lab end; ordinary browsing keeps pre-M3a same-view `_blank`/gesture
`window.open` behavior. A/B gates are unchanged;
B8c/B8d retain only their already-approved emulator advisory policy. C runs
before B because B's advisory video probe can wedge the emulator.

**Alt install diagnosis:** the emulator job previously assembled **only standard**
and then tried to install the nonexistent alt APK from that fresh runner.
It now assembles both debug APKs, captures the actual install output, and runs
the existing **full A-suite as the alt smoke test**, followed by C on alt when
smoke succeeds. This item's separate budget is **1 hour / 2 CI runs**; if still
unavailable, its STATUS.txt says **UNVERIFIED** and standard C remains mandatory.
No physical-device results are implied by any of these emulator checks.


## 11. M2.4 — long-press OK toggle (0.3.1-m2.4)

**Historical M2.4 behavior below is superseded by M2.5 §13 for held timing.**

Founder finding: on the Haier physical remote, long OK showed the HUD once and
then stopped working. The old handler only showed it when hidden, and only
recognized DPAD_CENTER. The shared activity now uses the pure JVM-tested
`LongOkPolicy` reducer. In Browser, a qualifying UP toggles regardless of HUD
visibility/focus, is consumed to prevent a click, and logs duration/key code.
Repeated DOWN events for all three OK codes are consumed without toggling;
short presses still click (the original DOWN/UP pair is dispatched on short
release in Browser). Buffering initial DOWN is necessary because WebView HTML
buttons can click on Enter DOWN, before a hold is known. Canceled buffered
releases are discarded, and leaving/stopping Browser cannot replay a stale key.

The blocking emulator regression runs before A/B/C (unchanged gates):

```bash
tools/emulator-m24-checks.sh dev.tvbrowse.w0harness ./acceptance-out-m24
```

It uses the bundled `m24-long-ok.html` click sentinel (no external resources),
asserts HUD Back focus, runs `adb shell input keyevent --longpress 23` twice and
`adb shell input keyevent --longpress 66` twice, and requires four alternating
hide/show events, four `LONG_OK_DETECTED` records ≥600 ms, repeated DOWNs and
**no HUD/page click**. A short-OK positive control then must click the page.
UI dumps, screenshots, native logs and SUMMARY.md join the emulator artifact.

API 34's shell injector uses the system `long_press_timeout` and can reuse the
initial timestamp on UP. The check temporarily sets that timeout to **650 ms**
(and restores its previous value on exit). The reducer retains the greatest
matching repeat/UP event duration; it does **not** trust FLAG_LONG_PRESS or
wall-clock queue delays. This lets the exact requested adb commands test the
unchanged 600 ms threshold rather than silently testing a shorter press.

**Physical remote: NOT TESTED by the agent.** Founder must re-test repeated
long OK with the HUD hidden/shown and a HUD button focused, plus short clicks,
on the Haier remote. Keyboard Enter/numpad Enter can be checked separately.
Emulator/JVM PASS is not a physical-device fix confirmation. M3b was held until
the founder authorized the separate follow-up below.


## 12. M3b — local SW comparison and basic View cursor

This is a W0 lab, **not FR-17 filtering or the FR-02 production cursor**.
No real filter lists, remote resources or harness-driven Turtlecute requests are
introduced. `assets/test-blocklist.txt` contains exactly **two reserved `.invalid`
hosts**; the parser rejects non-reserved hosts and lists over 20 entries.
Matching is exact host, HTTP(S) only; it is not a subdomain/rule engine.

### P2 control and P7 worker phases

The list and cursor are **OFF on fresh data**, persisted only after an explicit
setting change. With the list off and before opening the SW lab, no SW API/client
is installed: normal WebView is the P2 Turtlecute control. Choosing the external
Turtlecute reference remains a **manual device experiment**, never part of the
local automated driver. After a probe, wait for `SW_PROBE_STOPPED` before using
that control; return list/cursor to OFF. A process restart before P2 is safest.

**Tests** has D-pad entries for SW open, blocklist toggle, run with client, run
without client, and stop. Settings has the blocklist toggle too. The probe uses
only `https://appassets.androidplatform.net/assets/m3b/sw.html` and its local
worker. The page is inert until native guarded `w0Start()`; both it and the
cursor page are **outside** the worker-only `/assets/m3b/worker/` scope, so an
orphan registration cannot update on ordinary local-page navigation. Feature checks require `SERVICE_WORKER_BASIC_USAGE`,
`SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST` and `SERVICE_WORKER_BLOCK_NETWORK_LOADS`.
Missing support logs `SW_FEATURES` + `SW_PROBE_SKIPPED`, does not touch the
controller and does not crash. Provider exceptions are logged, not swallowed
into emulator PASS; unsupported-provider runtime remains a separate device test.

`SW_PROBE_READY` precedes each requested run; results separate `mainBlocked`
(WebView interception) from `workerBlocked` (SW interception), attempts, statuses,
list/client state and an independent network guard. Expected shipped-list phases:

| List | SW client | Worker blocked | Main blocked | Fetch statuses |
|---|---|---:|---:|---|
| OFF | ON | 0 | 0 | 503, 503 (independent local-only deny) |
| ON | OFF | 0 | 0 | -1, -1 (provider network guard rejects fetch) |
| ON | ON | 2 | 0 | 403, 403 (test-list interception) |

**Zero counted blocks does not mean traffic was allowed.** All phases keep
`serviceWorkerWebSettings.blockNetworkLoads=true`, including the no-client
baseline. The client serves only local assets or local denial responses, and the
worker accepts only the two shipped fake names. No real network comparison or
OS packet-capture claim is made. The worker has no fetch handler, autonomous
fetches, imports or timers; only explicit message requests fetch test URLs.

Stop waits for in-flight fetch results, registration completion and unregister
acknowledgement, removes the client and restores the previous global SW network
setting. Normal navigation/reload/tab changes while probing request stop and
log `SW_NAV_DEFERRED`: **wait for `SW_PROBE_STOPPED`, then retry**. Abrupt activity
teardown/renderer loss retains a fail-closed guard and logs `SW_GUARD_RETAINED`;
**force-stop/relaunch before P2** in that case (not silently a clean control).

### T-08 cursor comparison

Tests → **Cursor mode (basic)** opens a local centered click target and enables
an imperative overlay `View` above the WebView host. **Blue (186)** toggles
cursor/focus; Settings offers the same toggle and injection-mode selection.
D-pad moves 16 dp per initial key DOWN; OS hold repeats accelerate to 32 dp at
repeat 4 and 64 dp at repeat 10; position clamps to the viewport. No physics or
Compose state update occurs per move/frame. Short OK injects either:

* `synthetic_touch`: touchscreen/finger `ACTION_DOWN` + `ACTION_UP`;
* `mouse_hover`: mouse `ACTION_HOVER_MOVE` plus mouse-source primary `ACTION_BUTTON_PRESS/RELEASE` generic-motion click
  (`actionButton=BUTTON_PRIMARY`, pressed/released button state). Chromium uses
  those changed-button events for DOM mouse down/up; mouse-source touch DOWN/UP
  alone is not a click.

**Non-SDK experiment limitation:** Android exposes `getActionButton()` but not
its setter in the public SDK. The mouse lab attempts the platform
`setActionButton(int)` via guarded reflection, **without hidden-API exemptions,
privileged permissions or a touch fallback**. If the platform refuses it,
`CURSOR_INJECTION_UNAVAILABLE` is logged, no crash/keyboard click is generated,
and mouse comparison is BLOCKED on that device (never a PASS). This is a W0
compatibility result/dependency, not an approved production input architecture.
The blocking emulator gate still requires a real mouse DOM click.

`CURSOR_INJECT` records native actions, changed button, acceptance, source, mode and position; DOM
`W0_CURSOR_CLICK` / `W0_CURSOR_HOVER` are independent positive controls. Menu and
M2.4 long OK still toggle HUD; HUD focus/navigation remains normal, with cursor
hidden while HUD is shown or Browser is not visible. Cursor scheduling is
stopped in background/teardown. Blue is optional hardware: use Settings or adb
on remotes without that key.

`CURSOR_FRAME_STATS` logs sample count, nearest-rank p50/p95/max and buckets
(<16.7 / 16.7–33.3 / >33.3 ms). These are **Choreographer callback intervals**
during movement plus a 150 ms trailing sampling window, capped at 1200 samples,
not WebView render durations or a physical-TV performance PASS. Idle gaps are
excluded. Compare modes on the target physical remote/device before drawing
performance conclusions.

### M3b adb surface and blocking evidence

Use the same DUMP-permission shell broadcast as the existing hooks:

```bash
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action sw_probe
# Wait for SW_PROBE_READY; list is initially OFF. Run these phases in order:
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action sw_run -e w0h.value client
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action set_test_blocklist -e w0h.value true
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action sw_run -e w0h.value no_client
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action sw_run -e w0h.value client
# Wait for each SW_PROBE_RESULT before the next phase, then:
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action sw_stop
# Wait for SW_PROBE_STOPPED, then:
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action cursor_page
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action cursor_mode -e w0h.value mouse_hover
```

Other hooks: `blocklist_snapshot`; `set_test_blocklist true|false`;
`set_cursor true|false`; `cursor_mode synthetic_touch|mouse_hover`;
`cursor_center`; `cursor_move KEY:REPEAT` (key 19–22, repeat 0–100; diagnostic
movement, not an OS hold claim). Invalid values log `ADB_HOOKS_IGNORED`.

`tools/run-m3.sh PACKAGE OUTPUT` / `tools/emulator-m3-checks.sh` now run
**36 blocking checks**: the existing 28 plus defaults, SW three-phase comparison,
both cursor native/DOM click models, real D-pad + diagnostic acceleration/clamp
+ nonempty frame distribution, long OK/Menu no-click regression with cursor
active, real Blue focus toggle, and clean exit with list/cursor OFF. Tests-menu
D-pad traversal includes all new entries. SW comparison is **NOT TESTED** only
when feature support is absent (the skip handler must still validate); a broken
supported provider, missing result, held click or missing DOM click fails.
Both installed flavors run this sequence. Existing A/B/M2.4 gates remain
blocking and B8c/B8d alone remain advisory.

The driver's existing `SUMMARY.md` and single sibling zip/tar.gz include M3b
logs and cursor screenshot, app SHA and device props, including partial failures.
It temporarily sets shell `long_press_timeout=650` for the hold check, restoring
the prior setting on EXIT; app long-OK threshold remains 600 ms.
**Pull existing evidence first: this driver clears the chosen app's data.**

Host/static checks and pure JVM rules do not substitute for emulator results;
none substitutes for physical Haier/other-device P7/T-08 validation.
**Physical device and unsupported-provider runtime: NOT TESTED by the agent.**


## 13. M2.5 — long OK while held + fresh Home navigation root (0.4.0-m2.5)

Founder F1/F2 were recorded from the Haier remote in the Lead's manual findings
report (not independently reproduced on physical hardware by this agent).

**F1:** `LongOkPolicy` now toggles on the first matching repeat DOWN whose
elapsed event duration is ≥600 ms **or** whose FLAG_LONG_PRESS is set, never on
UP. The press retains a toggled bit, so later repeats and UP are consumed with
no second toggle, keyboard replay, HUD activation or cursor injection. Matching
initial DOWN and key/downTime are required; canceled/non-Browser streams cannot
initiate a toggle. A long UP without a qualifying held repeat is consumed, not
replayed into a page. Short presses remain buffered/replayed as before.
`LONG_OK_DETECTED` now includes `phase:"held"`. The still-blocking M2.4 emulator
check additionally requires DOWN → detection → HUD toggle → UP for each of the
four holds, and rejects release-time toggles. Its 650ms shell timeout is still
temporary/restored; the app threshold remains 600ms, with the explicit native
long-press flag alternative. No timer or new remote mapping was introduced.

**F2:** both Home typed Go and Home test-list selection mark the pending URL as
an explicit Home navigation. When that load commits in its active tab, its
WebView history and app-owned stack become a single new root, with scroll/title
reset and old saveState bundle discarded. `HOME_NAV_ROOT {tabId,url,stackSize,index}`
logs the commit. The commit-visible callback (page-finished fallback) checks the
pending request against the current load's original URL so server redirects can
settle at the new root, while unrelated/stale finishes cannot reset a later
page. The marker is removed once committed: subsequent in-page links build
history normally. Regular adb URL loads, explicit tab actions, restore,
popup-lab and SW-lab loads **do not** set that Home-only marker. The SW cleanup
navigation deferral remains in force.

New diagnostic hook (same Home queue, only accepted while Home is visible):

```bash
adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness \
  -e w0h.action home_url -e w0h.value https://appassets.androidplatform.net/assets/m25/example.html
```

The blocking F2 emulator driver runs **offline stand-ins**, not real network
requests to Example.com or Wikipedia:

```bash
tools/emulator-m25-checks.sh dev.tvbrowse.w0harness acceptance-out-m25
```

It clears the selected app's data (**pull prior logs first**), opens the local
Example stand-in through the shared Home queue, presses Back to Home, opens the
local Wikipedia portal through that queue, hides HUD and presses real OK on its
focused English link. Three real Back presses must give portal → Home → activity
exit. Native PAGE_FINISHED/STACK_NAV/BACK_DISPATCH and exactly two single-entry
HOME_NAV_ROOT records must agree; any Example revisit, extra root at an in-page
link, missing activity finish, nonlocal request or entry into a lab fails.
SUMMARY, raw logs and a portal screenshot join the emulator artifact and job
summary. This checks the navigation model, not live Wikipedia compatibility.
Existing A/B/C and the upgraded M2.4 gates remain blocking; B8c/B8d stay advisory.

**Physical remote/site retest: NOT TESTED by the agent.** Founder should verify
hold-time HUD response (not release), one toggle per hold and no click in focus
and cursor modes, Menu/short OK unchanged, then the actual Example.com → Home →
Wikipedia → English → Back → portal → Back → Home → Back → exit sequence. Confirm
Device Info shows `0.4.0-m2.5` (alt suffix where applicable) and the new build SHA.

## M2.7: process timer ownership, relaunch regression, local media

Android's WebView API explicitly documents `pauseTimers()` as pausing **all
layout, parsing and JavaScript timers for all WebViews**, not just the receiver;
`resumeTimers()` resumes them all. Both call `checkThread()` before invoking the
provider. Source read before implementation:
[AOSP WebView.java, Android 14, lines 1366–1383](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-14.0.0_r1/core/java/android/webkit/WebView.java#L1366-L1383),
[API reference](https://developer.android.com/reference/android/webkit/WebView#pauseTimers()).
Destroying an Activity/pool must not discard process-wide timer intent. See the
assignment's confirmed same-process device trace (R1), not a per-view assumption.

`HarnessApplication.webViewTimers` is the single-purpose owner; it weakly tracks
valid WebView handles and keeps a pure `WebViewTimerState`. Empty-pool resume is
pending until creation in `createWebView`, `ensurePrewarm`, or the popup lab.
Only a successful native call acknowledges an effect. A background creation
cannot resume timers. onPause marks a handle owner non-resumed before onStop,
so even a deferred resume cannot run during that lifecycle gap. Activity identities prevent a late old Activity stop from
pausing a newer resumed Activity. No AppState timer flag, Activity reference, UA
or blocklist change. `WEBVIEW_TIMERS {action,applied,via,liveInstances,paused}`
reports pending/no-op/failed calls as applied=false. `WEBVIEW_PROCESS` identifies
PID and a distinct Activity instance UUID on each creation.

Fail-first evidence is committed in `tools/evidence/m27-fail-first.txt`.
It is a **host simulation, not an emulator/device result**, of main's literal
empty lifecycle loops and the documented global native state; it invokes the
same `check-m27-log.py` as the real adb gate. To reproduce (expected exit 1):

```sh
git show 32b71e63989bf41875c5d712c7f7c78148ae139f:prototype/w0-harness/harness/src/main/java/dev/tvbrowse/w0harness/web/WebViewPool.kt > /tmp/m27-main-pool.kt
python3 -B tools/m27-fail-first.py /tmp/m27-main-pool.kt
```

The blocking gate `tools/emulator-m27-checks.sh` navigates the normal Home URL
entry with verified D-pad/OK and IME Done, Back-exits, verifies PID survives,
relaunches **without force-stop or clear**, and loads the timer page again.
Both 500 ms timeouts and animation-frame callbacks must appear, the second
within 5 s of load, with a deferred applied=true resume through a real handle.
An OS-killed/replaced PID fails; it is not retried as a cold-start substitute.

Tests offers **P1 fullscreen video (local clip)** and **P1 video (network)**.
The local 25 s testsrc2 + running timestamp + quiet 440 Hz sine clip is original
synthetic media, H.264 Constrained Baseline level 3.0, yuv420p, 480×270 at 24 fps,
AAC-LC stereo 44.1 kHz, 1,058,068 bytes. No third-party movie content is bundled.
Reproduce with `pip install imageio-ffmpeg==0.8.2` then
`python tools/generate-m27-clip.py` (requires the named DejaVu font; glyphs only
are rendered, no font file is bundled). The committed script prints the exact
ffmpeg command. Both pages have passive M27_VIDEO playing/timeupdate(1,5 s)/error
and avc1/mp4a, ac-3, ec-3 canPlayType diagnostics. They do not autoplay/preload.
The local media UI probe is isolated and **advisory** under swiftshader; it must
not turn an unavailable codec, unverified focus or timeout into playback PASS.
A source HEAD/host decode is not physical TV playback evidence.


### M2.7.1: local media runs LAST, independently advisory

Per [Lead review](https://github.com/storeregent/TVBrowser/pull/29#issuecomment-7290289307),
`emulator-m27-checks.sh` now contains only the unchanged blocking timer path.
The workflow completes M2.7 timers → M2.6 → M2.5 → M2.4 → C → A/B before
its separate **LAST device action** local-clip step (`continue-on-error: true`,
10-minute action deadline). The emulator-runner action terminates its emulator
when its script finishes, so this advisory action reboots the same persisted
AVD (`force-avd-creation: false`); it does not claim same-process continuity with
the blocking suites. No blocking device action follows it.

`emulator-m27-advisory.sh` starts its own logcat and fresh Home state, runs the
existing remote-only media probe with a 150s + 5s kill deadline, and snapshots
adb health **before and after** (also on child failure/timeout). Each phase records
`get-state`, `pidof`, and `am force-stop` stdout, stderr, and exact rc under
`acceptance-out-m27-video/`; commands are individually bounded to 10s + 2s.
The after snapshot captures the PID before force-stop. A missing PID may be
normal when the app is not running; inspect all three signals rather than
inferring a wedge from one command. Health diagnostics never imply playback.
Evidence and advisory summary are uploaded even on failure. A probe failure
remains UNVERIFIED/FAIL and cannot suppress an earlier blocking failure.

## M2.8: requested HUD URL and fullscreen remote routing

Source: assignment `prototype/handoffs/M2_8_ASSIGNMENT.md` on main and founder
N4/N5 report at main. Harness version **0.4.4-m2.8 / code 10**.

### Before coding: fullscreen behaviour sources

Read through GitHub API before implementation:
- [Chromium FullScreenView.java](https://github.com/chromium/chromium/blob/main/android_webview/java/src/org/chromium/android_webview/FullScreenView.java):
  the supplied fullscreen view renders HTML controls/subtitles; `requestFocus`
  notifies `mAwViewMethods`; `dispatchKeyEvent` forwards keys to that content
  implementation (Back UP can request fullscreen exit). A host FrameLayout
  holding focus is not that Chromium content path.
- [Official AOSP WebChromeClient.java (Android14)](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-14.0.0_r1/core/java/android/webkit/WebChromeClient.java):
  onShowCustomView gives the host the view to show; host must handle
  onHideCustomView; afterward content renders in the original WebView again.

The overlay is nonfocusable, FOCUS_AFTER_DESCENDANTS. We request focus on the
custom view, falling back to a focusable descendant, and log the actual focused
class/hasFocus/membership in the custom hierarchy. Keys are dispatched into that
hierarchy, never into the overlay or cursor injection. Short-OK uses the existing
LongOkPolicy DOWN/UP replay, now through the same fullscreen dispatch path as
D-pad. FULLSCREEN_KEY records actual dispatch, target, action, handled result,
and whether focus is in the custom subtree; delivered does not imply consumed
or video playback. The view may decline keys when a decoder is unavailable.

**Fullscreen long-OK policy:** retain the existing 600ms buffered recognizer,
but consume a qualifying hold/release without toggling the HUD and without
replaying a click. This intentionally chooses the assignment's allowed policy
alternative to passing a long hold through. Menu is also forwarded while
fullscreen; cursor interception is bypassed. Outside fullscreen the existing
Menu/long-OK/cursor policy is unchanged. Entry/exit clears buffered presses.
On exit, restore HUD Back if visible via its Compose FocusRequester; otherwise
restore WebView focus. FULLSCREEN_RETURN_FOCUS and a remote UI dump verify exit.

### URL rule

One added observable `requestedUrl`, set synchronously on Home queueing and
pool navigation (normal/Home load, retry/video/Tests paths, reload/history,
new/restored/switched tabs). `HudUrlRules.display` prefers pending request over
old actual URL, displaying `Loading · <url>` in muted text. An active-view start
or commit clears pending and displays the real URL, including redirects;
background tab callbacks cannot overwrite the active HUD. A ready live tab
uses its own actual URL immediately, and an empty tab clears the old address.
Five pure JVM cases cover precedence, redirects, repeat requests and blank tabs.

### Blocking gates and real FAIL-FIRST controls

`emulator-m28-checks.sh` uses verified D-pad/OK/normal URL input only, cursor OFF:
- A: open local A, Back Home, request B; the **first** UI dump after OK must show
  B and never A. The exact local-only `m28/slow.html` response sleeps 8s on the
  intercept background thread (not UI); M28_SLOW begin/end proves the dump was
  made before response completion. A missed delay window fails, not retries.
- B: open the inert local clip wrapper, focus/activate Go fullscreen, assert
  actual custom hierarchy focus, dispatch D-pad and short-OK DOWN/UP, hold OK
  without HUD toggle, Back/hide and verify page focus. This tests key delivery,
  not codecs. No Play button/autoplay is requested; decoder success is not a
  blocking predicate. The existing playback advisory remains LAST and advisory.

### M2.8.1: one-time FAIL-FIRST evidence, not a recurring gate

Per [Lead review](https://github.com/storeregent/TVBrowser/pull/31#issuecomment-7295932433),
the historical control build/run has been removed from the workflow entirely
(option a). CI now installs only the current APK and runs the **unchanged**
`emulator-m28-checks.sh` followed by every previous blocking suite. No historical
control install, second APK build, full-history checkout, or baseline device
probe precedes the real regression gates. The M2.7 playback advisory stays
separate, LAST and advisory. App code and fixed-build gates are unchanged.

The one-time real-Android evidence was captured in **push run 46536440691**,
head `c218104d46f887bcc2194af0462ee82aae217417`:
[workflow](https://github.com/storeregent/TVBrowser/actions/runs/46536440691),
[emulator job](https://github.com/storeregent/TVBrowser/actions/runs/46536440691/job/142264992686).
Its annotations confirm both required negative controls:

```text
M28 baseline a FAIL-FIRST confirmed at shared assertion, rc=1
M28 baseline b FAIL-FIRST confirmed at shared assertion, rc=1
M2.8 both blocking remote gate PASS (emulator only; not playback)
```

That run also passed the full old driver and local-clip playback advisory.
Emulator artifact **15436716837** (`w0-harness-emulator-m1.1-c218104`) contains
`acceptance-out-m28-baseline/{a,b}/`, `a-driver.txt`/`b-driver.txt`, and fixed
`acceptance-out-m28/` evidence. Full-driver archives: artifact **15436507043**.
These are historical emulator results, not physical-TV results or a claim that
new commits have passed without being tested.

The control was immutable main **28848eb** with ONLY identical slow local
response/asset and passive actual custom/DOM-focus diagnostics, no URL/focus/key
fix backport. Its negative driver rejected setup failures as proof. The prior
PR run **46536447949** hit adb `error: closed` in control-B setup before the
focus assertion; that invalid proof was correctly rejected. Repeating this
one-time control permanently in blocking CI added avoidable flake/device time.

`prepare-m28-baseline.py` and `emulator-m28-fail-first.sh` remain available for
**optional manual reproduction**, not invoked by the workflow. If reproducing,
fetch `28848eb7b4aa8bc0c4e2ebe974e6ff18e49822aa` explicitly before preparing the
control outside the checkout. The host preparation unit test uses synthetic
source excerpts to test archive/fixture/logging transformation without fetching
Git history, building an APK or contacting a device; it does not recapture
FAIL-FIRST evidence. Existing HUD/focus/key checker negative controls remain.

All previous blocking suites and summary thresholds remain unchanged. New gates
precede them. No physical-device fix/playback/performance claim is made.

M2.8 remote setup refinement: native WebView/virtual-child focus is checked in a
fresh UI dump and the inert clip wrapper passively logs `focusin` active-element
IDs. Only verified `fsbtn` focus may receive OK. This avoids relying on a
provider-specific accessibility text label for HTML buttons. The same passive
listener is copied into the baseline control; it never calls focus/click/play.
Control setup errors include diagnostic tails in annotations and cannot count
as either requested FAIL-FIRST assertion.

## M2.9: browser-owned fullscreen media actions (0.4.5-m2.9 / code 11)

The assignment was not yet present on main at task start; it was read at docs
PR32 head `f35e576d52f464673f3e8f03fbeb777f9048c2d4`, alongside the founder N5
report. This implements the user's matching explicit M2.9 brief; docs PR32 is
not merged/switched into this branch. Physical results in that report are
historical, not evidence of this new build.

### Sources read before the action implementation

- [Android14 WebView.evaluateJavascript source/docs](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-14.0.0_r1/core/java/android/webkit/WebView.java#L874-L894):
  asynchronous evaluation in the displayed page; call and callback on UI thread.
- [WHATWG Fullscreen spec source](https://github.com/whatwg/fullscreen/blob/main/fullscreen.bs),
  [fullscreenElement](https://fullscreen.spec.whatwg.org/#dom-document-fullscreenelement):
  identifies the fullscreen element, not the page's activeElement.
- [WHATWG HTML media source](https://github.com/whatwg/html/blob/main/source),
  [play](https://html.spec.whatwg.org/multipage/media.html#dom-media-play),
  [currentTime](https://html.spec.whatwg.org/multipage/media.html#dom-media-currenttime),
  [readyState](https://html.spec.whatwg.org/multipage/media.html#dom-media-readystate):
  play can reject (NotAllowedError/NotSupportedError); pause changes paused;
  setting currentTime seeks; HAVE_METADATA=1 provides duration, not proof of
  decoded frames. Source sections were read through GitHub API, not guessed.
- [Chromium FullScreenView](https://github.com/chromium/chromium/blob/main/android_webview/java/src/org/chromium/android_webview/FullScreenView.java):
  existing native key dispatch continues into content. That proves delivery,
  not which DOM node handles it or whether video reacts (the M2.8 gap).

### Action and fallback contract

Fullscreen short OK (23/66/160), Play-Pause85 toggle; Play126/Pause127 are
explicit; Left/Right21/22 and Rewind89/Fast-forward90 seek -/+10 seconds,
clamped to [0,duration]. Each completed press produces one action; held repeats
are consumed to avoid duplicate async toggles. Long-OK retains the M2.8 consume,
no HUD toggle/no click policy. Up/Down/other keys and Back keep native routing.

The WebChromeClient supplies its actual owning WebView at fullscreen entry;
the controller never chooses a later active tab. A serialized bounded queue
executes the bundled JS against that owner on UI thread, selecting fullscreen
VIDEO/AUDIO, then a video descendant, then the largest playing video in that
document. It does not traverse cross-origin iframes or move DOM focus. Pending
play promises are polled to settlement (2.5s bound, native 3s watchdog); errors,
timeouts and unknown JS results are logged, not promoted to playback success.
A random per-operation temporary property pins that same media element across
promise polls, removed on settlement/cancellation. Exit/destroy cancels queued
work and stale callbacks cannot steal focus or control a replacement session.

`found=false` alone triggers **exactly one original DOWN/UP pair** through the
M2.8 custom hierarchy. Script errors/unknown results are not falsely called
"no video" and do not replay a potentially already-executed action. Rejected
play does not disable autoplay policy or inject a second native click. A native
nonfocusable bottom label shows Playing/Paused/+10s/−10s/No video control for
1.5s without exposing Compose HUD or stealing key focus. FULLSCREEN_MEDIA logs
key/action/found/fallback/pausedBefore/pausedAfter/tBefore/tAfter/readyState/error.
The fields are actual JS state; they do not establish decoded/visible frames.

Passive diagnostics now record fullscreenchange, activeElement, paused,
currentTime and readyState. No passive observer plays/seeks/focuses anything;
no JavascriptInterface, action adb hook, touch tap or test-only page-action
bridge is added.

### Blocking gates and preserved delivery regression

`emulator-m29-checks.sh` opens the existing local clip by verified remote path,
verifies native page plus DOM Play focus, presses OK, requires metadata within
20s (explicit blocking failure otherwise), then verifies Go fullscreen focus
and enters. Two OK presses must each change paused; real Pause stabilizes seek
measurement, and real Rewind keys place the short looping clip away from its
end. Right must advance currentTime>=5s; Left must decrease>=5s. Assertions use
independent passive page observations AND browser FULLSCREEN_MEDIA JS result
fields, not FULLSCREEN_KEY delivery. Back/hide must restore actual page focus.
Swiftshader inability to reach metadata is a failure, never a skip.

M2.8's old focus/native-delivery/exit assertions are retained verbatim, now on
an inert **non-media fullscreen** fixture (`m29/fallback.html`), plus explicit
found=false/fallback=true checks. This is necessary because video keys now
belong to the browser and must not also be delivered to a possibly wrong DOM
button. It preserves the old routing contract on its intended M2.9 fallback
branch; M2.9 adds the stronger real-video outcome contract. Old HUD/timer/error/
Home/held-key/C/A/B gates are unchanged. M2.7 playback advisory remains LAST,
separate, and advisory. No new physical TV PASS claim.

### One-time FAIL-FIRST evidence (captured, never rebuilt in final CI)

On unchanged `41f35e1` app routing plus passive observations/new gate only,
commit **983abff94445c09107eff11876660b776b65250b**,
[push46611894750](https://github.com/storeregent/TVBrowser/actions/runs/46611894750)
(emulator job142521213048) failed at the **first real OK outcome**:

```text
M29_OUTCOME_FAIL toggle
before: paused=false currentTime=5.898798 readyState=4 fullscreen=true activeElement=fsbtn
after:  paused=false currentTime=11.052075 readyState=4 fullscreen=true activeElement=""
```

Remote Play/metadata/fullscreen setup completed; time advanced but paused did
not toggle. This is actual Android outcome evidence, not a host simulation or
setup failure. It does not prove activeElement stayed fsbtn after the key.
Exact annotation/provenance is in `tools/evidence/m29-fail-first.txt`.
No historical control build/run is retained. Final M2.9 gate is its own
**blocking**, timeout-bounded emulator action after the older full driver and
before the LAST M2.7 advisory, on a separate boot of the persisted AVD. A decoder
or metadata failure still fails M2.9, but cannot poison earlier blocking suites.

Historical M2.8 optional reproduction scripts must be paired with their pinned
M2.8 gate/assets from c218104, not the M2.9 fallback fixture used by today's
fixed-build native-delivery regression. Historical proof is already captured;
there is no reason to rerun it as a permanent CI prerequisite.

### M2.9.1 — local media byte ranges and bounded metadata setup

Lead review [7311477144](https://github.com/storeregent/TVBrowser/pull/33#issuecomment-7311477144)
authorizes this follow-up. Version **0.4.6-m2.9.1 / code 12**. The M2.9
`1fe8288` push remains actual seek-failure evidence (6.840604s → 0 after Right),
not proof of the root cause. Its PR run failed metadata setup. Do not replace
or reinterpret the earlier fail-first.

`LocalMediaServer` intercepts only local HTTPS `appassets.androidplatform.net/assets/**.mp4`
after the existing blocklist/local-origin policy. It uses `AssetManager.openFd`
and `AssetFileDescriptor.createInputStream` (asset-relative offset, descriptor
closed with stream), then skips to the selected range and bounds every read/skip.
`androidResources.noCompress += "mp4"` explicitly guarantees openFd support.
No sockets, new origin, external request, JS bridge or playback action is added.

The pure `MediaRange` parser implements single `bytes=a-b`, `bytes=a-`, `bytes=-n`:
206 includes Content-Range/Content-Length/Accept-Ranges; no Range returns200
with length/Accept-Ranges; malformed, multipart, overflowing, empty or
unsatisfiable ranges return416 with `Content-Range: bytes */length` and empty
body. End/suffix beyond EOF clamp to the asset. Missing/invalid assets return404.
`MEDIA_RANGE {path,range,status,start,end,length,error}` records actual responses.
Parser/header/bounded-stream JVM tests cover these boundaries and stream close.
References: [RFC 9110 range requests](https://www.rfc-editor.org/rfc/rfc9110.html#name-range-requests),
[Android AssetFileDescriptor source](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/java/android/content/res/AssetFileDescriptor.java),
[AndroidX default AssetsPathHandler source](https://github.com/androidx/androidx/blob/androidx-main/webkit/webkit/src/main/java/androidx/webkit/WebViewAssetLoader.java).

Passive M29_STATE now includes seekable ranges, networkState and event name at
fullscreen, seeking/seeked, loadstart/loadedmetadata/stalled/suspend/error,
play/pause and periodic fullscreen samples. It never changes media/focus.
`check-m291.py` adds proof of fullscreen seekable covering[0,25], actual206
serving, and seek events; it prints compact evidence in CI notice annotations.
All pre-existing M2.9 outcome assertions and M2.8 fallback checks are unchanged.

Only readyState<1 after20s permits **one** metadata SETUP retry. The failed
attempt navigation/media events are archived, `M29_SETUP_RETRY` includes media
events, then force-stop/clear/re-navigation/verified Play repeats from Home.
The second setup failure is terminal. Fullscreen/outcome actions run once,
outside this loop; no outcome assertion is retried. Pure-host executable
control-flow tests exercise ready-first, fail-then-ready, and fail-twice cases.
The old blocking driver is unchanged and the M2.7 clip advisory stays last.

M2.9.1 acceptance status and exact paired runs are maintained in PR33's §9 report;
host/JVM/emulator evidence is never a physical-device or frame-decode PASS.

### M2.10 — fullscreen routing, native focus and self-diagnosis

Assignment: `prototype/handoffs/M2_10_ASSIGNMENT.md`. Version **0.4.7-m2.10 / code13**.
The current branch starts after docsPR34; harness/workflow before changes match
`e1467ad`. Device symptom/root cause remains **UNPROVEN**; this work does not
claim a TV fix or physical-device PASS. Follow the founder's A/B check in the
assignment after Lead ACCEPT/founder merge.

- One Activity-owned `routeFullscreenKey(event, stage)` uses pure
  `FullscreenKeyRouter` for all ten specified media keys, independent of
  Compose screen/LongOkPolicy. Pre-IME overlay and Activity entries share the
  same state and bounded event-identity history (stage deliberately excluded).
  DOWN buffers, repeats consume, UP submits once or logs named
  orphan_up/canceled/long_ok/no_controller; all non-long drops show a label.
  OK holds >=600ms consume without HUD changes; the platform long-press flag
  also preserves the old adb-longpress consumption policy. Source/device are
  logged, not eligibility filters. Router state resets per fullscreen session.
- Settings → **Fullscreen key entry** toggles **pre-IME + activity** (default)
  versus **activity only**, applies immediately, persists and is in settings
  snapshots. No global media capture or site-specific hooks. Back is excluded
  from the reducer; uncanceled UP calls the existing host back callback at
  either active entry, preserving BACK_DISPATCH fullscreen_exit.
- Focus selects the first focusable descendant, never promotes the custom
  wrapper except an explicitly logged last resort. FULLSCREEN_FOCUS records
  actual class/depth/wrapperFallback. Wrapper/self focus no longer satisfies
  isInCustomHierarchy or the strengthened blocking M2.8 focus assertion.
- Closed-controller submit now logs error=controller_closed and gives feedback.
  Pure measured label logic reports signed actual seek delta, Seek did not
  move, measured Paused/Playing, No video in page, or No JS result: reason.
  Feedback lasts3s. **FALLBACK_ON_MISSING_JS=false**: js_timeout and unavailable
  JS fallback is prepared but OFF until the TV shows that diagnostic label;
  enabling it prematurely risks a delayed-JS double action. found=false
  continues exact native DOWN/UP fallback; no autoplay policy change.
- Each fullscreen entry shows a separate nonfocusable4s **Keys ready** banner
  with version/SHA/flavor/entry and logs FULLSCREEN_READY. It does not steal
  focus or replace the3s action label. Renderer crash exits fullscreen first,
  which closes controller and removes labels before teardown/recovery.
- New blocking remote gate enters **Tests → P1 local clip** with HUD visible
  (no URL entry/Menu shortcut), verifies built SHA/banner/descendant focus,
  OK→Right→Left→OK using unchanged M2.9 paused/time assertions, exactly one
  route/media per release, and host Back/hide/page focus. Runs in BOTH entry
  modes, real Settings row for A/B; no test action bridge/touch/JS injection.
  Existing M2.9 URL-path gate remains, along with all older blocking suites;
  M2.7 advisory remains last. CI checkout explicitly builds the PR head SHA,
  not an ephemeral merge SHA, so the banner is verifiable against run head.

Sources read before coding: AOSP
[ViewRootImpl](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/java/android/view/ViewRootImpl.java)
(ViewPreImeInputStage → IME → post-IME, handled pre-IME finishes delivery),
[ViewGroup.dispatchKeyEventPreIme/dispatchKeyEvent](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/java/android/view/ViewGroup.java)
(focused wrapper handles itself; otherwise delegates to focused descendant),
Chromium [FullScreenView](https://github.com/chromium/chromium/blob/main/android_webview/java/src/org/chromium/android_webview/FullScreenView.java)
(requestFocus forwards to AwViewMethods; dispatch handles Back itself, so host
must deliberately intercept Back) and
[AwContents FullScreenState](https://github.com/chromium/chromium/blob/main/android_webview/java/src/org/chromium/android_webview/AwContents.java)
(makes FullScreenView focusable/in-touch-mode). No reliance on Chromium-only
Back routing or on Back proving where other keys travel.

JVM tests cover named router drops, repeats/hold boundary, both sources, all
keys, same events at both entries→one action, and truthful measured labels.
Host controls reject wrapper focus and duplicate/missing route/media evidence.
One-time baseline focus evidence and exact final push/PR results are in the
PR's AGENTS§9 report; no recurring baseline build/control added to CI.

### M2.10.1 — verified native focus and pre-IME key traces

[Lead review7338721851](https://github.com/storeregent/TVBrowser/pull/35#issuecomment-7338721851)
requires this small follow-up, version **0.4.7-m2.10.1 / code14**.
Before every DOM-based button direction choice, the Tests/HUD-visible gate now
reads a fresh native UI dump. If no focused node is under android.webkit.WebView,
it sends Down only, at most6 times, and requires verification before considering
M28_PAGE_FOCUS. The visible Back/Reload HUD is required throughout setup;
verified Play remains mandatory. No Menu, URL, touch or JS action shortcut.

Consumed pre-IME media and Back events now call the existing KEY_EVENT logger
with stage=pre_ime; normal Activity events have stage=activity. A bounded shared
identity history suppresses double logging if an event is re-offered at Activity.
The logger counts initial Back DOWN exactly once in backKeyEventsSeen at either
entry, before the fullscreen host callback can hide the overlay. Isolated DOWN
and repeats remain traceable even without a subsequent UP. Router decisions,
media actions, fallback policy, labels and older gates are unchanged.

The existing exact-one ROUTE/MEDIA press checker additionally requires exactly
one staged KEY_EVENT DOWN and UP, so CI exercises the new trace, not merely a
static wiring check. Host controls reject missing/duplicate traces, HUD-native
focus mistaken for page focus, missing HUD, and verify the actual bounded
Down-only helper with ready/recovery/exhaustion cases. Final paired results and
historical M2.10 failure remain in PR35's AGENTS§9 report; no physical PASS claim.

### M2.10.3 — HUD-visible page-focus handoff and focus diagnostics

[Lead review 7352567837](https://github.com/storeregent/TVBrowser/pull/36#issuecomment-7352567837)
bumps the harness to **0.4.7-m2.10.3 / code 15**:
- `KEY_EVENT` records `focus` (`currentFocus?.javaClass?.name`) and
  `focusIsWebView` (`currentFocus === pool.currentWebView`), and pooled WebViews
  log `WEBVIEW_FOCUS {state, hasFocus, tabId}` from `setOnFocusChangeListener`.
- `WebViewPool.attach(wv)` requests `WebView` focus only when `!AppState.hudVisible`
  (hidden-HUD, error-panel, loading, crash-recovery, and fullscreen-exit focus
  paths remain unchanged), eliminating the HUD-visible `attach()` vs
  `BrowserScreen` `LaunchedEffect` focus ping-pong.
- Pressing `Down` from the visible `HudBar` over an uncovered page moves Compose
  focus down and explicitly calls `pool.focusPage()` so `currentWebView` owns
  real Android `View` focus.
- The blocking M2.10 gate (`check-m210.py hud-down` + `ready`) verifies zero
  `WEBVIEW_FOCUS` events before HUD `Down`, `WEBVIEW_FOCUS gained` with no `lost`
  before/during the first page key after `Down`, and `focusIsWebView=true` on
  that key across both entry modes. Emulator evidence only; no physical PASS claim.

### M2.10.4 — deterministic M2.10 setup for emulator K-1 (test-only)

[Lead review 7357634564](https://github.com/storeregent/TVBrowser/pull/36#issuecomment-7357634564)
keeps version **0.4.7-m2.10.3 / code 15** with zero Kotlin changes and hardens
M2.10 setup against **K-1** (emulator Chromium spatial-navigation drop of the
first `DPAD_RIGHT` after `WebView` gains focus, ~1/4 runs):
- `assets/m27/video-local.html` logs passive `M28_WINDOW_FOCUS {hasFocus}` on
  `window` `focus` (console only; no test bridge or synthetic focus/click).
- After HUD `Down`, `page_button` waits (bounded `≤3 s`) for both
  `WEBVIEW_FOCUS gained` and `M28_WINDOW_FOCUS` (`hasFocus=true`), plus a
  `500 ms` settle, before sending the first page key.
- Setup navigation (`page_button` only; never `action()` or `Back` checks)
  allows at most **one** logged `M210_SETUP_REPRESS {keyCode, reason}` per
  `page_button` call, and only when the previous identical key logged
  `KEY_EVENT` `DOWN`+`UP` with `focusIsWebView=true`, no `WEBVIEW_FOCUS lost`,
  and no `M28_PAGE_FOCUS` within the wait.

### M2.11 — W0 closure kit (0.4.8-m2.11 / code 16)

M2.11 packages the remaining W0 physical-device execution and reporting tools
without altering browser key, focus, or lifecycle behaviour:

1. **P1 sleep/wake trial recorder (no `adb` needed by founder)**
   - **Tests → "P1 sleep/wake trials (local clip)"** keeps the HUD visible,
     arms `P1TrialSession` (`P1_ARMED`), and opens bundled
     `m27/video-local.html`. Play and enter fullscreen with the TV remote;
     set the remote idle for `>=120 s` (5 min for full P1 protocol trials),
     then press any key to wake.
   - On the first key after `>=120 s` of no keys, `P1TrialRecorder` logs
     `P1_TRIAL` with `trial`, `idleS`, `keyCode`, `source`, `deviceId`,
     `variant` (`locked`/`unlocked`), `cursor` (`on`/`off`),
     `fullscreenBefore`/`fullscreenAfter`, `playingBefore`/`playingAfter`
     (from existing passive `M29_STATE` / `M27_VIDEO` diagnostics),
     `activityRecreated`, `customViewHidden`, `configChanged`,
     `firstKeyReachedApp`, `firstKeyResult`, `drop`, `drops`, and
     `dropReasons`.
   - Fullscreen displays a non-focusable top-right counter
     `P1 trial n · drops k` (`drop` = fullscreen lost, playback stopped,
     activity recreated, or first key ignored/dropped). Switch to Unlocked in
     **Settings → Activity variant** (and repeat ** Export all ** in **Logs**
     when finished) to record the 3 Unlocked control trials.
   - CI tests the `>=120 s` boundary via a `debug`-only `DEBUG_P1_CLOCK`
     broadcast hook (`src/debug/`); `release` and `benchmark` compile a no-op
     stub, and CI verifies `DEBUG_P1_CLOCK` is absent from `benchmark` APKs.

2. **Codex one-command physical-device runbook (`tools/run-w0-device.sh`)**
   - **Prerequisites:**
     - Physical Haier Android 14 TV connected via USB/TCP `adb` (`adb devices`
       shows a single `device`).
     - Local `<apk-dir>` holding the matching build's `standard` debug APK,
       `alt` debug APK, and `standard` `benchmark` APK (downloaded from CI
       artifacts `w0-harness-<sha>` and `w0-harness-bench-<sha>`).
     - ~35–40 minutes uninterrupted runtime (`p3-meminfo` samples host +
       sandboxed WebView renderer `dumpsys meminfo` every 60 s for 30 min across
       10 tabs).
   - **Dry-run check (no device changes):**
     ```bash
     prototype/w0-harness/tools/run-w0-device.sh --dry-run <apk-dir> /tmp/w0-dry
     ```
   - **One-command execution & upload path:**
     ```bash
     prototype/w0-harness/tools/run-w0-device.sh <apk-dir> reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/w0-device/
     ```
   - Installs `standard`, `alt`, and `benchmark` APKs; runs `run-m2.sh`,
     `run-m3.sh` (`standard` and `alt`), `benchmark` cold start ×3, and the
     30-minute 10-tab P3 `meminfo.sh` loop; pulls `w0logs` before any `pm clear`
     wipes package storage; records `device-props.sh` + installed build SHA
     (`SESSION_HEADER` / `FULLSCREEN_READY`); and writes
     `reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/w0-device/` plus its sibling
     archive via `bundle-evidence.py`.
   - Resumable per section (`<out>/.state/<section>.done`): re-running the exact
     same command skips completed sections and retries any `BLOCKED` /
     `NOT TESTED` section. Never touches Wi-Fi, airplane mode, or Private DNS.

3. **Draft W0 evidence report (`tools/w0-evidence-report.py`)**
   - Reads exported JSONL logs, `device-props.txt`, `meminfo` samples, and
     `.zip`/`.tar.gz` bundles and prints a draft Markdown D-2 assumption table
     (`A-01`, `A-02`, `A-03`, `A-05`, `A-12`, `A-13`, `A-18`, `A-23`, `A-26`):
     ```bash
     python3 prototype/w0-harness/tools/w0-evidence-report.py \
       reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/w0-device/ \
       -o /tmp/w0-draft-report.md
     ```
   - Enforces status rules (`NOT TESTED` when missing, `UNVERIFIED` when
     contradictory or mixed build SHAs, `emulator` labelled and never promoted
     to physical `PASS`, `founder-manual` files listed by path without
     auto-grading, and `A-01` `PASS` requiring `0/10` physical Locked drops plus
     `>=3` Unlocked control trials). Refuses `-o` paths inside
     `docs/validation/` or `reports/W0/`.

4. **Launcher banner & Known emulator issue K-1**
   - `res/drawable/tv_banner.png` (`320x180`) now reads `TVBrowse` /
     `W0 harness` / `validation build` with no milestone or version string so it
     does not go stale across releases.
   - **Known issue K-1 (emulator setup only):** On the API 34 x86 Android TV
     emulator, Chromium spatial navigation intermittently (~1/4 cold runs)
     consumes the very first `DPAD_RIGHT` (`keyCode=22`) immediately after
     `android.webkit.WebView` gains native focus without moving DOM focus
     (`KEY_EVENT` `DOWN`+`UP` logged with `focusIsWebView=true`, zero
     `M28_PAGE_FOCUS`). M2.10.4 mitigates K-1 strictly in test setup by waiting
     for `WEBVIEW_FOCUS gained` + `M28_WINDOW_FOCUS` (+ `500 ms` settle) after
     HUD `Down` and permitting at most one audited `M210_SETUP_REPRESS` during
     `page_button` setup only (never during `action()` or `Back` checks).

### M2.11.1 — P1 recorder survives process death, report integrity, CI infra classification (0.4.9-m2.11.1 / code 17)

Follow-up to the Lead review of M2.11 (PR #38, findings F1–F3). The recorder still only observes:
no key is consumed and no dispatch result changes.

1. **F1: process death is a drop, not a silent reset**
   - `P1TrialSession` stores `armed`, `variant`, `cursor`, `trials`, `drops` and the session id in the
     `w0_p1` prefs. Writes run on the LogIo thread, so the main thread does no disk writes (A6).
   - If the app cold-starts while the recorder is armed (the TV killed the process, or it crashed),
     `HarnessApplication` logs one `P1_TRIAL` with `drop: true`, `dropReasons: ["process_restarted"]`
     and `previousSession`, in the new session. The series then continues: the counter shows e.g.
     `P1 trial 6 · drops 1` the next time fullscreen opens.
   - **Founder flow after a restart:** open Tests → `P1 sleep/wake trials (local clip)` again. For
     the variant that is already armed this logs `P1_RESUMED` and keeps the trial numbers and drops.
     Do **not** clear app data. That would start a new series, and the report would mark it
     UNVERIFIED (see below).
   - A clean exit (Back out of the app, so the last activity finishes) logs `P1_DISARMED` with
     `reason: clean_exit`. A later cold start is then not counted as a drop. Arming the other variant
     starts that variant's own series (`P1_ARMED`).
   - Emulator gate: after the clean trial, `emulator-m211-checks.sh` force-stops the app while it is
     armed and relaunches it. `check-m211.py verify-restart` then requires exactly one
     `process_restarted` drop in a new session, with `trial` and `drops` each one higher than before
     and `previousSession` matching.
   - JVM: `P1TrialPersistenceTest` covers restore, resume, disarm and the persisted snapshot.

2. **F1: report integrity (`w0-evidence-report.py`, A-01)**
   - More than one `P1_ARMED` for the same variant, or a `P1_TRIAL` in a different session than its
     `P1_ARMED`, makes A-01 **UNVERIFIED**. The evidence names the reason:
     `re-armed: 2 P1_ARMED for variant locked` or
     `session change after P1_ARMED (locked: s-a -> s-b)`.
   - A recorded drop, including `process_restarted`, still gives **FAIL**, with the integrity reasons
     appended. Gaps in the record can hide drops but cannot invent them.

3. **F2:** the A-01 evidence now shows unlocked drops too, e.g.
   `0/10 locked drops, 2/3 unlocked drops, 1 process_restarted (...)`. Unlocked is still a control
   and does not change the status.

4. **F3: CI**
   - `emulator-m211-checks.sh` and the two armed reruns moved out of the M2.9 step into their own
     emulator step and boot: `M2.11 blocking P1 trial gate + armed M2.9/M2.10 reruns`, 15 min,
     blocking. It runs after the M2.9 step even if M2.9 failed, as long as the first emulator step
     passed.
   - Each blocking suite in the emulator steps (except `ci-m3-checks.sh` and the combined
     M1.1/M2 driver line) runs through `tools/ci-adb-guard.sh <label> <cmd...>`. The guard runs the
     command **once** and returns its exit code unchanged: no retry, no masking.
     - **Suite fails and `adb get-state` is not `device`:** the guard emits
       `::error title=BLOCKED (infra)::` with `adb get-state`, the emulator process (`pgrep`) and
       host `free -m`. It also appends that line to `acceptance-out-infra/BLOCKED.md`. The
       *Report check failures* step re-emits the line, because device steps hit the annotation cap,
       and the check summary shows it.
     - **Suite fails but adb is healthy:** the failure is annotated as a check FAIL, never as infra.
   - BLOCKED (infra) is a classification for triage only. The job still fails.
