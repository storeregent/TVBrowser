# External Code Review: `main` @ `e1467ad` (v0.4.6-m2.9.1)

> Shared by the founder in chat on 2026-12-02. Stored verbatim for traceability (read-only review; the reviewer modified nothing).
> Lead verification and disposition: `LEAD_TRIAGE_e1467ad.md` (same folder).

## Prioritized Improvements (as received)

1. **[Critical] YouTube and real-site fullscreen D-pad control failure (4 compounding bugs).** `mediaPlaybackRequiresUserGesture` stays true (NotAllowedError on `play()` from `evaluateJavascript`); the controller falls back only when `found == false`; `enterFullscreen()` focuses the outer wrapper; `fullscreen-media.js` drops paused videos, takes the first `<video>`, fails on live `Infinity`, and bypasses YouTube's `#movie_player` API.
2. **[Critical] Renderer crash during fullscreen leaves a dead black overlay.** `onRenderProcessGoneInternal()` never calls `fullscreenHost?.exitFullscreen()`.
3. **[High] Data race.** `shouldInterceptRequest()` (IO thread) → `popupLab.guard` → `labLiveCount()` reads the UI-thread `LinkedHashMap live` and `prewarm`.
4. **[High] The process-global `AppState` singleton leaks stale state across activity recreation / relaunch** (crashGuardTripped, pageError, popupPrompt, tabCount, hudVisible).
5. **[High] Main-thread disk I/O.** `ExitMarker.readPrevious()` calls `readText()` on the whole previous JSONL; `restoreSession()` loads synchronously; `fullscreen-media.js` is read on every fullscreen entry.
6. **[High] `UrlNormalizer` accepts `file://` and malformed schemes; WebSettings file/content access left at defaults.**
7. **[Medium] Test fixtures** (8 s `Thread.sleep`, 1 MB MP4, ADB hooks) ship in `src/main` and in benchmark APKs.
8. **[Medium] Non-SDK reflection** (`MotionEvent.setActionButton`); `CursorLab.shutdown()` is never called.
9. **[High] Test gaps:** FullscreenMediaController, fullscreen-media.js, TabPersistence, ExitMarker, LocalMediaServer.
10. **[Medium] Docs:** root README.md / .gitignore / reference README are empty; `docs/validation/validation-results.md` is still all ⏳.
11. **[Medium] CI:** builds APKs twice; `BUILD_TIME` busts the Gradle cache; hardcoded summary line counts; no debug lint.

## YouTube Fullscreen D-pad Root Causes (as received)

1. `evaluateJavascript` has no user gesture, plus `mediaPlaybackRequiresUserGesture`, plus no fallback on error.
2. `enterFullscreen()` makes the outer wrapper focusable (the child-focus fallback is dead code); `dispatchContentKey()` traps Up/Down; repeats are consumed (no hold-to-scrub).
3. `fullscreen-media.js`: paused filter, first-video choice, Shadow DOM / multi-video ads, live `Infinity`, no YouTube player API.
4. The default mobile UA serves m.youtube.com (touch UI; possibly CSS fullscreen without `onShowCustomView`); a renderer crash leaves the overlay stuck.
