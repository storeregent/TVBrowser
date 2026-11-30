# W0 Harness M2.8 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` @ `28848eb` (M2.7) |
| Source | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md`, findings N4 and N5 |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 1.25 h / 4 CI runs. S1–S5 apply |
| PR title | `W0 harness M2.8: HUD requested URL + remote keys reach fullscreen video` |
| Version | `0.4.4-m2.8` (code 10) |

## A. Defect N4: stale HUD URL (root cause confirmed)

`AppState.currentUrl` is set only in `HarnessWebViewClient.onPageStarted`. After a Home navigation, the HUD URL line shows the **previous** page's URL until `onPageStarted` arrives. On the founder's TV that takes 0.5–5 s.

### Required (A)

1. **Pending URL in the HUD.**
   - When a navigation is requested (`loadUrl`, both `fromHome` and normal; `retryPageError`; `openP1Video`; the Tests-screen page loads), set the HUD to the **requested** URL immediately.
   - While the page has not committed, show it as pending (for example "Loading · <url>" in the muted colour).
   - On `onPageStarted` / commit, show the real URL (redirects included) as today.
   - Back / forward / tab switch: show the target stack URL immediately.
   - Never show the previous page's URL for a new navigation.
2. **Keep it simple.** Prefer one small pure function, for example `HudUrlRules.display(requested, started, committed)`, with JVM tests. Do not add new ad-hoc flags to `AppState` beyond a single `requestedUrl` (or equivalent) state.
3. **Emulator gate (blocking), remote path only:**
   - Open local page A from Home, then Back to Home, then open local page B via verified D-pad + OK.
   - The **first** UI dump after OK must not contain A's URL in the HUD; it must contain B's (pending or final).
   - Use a local asset with an artificial delay (for example `shouldInterceptRequest` on a test-only `m28/slow.html` path that sleeps ~2 s on a background thread) so the race is reliably exercised.
   - The gate must FAIL on current main (show the evidence) and PASS after the fix.

## B. Defect N5: remote keys do not reach fullscreen video (root cause confirmed)

In `BrowserActivityBase.enterFullscreen`, `fullscreenOverlay.requestFocus()` focuses the **container**, because the overlay itself is `isFocusable = true`. The WebView custom view never receives D-pad/OK, so the founder sees no controls and cannot pause or seek; only Back works (activity-level callback). With cursor mode ON, keys work because `dispatchKeyEvent` intercepts them first.

### Required (B)
1. Before coding, read and cite how Chromium WebView's fullscreen custom view handles key events (Chromium `android_webview` source or official docs). No guessing.
2. Give key focus to the custom view, not the container. For example: the overlay is not focusable itself (`FOCUS_AFTER_DESCENDANTS`); after `addView`, make the custom view focusable and call `requestFocus()` on it, with a fallback to its first focusable descendant. Log `FULLSCREEN_FOCUS {target class, hasFocus}`.
3. Make sure the short-OK replay from `LongOkPolicy` reaches the focused fullscreen view. **Decide and document** what long-OK does in fullscreen (recommended: no HUD toggle while fullscreen; pass the key through).
4. When fullscreen exits, return focus deterministically (HUD Back if the HUD is visible, otherwise the page).
5. **Emulator gate (blocking), remote path only:**
   - Open the local clip via verified D-pad + OK → Go fullscreen → `FULLSCREEN_SHOW`.
   - Assert `FULLSCREEN_FOCUS` shows the custom view (or a descendant) has focus.
   - Press D-pad / OK and assert the key is **delivered to the fullscreen view hierarchy**: a focused-view key log, or a media event such as `M27_VIDEO pause/play` if the emulator supports it (advisory if swiftshader cannot play).
   - Back → `FULLSCREEN_HIDE` and focus returned.
   - It must FAIL on current main (focus on the container) and PASS after the fix.

## Version

`0.4.4-m2.8` (code 10).

## Rules

- All existing gates stay green on **both** push and PR at the final head. The M2.7 local-clip advisory stays advisory and last.
- No physical-device claims.
- AGENTS.md §9 report in the PR body. Do not merge. The founder merges after Lead ACCEPT.
